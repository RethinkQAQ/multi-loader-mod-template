plugins {
    id("multiloader-loader")
    id("fabric-loom-compat")
}

dependencies {
    minecraft("com.mojang:minecraft:${commonMod.mc}")
    if (!commonMod.unobfuscated) {
        mappings(loom.layered {
            officialMojangMappings()
            if (!providers.gradleProperty("skipOptionalDependencies").isPresent) {
                commonMod.depOrNull("parchment")?.let { parchmentVersion ->
                    parchment("org.parchmentmc.data:parchment-${commonMod.mc}:$parchmentVersion@zip")
                }
            }
        })
    }
    modImplementation("net.fabricmc:fabric-loader:${commonMod.dep("fabric-loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${commonMod.dep("fabric-api")}") {
        exclude(group = "net.fabricmc", module = "fabric-loader")
    }
    // Mod Menu is required for every Fabric version. Its older POMs may
    // declare another loader version, so keep only the explicitly pinned one.
    modLocalRuntime("com.terraformersmc:modmenu:${commonMod.dep("modmenu")}") {
        exclude(group = "net.fabricmc", module = "fabric-loader")
    }
}

configureMixinSupport(MixinTarget.FABRIC)

loom {
    val accessWidener = rootProject.file("common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener")
    check(accessWidener.isFile) { "Missing Access Widener: ${accessWidener.path}" }
    accessWidenerPath.set(accessWidener)
    if (!commonMod.unobfuscated) {
        mixin {
            useLegacyMixinAp.set(true)
            defaultRefmapName.set("${commonMod.id}.refmap.json")
        }
    }
    runs {
        if (providers.gradleProperty("run.client").map { it.toBoolean() }.orElse(true).get()) {
            named("client") {
                client()
                configName = "Fabric Client ${commonMod.mc}"
                // The template provides version-aware Gradle launchers from
                // generateIdeGradleRunConfigurations. Avoid IDEA Application
                // launchers, which bypass Gradle's selected Java toolchain.
                ideConfigGenerated(false)
                runDir("runs/client")
            }
        }
        if (providers.gradleProperty("run.server").map { it.toBoolean() }.orElse(true).get()) {
            named("server") {
                server()
                configName = "Fabric Server ${commonMod.mc}"
                ideConfigGenerated(false)
                runDir("runs/server")
            }
        }
    }
}

tasks.processResources {
    from(rootProject.file("common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener")) {
        rename { "${commonMod.id}.accesswidener" }
    }
}
