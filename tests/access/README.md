# Removable access widening acceptance fixture

These files are deliberately outside Minecraft source/resource sets. They do not
change gameplay or grant permissions in published template jars.

1. Append `rules.accesswidener.txt` (excluding its comment) to the selected
   version's AW, keeping its existing `named` or `official` header.
2. Copy `AccessProbe.java.txt` to
   `common/src/main/java/com/rethinkqaq/modtemplate/AccessProbe.java`, then
   temporarily call `AccessProbe.verify()` from `CommonClass.init()`.
3. To prove Forge-only source also sees the widened Minecraft classes, copy
   `ForgeAccessProbe.java.txt` to
   `forge/src/main/java/com/rethinkqaq/modtemplate/ForgeAccessProbe.java` and
   call `ForgeAccessProbe.verify()` from `ModTemplateForge()`.
4. Use the root Wrapper to build the selected nodes. Dependency resolution must
   generate Forge's AT without running an AT generation task first. For example:

   ```powershell
   .\gradlew.bat :fabric:1.21.1:build :forge:1.21.1:build :neoforge:1.21.1:build --rerun-tasks --no-daemon
   ```

5. Check that Forge's artifact-transform cache contains the converted AT and
   NeoForge has
   `build/generated/access-transformer/META-INF/accesstransformer.cfg`. Each
   must include the Vec3i field, Vec3 final-field removal, and Vec3 method final
   removal. The `named` and `official` namespaces retain Mojang names during
   syntax conversion.
6. Inspect the **production** jar, not a dev or sources jar. Fabric must contain
   `<modId>.accesswidener`; Forge/NeoForge must contain the selected AT at
   `META-INF/accesstransformer.cfg`. No jar should contain other versions'
   `accesswideners/` files.
7. Launch the client/server and require:
   `AccessProbe passed: accessible, extendable, mutable` and
   `ForgeAccessProbe passed: accessible, extendable, mutable`. Compilation
   alone does not prove runtime access changes were applied.
8. Repeat for Forge 1.16.5 and enabled 26.x nodes. For Forge 1.16.5, use
   `LegacyAccessProbe.java.txt`; its Minecraft packages differ from Common
   Loom's while the AW keeps Common's Mojmap names. Test the Common probe
   separately on this version.
9. Remove the temporary Java classes, calls, and AW rules, then rebuild before
   publishing.

Negative controls: removing the AW rules must make the probes fail compilation;
an unsupported namespace or invalid rule must fail rather than yield AT entries.
Forge production remapping must be checked separately by running the final jar
in a normal installed loader.
