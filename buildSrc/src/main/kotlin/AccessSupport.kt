import com.rethinkqaq.gradle.aw2at.AccessWidenerConverter
import org.gradle.api.Project
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.named
import org.gradle.language.jvm.tasks.ProcessResources

private val accessFormat = Attribute.of("com.rethinkqaq.access-format", String::class.java)

data class LegacyForgeAccessMappings(
    val commonMappings: Any,
    val forgeMappings: Any
)

/**
 * Resolves the selected AW through a cacheable artifact transform. The returned
 * file collection retains Gradle's resolution relationship, so it can be used
 * both as the Forge AT transform input and as a jar resource.
 */
fun Project.resolveAccessTransformer(
    accessWidener: java.io.File,
    namespace: String,
    legacyMappings: LegacyForgeAccessMappings? = null
): org.gradle.api.file.FileCollection {
    check(accessWidener.isFile) { "Missing Access Widener: $accessWidener" }

    dependencies.artifactTypes.maybeCreate("accesswidener").attributes
        .attribute(accessFormat, "access-widener")
    dependencies.registerTransform(AccessWidenerAtTransform::class.java) {
        from.attribute(accessFormat, "access-widener")
        to.attribute(accessFormat, "access-transformer")
        parameters.namespace.set(namespace)
        parameters.remapForLegacyForge.set(legacyMappings != null)
        legacyMappings?.let { mappings ->
            parameters.commonMappings.from(mappings.commonMappings)
            parameters.forgeMappings.from(mappings.forgeMappings)
        }
    }

    val input = configurations.create("accessWidenerToAccessTransformer") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }
    dependencies.add(input.name, files(accessWidener))
    return input.incoming.artifactView {
        attributes.attribute(accessFormat, "access-transformer")
    }.files
}

abstract class ConvertAccessWidenerToAt : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val accessWidener: RegularFileProperty

    @get:Input
    abstract val namespace: Property<String>

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun convert() {
        AccessWidenerConverter.convert(
            accessWidener.get().asFile,
            output.get().asFile,
            namespace.get()
        )
    }
}

/** Task-backed variant used by ModDevGradle for both compile AT and packaging. */
fun Project.configureAccessConversion(): TaskProvider<ConvertAccessWidenerToAt> {
    val accessWidener = rootProject.file(
        "common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener"
    )
    val task = tasks.register<ConvertAccessWidenerToAt>("convertAccessWidenerToAt") {
        this.accessWidener.set(accessWidener)
        namespace.set(if (commonMod.unobfuscated) "official" else "named")
        output.set(layout.buildDirectory.file("generated/access-transformer/META-INF/accesstransformer.cfg"))
    }
    tasks.named<ProcessResources>("processResources") {
        from(task.flatMap { it.output }) { into("META-INF") }
    }
    return task
}

/** Remap an already converted AT using public mapping/AT libraries. */
fun remapAccessTransformer(input: java.io.File, output: java.io.File,
                           mappings: net.minecraftforge.srgutils.IMappingFile) {
    val lorenz = org.cadixdev.lorenz.MappingSet.create()
    mappings.classes.forEach { source ->
        val target = lorenz.getOrCreateClassMapping(source.original)
        target.deobfuscatedName = source.mapped
        source.fields.forEach { target.getOrCreateFieldMapping(it.original).deobfuscatedName = it.mapped }
        source.methods.forEach {
            target.getOrCreateMethodMapping(it.original, it.descriptor).deobfuscatedName = it.mapped
        }
    }
    val format = org.cadixdev.at.io.AccessTransformFormats.FML
    output.parentFile.mkdirs()
    format.write(output.toPath(), format.read(input.toPath()).remap(lorenz))
}
