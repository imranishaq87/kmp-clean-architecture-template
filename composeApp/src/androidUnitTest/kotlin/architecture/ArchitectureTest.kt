package architecture

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Enforces the Clean Architecture dependency rules on this module's production code.
 *
 * Rules (see the dependency rules table in the README):
 * - `domain` depends only on itself, the Kotlin standard library and coroutines: no `data`, `presentation`,
 *   `di`, `core`, Android, Compose, Koin, serialization or platform (iOS) APIs.
 * - `data` may depend on `domain`, but not on `presentation`, `di` or `core`.
 * - `presentation` may depend on `domain` and `core`, but not on `data` or `di`.
 * - `core` (design system) does not depend on any feature layer.
 * - `di` and the root package (platform entry points, `App`) may wire all layers; `di` declares no types.
 * - Every production file must live in one of these layers.
 *
 * Scope: every production source set (`commonMain`, `androidMain`, `iosMain`), so iOS-only Kotlin is
 * checked too. Test source sets are not checked, because tests may combine layers on purpose.
 *
 * Limitations: the check reads source text, so it sees imports and fully-qualified names but not
 * dependencies that never appear in the text (for example through type aliases or reflection), and
 * it does not check Swift code. It runs as an Android unit test because it needs file access on the JVM.
 * Its package is independent of the app package, so renaming the app package does not affect it.
 */
class ArchitectureTest {

    private val files = ProductionSources.load()
    private val rules = ArchitectureRules(ProductionSources.rootPackage(files))

    @Test
    fun everyLayerIsFoundSoTheChecksAreNotVacuous() {
        val layers = files.mapNotNull { rules.layerOf(it.packageName) }.toSet()
        listOf(Layer.DOMAIN, Layer.DATA, Layer.PRESENTATION, Layer.DI, Layer.ROOT).forEach {
            assertTrue(it in layers, "no production files found for $it; is the source scan pointing at the right directory?")
        }
        listOf("commonMain/", "androidMain/", "iosMain/").forEach { set ->
            assertTrue(files.any { it.path.startsWith(set) }, "no files scanned in $set")
        }
    }

    @Test
    fun everyFileIsInAKnownLayer() = assertNoViolations(rules.filesOutsideKnownLayers(files))

    @Test
    fun layersOnlyDependOnAllowedLayers() = assertNoViolations(rules.forbiddenLayerDependencies(files))

    @Test
    fun domainIsFreeOfFrameworksAndPlatformApis() = assertNoViolations(rules.domainFrameworkDependencies(files))

    @Test
    fun diOnlyWiresAndDeclaresNoTypes() = assertNoViolations(rules.typesDeclaredInDi(files))

    private fun assertNoViolations(violations: List<String>) {
        if (violations.isNotEmpty()) {
            fail("Architecture violations:\n" + violations.joinToString("\n") { "  - $it" })
        }
    }
}
