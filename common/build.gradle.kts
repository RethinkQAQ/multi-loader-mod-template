import org.gradle.api.attributes.Attribute

plugins {
    id("multiloader-common")
    id("fabric-loom-compat")
}

stonecutter {
    // Minecraft switched the vanilla logging API from Log4j2 to SLF4J in 1.18.2.
    // Keep shared sources on the modern API and rewrite them for older nodes.
    val legacyLogging = stonecutter.eval(commonMod.mc, "<=1.17.1")
    replacements.string(legacyLogging) {
        replace("import org.slf4j.LoggerFactory;", "import org.apache.logging.log4j.LogManager;")
        replace("import org.slf4j.Logger;", "import org.apache.logging.log4j.Logger;")
        replace("LoggerFactory.getLogger", "LogManager.getLogger")
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${commonMod.mc}")
    // Shared sources use SLF4J on modern nodes. Older nodes preprocess these
    // imports to Log4j, but the raw source set is still compiled by Gradle
    // before Stonecutter's generated source is consumed by loader projects.
    compileOnly("org.slf4j:slf4j-api:2.0.17")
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
}

val commonSourceKind = Attribute.of("com.example.multiloader.source-kind", String::class.java)
val commonJava = configurations.consumable("commonJava") {
    attributes.attribute(commonSourceKind, "java")
}
val commonResources = configurations.consumable("commonResources") {
    attributes.attribute(commonSourceKind, "resources")
}

artifacts {
    add(commonJava.name, stonecutterGeneratedMain.map { it.dir("java") }) {
        builtBy(stonecutterGenerateTask)
    }
    add(commonResources.name, stonecutterGeneratedMain.map { it.dir("resources") }) {
        builtBy(stonecutterGenerateTask)
    }
}
