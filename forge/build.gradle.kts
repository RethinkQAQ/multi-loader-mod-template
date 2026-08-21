import net.minecraftforge.jarjar.gradle.JarJar
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.withGroovyBuilder

buildscript {
    repositories { maven("https://maven.minecraftforge.net/") }
    dependencies { classpath("net.minecraftforge:renamer-gradle:1.1.2") }
}

plugins {
    id("multiloader-loader")
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
    id("net.minecraftforge.jarjar") version "0.2.3"
}

val legacyObfuscation = stonecutter.eval(commonMod.mc, "<=1.20.4")
if (legacyObfuscation) pluginManager.apply("net.minecraftforge.renamer")

minecraft {
    mappings("official", commonMod.mc)
}

val runClient = providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()
val runServer = providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()

extensions.getByName("minecraft").withGroovyBuilder {
    "runs" {
        fun registerRun(name: String) {
            "create"(name) {
                "systemProperties"(mapOf(
                    "forge.logging.markers" to "SCAN,REGISTRIES,REGISTRYDUMP",
                    "forge.logging.console.level" to "debug"
                ))
                setProperty("workingDir", project.file("run"))
                setProperty("client", name == "client")
                "mods" {
                    "create"(commonMod.id) {
                        "source"(sourceSets["main"])
                    }
                }
            }
        }
        if (runClient) registerRun("client")
        if (runServer) registerRun("server")
    }
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
}

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:${commonMod.mc}-${commonMod.dep("forge")}"))
}

jarJar.register {
    archiveClassifier = if (legacyObfuscation) "slim" else null
}
val jarJarTask = tasks.named<JarJar>("jarJar")

// Registering the JarJar container creates the dedicated dependency configuration.
configureMixinSupport(MixinTarget.FORGE)

if (legacyObfuscation) {
    val renamerExtension = extensions.getByType<RenamerExtension>()
    renamerExtension.enableMixinRefmaps {
        config("${commonMod.id}.mixins.json")
        config("${commonMod.id}.forge.mixins.json")
    }
    renamerExtension.mappings(minecraft.dependency.toSrg)
    val productionJar = renamerExtension.classes("renameJar", jarJarTask) {
        archiveClassifier.set("all")
        mappings(renamerExtension.mixin.generatedMappings)
    }
    tasks.named("build") { dependsOn(productionJar) }
    afterEvaluate {
        publishing.publications.named<MavenPublication>("mavenJava") {
            artifacts.clear()
            artifact(productionJar) { classifier = null }
            artifact(tasks.named("sourcesJar"))
        }
    }
} else {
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
    manifest.attributes["MixinConfigs"] = "${commonMod.id}.mixins.json,${commonMod.id}.forge.mixins.json"
}

// The Maven publication intentionally replaces the Java component's slim jar
// with the production JarJar/Renamer output. Gradle module metadata cannot model
// that artifact replacement, while the generated Maven POM can.
tasks.withType<GenerateModuleMetadata>().configureEach { enabled = false }
