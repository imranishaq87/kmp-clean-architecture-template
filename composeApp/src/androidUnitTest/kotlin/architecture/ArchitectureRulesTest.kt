package architecture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Proves each rule in [ArchitectureRules] catches violations, using in-memory fixtures (no files on disk). */
class ArchitectureRulesTest {

    private val root = "org.sample.app"
    private val rules = ArchitectureRules(root)

    private fun file(pkg: String, vararg lines: String) =
        SourceFile("$pkg.kt", "package $pkg\n\n" + lines.joinToString("\n"))

    private fun assertFlags(violations: List<String>, vararg expected: String) {
        assertEquals(expected.size, violations.size, "violations: $violations")
        expected.forEach { e -> assertTrue(violations.any { e in it }, "expected '$e' in $violations") }
    }

    // --- layer dependencies -------------------------------------------------------------------

    @Test
    fun domainImportingDataIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.domain.model", "import $root.data.source.TaskDto"))),
        "domain must not depend on data",
    )

    @Test
    fun domainImportingPresentationIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.domain.usecase", "import $root.presentation.Foo"))),
        "domain must not depend on presentation",
    )

    @Test
    fun domainUsingAFullyQualifiedDataNameIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.domain", "val x: $root.data.Repo? = null"))),
        "domain must not depend on data",
    )

    @Test
    fun presentationImportingDataOrDiIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(
            listOf(file("$root.presentation.feature", "import $root.data.Repo", "import $root.di.appModules")),
        ),
        "presentation must not depend on data",
        "presentation must not depend on di",
    )

    @Test
    fun dataImportingPresentationIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.data", "import $root.presentation.State"))),
        "data must not depend on presentation",
    )

    @Test
    fun coreImportingAFeatureLayerIsFlagged() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.core.designsystem", "import $root.domain.model.Task"))),
        "core must not depend on domain",
    )

    @Test
    fun allowedDependenciesPass() = assertFlags(
        rules.forbiddenLayerDependencies(
            listOf(
                file("$root.data.repository", "import $root.domain.repository.Repo", "import $root.domain.model.Task"),
                file("$root.presentation.feature", "import $root.domain.usecase.Add", "import $root.core.designsystem.Theme"),
                file("$root.di", "import $root.data.Repo", "import $root.domain.Add", "import $root.presentation.Vm"),
                file(root, "import $root.di.initKoin", "import $root.presentation.Route", "import $root.core.Theme"),
            ),
        ),
    )

    @Test
    fun lookalikePackagesAreNotMistakenForTheApp() = assertFlags(
        rules.forbiddenLayerDependencies(listOf(file("$root.domain", "import org.sample.apple.data.Thing"))),
    )

    // --- domain framework independence ---------------------------------------------------------

    @Test
    fun domainImportingAndroidComposeOrIosIsFlagged() = assertFlags(
        rules.domainFrameworkDependencies(
            listOf(
                file(
                    "$root.domain.model",
                    "import android.util.Log",
                    "import androidx.compose.runtime.Immutable",
                    "import platform.UIKit.UIView",
                    "import org.koin.core.component.KoinComponent",
                    "import kotlinx.serialization.Serializable",
                ),
            ),
        ),
        "import android.util.Log",
        "import androidx.compose.runtime.Immutable",
        "import platform.UIKit.UIView",
        "import org.koin.core.component.KoinComponent",
        "import kotlinx.serialization.Serializable",
    )

    @Test
    fun domainUsingAFullyQualifiedFrameworkNameIsFlagged() = assertFlags(
        rules.domainFrameworkDependencies(listOf(file("$root.domain", "val id = java.util.UUID.randomUUID()"))),
        "reference java.*",
    )

    @Test
    fun domainMayUseStdlibAndCoroutines() = assertFlags(
        rules.domainFrameworkDependencies(
            listOf(
                file(
                    "$root.domain.usecase",
                    "import kotlin.math.max",
                    "import kotlinx.coroutines.flow.Flow",
                    "import $root.domain.model.Task",
                ),
            ),
        ),
    )

    @Test
    fun rulesOnlyApplyToTheDomainLayer() = assertFlags(
        rules.domainFrameworkDependencies(listOf(file("$root.presentation", "import androidx.compose.runtime.Composable"))),
    )

    // --- DI and layer membership ---------------------------------------------------------------

    @Test
    fun typesDeclaredInDiAreFlagged() = assertFlags(
        rules.typesDeclaredInDi(
            listOf(
                file("$root.di", "val dataModule = module { }", "fun initKoin() = Unit"),
                file("$root.di", "internal class PriceCalculator", "object Helpers", "fun interface Rule { fun x() }"),
            ),
        ),
        "class PriceCalculator",
        "object Helpers",
        "interface Rule",
    )

    @Test
    fun filesOutsideKnownLayersAreFlagged() = assertFlags(
        rules.filesOutsideKnownLayers(
            listOf(file("$root.util", "val x = 1"), file("org.other", "val y = 2"), file("$root.domain", "val z = 3")),
        ),
        "package '$root.util'",
        "package 'org.other'",
    )

    // --- parsing ------------------------------------------------------------------------------

    @Test
    fun commentsAreIgnored() {
        val commented = file(
            "$root.domain",
            "// import android.util.Log",
            "/** See [$root.data.Repo] and android.util.Log. */",
            "/* import $root.presentation.Vm */",
            "val ok = 1",
        )
        assertFlags(rules.allViolations(listOf(commented)))
    }

    @Test
    fun rootPackageIsTheLongestSharedPrefix() {
        val files = listOf(file(root), file("$root.domain.model"), file("$root.data.source"))
        assertEquals(root, ProductionSources.rootPackage(files))
    }
}
