import net.minecraftforge.jarjar.gradle.JarJar
import net.minecraftforge.jarjar.gradle.JarJarExtension
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.api.provider.Provider
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.withGroovyBuilder
import java.util.zip.ZipFile

plugins {
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
    id("multiloader-loader")
}

val parts = commonMod.mc.split('.').mapNotNull(String::toIntOrNull)
val major = parts.getOrElse(0) { 0 }
val minor = parts.getOrElse(1) { 0 }
val patch = parts.getOrElse(2) { 0 }
val legacyObfuscation = major == 1 && (minor < 20 || minor == 20 && patch <= 4)
val supportsJarJar = minor >= 17
if (supportsJarJar) pluginManager.apply("net.minecraftforge.jarjar")

configureMixinSupport(MixinTarget.FORGE)
mixin {
    add(sourceSets["main"], "${commonMod.id}.refmap.json")
    config("${commonMod.id}.mixins.json")
    config("${commonMod.id}.forge.mixins.json")
}

minecraft {
    mappings("official", commonMod.mc)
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
}

extensions.getByName("minecraft").withGroovyBuilder {
    "runs" {
        fun registerRun(name: String, client: Boolean) {
            "create"(name) {
                if (minor >= 17) "jvmArgs"("--add-opens=java.base/java.lang.invoke=ALL-UNNAMED")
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
    tasks.named<JarJar>("jarJar") { archiveClassifier.set(if (legacyObfuscation) "slim" else null) }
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

tasks.jar { archiveClassifier = "slim" }
tasks.withType<GenerateModuleMetadata>().configureEach { enabled = false }

tasks.register("verifyProductionJar") {
    group = "verification"
    dependsOn(tasks.named("build"))
    doLast {
        val jars = layout.buildDirectory.dir("libs").get().asFile.listFiles()?.filter { it.extension == "jar" && !it.name.contains("sources") }.orEmpty()
        check(jars.isNotEmpty()) { "No Forge production JAR found" }
        val jar = jars.maxBy { it.lastModified() }
        ZipFile(jar).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            check(names.any { it.startsWith("com/rethinkqaq/modtemplate/") })
            check("${commonMod.id}.mixins.json" in names)
            check("${commonMod.id}.forge.mixins.json" in names)
            check(names.none { it.endsWith(".jar") && it.contains("common") })
        }
        logger.lifecycle("Verified Forge production JAR: ${jar.name}")
    }
}
