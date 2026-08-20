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
    modImplementation("net.fabricmc.fabric-api:fabric-api:${commonMod.dep("fabric-api")}")
    if (!providers.gradleProperty("skipOptionalDependencies").isPresent) {
        commonMod.depOrNull("modmenu")?.let { modLocalRuntime("com.terraformersmc:modmenu:$it") }
    }
}

configureMixinSupport(MixinTarget.FABRIC)

if (!commonMod.unobfuscated) {
    loom {
        mixin {
            useLegacyMixinAp.set(true)
            defaultRefmapName.set("${commonMod.id}.refmap.json")
        }
    }
}

loom {
    runs {
        named("client") {
            client()
            configName = "Fabric Client ${commonMod.mc}"
            ideConfigGenerated(true)
            runDir("runs/client")
        }
        named("server") { isIdeConfigGenerated = false }
    }
}
tasks.matching { it.name == "runServer" }.configureEach { enabled = false }
