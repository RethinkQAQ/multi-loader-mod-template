# Mod Template

基于 [Stonecutter](https://stonecutter.kikugie.dev/) 的 Fabric、Forge、NeoForge 多版本 Mod 开发模板。主开发版本和默认 IDE 活动节点为 Minecraft `1.21.1`。

模板默认信息：

- Mod ID：`mod_template`
- 显示名称：`Mod Template`
- Maven group：`com.rethinkqaq.modtemplate`
- 作者：`RethinkQAQ`
- 许可证：`LGPL-3.0-only`

## 构建体系

- Fabric 使用原生 Fabric Loom。
- Forge 使用原生 ForgeGradle 7 与 Forge JarJar。
- NeoForge 使用原生 ModDevGradle。
- 本项目不使用 Architectury Loom。
- Mixin 与 MixinExtras 由 `buildSrc` 内置管理，不需要在版本属性中填写其版本或兼容范围。
- `26.1+` 使用非混淆 Minecraft 路径；旧版本继续使用官方映射及可选 Parchment。
- `>=1.21.11` 的 Stonecutter 生成阶段会把共享示例中的 `ResourceLocation` 替换成 `Identifier`。

## 支持节点

维护节点为 `1.14.4`、`1.15.2`、`1.16.5`、`1.17.1`、`1.18.2`、`1.19.2`、`1.19.4`、`1.20.1`、`1.20.4`、`1.20.6`、`1.21.1`、`1.21.4`、`1.21.8`、`1.21.11`、`26.1`、`26.2`。

每个 `versions/<版本>/gradle.properties` 中的 `enable_platforms` 是该节点唯一的平台声明：

```properties
enable_platforms=fabric,forge,neoforge
java.version=21
minecraft_version=1.21.1
publish_version=1.21,1.21.1
minecraft_version_range_fabric=>=1.21 <=1.21.1
minecraft_version_range_forge=[1.21,1.21.1]
minecraft_version_range_neoforge=[1.21,1.21.1]
```

设置、构建、产物收集和发布工作流都读取此属性。新增节点时还应填写该 Minecraft 版本实际使用的 loader、Fabric API、Parchment、Mod Menu 等依赖；不要添加 MixinExtras 属性。不存在真实上游支持的平台不得写入 `enable_platforms`。

## 开发命令

```shell
./gradlew build
./gradlew validateVersionProperties
./gradlew licenseFormat
./gradlew licenseCheck
./gradlew :fabric:1.21.1:build
./gradlew :forge:1.21.1:build
./gradlew :neoforge:1.21.1:build
```

用 Stonecutter 切换活动版本：

```shell
./gradlew "Set active project to 1.21.1"
```

模板会发布公共代码及各 loader 的 Maven 产物，JitPack 使用 `build` 与 `publishToMavenLocal`。JitPack 仓库已在共享构建脚本中声明，可以直接依赖 `com.github.*` 坐标。

## CI 与发布

每次 push 和 pull request 都会校验版本元数据、许可证并编译所有由 `enable_platforms` 启用的组合。普通构建版本附加 `build.<GitHub run number>`，所有可发布 jar 会汇总到名为 `mod-jars` 的 artifact。

发布 GitHub Release 时，Release tag（可带 `v` 前缀）作为正式 Mod 版本重新构建。产物会上传到该 GitHub Release，并按版本节点分别上传 Modrinth 与 CurseForge。GitHub pre-release 映射为 `beta`，普通 Release 映射为 `release`。

发布前配置仓库：

- Secrets：`MODRINTH_TOKEN`、`CURSEFORGE_TOKEN`
- Variables：`MODRINTH_PROJECT_ID`、`CURSEFORGE_PROJECT_ID`

## 许可证

项目采用 `LGPL-3.0-only`。`LICENSE` 保存 FSF 的 LGPL v3 原文，`HEADER.txt` 用于源文件头；许可证插件配置内嵌于共享 Gradle 约定脚本。提交前执行 `licenseFormat` 和 `licenseCheck`。
