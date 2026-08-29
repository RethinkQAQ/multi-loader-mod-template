import org.gradle.kotlin.dsl.withGroovyBuilder

plugins {
    id("net.minecraftforge.gradle") version "[7.0.29,8.0)"
    id("multiloader-forge-conventions")
}

configureMixinSupport(MixinTarget.FORGE)
mixin {
    add(sourceSets["main"], "${commonMod.id}.refmap.json")
    config("${commonMod.id}.mixins.json")
    config("${commonMod.id}.forge.mixins.json")
}
val minecraftMinor = commonMod.mc.split('.').getOrNull(1)?.toIntOrNull() ?: 0
val supportsJavaModuleOptions = minecraftMinor >= 17

minecraft {
    mappings("official", commonMod.mc)
}

extensions.getByName("minecraft").withGroovyBuilder {
    "runs" {
        fun registerTemplateRun(name: String, isClient: Boolean) {
            "create"(name) {

                if (supportsJavaModuleOptions) {
                    "jvmArgs"("--add-opens=java.base/java.lang.invoke=ALL-UNNAMED")
                }
                "systemProperties"(mapOf(
                    "forge.logging.markers" to "SCAN,REGISTRIES,REGISTRYDUMP",
                    "forge.logging.console.level" to "debug"
                ))

                "args"("-mixin.config=${commonMod.id}.mixins.json")
                "args"("-mixin.config=${commonMod.id}.forge.mixins.json")
                setProperty("workingDir", project.file("run/$name"))
                setProperty("client", isClient)
                "mods" {
                    "create"(commonMod.id) {
                        "source"(sourceSets["main"])
                    }
                }
            }
        }

        if (providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()) {
            registerTemplateRun("client", true)
        }
        if (providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()) {
            registerTemplateRun("server", false)
        }
    }
}

// Add Forge-specific dependencies here. Version values can come from
// versions/<mc-version>/gradle.properties via commonMod.dep(...).
dependencies {
}
