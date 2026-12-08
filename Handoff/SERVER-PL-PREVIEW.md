# PL 试玩逐文件清单（历史）

当前工作区未部署 `Server/PL-Preview`，以下为保留的历史路径和职责。

此表记录 2026 年 12 月 2 日独立试玩目录的启动配置和运行文件。地图、工具和依赖复制至试玩目录后分别存储，运行时只使用试玩房的登记库、世界与结算库。启动和退场接口见 [PL 本机试玩房](Mods/PL/PREVIEW.md)。

## 启动、模板与登记

| 项目相对路径 | 职责 |
| --- | --- |
| `Server/PL-Preview/instances.sqlite` | 试玩专用的编号、端口、房间 UUID 与空闲号栈，`InstanceRegistry` 读写。 |
| `Server/PL-Preview/room.cmd` | 试玩根下调用 `InstanceCommand` 的房间管理脚本。 |
| `Server/PL-Preview/start-preview.cmd` | 使用此根下的 `room.cmd run 1` 启动试玩，限定堆大小、处理器数和回大厅端口。 |
| `Server/PL-Preview/template/eula.txt` | Minecraft 启动时读取的许可确认。 |
| `Server/PL-Preview/template/fabric-server-launch.jar` | 固定 Minecraft 1.21.8 和 Fabric Loader 0.19.5 的启动器。 |
| `Server/PL-Preview/template/mods/fabric-api-0.136.1+1.21.8.jar` | PL 插件使用的 Fabric API 依赖。 |
| `Server/PL-Preview/template/mods/zb-pl.jar` | 含 `LocalPreviewLink` 的 PL 游戏插件，来自 `Mods/PL/pl` 的 `remapJar`。 |
| `Server/PL-Preview/template/resources.zip` | 大厅和 PL 的共用资源包供客户端手动安装，从同一资源包源构建。 |
| `Server/PL-Preview/template/server.properties` | 试玩模板的本机端口、正版验证、转服、空房 tick 和低视距配置，创建房间时复制。 |
| `Server/PL-Preview/template/world/level.dat` | 从 PL 导入模板复制的干净世界元数据。 |
| `Server/PL-Preview/template/world/region/r.0.0.mca` | 从 PL 导入模板复制的原地图区域文件。 |
| `Server/PL-Preview/tools/sqlite-jdbc.jar` | 房间工具使用的 Xerial SQLite JDBC，源为 PL 构建依赖。 |

## 试玩实例运行文件

| 项目相对路径 | 职责 |
| --- | --- |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/banned-ips.json` | Minecraft 地址封禁表。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/banned-players.json` | Minecraft 玩家封禁表。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/data/zb_pl/matches.sqlite` | 试玩房的完局结果库，`LocalResults` 读写。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/data/zb_pl/preview.status` | `LocalPreviewLink` 写给大厅的当前房间阶段、在线数和时间戳。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/eula.txt` | Minecraft 启动时读取的许可确认。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/fabric-server-launch.jar` | 固定 Minecraft 1.21.8 和 Fabric Loader 0.19.5 的启动器。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/launch.lock` | `InstanceCommand` 持有的启动锁，阻止同房间并行启动与归还。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/logs/latest.log` | Minecraft 和 PL 插件写入的运行日志。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/mods/fabric-api-0.136.1+1.21.8.jar` | PL 插件使用的 Fabric API 依赖。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/mods/zb-pl.jar` | 含 `LocalPreviewLink` 的 PL 游戏插件，来自 `Mods/PL/pl` 的 `remapJar`。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/ops.json` | 当前试玩实例的 Minecraft 管理员列表，服务启动时加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/resources.zip` | 大厅和 PL 的共用资源包供客户端手动安装，从同一资源包源构建。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/server.lock` | `InstanceRuntime` 持有的运行锁，绑定实际房间进程。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/server.properties` | 房间监听和玩法配置，从试玩模板与 SQLite 预留端口生成，服务器启动时读取。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/usercache.json` | Minecraft 正版用户档案查询缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/whitelist.json` | Minecraft 白名单配置。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/advancements/532a8776-7d8e-4549-bb93-7f913c44e73d.json` | Minecraft 保存的试玩玩家进度文件。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/data/chunks.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/data/raids.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/data/random_sequences.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/data/scoreboard.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/DIM-1/data/chunks.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/DIM-1/data/raids.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/DIM1/data/chunks.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/DIM1/data/raids_end.dat` | Minecraft 保存的试玩世界运行数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/entities/r.0.0.mca` | Minecraft 写入的区块实体存档。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/level.dat` | 试玩房世界元数据与规则，初始来自试玩模板，运行时由 Minecraft 保存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/level.dat_old` | Minecraft 写入世界元数据时保留的前一版。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/playerdata/532a8776-7d8e-4549-bb93-7f913c44e73d.dat` | Minecraft 保存的试玩玩家档案，仅由此运行实例读写。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/playerdata/532a8776-7d8e-4549-bb93-7f913c44e73d.dat_old` | Minecraft 保存的试玩玩家档案上一版。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/poi/r.0.-1.mca` | Minecraft 写入的世界区块兴趣点数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/poi/r.0.0.mca` | Minecraft 写入的世界区块兴趣点数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/poi/r.1.-1.mca` | Minecraft 写入的世界区块兴趣点数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/poi/r.1.0.mca` | Minecraft 写入的世界区块兴趣点数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/region/r.0.-1.mca` | Minecraft 读写或生成的世界区块区域数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/region/r.0.0.mca` | 试玩地图区块初始来自独立模板，运行时由 Minecraft 保存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/region/r.1.-1.mca` | Minecraft 读写或生成的世界区块区域数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/region/r.1.0.mca` | Minecraft 读写或生成的世界区块区域数据。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/session.lock` | Minecraft 世界进程锁。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/world/stats/532a8776-7d8e-4549-bb93-7f913c44e73d.json` | Minecraft 保存的试玩实例原版玩家统计。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/crash-reports/crash-2026-12-02_21.50.24-server.txt` | Minecraft 保存的试玩进程崩溃报告，记录重复魔像刷新时的异常调用栈。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/logs/2026-12-02-1.log.gz` | Minecraft 重启时轮转的旧日志，包含试玩故障与关服记录。 |

## Fabric 与 Minecraft 运行依赖

| 项目相对路径 | 职责 |
| --- | --- |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-api-base-0.5.0+cd8c0daa2c-8ef8fff5bda41454.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-api-lookup-api-v1-1.6.101+946bf4c32c-f2572d59d0dcf3e7.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-biome-api-v1-16.1.0+c21d71cc2c-72c46a966c113711.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-block-api-v1-1.1.3+946bf4c32c-b971f7574b59c538.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-block-view-api-v2-1.0.31+946bf4c32c-2dda2c132fbe8a7f.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-command-api-v2-2.3.1+52fff9ec2c-90291ef5debc0eb8.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-content-registries-v0-10.+c75de69d2c-2ab6e6b56add8939.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-convention-tags-v1-2.1.41+7f945d5b2c-ee23a2626e59ee91.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-convention-tags-v2-2.15.6+eb5df52f2c-8556d46c0c0617ac.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-crash-report-info-v1-0.3.+946bf4c32c-e088b4fd0d103b50.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-data-attachment-api-v1-1.+97214db32c-4fe33c3908165feb.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-data-generation-api-v1-23+2e1c6d322c-d40da6afa09a1292.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-dimensions-v1-4.0.20+948fc79a2c-7568d6083c3bb242.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-entity-events-v1-2.1.2+c9e472732c-7786157fc423130e.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-events-interaction-v0-4.0+946bf4c32c-a0beefa806a362d7.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-game-rule-api-v1-1.0.73+c64c9c5b2c-eabe0cd8938fa632.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-item-api-v1-11.5.0+02ce13f42c-1cdd6a4731f20dbc.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-item-group-api-v1-4.2.14+c5f9bbc12c-fc1561e191a0dfde.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-lifecycle-events-v1-2.6.4+db4dfd852c-f17cf17b59df5ffd.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-loot-api-v2-3.0.56+3f89f5a52c-c90fea5ad5b1c70a.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-loot-api-v3-2.0.3+946bf4c32c-c2cee190da81076c.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-message-api-v1-6.1.2+946bf4c32c-f5083f146913f21.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-networking-api-v1-5.1.0+57cb96dd2c-dfa9c42bb69329e3.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-object-builder-api-v1-21.+946bf4c32c-62f01b99bc1e7387.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-particles-v1-4.1.10+946bf4c32c-ccb040d0b4aee56f.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-recipe-api-v1-8.1.17+946bf4c32c-2b8def78d375521f.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-registry-sync-v0-6.1.30+946bf4c32c-919f9523c4286191.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-rendering-fluids-v1-3.1.3+fa6cb72b2c-eddff0f61e121456.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-resource-conditions-api-v5+98e6d6db2c-7cd870bfe8fe17a.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-resource-loader-v0-3.1.12+020423442c-8448200c77fba0ff.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-screen-handler-api-v1-1.3+946bf4c32c-1116960af759c863.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-serialization-api-v1-1.0.+fc0e5aba2c-d0dbbcf2c6436234.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-tag-api-v1-1.2.2+946bf4c32c-30be807947ea6463.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-transfer-api-v1-6.0.6+946bf4c32c-2e5243cd31e3687d.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/fabric-transitive-access-widener+c847ce762c-a08712daa1e04e4a.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/mixinextras-0.5.5-cd81fe35163f5828.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/processedMods/org_xerial_sqlite-jdbc-3.51.3.0-ccd93d6bc28cc4ae.jar` | Fabric Loader 从插件包中提取的嵌套依赖缓存。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/remappedJars/minecraft-1.21.8-0.19.5/server-intermediary.jar` | Fabric Loader 缓存，由启动时的重映射和依赖处理生成。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/server/1.21.8-server.jar` | Fabric Loader 缓存，由启动时的重映射和依赖处理生成。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/.fabric/server/fabric-loader-server-0.19.5-minecraft-1.21.8.jar` | Fabric Loader 缓存，由启动时的重映射和依赖处理生成。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/fasterxml/jackson/core/jackson-annotations/2.13.4/jackson-annotations-2.13.4.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/fasterxml/jackson/core/jackson-core/2.13.4/jackson-core-2.13.4.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/fasterxml/jackson/core/jackson-databind/2.13.4.2/jackson-databind-2.13.4.2.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/github/oshi/oshi-core/6.6.5/oshi-core-6.6.5.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/github/stephenc/jcip/jcip-annotations/1.0-1/jcip-annotations-1.0-1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/google/guava/failureaccess/1.0.2/failureaccess-1.0.2.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/google/guava/guava/33.3.1-jre/guava-33.3.1-jre.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/microsoft/azure/msal4j/1.17.2/msal4j-1.17.2.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/mojang/authlib/6.0.58/authlib-6.0.58.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/mojang/brigadier/1.3.10/brigadier-1.3.10.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/mojang/datafixerupper/8.0.16/datafixerupper-8.0.16.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/mojang/jtracy/1.0.29/jtracy-1.0.29.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/mojang/logging/1.5.10/logging-1.5.10.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/nimbusds/content-type/2.3/content-type-2.3.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/nimbusds/lang-tag/1.7/lang-tag-1.7.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/nimbusds/nimbus-jose-jwt/9.40/nimbus-jose-jwt-9.40.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/com/nimbusds/oauth2-oidc-sdk/11.18/oauth2-oidc-sdk-11.18.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/commons-io/commons-io/2.17.0/commons-io-2.17.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-buffer/4.1.118.Final/netty-buffer-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-codec/4.1.118.Final/netty-codec-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-common/4.1.118.Final/netty-common-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-handler/4.1.118.Final/netty-handler-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-resolver/4.1.118.Final/netty-resolver-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-transport/4.1.118.Final/netty-transport-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-transport-classes-epoll/4.1.118.Final/netty-transport-classes-epoll-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-transport-native-epoll/4.1.118.Final/netty-transport-native-epoll-4.1.118.Final-linux-aarch_64.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-transport-native-epoll/4.1.118.Final/netty-transport-native-epoll-4.1.118.Final-linux-x86_64.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/io/netty/netty-transport-native-unix-common/4.1.118.Final/netty-transport-native-unix-common-4.1.118.Final.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/it/unimi/dsi/fastutil/8.5.15/fastutil-8.5.15.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/fabricmc/fabric-loader/0.19.5/fabric-loader-0.19.5.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/fabricmc/intermediary/1.21.8/intermediary-1.21.8.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/fabricmc/sponge-mixin/0.17.4+mixin.0.8.7/sponge-mixin-0.17.4+mixin.0.8.7.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/java/dev/jna/jna/5.15.0/jna-5.15.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/java/dev/jna/jna-platform/5.15.0/jna-platform-5.15.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/minidev/accessors-smart/2.5.1/accessors-smart-2.5.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/minidev/json-smart/2.5.1/json-smart-2.5.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/apache/commons/commons-lang3/3.17.0/commons-lang3-3.17.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/apache/logging/log4j/log4j-api/2.24.1/log4j-api-2.24.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/apache/logging/log4j/log4j-core/2.24.1/log4j-core-2.24.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/apache/logging/log4j/log4j-slf4j2-impl/2.24.1/log4j-slf4j2-impl-2.24.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/joml/joml/1.10.8/joml-1.10.8.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/lz4/lz4-java/1.8.0/lz4-java-1.8.0.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm/9.6/asm-9.6.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm-analysis/9.10.1/asm-analysis-9.10.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm-commons/9.10.1/asm-commons-9.10.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm-tree/9.10.1/asm-tree-9.10.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/ow2/asm/asm-util/9.10.1/asm-util-9.10.1.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/libraries/org/slf4j/slf4j-api/2.0.16/slf4j-api-2.0.16.jar` | 启动器准备的 Minecraft 或 Fabric Java 依赖，按路径内版本加载。 |
| `Server/PL-Preview/instances/ee439980-1ef2-4087-bcdd-6ba5c240233b/versions/1.21.8/server-1.21.8.jar` | 启动器准备的 Minecraft 1.21.8 服务端本体。 |
