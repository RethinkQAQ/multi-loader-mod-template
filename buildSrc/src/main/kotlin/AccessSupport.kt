import dev.kikugie.fletching_table.extension.FletchingTableExtension
import org.gradle.api.Project
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.Sync
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.language.jvm.tasks.ProcessResources

/** Convert only this node's AW before Minecraft dependencies are transformed. */
fun Project.configureAccessConversion(packageOutput: Boolean = true): TaskProvider<ProcessResources> {
    pluginManager.apply("dev.kikugie.fletching-table")
    val aw = rootProject.file("common/src/main/resources/accesswideners/${commonMod.mc}-${commonMod.id}.accesswidener")
    check(aw.isFile) { "Missing Access Widener: $aw" }

    // alpha.22 only recognizes 'named' in its lexer. In unobfuscated
    // Minecraft these are already Mojang names: adapt the header on a build
    // copy only, never rename classes, members or descriptors.
    val conversionInput: Any = if (commonMod.unobfuscated) {
        tasks.register("prepareAccessWidener", Sync::class.java) {
            from(aw)
            into(layout.buildDirectory.dir("generated/access-converter/input"))
            filter { line: String ->
                line.replace(Regex("^(\\s*accessWidener\\s+v[12]\\s+)official(\\s*(?:#.*)?)$"), "$1named$2")
            }
        }
    } else aw.parentFile

    // A resource-only source set gives Fletching Table its supported public
    // processResources integration without depending on main classes/refmaps.
    val access = extensions.getByType<SourceSetContainer>().create("accessTransformer") {
        resources.setSrcDirs(listOf(conversionInput))
        resources.include(aw.name)
    }
    extensions.getByType<FletchingTableExtension>().accessConverter.register(access.name) {
        add(aw.name)
    }
    return tasks.named<ProcessResources>(access.processResourcesTaskName) {
        inputs.file(aw)
        doFirst {
            // Fletching Table converts syntax, not mappings. The template uses
            // Mojmap in named environments and Mojang official names in 26.x.
            val expected = if (commonMod.unobfuscated) "official" else "named"
            val header = aw.useLines { lines ->
                lines.map { it.substringBefore('#').trim() }.firstOrNull(String::isNotEmpty)
            }
            check(header?.split(Regex("\\s+"))?.lastOrNull() == expected) {
                "Expected $expected Mojang names in $aw; AW-to-AT conversion does not remap names"
            }
        }
        doLast {
            val at = destinationDir.resolve("META-INF/accesstransformer.cfg")
            check(at.isFile) { "AW conversion produced no AT for $aw" }
            val hasRules = aw.readLines().map { it.substringBefore('#').trim() }
                .any { it.isNotEmpty() && !Regex("^accessWidener\\s").containsMatchIn(it) }
            check(!hasRules || at.readText().lineSequence().any { it.substringBefore('#').isNotBlank() }) {
                "Non-empty AW produced an empty AT: $aw"
            }
        }
    }.also { conversion ->
        if (packageOutput) tasks.named<ProcessResources>("processResources") { from(conversion) }
    }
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
