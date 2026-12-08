# 大厅运行文件清单

以下是 2026 年 11 月 29 日本机运行 `Server/Lobby/start.cmd` 后确认的文件。项目手工维护的配置、地图基线和构建产物见 [Server 逐文件清单](SERVER.md)。运行依赖由 Fabric 和 Minecraft 安装，日志及世界数据由运行中的服务器维护。2026-12-08 起，Lobby 建立新 PL 房间时，`InstanceCommand` 会把本机当前兼容版本的 `libraries/`、`versions/` 依赖缓存复制到房间目录；这些仍是生成／下载文件，不是源码依赖。

| 项目相对路径 | 职责与来源 |
| --- | --- |
| `Server/Lobby/config/attributefix/minecraft/max_health.json` | 共用 AttributeFix 服务端运行配置；`deployLobby` 从 `Mods/Zombies/runtime/config/attributefix/minecraft/max_health.json` 更新，启动时将 `minecraft:max_health` 最大范围扩展至 1,000,000。 |
| `Server/Lobby/config/attributefix/minecraft/attack_damage.json` | 共用 AttributeFix 服务端运行配置；`deployLobby` 从 `Mods/Zombies/runtime/config/attributefix/minecraft/attack_damage.json` 更新，将 `minecraft:attack_damage` 最大范围扩展至 1,000,000。 |
| `Server/Lobby/.fabric/processedMods/fabric-api-base-0.5.0+cd8c0daa2c-8ef8fff5bda41454.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-api-lookup-api-v1-1.6.101+946bf4c32c-f2572d59d0dcf3e7.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-biome-api-v1-16.1.0+c21d71cc2c-72c46a966c113711.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-block-api-v1-1.1.3+946bf4c32c-b971f7574b59c538.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-block-view-api-v2-1.0.31+946bf4c32c-2dda2c132fbe8a7f.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-command-api-v2-2.3.1+52fff9ec2c-90291ef5debc0eb8.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-content-registries-v0-10.+c75de69d2c-2ab6e6b56add8939.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-convention-tags-v1-2.1.41+7f945d5b2c-ee23a2626e59ee91.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-convention-tags-v2-2.15.6+eb5df52f2c-8556d46c0c0617ac.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-crash-report-info-v1-0.3.+946bf4c32c-e088b4fd0d103b50.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-data-attachment-api-v1-1.+97214db32c-4fe33c3908165feb.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-data-generation-api-v1-23+2e1c6d322c-d40da6afa09a1292.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-dimensions-v1-4.0.20+948fc79a2c-7568d6083c3bb242.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-entity-events-v1-2.1.2+c9e472732c-7786157fc423130e.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-events-interaction-v0-4.0+946bf4c32c-a0beefa806a362d7.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-game-rule-api-v1-1.0.73+c64c9c5b2c-eabe0cd8938fa632.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-item-api-v1-11.5.0+02ce13f42c-1cdd6a4731f20dbc.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-item-group-api-v1-4.2.14+c5f9bbc12c-fc1561e191a0dfde.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-lifecycle-events-v1-2.6.4+db4dfd852c-f17cf17b59df5ffd.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-loot-api-v2-3.0.56+3f89f5a52c-c90fea5ad5b1c70a.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-loot-api-v3-2.0.3+946bf4c32c-c2cee190da81076c.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-message-api-v1-6.1.2+946bf4c32c-f5083f146913f21.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-networking-api-v1-5.1.0+57cb96dd2c-dfa9c42bb69329e3.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-object-builder-api-v1-21.+946bf4c32c-62f01b99bc1e7387.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-particles-v1-4.1.10+946bf4c32c-ccb040d0b4aee56f.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-recipe-api-v1-8.1.17+946bf4c32c-2b8def78d375521f.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-registry-sync-v0-6.1.30+946bf4c32c-919f9523c4286191.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-rendering-fluids-v1-3.1.3+fa6cb72b2c-eddff0f61e121456.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-resource-conditions-api-v5+98e6d6db2c-7cd870bfe8fe17a.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-resource-loader-v0-3.1.12+020423442c-8448200c77fba0ff.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-screen-handler-api-v1-1.3+946bf4c32c-1116960af759c863.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-serialization-api-v1-1.0.+fc0e5aba2c-d0dbbcf2c6436234.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-tag-api-v1-1.2.2+946bf4c32c-30be807947ea6463.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-transfer-api-v1-6.0.6+946bf4c32c-2e5243cd31e3687d.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/fabric-transitive-access-widener+c847ce762c-a08712daa1e04e4a.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/processedMods/mixinextras-0.5.5-cd81fe35163f5828.jar` | Fabric Loader 从 Fabric API 或 Loader JAR 提取的嵌套依赖缓存。 |
| `Server/Lobby/.fabric/remappedJars/minecraft-1.21.8-0.19.5/server-intermediary.jar` | Fabric Loader 生成并加载的 Minecraft 中间映射缓存。 |
| `Server/Lobby/.fabric/server/1.21.8-server.jar` | Fabric 启动器缓存的 Mojang 服务端 JAR。 |
| `Server/Lobby/.fabric/server/fabric-loader-server-0.19.5-minecraft-1.21.8.jar` | Fabric 启动器生成的内部服务端启动 JAR。 |
| `Server/Lobby/banned-ips.json` | Minecraft 读写的 IP 封禁列表，由封禁命令管理。 |
| `Server/Lobby/banned-players.json` | Minecraft 读写的玩家封禁列表，由封禁命令管理。 |
| `Server/Lobby/eula.txt` | Minecraft 启动时读取的 EULA 设置，沿用原测试服已有的确认值。 |
| `Server/Lobby/libraries/com/fasterxml/jackson/core/jackson-annotations/2.13.4/jackson-annotations-2.13.4.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/fasterxml/jackson/core/jackson-core/2.13.4/jackson-core-2.13.4.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/fasterxml/jackson/core/jackson-databind/2.13.4.2/jackson-databind-2.13.4.2.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/github/oshi/oshi-core/6.6.5/oshi-core-6.6.5.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/github/stephenc/jcip/jcip-annotations/1.0-1/jcip-annotations-1.0-1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/google/guava/failureaccess/1.0.2/failureaccess-1.0.2.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/google/guava/guava/33.3.1-jre/guava-33.3.1-jre.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/microsoft/azure/msal4j/1.17.2/msal4j-1.17.2.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/mojang/authlib/6.0.58/authlib-6.0.58.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/mojang/brigadier/1.3.10/brigadier-1.3.10.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/mojang/datafixerupper/8.0.16/datafixerupper-8.0.16.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/mojang/jtracy/1.0.29/jtracy-1.0.29.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/mojang/logging/1.5.10/logging-1.5.10.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/nimbusds/content-type/2.3/content-type-2.3.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/nimbusds/lang-tag/1.7/lang-tag-1.7.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/nimbusds/nimbus-jose-jwt/9.40/nimbus-jose-jwt-9.40.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/com/nimbusds/oauth2-oidc-sdk/11.18/oauth2-oidc-sdk-11.18.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/commons-io/commons-io/2.17.0/commons-io-2.17.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-buffer/4.1.118.Final/netty-buffer-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-codec/4.1.118.Final/netty-codec-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-common/4.1.118.Final/netty-common-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-handler/4.1.118.Final/netty-handler-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-resolver/4.1.118.Final/netty-resolver-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-transport-classes-epoll/4.1.118.Final/netty-transport-classes-epoll-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-transport-native-epoll/4.1.118.Final/netty-transport-native-epoll-4.1.118.Final-linux-aarch_64.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-transport-native-epoll/4.1.118.Final/netty-transport-native-epoll-4.1.118.Final-linux-x86_64.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-transport-native-unix-common/4.1.118.Final/netty-transport-native-unix-common-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/io/netty/netty-transport/4.1.118.Final/netty-transport-4.1.118.Final.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/it/unimi/dsi/fastutil/8.5.15/fastutil-8.5.15.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/net/fabricmc/fabric-loader/0.19.5/fabric-loader-0.19.5.jar` | Fabric 启动器安装的 Fabric 运行库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/net/fabricmc/intermediary/1.21.8/intermediary-1.21.8.jar` | Fabric 启动器安装的 Fabric 运行库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/net/fabricmc/sponge-mixin/0.17.4+mixin.0.8.7/sponge-mixin-0.17.4+mixin.0.8.7.jar` | Fabric 启动器安装的 Fabric 运行库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/net/java/dev/jna/jna-platform/5.15.0/jna-platform-5.15.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/net/java/dev/jna/jna/5.15.0/jna-5.15.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/net/minidev/accessors-smart/2.5.1/accessors-smart-2.5.1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/net/minidev/json-smart/2.5.1/json-smart-2.5.1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/apache/commons/commons-lang3/3.17.0/commons-lang3-3.17.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/apache/logging/log4j/log4j-api/2.24.1/log4j-api-2.24.1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/apache/logging/log4j/log4j-core/2.24.1/log4j-core-2.24.1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/apache/logging/log4j/log4j-slf4j2-impl/2.24.1/log4j-slf4j2-impl-2.24.1.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/joml/joml/1.10.8/joml-1.10.8.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/lz4/lz4-java/1.8.0/lz4-java-1.8.0.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm-analysis/9.10.1/asm-analysis-9.10.1.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm-commons/9.10.1/asm-commons-9.10.1.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm-tree/9.10.1/asm-tree-9.10.1.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm-util/9.10.1/asm-util-9.10.1.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/ow2/asm/asm/9.6/asm-9.6.jar` | Fabric 启动器安装的 ASM 字节码库，由 Fabric Loader 加载。 |
| `Server/Lobby/libraries/org/slf4j/slf4j-api/2.0.16/slf4j-api-2.0.16.jar` | Mojang 服务端包解出的随服 Java 运行库，由 Minecraft 加载。 |
| `Server/Lobby/logs/latest.log` | Minecraft 和大厅插件写入的本次启动日志，包含加载版本、监听地址、启动结果和当前季节。 |
| `Server/Lobby/ops.json` | Minecraft 读写的管理员列表，由 `op` 和 `deop` 管理。 |
| `Server/Lobby/usercache.json` | Minecraft 维护的玩家档案查找缓存。 |
| `Server/Lobby/versions/1.21.8/server-1.21.8.jar` | Mojang 服务端包解出的原版服务器 JAR，由 Fabric Loader 加载。 |
| `Server/Lobby/whitelist.json` | Minecraft 读写的玩家白名单，由 `whitelist` 命令管理。 |
| `Server/Lobby/world/data/chunks.dat` | Minecraft 保存的对应维度区块运行数据。 |
| `Server/Lobby/world/data/raids.dat` | Minecraft 保存的对应维度袭击运行数据。 |
| `Server/Lobby/world/data/random_sequences.dat` | Minecraft 保存的世界随机序列状态。 |
| `Server/Lobby/world/data/scoreboard.dat` | Minecraft 保存的原版计分板运行状态，大厅插件会在启动时重新注册自己的侧边栏目标。 |
| `Server/Lobby/world/DIM-1/data/chunks.dat` | Minecraft 保存的对应维度区块运行数据。 |
| `Server/Lobby/world/DIM-1/data/raids.dat` | Minecraft 保存的对应维度袭击运行数据。 |
| `Server/Lobby/world/DIM1/data/chunks.dat` | Minecraft 保存的对应维度区块运行数据。 |
| `Server/Lobby/world/DIM1/data/raids_end.dat` | Minecraft 保存的对应维度袭击运行数据。 |
| `Server/Lobby/world/entities/r.0.1.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/entities/r.1.1.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/level.dat_old` | Minecraft 保存世界时保留的上一份世界元数据。 |
| `Server/Lobby/world/poi/r.0.1.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/poi/r.1.1.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/session.lock` | Minecraft 启动时获取的世界存档会话锁。 |
| `Server/Lobby/world/poi/r.1.0.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/logs/2026-11-29-1.log.gz` | Minecraft 压缩轮转的旧启动和运行日志。 |
| `Server/Lobby/world/advancements/532a8776-7d8e-4549-bb93-7f913c44e73d.json` | Minecraft 保存的玩家进度数据。 |
| `Server/Lobby/world/entities/r.0.0.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/entities/r.1.0.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/entities/r.2.0.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/entities/r.2.1.mca` | Minecraft 写入的对应区域实体运行数据。 |
| `Server/Lobby/world/playerdata/532a8776-7d8e-4549-bb93-7f913c44e73d.dat` | Minecraft 保存的玩家存档。 |
| `Server/Lobby/world/playerdata/532a8776-7d8e-4549-bb93-7f913c44e73d.dat_old` | Minecraft 保留的上一份玩家存档。 |
| `Server/Lobby/world/poi/r.-1.0.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/poi/r.-1.1.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/poi/r.0.0.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/poi/r.2.0.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/poi/r.2.1.mca` | Minecraft 写入的对应区域兴趣点运行数据。 |
| `Server/Lobby/world/region/r.-1.0.mca` | Minecraft 生成并读写的区块区域文件。 |
| `Server/Lobby/world/region/r.-1.1.mca` | Minecraft 生成并读写的区块区域文件。 |
| `Server/Lobby/world/stats/532a8776-7d8e-4549-bb93-7f913c44e73d.json` | Minecraft 保存的玩家统计数据。 |
| `Server/Lobby/logs/2026-11-29-2.log.gz` | Minecraft 压缩轮转保存的旧启动和运行日志。 |
| `Server/Lobby/world/poi/r.0.2.mca` | Minecraft 在运行期间生成并读写的主世界区块兴趣点数据。 |
| `Server/Lobby/world/poi/r.1.2.mca` | Minecraft 在运行期间生成并读写的主世界区块兴趣点数据。 |
| `Server/Lobby/world/region/r.0.2.mca` | Minecraft 在运行期间生成并读写的主世界区块区域文件。 |
| `Server/Lobby/world/region/r.1.2.mca` | Minecraft 在运行期间生成并读写的主世界区块区域文件。 |
| `Server/Lobby/.fabric/processedMods/org_xerial_sqlite-jdbc-3.51.3.0-ccd93d6bc28cc4ae.jar` | Fabric Loader 从 `zb-lobby.jar` 解包的 SQLite JDBC 运行缓存。更新驱动时改大厅 Gradle 配置。 |
| `Server/Lobby/data/zb-lobby.sqlite3` | 大厅 SQL 主文件。`LobbyDatabase` 启动创建，保存玩家设置及对局记录。备份方式见 [分服接入](Mods/Lobby/CHILD-SERVERS.md#sql-存储)。 |
| `Server/Lobby/data/zb-lobby.sqlite3-shm` | SQLite 运行期 WAL 索引，由驱动管理。 |
| `Server/Lobby/data/zb-lobby.sqlite3-wal` | SQLite 运行期事务日志，由驱动管理。 |
| `Server/Lobby/logs/2026-11-29-3.log.gz` | Minecraft 的大厅归档日志。 |
| `Server/Lobby/logs/2026-11-29-4.log.gz` | Minecraft 的大厅归档日志。 |
| `Server/Lobby/logs/2026-11-29-5.log.gz` | Minecraft 的大厅归档日志。 |
| `Server/Lobby/logs/2026-11-29-6.log.gz` | Minecraft 的大厅归档日志。 |
| `Server/Lobby/logs/2026-11-29-7.log.gz` | Minecraft 压缩归档的大厅 1.2.2 运行日志，包含本次更换版本前的正常停服记录。 |
| `Server/Lobby/world/poi/r.2.2.mca` | Minecraft 在运行期间生成并读写的主世界区块兴趣点数据。 |
| `Server/Lobby/world/region/r.2.2.mca` | Minecraft 在运行期间生成并读写的主世界区块区域文件。 |
| `Server/Lobby/logs/2026-11-30-1.log.gz` | Minecraft 压缩轮转保存的大厅运行日志。 |
| `Server/Lobby/logs/2026-12-02-1.log.gz` | 大厅切换到试玩接入前的归档日志，包含正常停服与保存记录。 |
