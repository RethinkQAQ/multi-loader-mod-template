import org.gradle.api.attributes.Attribute

plugins {
    id("multiloader-common")
    id("fabric-loom-compat")
}

stonecutter {
    replacements.string(stonecutter.eval(commonMod.mc, ">=1.21.11")) {
        replace("ResourceLocation", "Identifier")
    }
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
}

configureMixinSupport(MixinTarget.COMMON)

if (!commonMod.unobfuscated) {
    loom {
        mixin {
            useLegacyMixinAp.set(true)
            defaultRefmapName.set("${commonMod.id}.refmap.json")
        }
    }
}

val commonSourceKind = Attribute.of("com.rethinkqaq.modtemplate.source-kind", String::class.java)
val commonJava = configurations.consumable("commonJava") {
    attributes.attribute(commonSourceKind, "java")
}
val commonResources = configurations.consumable("commonResources") {
    attributes.attribute(commonSourceKind, "resources")
}

val generatedMain = layout.buildDirectory.dir("generated/stonecutter/main")
artifacts {
    add(commonJava.name, generatedMain.map { it.dir("java") }) {
        builtBy(tasks.named("stonecutterGenerate"))
    }
    add(commonResources.name, generatedMain.map { it.dir("resources") }) {
        builtBy(tasks.named("stonecutterGenerate"))
    }
}
