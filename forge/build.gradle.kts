import net.minecraftforge.jarjar.gradle.JarJar
import net.minecraftforge.jarjar.gradle.JarJarExtension
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.api.provider.Provider
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.withGroovyBuilder

plugins {
    id("net.minecraftforge.accesstransformers") version "2.0.0"
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
    id("multiloader-loader")
}

apply(plugin = "dev.kikugie.fletching-table")

val parts = minecraftVersionParts(commonMod.mc)
val major = parts.getOrElse(0) { 0 }
val minor = parts.getOrElse(1) { 0 }
val patch = parts.getOrElse(2) { 0 }
val legacyObfuscation = major == 1 && (minor < 20 || minor == 20 && patch <= 4)
val supportsJarJar = minecraftVersionAtLeast(commonMod.mc, 1, 17) || major >= 26
if (supportsJarJar) pluginManager.apply("net.minecraftforge.jarjar")

configureMixinSupport(MixinTarget.FORGE)
mixin {
    add(sourceSets["main"], "${commonMod.id}.refmap.json")
    config("${commonMod.id}.mixins.json")
    config("${commonMod.id}.forge.mixins.json")
}

val accessWidener = rootProject.file("common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener")
check(accessWidener.isFile) { "Missing Access Widener: ${accessWidener.path}" }

extensions.getByName("fletchingTable").withGroovyBuilder {
    "accessConverter" {
        "register"("main") {
            "add"(accessWidener.absolutePath)
        }
    }
}

minecraft {
    mappings("official", commonMod.mc)
    useDefaultAccessTransformer()
}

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

sourceSets.named("main") {
    val outputDirectory = layout.buildDirectory.dir("sourceSets/$name")
    java.destinationDirectory.set(outputDirectory)
    output.setResourcesDir(outputDirectory.get().asFile)
    resources.srcDir(layout.buildDirectory.dir("generated/access-transformer"))
}

extensions.getByName("minecraft").withGroovyBuilder {
    "runs" {
        fun registerRun(name: String, client: Boolean) {
            "create"(name) {
                if (minecraftVersionAtLeast(commonMod.mc, 1, 17) || major >= 26) {
                    "jvmArgs"("--add-opens=java.base/java.lang.invoke=ALL-UNNAMED")
                }
                "systemProperties"(mapOf("forge.logging.markers" to "SCAN,REGISTRIES,REGISTRYDUMP", "forge.logging.console.level" to "debug"))
                "args"("-mixin.config=${commonMod.id}.mixins.json")
                "args"("-mixin.config=${commonMod.id}.forge.mixins.json")
                setProperty("workingDir", project.file("run/$name"))
                setProperty("client", client)
                "mods" { "create"(commonMod.id) { "source"(sourceSets["main"]) } }
            }
        }
        if (providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()) registerRun("client", true)
        if (providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()) registerRun("server", false)
    }
}

val jarJarTask = if (supportsJarJar) {
    extensions.getByType<JarJarExtension>().register()
    tasks.named<JarJar>("jarJar") { archiveClassifier.set("all") }
} else null

if (legacyObfuscation && jarJarTask != null) {
    pluginManager.apply("net.minecraftforge.renamer")
    val renamer = extensions.getByType<RenamerExtension>()
    renamer.enableMixinRefmaps { config("${commonMod.id}.mixins.json"); config("${commonMod.id}.forge.mixins.json") }
    val toSrg = requireNotNull(forgeDependency.withGroovyBuilder { getProperty("toSrg") })
    renamer.mappings(toSrg as Provider<*>)
    val productionJar = renamer.classes("renameJar", jarJarTask) { archiveClassifier.set("all"); mappings(renamer.mixin.generatedMappings) }
    tasks.named("build") { dependsOn(productionJar) }
    afterEvaluate { publishing.publications.named<MavenPublication>("mavenJava") { artifacts.clear(); artifact(productionJar) { classifier = null }; artifact(tasks.named("sourcesJar")) } }
} else if (jarJarTask != null) {
    afterEvaluate { publishing.publications.named<MavenPublication>("mavenJava") { artifacts.clear(); artifact(jarJarTask) { classifier = null }; artifact(tasks.named("sourcesJar")) } }
}

tasks.jar { archiveClassifier = if (supportsJarJar) "dev" else null }
tasks.withType<GenerateModuleMetadata>().configureEach { enabled = false }
