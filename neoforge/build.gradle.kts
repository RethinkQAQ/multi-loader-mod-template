import org.gradle.kotlin.dsl.withGroovyBuilder
import org.gradle.language.jvm.tasks.ProcessResources

plugins {
    id("multiloader-loader")
    id("net.neoforged.moddev") version "2.0.143"
}

apply(plugin = "dev.kikugie.fletching-table.neoforge")

configureMixinSupport(MixinTarget.NEOFORGE)

val accessWidener = rootProject.file("common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener")
check(accessWidener.isFile) { "Missing Access Widener: ${accessWidener.path}" }

extensions.getByName("fletchingTable").withGroovyBuilder {
    "accessConverter" {
        "register"("main") {
            "add"(accessWidener.absolutePath)
        }
    }
}

neoForge {
    version = commonMod.dep("neoforge")
    accessTransformers.from(project.file("build/resources/main/META-INF/accesstransformer.cfg"))
    if (!commonMod.unobfuscated && !providers.gradleProperty("skipOptionalDependencies").isPresent) {
        commonMod.depOrNull("parchment")?.let { parchmentVersion ->
            parchment {
                minecraftVersion = commonMod.mc
                mappingsVersion = parchmentVersion
            }
        }
    }
    runs {
        if (providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()) {
            register("client") {
                client()
                ideName = "NeoForge Client ${commonMod.mc}"
                disableIdeRun()
            }
        }
        if (providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()) {
            register("server") {
                server()
                ideName = "NeoForge Server ${commonMod.mc}"
                disableIdeRun()
            }
        }
    }
    mods {
        register(commonMod.id) { sourceSet(sourceSets.main.get()) }
    }
}

tasks.named<ProcessResources>("processResources") {
    // Fletching Table omits an output file when an AW contains only its
    // header. NeoForm still expects the configured AT path to exist, so keep
    // an empty standard AT file for versions without access changes.
    doLast {
        val atFile = destinationDir.resolve("META-INF/accesstransformer.cfg")
        if (!atFile.exists()) {
            atFile.parentFile.mkdirs()
            atFile.writeText("# Generated from the versioned access widener.\n")
        }
    }
}

// The generated AT is written by processResources and consumed while
// NeoForge creates its Minecraft artifacts. Declare the edge explicitly for
// Gradle's task validation and deterministic builds.
tasks.named("createMinecraftArtifacts") {
    dependsOn(tasks.named("processResources"))
}
