plugins {
    id("multiloader-loader")
    id("net.neoforged.moddev") version "2.0.143"
}

configureMixinSupport(MixinTarget.NEOFORGE)

neoForge {
    version = commonMod.dep("neoforge")
    if (!commonMod.unobfuscated && !providers.gradleProperty("skipOptionalDependencies").isPresent) {
        commonMod.depOrNull("parchment")?.let { parchmentVersion ->
            parchment {
                minecraftVersion = commonMod.mc
                mappingsVersion = parchmentVersion
            }
        }
    }
    runs {
        register("client") {
            client()
            ideName = "NeoForge Client ${commonMod.mc}"
        }
    }
    mods {
        register(commonMod.id) { sourceSet(sourceSets.main.get()) }
    }
}
