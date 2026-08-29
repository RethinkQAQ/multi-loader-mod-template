import net.minecraftforge.jarjar.gradle.JarJar
import net.minecraftforge.jarjar.gradle.JarJarExtension
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.withGroovyBuilder
import java.util.zip.ZipFile

plugins {
    id("multiloader-loader")
}

// One ForgeGradle 7 convention for every Stonecutter Forge node. The public
// build script stays version-free; only the legacy remapping path branches.
val versionParts = commonMod.mc.split('.').mapNotNull(String::toIntOrNull)
val minecraftMajor = versionParts.getOrElse(0) { 0 }
val minecraftMinor = versionParts.getOrElse(1) { 0 }
val minecraftPatch = versionParts.getOrElse(2) { 0 }
val legacyObfuscation = minecraftMajor == 1 &&
    (minecraftMinor < 20 || minecraftMinor == 20 && minecraftPatch <= 4)
// Forge 1.16 and older cannot parse JarJar's GAMELIBRARY mod type.
val supportsJarJar = minecraftMinor >= 17
if (supportsJarJar) pluginManager.apply("net.minecraftforge.jarjar")
val minecraftExtension = extensions.getByName("minecraft")
val forgeDependency = requireNotNull(minecraftExtension.withGroovyBuilder {
    "dependency"("net.minecraftforge:forge:${commonMod.mc}-${commonMod.dep("forge")}")
})

repositories {
    minecraftExtension.withGroovyBuilder { "mavenizer"(this@repositories) }
    maven("https://maven.minecraftforge.net/")
    maven("https://libraries.minecraft.net/")
}

dependencies {
    add("implementation", forgeDependency)
}

// Forge userdev treats Java and resources as separate mod candidates by
// default. One output directory keeps mods.toml beside its @Mod classes.
sourceSets.named("main") {
    val outputDirectory = layout.buildDirectory.dir("sourceSets/$name")
    java.destinationDirectory.set(outputDirectory)
    output.setResourcesDir(outputDirectory.get().asFile)
}

// Verify the artifact that CI/Release is about to publish instead of relying
// on the intermediate build/resources directory.
tasks.register("verifyProductionJar") {
    group = "verification"
    description = "Checks the Forge production JAR for merged common classes and Mixin resources."
    dependsOn(tasks.named("build"))
    doLast {
        val candidates = layout.buildDirectory.dir("libs").get().asFile.listFiles()
            ?.filter { it.extension == "jar" && !it.name.contains("sources") }
            .orEmpty()
        check(candidates.isNotEmpty()) { "No Forge production JAR found in build/libs" }
        val jar = candidates.maxBy { it.lastModified() }
        ZipFile(jar).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            check(names.any { it.startsWith("com/rethinkqaq/modtemplate/") }) {
                "${jar.name} does not contain merged mod classes"
            }
            check("${commonMod.id}.mixins.json" in names) { "Missing common Mixin config in ${jar.name}" }
            check("${commonMod.id}.forge.mixins.json" in names) { "Missing Forge Mixin config in ${jar.name}" }
            check(names.none { it.endsWith(".jar") && it.contains("common") }) {
                "${jar.name} contains a nested common JAR"
            }
        }
        logger.lifecycle("Verified Forge production JAR: ${jar.name}")
    }
}

val jarJarTask = if (supportsJarJar) {
    extensions.getByType<JarJarExtension>().register()
    tasks.named<JarJar>("jarJar") {
        archiveClassifier.set(if (legacyObfuscation) "slim" else null)
    }
} else null

if (legacyObfuscation && jarJarTask != null) {
    pluginManager.apply("net.minecraftforge.renamer")
    val renamer = extensions.getByType<RenamerExtension>()
    renamer.enableMixinRefmaps {
        config("${commonMod.id}.mixins.json")
        config("${commonMod.id}.forge.mixins.json")
    }
    val toSrg = requireNotNull(forgeDependency.withGroovyBuilder { getProperty("toSrg") })
    renamer.mappings(toSrg as Provider<*>)
    val productionJar = renamer.classes("renameJar", jarJarTask) {
        archiveClassifier.set("all")
        mappings(renamer.mixin.generatedMappings)
    }
    tasks.named("build") { dependsOn(productionJar) }
    afterEvaluate {
        publishing.publications.named<MavenPublication>("mavenJava") {
            artifacts.clear()
            artifact(productionJar) { classifier = null }
            artifact(tasks.named("sourcesJar"))
        }
    }
} else if (jarJarTask != null) {
    afterEvaluate {
        publishing.publications.named<MavenPublication>("mavenJava") {
            artifacts.clear()
            artifact(jarJarTask) { classifier = null }
            artifact(tasks.named("sourcesJar"))
        }
    }
}

tasks.jar {
    archiveClassifier = "slim"
}

tasks.withType<GenerateModuleMetadata>().configureEach { enabled = false }
