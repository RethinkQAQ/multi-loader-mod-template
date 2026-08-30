import dev.kikugie.stonecutter.build.StonecutterBuildExtension
import dev.kikugie.stonecutter.controller.StonecutterControllerExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.maven

fun minecraftVersionParts(version: String): List<Int> = version.substringBefore('-')
    .split('.')
    .map { it.toIntOrNull() ?: 0 }

fun minecraftVersionAtLeast(version: String, major: Int, minor: Int, patch: Int = 0): Boolean {
    val actual = minecraftVersionParts(version)
    return actual[0] > major ||
        (actual[0] == major && actual.getOrElse(1) { 0 } > minor) ||
        (actual[0] == major && actual.getOrElse(1) { 0 } == minor && actual.getOrElse(2) { 0 } >= patch)
}

val Project.mod: ModData get() = ModData(this)
fun Project.prop(key: String): String? = findProperty(key)?.toString()

fun RepositoryHandler.strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
    forRepository { maven(url) { name = alias } }
    filter { groups.forEach(::includeGroup) }
}

val Project.stonecutterBuild get() = extensions.getByType<StonecutterBuildExtension>()
val Project.stonecutterController get() = extensions.getByType<StonecutterControllerExtension>()
val Project.common get() = requireNotNull(stonecutterBuild.node.sibling("common")) { "No common project for $project" }
val Project.commonProject get() = rootProject.project(stonecutterBuild.current.project)
val Project.commonMod get() = commonProject.mod
val Project.loader: String? get() = prop("loader")

@JvmInline
value class ModData(private val project: Project) {
    val id: String get() = modProp("id")
    val name: String get() = modProp("name")
    val version: String get() = modProp("version")
    val group: String get() = modProp("group")
    val author: String get() = modProp("author")
    val description: String get() = modProp("description")
    val license: String get() = modProp("license")
    val github: String get() = modProp("github")
    val mc: String get() = prop("minecraft_version")
    val unobfuscated: Boolean
        get() = mc.substringBefore('-').split('.').firstOrNull()?.toIntOrNull()?.let { it >= 26 } == true

    fun propOrNull(key: String) = project.prop(key)?.takeIf(String::isNotBlank)
    fun prop(key: String) = requireNotNull(propOrNull(key)) { "Missing '$key'" }
    fun modProp(key: String) = requireNotNull(project.prop("mod.$key")) { "Missing 'mod.$key'" }
    fun depOrNull(key: String) = propOrNull("deps.$key")
    fun dep(key: String) = requireNotNull(depOrNull(key)) { "Missing 'deps.$key'" }
}
