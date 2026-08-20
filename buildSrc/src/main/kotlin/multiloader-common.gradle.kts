import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.withGroovyBuilder
import java.time.Year

plugins {
    java
    idea
    `java-library`
    `maven-publish`
    id("com.github.hierynomus.license")
}

val stonecutterGenerateTask = ":common:${commonMod.prop("minecraft_version")}:stonecutterGenerate"
val licenseFormat = tasks.named("licenseFormat") {
    dependsOn(stonecutterGenerateTask)
}
tasks.register("licenseCheck") {
    group = "verification"
    dependsOn("licenseMain")
}
tasks.withType<JavaCompile>().configureEach { dependsOn(licenseFormat) }

extensions.getByName("license").withGroovyBuilder {
    setProperty("header", rootProject.file("HEADER.txt"))
    setProperty("skipExistingHeaders", true)
    setProperty("ignoreFailures", false)
    "include"("**/*.java")
    "include"("**/*.kt")
    "include"("**/*.kts")
    "include"("**/*.groovy")
    "include"("**/*.gradle")
    "ext" {
        setProperty("name", commonMod.name)
        setProperty("author", commonMod.author)
        setProperty("year", Year.now().value.toString())
    }
}

val buildSuffix = commonMod.propOrNull("build.number")?.trim()?.takeIf(String::isNotEmpty)
version = listOfNotNull(commonMod.version, buildSuffix, "mc${commonMod.mc}").joinToString("-")
// Stonecutter branches share the same Gradle project name (the MC version).
// Give internal components distinct module identities to prevent Gradle 9 from
// substituting a common project dependency with the current loader project.
group = "${commonMod.group}.${loader ?: "common"}"
base { archivesName = "${commonMod.id}-${loader ?: "common"}" }

java {
    toolchain.languageVersion = JavaLanguageVersion.of(commonProject.prop("java.version")!!)
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://jitpack.io") {
        name = "JitPack"
        content { includeGroupByRegex("com\\.github\\..+") }
    }
    maven("https://maven.fabricmc.net/") { name = "FabricMC" }
    maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
    maven("https://maven.minecraftforge.net/") { name = "MinecraftForge" }
    strictMaven("https://repo.spongepowered.org/repository/maven-public", "Sponge", "org.spongepowered")
    maven("https://maven.parchmentmc.org") { name = "ParchmentMC" }
    maven("https://maven.terraformersmc.com/releases/") { name = "TerraformersMC" }
    // Mod Menu's optional text-placeholder integration resolves from Nucleoid's Maven.
    maven("https://maven.nucleoid.xyz") { name = "Nucleoid" }
}

tasks.processResources {
    val values = mapOf(
        "modId" to commonMod.id,
        "modName" to commonMod.name,
        "modVersion" to commonMod.version,
        "modGroup" to commonMod.group,
        "modAuthor" to commonMod.author,
        "modDescription" to commonMod.description,
        "modLicense" to commonMod.license,
        "modGitHub" to commonMod.github,
        "minecraftVersion" to commonMod.mc,
        "javaVersion" to commonMod.prop("java.version"),
        "minecraftVersionRangeFabric" to (commonMod.propOrNull("minecraft_version_range_fabric") ?: ""),
        "minecraftVersionRangeForge" to (commonMod.propOrNull("minecraft_version_range_forge") ?: ""),
        "minecraftVersionRangeNeoForge" to (commonMod.propOrNull("minecraft_version_range_neoforge") ?: ""),
        "fabricLoaderMinVersion" to (commonMod.depOrNull("fabric-loader-min") ?: ""),
        "forgeMinVersion" to (commonMod.depOrNull("forge-min") ?: ""),
        "neoForgeMinVersion" to (commonMod.depOrNull("neoforge-min") ?: "")
    )
    val jsonValues = values.mapValues { (_, value) -> value.replace("\n", "\\n") }
    filesMatching(listOf("META-INF/mods.toml", "META-INF/neoforge.mods.toml")) { expand(values) }
    filesMatching(listOf("pack.mcmeta", "fabric.mod.json", "*.mixins.json")) { expand(jsonValues) }
    inputs.properties(values)
}
tasks.named("processResources") { dependsOn(stonecutterGenerateTask) }

publishing {
    publications.register<MavenPublication>("mavenJava") {
        groupId = commonMod.group
        artifactId = "${commonMod.id}-${loader ?: "common"}-mc${commonMod.mc}"
        version = commonMod.version
        from(components["java"])
    }
}
