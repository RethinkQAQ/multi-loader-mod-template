# Removable access widening acceptance fixture

These files are deliberately outside Minecraft source/resource sets. They do not
change the template's gameplay or grant permissions in published template jars.

1. Append `rules.accesswidener.txt` (excluding its comment) to the selected
   version's AW, keeping that file's existing `named`/`official` header.
2. Copy `AccessProbe.java.txt` to
   `common/src/main/java/com/rethinkqaq/modtemplate/AccessProbe.java`.
3. Temporarily call `AccessProbe.verify()` from `CommonClass.init()`.
4. Back up and move aside the selected nodes' `build` directories. Use the root
   Wrapper to build each enabled loader, with `--rerun-tasks`. For example:

   ```powershell
   .\gradlew.bat :fabric:1.21.1:build :forge:1.21.1:build :neoforge:1.21.1:build --rerun-tasks --no-daemon
   ```

5. Check `build/resources/accessTransformer/META-INF/accesstransformer.cfg`
   under Forge/NeoForge nodes. It must include the Vec3i field, Vec3 final-field
   removal, and Vec3 method final removal. Both `named` and `official` inputs
   retain their Mojang member names during format conversion.
6. Inspect the **production** jar (not a dev/sources jar). Fabric must contain
   `<modId>.accesswidener`; Forge/NeoForge must contain the generated AT. None
   should contain `accesswideners/` with other versions' files. Compare the
   packaged AT against the conversion task output.
7. Launch each loader's `runClient`/`runServer`. Require the log:
   `AccessProbe passed: accessible, extendable, mutable`. Compilation alone is
   insufficient: runtime bytecode must also have the changed permissions.
8. Repeat for Forge 1.16.5 and the enabled 26.x nodes; keep separate records for
   compilation, jar contents, development launch and installed production launch.
   For Forge 1.16.5, use `LegacyAccessProbe.java.txt` in Forge sources and call it
   from the Forge constructor. Its Minecraft packages differ from Common Loom's;
   the AW still uses Common's Mojmap names. Test the ordinary common probe
   separately in Fabric/Common on this version.
9. Remove the temporary Java class, its init call and all appended AW rules.
   Rebuild the selected nodes to avoid publishing the test classes or rules.

Negative controls: removing the AW rules must make the probe fail compilation;
an unsupported namespace or invalid AW rule must fail instead of producing a
placeholder AT. The converter is Fletching Table's implementation, not a custom
parser. Forge production obfuscation/remapping must be checked separately by
running the resulting jar in a normal installed loader.
