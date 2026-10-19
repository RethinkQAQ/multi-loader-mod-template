import net.minecraftforge.jarjar.gradle.JarJar
import net.minecraftforge.accesstransformers.gradle.AccessTransformersExtension
import net.minecraftforge.gradle.MavenizerInstance
import net.minecraftforge.jarjar.gradle.JarJarExtension
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.api.provider.Provider
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.withGroovyBuilder
import java.util.zip.GZIPInputStream

plugins {
    id("net.minecraftforge.accesstransformers") version "2.0.0"
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
    id("multiloader-loader")
}

val minecraftVersion = commonMod.minecraftVersion
val major = minecraftVersion.major
val minor = minecraftVersion.minor
val patch = minecraftVersion.patch
val legacyObfuscation = major == 1 && (minor < 20 || minor == 20 && patch <= 4)
val supportsJarJar = minecraftVersion.atLeast(1, 17) || major >= 26
if (supportsJarJar) pluginManager.apply("net.minecraftforge.jarjar")

configureMixinSupport(MixinTarget.FORGE)
mixin {
    add(sourceSets["main"], "${commonMod.id}.refmap.json")
    config("${commonMod.id}.mixins.json")
    config("${commonMod.id}.forge.mixins.json")
}

val convertedAccess = configureAccessConversion(packageOutput = false)

minecraft {
    mappings("official", commonMod.mc)
}

val minecraftExtension = extensions.getByName("minecraft")
val forgeDependency = requireNotNull(minecraftExtension.withGroovyBuilder {
    "dependency"("net.minecraftforge:forge:${commonMod.mc}-${commonMod.dep("forge")}")
})

val effectiveAccess = if (minecraftVersion.major == 1 && minecraftVersion.minor <= 16) {
    evaluationDependsOn(":common:${commonMod.mc}")
    val loomMappings = project(":common:${commonMod.mc}").extensions
        .getByType<net.fabricmc.loom.api.LoomGradleExtensionAPI>().mappingsFile
    val forgeMappings = (forgeDependency as MavenizerInstance).toObfFile
    val remap = tasks.register("remapAccessTransformer") {
        dependsOn(convertedAccess)
        inputs.file(loomMappings)
        inputs.file(forgeMappings)
        inputs.files(convertedAccess)
        val output = layout.buildDirectory.file("generated/forge-access/META-INF/accesstransformer.cfg")
        outputs.file(output)
        doLast {
            val commonToObf = net.minecraftforge.srgutils.INamedMappingFile.load(loomMappings)
                .getMap("named", "official")
            val file = forgeMappings.get()
            val forgeToObf = file.inputStream().let { stream ->
                if (file.name.endsWith(".gz")) GZIPInputStream(stream) else stream
            }.use { net.minecraftforge.srgutils.IMappingFile.load(it) }
            remapAccessTransformer(
                convertedAccess.get().destinationDir.resolve("META-INF/accesstransformer.cfg"),
                output.get().asFile, commonToObf.chain(forgeToObf.reverse()))
        }
    }
    remap.map { layout.buildDirectory.file("generated/forge-access/META-INF/accesstransformer.cfg").get().asFile }
} else convertedAccess.map { it.destinationDir.resolve("META-INF/accesstransformer.cfg") }

tasks.processResources { from(effectiveAccess) { into("META-INF") } }

repositories {
    minecraftExtension.withGroovyBuilder { "mavenizer"(this@repositories) }
    maven("https://maven.minecraftforge.net/")
    maven("https://libraries.minecraft.net/")
}

val transformedMinecraft = extensions.getByType<AccessTransformersExtension>().register {
    setClasspath("net.minecraftforge:accesstransformers:8.2.17")
    setMainClass("net.minecraftforge.accesstransformer.TransformerProcessor")
    setConfig(effectiveAccess)
}
dependencies {
    add("implementation", transformedMinecraft.dep((forgeDependency as MavenizerInstance).asProvider()))
}
tasks.compileJava { dependsOn(effectiveAccess) }

sourceSets.named("main") {
    val outputDirectory = layout.buildDirectory.dir("sourceSets/$name")
    java.destinationDirectory.set(outputDirectory)
    output.setResourcesDir(outputDirectory.get().asFile)
}

extensions.getByName("minecraft").withGroovyBuilder {
    "runs" {
        fun registerRun(name: String, client: Boolean) {
            "create"(name) {
                if (minecraftVersion.atLeast(1, 17) || major >= 26) {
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
