# AW/AT acceptance results (2026-10-19)

Tested with the repository Gradle 9.5.1 Wrapper, Fletching Table alpha.22,
ForgeGradle 7.0.40, at-gradle 2.0.0 with build-only AT processor 8.2.17,
and ModDevGradle 2.0.143. Gradle used JDK 25; game processes used the template's
per-version toolchains. Temporary fixtures exercised private field access,
final field writes, and overriding a final method.

| Node | Nonempty AW compile/build | Production jar contents | Development client probe |
| --- | --- | --- | --- |
| Forge 1.16.5 | Passed, including legacy package remapping | AT only, legacy names | Passed (Java 8) |
| Forge 1.21.1 | Passed | AT only | Passed |
| Forge 26.1 | Passed with Java 25 capable AT processor | AT only | Not run |
| Fabric 1.21.1 | Passed | Selected AW, remapped to intermediary | Passed |
| Fabric 26.1 | Passed | Selected AW, official names | Not run |
| NeoForge 1.21.1 | Passed | AT only | Not run |
| NeoForge 26.1 | Passed | AT only | Passed |

All four tested clients logged
`AccessProbe passed: accessible, extendable, mutable`.
The selected version build directories were moved aside before the final
`--rerun-tasks` build: all seven nodes built successfully without old version
outputs. Shared dependency/download caches were retained. Each jar had only its
selected access file, with no `accesswideners/` directory of other versions.
Removing the 1.21.1 rules made the real probe fail compilation with the expected
three access/final errors. All temporary activation code and AW rules were then
removed; fixture templates remain outside mod sources for reproduction.
The seven representative nodes were then rebuilt again from missing version
build directories with header-only AW files and `--rerun-tasks`: passed. Final
jars were rechecked to contain exactly one access resource and no probe classes
or other versions' AW files.

Not verified: running installed production jars (including old Forge production
obfuscation/reobfuscation), the development clients marked above, dedicated
servers beyond the Forge 1.21.1 EULA gate, 26.2, and the rest of the matrix.
Compilation, jar inspection and development launch are separate checks; none
substitutes for an installed production smoke test.

Local logs are in the ignored root `build/access-*.log` files. Recoverable copies
of the prior version build outputs are in `build/access-test-backup/`.
