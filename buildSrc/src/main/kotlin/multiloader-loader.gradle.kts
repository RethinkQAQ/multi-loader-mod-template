import org.gradle.api.attributes.Attribute

plugins {
    java
    idea
    id("multiloader-common")
}

val commonPath = ":common:${commonMod.mc}"
val commonSourceKind = Attribute.of("com.rethinkqaq.modtemplate.source-kind", String::class.java)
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
    compileOnly(project(commonPath))
    val commonJavaProject = project.dependencies.project(commonPath)
    val commonResourcesProject = project.dependencies.project(commonPath)
    add(commonJavaDependencies.name, commonJavaProject)
    add(commonResourcesDependencies.name, commonResourcesProject)
}

tasks.compileJava {
    source(commonJava)
}
tasks.processResources {
    from(commonResources)
}
