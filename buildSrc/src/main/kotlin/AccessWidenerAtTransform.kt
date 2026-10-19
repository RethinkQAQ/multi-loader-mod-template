import com.rethinkqaq.gradle.aw2at.AccessWidenerConverter
import net.minecraftforge.srgutils.INamedMappingFile
import net.minecraftforge.srgutils.IMappingFile
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import java.util.zip.GZIPInputStream

@CacheableTransform
abstract class AccessWidenerAtTransform : TransformAction<AccessWidenerAtTransform.Parameters> {
    interface Parameters : TransformParameters {
        @get:Input
        val namespace: Property<String>

        @get:Input
        val remapForLegacyForge: Property<Boolean>

        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NONE)
        val commonMappings: ConfigurableFileCollection

        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NONE)
        val forgeMappings: ConfigurableFileCollection
    }

    @get:InputArtifact
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val inputArtifact: Provider<FileSystemLocation>

    override fun transform(outputs: TransformOutputs) {
        val output = outputs.file("accesstransformer.cfg")
        val input = inputArtifact.get().asFile
        if (!parameters.remapForLegacyForge.get()) {
            AccessWidenerConverter.convert(input, output, parameters.namespace.get())
            return
        }

        val commonMappingFile = parameters.commonMappings.singleFile
        val forgeMappingFile = parameters.forgeMappings.singleFile
        val commonToObfuscated = INamedMappingFile.load(commonMappingFile)
            .getMap("named", "official")
        val forgeToObfuscated = forgeMappingFile.inputStream().let { stream ->
            if (forgeMappingFile.name.endsWith(".gz")) GZIPInputStream(stream) else stream
        }.use { IMappingFile.load(it) }

        val converted = output.parentFile.resolve("converted-accesstransformer.cfg")
        try {
            AccessWidenerConverter.convert(input, converted, parameters.namespace.get())
            remapAccessTransformer(
                converted,
                output,
                commonToObfuscated.chain(forgeToObfuscated.reverse())
            )
        } finally {
            converted.delete()
        }
    }
}
