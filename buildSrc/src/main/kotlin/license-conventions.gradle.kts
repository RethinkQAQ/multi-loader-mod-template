import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.withGroovyBuilder
import java.time.Year

// Shared license policy for every JVM/Gradle module in the repository.
// Applying this convention does not require the module to use Stonecutter,
// Minecraft or one of the loader plugins.
plugins {
    id("com.github.hierynomus.license")
}

val licenseFormat = tasks.named("licenseFormat")
tasks.named("licenseMain") {
    dependsOn(licenseFormat)
}
tasks.register("licenseCheck") {
    group = "verification"
    dependsOn("licenseMain")
}
tasks.withType<JavaCompile>().configureEach {
    dependsOn(licenseFormat)
}

extensions.getByName("license").withGroovyBuilder {
    setProperty("header", rootProject.file("HEADER.txt"))
    setProperty("skipExistingHeaders", true)
    setProperty("ignoreFailures", false)

    "mapping" {
        setProperty("java", "SLASHSTAR_STYLE")
        setProperty("kotlin", "SLASHSTAR_STYLE")
        setProperty("groovy", "SLASHSTAR_STYLE")
        setProperty("gradle", "SLASHSTAR_STYLE")
    }
    "include"("**/*.java")
    "include"("**/*.kt")
    "include"("**/*.kts")
    "include"("**/*.groovy")
    "include"("**/*.gradle")
    "ext" {
        setProperty("name", providers.gradleProperty("mod.name").get())
        setProperty("author", providers.gradleProperty("mod.author").get())
        setProperty("year", Year.now().value.toString())
    }
}
