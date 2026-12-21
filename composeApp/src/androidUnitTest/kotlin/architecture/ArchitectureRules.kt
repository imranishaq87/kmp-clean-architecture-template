package architecture

import java.io.File

/**
 * A small, dependency-free checker for the template's Clean Architecture rules.
 *
 * It reads Kotlin source text (not compiled code) and looks at `package` declarations, `import`
 * statements and fully-qualified names. Comments are ignored. This keeps it fast and framework-free,
 * at the cost of not seeing anything that never appears in source text (see the limitations in
 * [ArchitectureTest]).
 */
internal enum class Layer(val segment: String?) {
    DOMAIN("domain"),
    DATA("data"),
    PRESENTATION("presentation"),
    DI("di"),
    CORE("core"),

    /** Files directly in the root package: platform entry points and the root composable. */
    ROOT(null),
}

/** A Kotlin source file with comments removed. */
internal class SourceFile(val path: String, text: String) {
    val code: String = text.replace(BLOCK_COMMENT, " ").replace(LINE_COMMENT, "")
    val packageName: String = PACKAGE.find(code)?.groupValues?.get(1).orEmpty()
    val imports: List<String> = IMPORT.findAll(code).map { it.groupValues[1] }.toList()

    /** The code after the `package` line, so the declaration itself is not counted as a reference. */
    val body: String = code.replaceFirst(PACKAGE, "")

    override fun toString() = path

    private companion object {
        val BLOCK_COMMENT = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)
        val LINE_COMMENT = Regex("""//[^\n]*""")
        val PACKAGE = Regex("""^\s*package\s+([\w.]+)""", RegexOption.MULTILINE)
        val IMPORT = Regex("""^\s*import\s+([\w.]+)""", RegexOption.MULTILINE)
    }
}

internal class ArchitectureRules(private val rootPackage: String) {

    /** Which app layers each layer may reference. DI and the root package compose everything. */
    private val allowedDependencies: Map<Layer, Set<Layer>> = mapOf(
        Layer.DOMAIN to setOf(Layer.DOMAIN),
        Layer.DATA to setOf(Layer.DATA, Layer.DOMAIN),
        Layer.PRESENTATION to setOf(Layer.PRESENTATION, Layer.DOMAIN, Layer.CORE),
        Layer.CORE to setOf(Layer.CORE),
        Layer.DI to Layer.entries.toSet(),
        Layer.ROOT to Layer.entries.toSet(),
    )

    /** The only external libraries the domain layer may import: the Kotlin standard library and coroutines. */
    private val domainAllowedImportPrefixes = listOf("kotlin.", "kotlinx.coroutines.")

    /** Framework namespaces the domain layer must not reference, even by fully-qualified name. */
    private val domainForbiddenNamespaces = listOf(
        "android", "androidx", "java", "javax", "platform", "org.jetbrains.compose", "org.koin", "kotlinx.serialization",
    )

    private val appReference = Regex("""(?<![\w.])${Regex.escape(rootPackage)}\.(\w+)""")
    private val typeDeclaration = Regex(
        """^\s*(?:(?:public|internal|private|protected|data|sealed|abstract|open|enum|annotation|value|inner|fun)\s+)*""" +
            """(class|interface|object)\s+\w+""",
        RegexOption.MULTILINE,
    )

    fun layerOf(packageName: String): Layer? = when {
        packageName == rootPackage -> Layer.ROOT
        packageName.startsWith("$rootPackage.") -> {
            val segment = packageName.removePrefix("$rootPackage.").substringBefore('.')
            Layer.entries.firstOrNull { it.segment == segment }
        }
        else -> null
    }

    /** Every file must live in a known layer, so new code cannot bypass the rules with a new package. */
    fun filesOutsideKnownLayers(files: List<SourceFile>): List<String> =
        files.filter { layerOf(it.packageName) == null }
            .map { "$it: package '${it.packageName}' is not in a known layer under $rootPackage" }

    /** Cross-layer references that the dependency table does not allow. */
    fun forbiddenLayerDependencies(files: List<SourceFile>): List<String> = files.flatMap { file ->
        val from = layerOf(file.packageName) ?: return@flatMap emptyList()
        val allowed = allowedDependencies.getValue(from)
        appReference.findAll(file.body)
            .mapNotNull { match ->
                val segment = match.groupValues[1]
                // A capitalised segment is a declaration in the root package, e.g. `<root>.App`.
                val to = if (segment.first().isUpperCase()) Layer.ROOT else Layer.entries.firstOrNull { it.segment == segment }
                if (to == null || to in allowed) null
                else "$file: ${from.label} must not depend on ${to.label} (${match.value})"
            }
            .distinct()
            .toList()
    }

    /** The domain layer may only use the Kotlin standard library and coroutines from outside the app. */
    fun domainFrameworkDependencies(files: List<SourceFile>): List<String> =
        files.filter { layerOf(it.packageName) == Layer.DOMAIN }.flatMap { file ->
            val badImports = file.imports
                .filterNot { it.startsWith("$rootPackage.") }
                .filterNot { import -> domainAllowedImportPrefixes.any { import.startsWith(it) } }
                .map { "$file: domain must not import $it" }
            val badQualifiedNames = domainForbiddenNamespaces
                .filter { ns -> Regex("""(?<![\w.])${Regex.escape(ns)}\.\w""").containsMatchIn(file.body.withoutImports()) }
                .map { "$file: domain must not reference $it.*" }
            badImports + badQualifiedNames
        }

    /**
     * The DI layer only wires things together: it declares Koin modules and start-up functions,
     * never its own classes, interfaces or objects (where business logic would otherwise creep in).
     * This is a heuristic: it cannot judge what a top-level function does.
     */
    fun typesDeclaredInDi(files: List<SourceFile>): List<String> =
        files.filter { layerOf(it.packageName) == Layer.DI }.flatMap { file ->
            typeDeclaration.findAll(file.body).map { "$file: DI must not declare types (${it.value.trim()})" }.toList()
        }

    fun allViolations(files: List<SourceFile>): List<String> =
        filesOutsideKnownLayers(files) + forbiddenLayerDependencies(files) +
            domainFrameworkDependencies(files) + typesDeclaredInDi(files)

    private val Layer.label get() = segment ?: "root package"

    private fun String.withoutImports() = replace(Regex("""^\s*import\s+[\w.]+.*$""", RegexOption.MULTILINE), "")
}

/** Loads the production Kotlin sources of this module from disk. */
internal object ProductionSources {

    /** Production source sets: every `src/<name>Main/kotlin` directory (commonMain, androidMain, iosMain, ...). */
    fun load(): List<SourceFile> {
        val srcDir = listOf(File("src"), File("composeApp/src")).firstOrNull { File(it, "commonMain").isDirectory }
            ?: error("Could not find the module's src directory from ${File(".").absolutePath}")
        return srcDir.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.endsWith("Main") }
            .flatMap { File(it, "kotlin").walkTopDown().filter { f -> f.isFile && f.extension == "kt" }.toList() }
            .map { SourceFile(it.relativeTo(srcDir).path, it.readText()) }
    }

    /** The app's root package: the longest package prefix shared by every production file. */
    fun rootPackage(files: List<SourceFile>): String =
        files.map { it.packageName.split('.') }
            .reduce { acc, parts -> acc.zip(parts).takeWhile { (a, b) -> a == b }.map { it.first } }
            .joinToString(".")
}
