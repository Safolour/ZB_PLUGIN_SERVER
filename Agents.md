# 项目协作说明

- `Mods/Zombies/` 是统一的 Zombies 多项目源码工程；`Server/` 存放本地运行服和模板；`Resourse Pack/` 存放客户端资源包源文件（保留此拼写）；`Handoff/` 是架构、入口、接口、逐文件清单和验证记录的交接入口。
- 修改 `Mods/`、`Server/` 或 `Resourse Pack/` 前，先读 [`Handoff/README.md`](Handoff/README.md)，再查对应 Mod 的职责、功能入口、接口与逐文件清单，并对照代码或配置确认。
- 有合适的现成实现就复用或修改原入口。索引没写不代表没有实现；先查定义、注册和调用方，确认没有合适入口后再新增。
- 从旧服重写功能时以旧服玩法、可见表现和录像为准。能用 Java 与 Minecraft 服务端 API 直接实现的逻辑，优先使用 Java 状态、事件和 API；数据包中的命令链、计分板中转及临时标记实体只作行为参考。

## Zombies 工程与模块边界

- 源码只在 `Mods/Zombies/` 维护，根 Gradle 工程包含 `lib/`、`lobby/`、`pl/`；编译时分别产出 `zombies-lib.jar`、`zombies-lobby.jar`、`zombies-pl.jar`。不要把已合并的类复制到第二处维护。
- `lib/` 是支持库：多服共用接口、SQL/玩家设置/统计、房间生命周期、跨服聊天与 Tab、联机协议和通用工具放这里。`lobby/` 与 `pl/` 只依赖 `lib/`，不得彼此依赖；各自的专属地图、入口、状态与玩法留在对应模块。
- 大厅部署 `zombies-lib.jar + zombies-lobby.jar`；PL 子服部署 `zombies-lib.jar + zombies-pl.jar`，两服都加载 Minecraft 1.21.8 对应的 Fabric Loader、Fabric API，以及由 `lib` 声明的服务端 AttributeFix／Prickle 和两份范围配置；玩家使用 1.21.8 客户端与资源包即可加入。通过根工程任务统一构建、部署与打包：`gradle --offline -p Mods/Zombies build`、`deployLobby`、`deployPl`、`packageStandalonePl`。
- 跨服玩家、设置、聊天与结算等共享记录由大厅服务根目录的 `data/zombies/` 管理；子服按稳定 UUID/对局 ID 通过库接口提交。单服或未连接大厅的 PL 测试目录可用自己的 `data/zb_pl/` 隔离保存，不得把试玩数据混进正式大厅库。
- Lobby 与 PL 共用库接口、聊天/Tab 协议、身份与统计契约；新增或改接口时同步核对两端调用方和 `Handoff/Mods/Zombies/` 文档。子服独有的游戏过程逻辑不放进支持库。

## 服务、资源与交付

- `Mods/Zombies/pl/standalone/` 仅用于独立发行。Polymer AutoHost 从 `resources.zip` 生成资源包并经游戏端口下发，不加入 `lib` 或大厅开的房间。Git 只跟踪源码、资源和干净模板；运行世界、数据库、玩家记录、锁、日志和缓存不入库，成品 ZIP 通过 Releases 分发。
- 大厅入口由 `Mods/Zombies/lobby/` 的 `zb.lobby.LobbyMod` 组装职责模块；PL 入口由 `Mods/Zombies/pl/` 的 `zb.pl.Zombies` 选地图并由 `PortalLabRuntime` 组装游戏。`/hub`、跨服聊天/Tab 属于共用库；大厅菜单由大厅模块负责；PL 对局命令和系统由 PL 模块负责。
- 玩家可见文案通过文本键和资源包提供。原样移植界面的文本键、文案、布局及录像保持一致；服务端功能更新到哪里，资源包就同步补齐、修改或删除对应键和资产，不整包迁入原服资源。
- 旧的大厅源码与单体 PL 工程不再是新功能的维护入口。旧目录、旧 JAR 名仅可作为历史迁移记录；动工前以根 `Mods/Zombies/settings.gradle`、模块 `fabric.mod.json`、部署任务和服端实际加载文件为准。
- 每次交付前在 `Handoff/` 记载实际架构、实现、接入调用方式、验证结果及限制，并同步受影响的逐文件清单、入口和接口索引；新增/移动/删除时检查旧路径与引用。未实现的方案不得写成现有能力。

## 参考资源（旧项目只读）

| 用途 | 位置 |
| --- | --- |
| 新项目资源包源与测试包 | `D:\ZB_PLUGIN_SERVER\Resourse Pack` → `D:\ZB_PLUGIN_SERVER\Server\Lobby\resources.zip` |
| 原 FZB 测试服务器 | `D:\FZB PL Revive\测试服务器` |
| 四季大厅地图原件 | `D:\FZB PL Revive\测试服务器\world`（仅导入四季大厅区块，不复制旧服玩家或玩法数据） |
| 原大厅计分板、时间和出生点行为 | `D:\FZB PL Revive\测试服务器\world\datapacks\function_zombies\data\mainlobby\function`；旧时间实现另见同数据包的 `data/system/function/_get_time.mcfunction` |
| 原四季大厅装饰 | `D:\FZB PL Revive\测试服务器\world\datapacks\function_zombies\data\decoration\function\lobby`，由同数据包的 `data/system/function/system_tick.mcfunction` 调用 |
| 原 FZB 资源包及语言源 | `D:\FZB PL Revive\测试服务器\world\resources.zip`；`D:\FZB PL Revive\修改区\资源包源\assets\minecraft\lang` |
| 补充的 FZB 资源参考 | `D:\FZB PL Revive\参考资源\新版资源包`；原 Fabric 运行依赖参考原测试服的 `fabric-server-launch.jar` 和 `mods/fabric-api-0.136.1+1.21.8.jar` |
| 大厅游戏目录录像 | `D:\FZB PL Revive\参考资源\Replay Mod资源\Replay_dx\replay_recordings_1\2026_10_20_12_56_35.mcpr`，首次游戏目录打开在录像 `00:00:03.904` |
| 原大厅多段跳 | `D:\FZB PL Revive\修改区\模组源码\lobbyjump\src\fzb\lobbyjump\LobbyJump.java`、`D:\FZB PL Revive\测试服务器\mods\fzb-lobbyjump-1.0.0.jar` 和 `D:\FZB PL Revive\测试服务器\world\datapacks\function_zombies\data\mainlobby\function\jump\effect.mcfunction`。 |
| 原玩家设置与统计字段 | 原测试服数据包 `function_zombies/data/system/function/setting/`、`system/function/tick2.mcfunction`、`system/function/game_stat/get/3.mcfunction` |
| 原入口标签高度 | 原测试服 `function_zombies/data/mainlobby/function/npc/joingame/spawn.mcfunction` 及 `world/entities` 内保留的秋厅实体。 |
| 原排行榜的位置及摆放 | 原测试服 `function_zombies/data/mainlobby/function/load.mcfunction` 和 `hologram/round/`。 |
| 排行榜聊天选单及动画录像 | `D:\FZB PL Revive\参考资源\Replay Mod资源\Replay_dx\replay_recordings_1\2026_10_06_11_48_36.mcpr`、`D:\FZB PL Revive\参考资源\Replay Mod资源\Replay_dx\replay_recordings_1\raw\2026_10_20_12_42_03.mcpr`。后者的 `00:00:22.444` 和 `00:00:36.115` 可核对榜单上升。旧确认流程和设置见 `D:\FZB PL Revive\参考资源\Replay Mod资源\replay_ClearArua\2026_09_28_18_03_16_1.mcpr`。 |
