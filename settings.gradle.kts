import java.util.Properties

val isCi = System.getenv("CI") == "true"
gradle.startParameter.isParallelProjectExecutionEnabled = !isCi
gradle.startParameter.isBuildCacheEnabled = true
gradle.startParameter.isConfigureOnDemand = !isCi

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.neoforged.net/releases/")
        maven("https://maven.minecraftforge.net/")
        maven("https://maven.kikugie.dev/releases")
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.7.11"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val supportedVersions = providers.gradleProperty("stonecutter_enabled_versions")
    .get().split(',').map(String::trim).filter(String::isNotEmpty)
val allowedPlatforms = setOf("fabric", "forge", "neoforge")

fun versionProperties(version: String): Properties = Properties().apply {
    val source = file("versions/$version/gradle.properties")
    check(source.isFile) { "Missing version properties file: ${source.path}" }
    source.inputStream().use(::load)
}

fun enabledPlatforms(version: String): Set<String> {
    val value = versionProperties(version).getProperty("enable_platforms")
        ?: error("Version $version is missing enable_platforms")
    val platforms = value.split(',').map(String::trim).filter(String::isNotEmpty).toSet()
    check(platforms.isNotEmpty()) { "Version $version enables no platforms" }
    check(platforms.all { it in allowedPlatforms }) {
        "Version $version contains unsupported platforms: ${platforms - allowedPlatforms}"
    }
    return platforms
}

val platformVersions = allowedPlatforms.associateWith { platform ->
    supportedVersions.filter { platform in enabledPlatforms(it) }
}

stonecutter {
    kotlinController = true
    centralScript = "build.gradle.kts"

    create(rootProject) {
        versions(*supportedVersions.toTypedArray())
        vcsVersion = "1.21.1"
        branch("common") { versions(*supportedVersions.toTypedArray()) }
        platformVersions.forEach { (platform, versions) ->
            branch(platform) { versions(*versions.toTypedArray()) }
        }
    }
}

rootProject.name = "mod-template"

gradle.projectsLoaded {
    rootProject.pluginManager.apply("base")
    rootProject.group = providers.gradleProperty("mod.group").get()
    rootProject.version = providers.gradleProperty("mod.version").get()
    val validateVersionProperties = rootProject.tasks.register("validateVersionProperties") {
        group = "verification"
        inputs.files(supportedVersions.map { rootProject.layout.projectDirectory.file("versions/$it/gradle.properties") })
        doLast {
            supportedVersions.forEach { version ->
                val values = versionProperties(version)
                listOf("enable_platforms", "java.version", "minecraft_version", "publish_version").forEach { key ->
                    check(!values.getProperty(key).isNullOrBlank()) {
                        "versions/$version/gradle.properties is missing $key"
                    }
                }
                check(values.getProperty("minecraft_version") == version) {
                    "versions/$version/gradle.properties must declare minecraft_version=$version"
                }
                enabledPlatforms(version).forEach { platform ->
                    check(!values.getProperty("minecraft_version_range_$platform").isNullOrBlank()) {
                        "versions/$version/gradle.properties is missing minecraft_version_range_$platform"
                    }
                }
            }
        }
    }
    val loaderTaskPaths = platformVersions.flatMap { (platform, versions) ->
        versions.map { version -> ":$platform:$version:build" }
    }
    val licenseTaskPaths = buildList {
        supportedVersions.forEach { version -> add(":common:$version:licenseCheck") }
        platformVersions.forEach { (platform, versions) ->
            versions.forEach { version -> add(":$platform:$version:licenseCheck") }
        }
    }

    rootProject.tasks.named("build") {
        dependsOn(loaderTaskPaths)
        dependsOn(validateVersionProperties)
    }
    rootProject.tasks.register("collectJars", Copy::class.java) {
        group = "build"
        dependsOn(rootProject.tasks.named("build"))
        into(rootProject.layout.buildDirectory.dir("mod-jars"))
        platformVersions.forEach { (platform, versions) ->
            versions.forEach { version ->
                val candidate = rootProject.project(":$platform:$version")
                from(candidate.layout.buildDirectory.dir("libs")) {
                    include("*.jar")
                    exclude("*-sources.jar", "*-javadoc.jar", "*-dev.jar", "*-slim.jar")
                }
            }
        }
    }
    rootProject.tasks.register("licenseFormat") {
        group = "formatting"
        dependsOn(licenseTaskPaths.map { it.replace(":licenseCheck", ":licenseFormat") })
    }
    rootProject.tasks.register("licenseCheck") {
        group = "verification"
        dependsOn(licenseTaskPaths)
    }
}
