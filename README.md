# Mod Template

An LGPL-3.0-only multi-loader, multi-version Minecraft mod template powered by [Stonecutter](https://stonecutter.kikugie.dev/).

This project is based on [multiloader-stonecutter](https://github.com/cosmiclabstudio/multiloader-stonecutter), with ideas and implementation references from [TotemDoll](https://github.com/RethinkQAQ/TotemDoll) and the official Stonecutter documentation. Thanks to their authors and contributors.

The default development node is Minecraft `1.21.1`. The template uses native Fabric Loom, ForgeGradle and NeoForge ModDevGradle; it does **not** use Architectury Loom.

## Customize the template first

Before adding mod code, replace the template metadata in the root `gradle.properties`:

```properties
mod.name=My Mod
mod.id=my_mod
mod.group=com.example.mymod
mod.author=YourName
mod.description=My multi-loader Minecraft mod.
mod.github=YourName/my-mod
```

Keep `mod.id` lowercase and use only the characters accepted by Minecraft resource
locations. The same ID must be used by any loader-specific metadata you add under
`fabric/`, `forge/` or `neoforge/`. Update the package name in `common/src`, loader
source sets and resource paths if you change `mod.group` or the Java package.

## Default metadata

```text
Mod ID:       mod_template
Display name: Mod Template
Maven group:  com.rethinkqaq.modtemplate
Author:       RethinkQAQ
License:      LGPL-3.0-only
```

## Version and platform registration

`stonecutter_enabled_versions` in the root `gradle.properties` is the single source of truth for the versions registered in the current checkout. It controls Stonecutter branches, Gradle projects, CI builds, artifact collection and generated IDE run configurations.

For a focused development checkout, list only the versions you need:

```properties
stonecutter_enabled_versions=1.21.1,1.21.11
```

The active development/VCS node is selected by Stonecutter's normal branch/VCS
workflow, as in the upstream template; it is not pinned in `gradle.properties`.
After switching branches or changing the registered version list, run
`./gradlew stonecutterIdea` and refresh/re-import the Gradle project in the IDE.

### Add or remove a Minecraft version

1. Copy an existing compatible directory, for example `versions/1.21.1`, to
   `versions/1.21.4`.
2. Edit `versions/1.21.4/gradle.properties`: set `minecraft_version`,
   `publish_version`, mappings, loader versions, compatibility ranges and the
   single `enable_platforms` list for that node.
3. Add `1.21.4` to `stonecutter_enabled_versions`.
4. Run `./gradlew validateVersionProperties stonecutterIdea` and refresh Gradle.

To remove a version from the current checkout, remove it from
`stonecutter_enabled_versions`. The directory under `versions/` is intentionally
kept as a reference and is not built or exposed in the IDE until registered again.

Each registered version must have `versions/<version>/gradle.properties`. Versions not listed there may remain as reference files, but they are not registered, built or exposed in the IDE. `enable_platforms` is the only platform declaration for a version:

```properties
enable_platforms=fabric,forge,neoforge
minecraft_version=1.21.1
publish_version=1.21,1.21.1
minecraft_version_range_fabric=>=1.21 <=1.21.1
minecraft_version_range_forge=[1.21,1.21.1]
minecraft_version_range_neoforge=[1.21,1.21.1]
```

Add the version-specific loader, mapping, Fabric API, Forge/NeoForge, Parchment and Mod Menu properties there. Do not add MixinExtras properties: Mixin and MixinExtras are managed internally by the shared build logic.

The project automatically selects the Java toolchain required by each Minecraft version while Gradle itself may run on a newer JDK. Minecraft `26.1+` uses the unobfuscated build path; older nodes use their normal mappings and optional Parchment configuration.

Minecraft `26.4` is enabled for Fabric, Forge and NeoForge. Its Fabric development
toolchain uses Loom `1.19-SNAPSHOT`, Gradle `9.8.0`, Fabric Loader `0.20.1` and
Fabric API `0.169.3+26.4`. The development-only Mod Menu dependency is
currently `22.0.0-rc.1`. The Forge dependency is `67.0.2`, and the NeoForge
dependency is `26.4.0.16-beta`; the NeoForge release is still in beta.

## Add an independent JVM module

License configuration is provided by the reusable `license-conventions` plugin
in `buildSrc`. A module that does not use Minecraft or Stonecutter can opt in
without copying the license setup:

```kotlin
plugins {
    `java-library`
    id("license-conventions")
}
```

Then add the module to `settings.gradle.kts`, and add its `:module:licenseCheck`
path to the root license task list if it should be covered by the aggregate
`licenseCheck` task. Add its `build` task to the root build only when the module
is part of the published mod workflow. The convention uses the root
`HEADER.txt`, `mod.name` and `mod.author` properties and provides
`licenseFormat` and `licenseCheck` consistently for every module.

## Development

```shell
./gradlew validateVersionProperties
./gradlew build
./gradlew licenseCheck
./gradlew licenseFormat
./gradlew :fabric:1.21.1:build
./gradlew :forge:1.21.1:build
./gradlew :neoforge:1.21.1:build
```

Run `stonecutterIdea` after changing the Stonecutter properties to refresh the registered projects and IDE Gradle run configurations. Only registered versions and their enabled loaders receive client/server configurations. Set these properties to disable one side:

```properties
run.client=true
run.server=true
```

Use `printRunJava` in a version project to inspect the Java executable selected for its Minecraft run tasks.

Shared code can use Stonecutter preprocessing for breaking API changes. In the provided compatibility example, versions `1.21.11+` use `Identifier`, while older versions use the appropriate `ResourceLocation` mapping for the selected loader.

### Forge customization

Forge keeps the native ForgeGradle entry points. Version-aware defaults for
common sources, Mixin launch arguments, JarJar and legacy remapping are kept
directly in `forge/build.gradle.kts`, so project-specific changes use the
same file:

```kotlin
minecraft {
    runs {
        named("client") {
            workingDirectory(project.file("run-client"))
            jvmArgs("-Dexample.mode=client")
            systemProperty("forge.logging.console.level", "debug")
        }
        create("data") {
            workingDirectory(project.file("run-data"))
            args("--mod", modId, "--all", "--output", file("src/generated/resources"))
        }
    }
}

dependencies {
    implementation(fg.deobf("group:required-mod:${requiredModVersion}"))
    compileOnly(fg.deobf("group:optional-api:${optionalApiVersion}"))
    runtimeOnly(fg.deobf("group:test-mod:${testModVersion}"))
}
```

Gradle dependencies provide classes to the compiler and development runtime;
declare the corresponding runtime relationship in
`forge/src/main/resources/META-INF/mods.toml`. Use `jarJar(...)` only for a
library intentionally embedded in the final artifact. Forge-specific Mixins
and version-specific resources remain ordinary files under
`forge/src/main/resources` or `forge/versions/<version>/src/main/resources`.

### Access widening (Fabric, Forge and NeoForge)

Maintain one file per Minecraft version:
`common/src/main/resources/accesswideners/<version>-<modId>.accesswidener`.
Use Mojang names with `accessWidener v2 named` before 26.x, and
`accessWidener v2 official` for 26.x. `named` here means the template's
Mojmap development namespace, not Yarn or intermediary names.

Common and Fabric Loom apply that AW directly. Fabric packages only the selected
file as `<modId>.accesswidener`. ForgeGradle and ModDevGradle receive an AT
converted from the same selected AW. The parser and conversion model are adapted
from Fletching Table 0.1.0-alpha.22 under its MIT license; the build uses a
small local facade rather than depending on the plugin's internal API. That
parser version does not recognize the `official` header token, so the facade
normalizes only that header token for parsing; it leaves all class names, member
names and descriptors unchanged.

Forge conversion runs as a cacheable Gradle artifact transform during dependency
resolution. Its output is consumed by ForgeGradle's AT transform for compilation
and by resource processing for the final `META-INF/accesstransformer.cfg`.
This lets a first IDE sync resolve Forge's Minecraft dependency without a
pre-existing generated AT. NeoForge uses a task with declared inputs and output
and passes that output to ModDevGradle and resource processing. Both paths
validate the AW namespace and fail on invalid rules. Header-only AW files
produce an empty AT; non-empty rules must produce AT entries.

For Forge 1.16.5, the same transform also composes Common Loom and ForgeGradle
mapping inputs to remap the converted AT into Forge's legacy names. Newer Forge
versions and 26.x keep the Mojang member names from the AW; `named` is the
template's Mojmap development namespace, and `official` is used for 26.x.
Stonecutter processes versioned source code independently of this conversion.

The generated AT is stored in Gradle's normal transform cache and is copied into
the production JAR. It is not a separate mod, nested JAR, or tracked source file.
No additional runtime mod dependency is introduced.

For a real permission test, see [the removable acceptance fixture](tests/access/README.md).
An ordinary build with header-only AW files does not prove that permissions changed.

## CI and releases

Pushes and pull requests validate version metadata, check license headers and build every registered loader/version combination. Non-release builds append `build.<GitHub run number>` to the version, and publishable jars are uploaded as the `mod-jars` artifact.

Publishing a GitHub Release rebuilds the registered targets using the release tag and uploads the jars to that GitHub Release. Modrinth and CurseForge publishing is currently disabled in the workflow; it can be enabled later after configuring the required project IDs and tokens.

## JitPack

JitPack uses Gradle `build` and `publishToMavenLocal`. The shared build logic declares the JitPack repository for `com.github.*` dependencies and publishes the common and loader Maven artifacts.

## License

The root [`LICENSE`](LICENSE) file contains the standard GNU Lesser General Public License, version 3, text from the Free Software Foundation. `HEADER.txt` is used to add the LGPL notice to Java, Kotlin, Groovy and Gradle source files. Run `licenseFormat` before committing and `licenseCheck` in CI.
