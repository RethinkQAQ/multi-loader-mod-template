plugins {
    id("multiloader-loader")
    id("net.neoforged.moddev") version "2.0.143"
}

configureMixinSupport(MixinTarget.NEOFORGE)

val convertedAccess = configureAccessConversion()

neoForge {
    version = commonMod.dep("neoforge")
    accessTransformers.from(convertedAccess.map { it.destinationDir.resolve("META-INF/accesstransformer.cfg") })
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
