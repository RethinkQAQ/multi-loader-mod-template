import org.gradle.api.attributes.Attribute

plugins {
    java
    idea
    id("multiloader-common")
}

val commonPath = ":common:${commonMod.mc}"
val commonSourceKind = Attribute.of("com.example.multiloader.source-kind", String::class.java)
val commonJavaDependencies = configurations.dependencyScope("commonJavaDependencies")
val commonResourcesDependencies = configurations.dependencyScope("commonResourcesDependencies")
val commonJava = configurations.resolvable("commonJava") {
    extendsFrom(commonJavaDependencies.get())
    attributes.attribute(commonSourceKind, "java")
}
val commonResources = configurations.resolvable("commonResources") {
    extendsFrom(commonResourcesDependencies.get())
    attributes.attribute(commonSourceKind, "resources")
}

dependencies {
    // Keep an IDE/compile-only project edge to the matching Stonecutter common
    // project. Common sources are still consumed through commonJava below, so
    // this dependency must not be added to the runtime classpath.
    compileOnly(project(commonPath))
    val commonJavaProject = project.dependencies.project(commonPath)
    val commonResourcesProject = project.dependencies.project(commonPath)
    add(commonJavaDependencies.name, commonJavaProject)
    add(commonResourcesDependencies.name, commonResourcesProject)
}

val generatedPlatformJava = layout.buildDirectory.dir("generated/stonecutter/main/java")
tasks.compileJava {
    // Compile the Stonecutter-generated platform sources instead of the raw
    // branch sources. This is required for platform-specific preprocessing
    // such as ResourceLocation/Identifier and legacy mappings.
    dependsOn("stonecutterGenerate")
    setSource(files(generatedPlatformJava, commonJava))
}
tasks.processResources {
    from(commonResources) {
        // Access wideners are consumed by each loader's own integration;
        // never copy every version's AW into platform artifacts.
        exclude("accesswideners/**")
    }
}
