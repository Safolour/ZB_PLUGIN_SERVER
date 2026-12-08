# Mods 逐文件清单

本页记录 `Mods/Zombies/lobby/` 的大厅模块及其直接使用的共享接口；发布时大厅由 `zombies-lib.jar + zombies-lobby.jar` 组成。统一工程边界见[架构说明](../Zombies/README.md)。

每个实际文件一条记录。路径从 `Mods/` 开始。入口写具体类、方法、配置键或注册位置；依赖与调用方尽量指向实际文件和符号。没有对应项时写「不适用」，没确认时写「待核对」。非手工维护的文件要说明生成或引入来源、以及正确的改动位置。

| 项目相对路径 | 类型 | 文件职责 | 入口 / 调用方 | 依赖 / 调用对象 | 应改哪里 |
| --- | --- | --- | --- | --- | --- |
| `Mods/Zombies/settings.gradle` | 构建配置 | 声明 Gradle 工程名与 Loom 来源 | Gradle 插件解析 | Fabric Maven、Gradle Plugin Portal | 此文件 |
| `Mods/Zombies/lobby/build.gradle` | 大厅子模块构建配置 | 依赖共享支持库并编译大厅 Mod | `:zombies-lobby:build`、`check` | 根工程统一配置 Fabric Loom 与 Java 21 | 此文件；跨模块任务改根 `Mods/Zombies/build.gradle` |
| `Mods/Zombies/lobby/src/main/resources/fabric.mod.json` | 插件元数据 | 声明服务端插件 ID、依赖、入口 | Fabric Loader → `zb.lobby.LobbyMod` | Gradle `processResources` 填入版本，登记服务端 Mixin | 此文件；版本值改 `build.gradle` |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/LobbyMod.java` | 插件入口 | 注册 Fabric 回调、组装模块并传递时间等输入 | `onInitialize()`、`start()`、`tick()`、`stop()` | 装配大厅各模块，驱动玩家规则和多段跳，发布 `LobbyServices` | 入口与事件编排改这里；行为改各模块 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/time/TimeModule.java` | 时间模块 | 读取带时区的真实日期和时间 | `fromServerSettings()`、`now()` | `java.time.Clock`；`LobbyMod` 调用 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/spawn/Season.java` | 出生点地图规则 | 月份映射、出生坐标与朝向数据 | `fromMonth()`、`spawnPoint()` | `SpawnModule`、测试 | 此文件；地图变更同步检查实地 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/spawn/SpawnModule.java` | 出生点模块 | 设置主世界出生点，跟踪当前季节并传送 | `updateSeason()`、`teleport()`、`reset()` | `Season`，由 `LobbyMod` 和 `CommandModule` 调用 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/scoreboard/ScoreboardModule.java` | 计分板模块 | 管理大厅侧边栏的生命周期、行序、格式和翻译键 | `start()`、`refresh()`、`stop()`、`Row.render()` | 原版 `Scoreboard`，`LobbyMod` 提供数据，客户端包翻译 | 行为改此文件，词条改资源包 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/rules/LobbyRules.java` | 大厅规则 | 关闭 PvP 和摔落伤害，设置玩家固定饥饿值 | `LobbyMod`、`LobbyHungerMixin` | 原版 PvP 开关、`GameRules.FALL_DAMAGE`、`HungerManager` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/mixin/LobbyHungerMixin.java` | 饥饿适配 | 在原版结算饥饿前重置饥饿值和消耗，保留自然回血 | `HungerManager.update()` | `LobbyRules.lockFood()` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/movement/LobbyJumpModule.java` | 玩家移动 | 双击跳跃输入、续跳状态、运动同步、脚底粒子环和音效 | `LobbyMod` 每 tick 和玩家生命周期回调 | 原版能力包、速度包和世界声效与粒子 API | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/command/CommandModule.java` | 指令模块 | 注册 `/l`、`/lobby` 和 `/setting` | `register()`、`returnToSpawn()` | `LobbyMod` 注册，调用 `SpawnModule`、`SettingsModule` 和排行榜聊天回调 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/effect/EffectModule.java` | 特效模块 | 按旧服实际坐标和节奏发出春厅樱花、夏厅音爆和旋转粒子、冬厅飘雪 | `tick()`、`stop()` | `LobbyMod` 提供主世界与时钟时间，`WinterClockEffect` 渲染时钟，`ParticleAudience` 按人发送 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/effect/WinterClockEffect.java` | 冬厅子功能 | 计算钟盘和三根指针、生成整秒脉冲、维护四个临时刻度 | `tick()`、`clear()` | `EffectModule`、原版粒子、原版 `TextDisplayEntity`、双语资源包 | 此文件 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/time/TimeModuleTest.java` | 测试 | 验证上海时区跨季边界 | `monthChangesAccordingToTheConfiguredTimeZone()` | 固定 `Clock`、`TimeModule`、`Season` | 时间或时区规则变化时同步 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/spawn/SeasonTest.java` | 测试 | 验证 12 个月份、四个出生点和朝向 | `allMonthsUseFzbSeasonBoundaries()`、`spawnPointsKeepOriginalCoordinatesAndFacing()` | `Season` | 季节规则变化时同步 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/scoreboard/ScoreboardModuleTest.java` | 测试 | 验证六行及文案键、颜色、动态值；没有游戏行 | `sidebarContainsOnlyTheSixRequestedRows()` | `ScoreboardModule.Row.render()` | 侧边栏内容变化时同步 |
| `Mods/Zombies/lobby/src/main/resources/zb-lobby.mixins.json` | Fabric 配置 | 注册服务端饥饿锁定、音乐同步和 Tab 显示名注入 | `fabric.mod.json` 的 `mixins` | Mixin、Java 21 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/LobbyServices.java` | 接口入口 | 发布大厅统计、分服目录、玩家设置与本地 Tab 服务 | `LobbyMod.start()` 调用 ObjectShare | `StatisticsModule`、`GameDirectory`、`SettingsStore`、`TabListModule` | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/tab/TabListModule.java` | Tab 模块 | 提供本服服务器名、显示格式和由桥接接管的开关 | `LobbyServices.tabList()`、Tab Mixin | 原版玩家列表更新包、资源包 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/mixin/ServerPlayerTabListMixin.java` | Tab 适配 | 在原版玩家列表名称返回时读取本地 Tab 模块 | `ServerPlayerEntity.getPlayerListName()` | `LobbyServices.tabList()` | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/storage/LobbyDatabase.java` | 存储 | SQLite 连接、版本 2 表结构、工作线程和关闭 | `LobbyMod`、`SettingsStore`、`StatisticsModule` | Xerial SQLite JDBC | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/settings/PlayerSettings.java` | 设置模型 | 选项类型、命令值和默认设置 | `CommandModule`、`SettingsStore`、`SettingsModule` | Java 枚举与记录 | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/settings/SettingsStore.java` | 玩家变量持久化 | 按 UUID 读写一个设置并返回完整快照 | `SettingsModule`、`LobbyServices` | `LobbyDatabase` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/settings/SettingsModule.java` | 设置模块 | 登录加载、聊天菜单、写入后更新会话快照 | `LobbyMod`、`CommandModule` | `SettingsStore`、资源包 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/settings/NightVisionModule.java` | 夜视模块 | 消费已提交的玩家夜视偏好，应用、续期及撤下大厅夜视 | `LobbyMod` 调用 `tick()`、`clear()` | 只读 `Predicate<UUID>`、原版状态效果 | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/VanillaMusicRegistryMixin.java` | 共用音乐同步 | 发空的生物群系播放列表 | Fabric Mixin 注入 `SynchronizeRegistriesTask` | Minecraft 1.21.8 注册表协议 | 共用库 |
| `Mods/Zombies/lib/src/main/java/zb/lib/ZombiesLib.java` | 共用入口 | 进服停止原版 MUSIC 声道、接管跨服聊天与 Tab 生命周期 | Fabric 登录、断开、Tick 及聊天事件 | 共用资源包、`SocialNetwork` | 共用库 |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/DisableAdvancements.java` | 共用进度规则 | 阻止授予原版成就进度 | `PlayerAdvancementTracker.grantCriterion()` | `zombies-lib.mixins.json` 注册 | 共用库 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/effect/ParticleAudience.java` | 特效接收方 | 按设置和原版距离条件发装饰粒子 | `EffectModule`、`WinterClockEffect` | `ServerWorld.spawnParticles`、`PlayerSettings.Particles` | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/stats/MatchResult.java` | 统计接口数据 | 结算、可选模式和玩家增量的不可变输入及参数校验 | `StatisticsModule.recordSettlement()` | Java UUID 和时间 | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/stats/StatMetric.java` | 统计类型 | 指标及数值格式 | `StatisticsModule`、`GameMenuModule`、`LeaderboardModule` | 基础 SQL 列 | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/stats/StatisticsModule.java` | 数据统计 | 事务入库、校验重放、全服及地图／模式聚合 | `LobbyServices`、菜单、排行榜 | `LobbyDatabase`、`MatchResult` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/scoreboard/LeaderboardModule.java` | 排行榜模块 | 四季悬浮榜、右键选单、一键加载、结算刷新与原版上升动画 | `LobbyMod`、`CommandModule` | `StatisticsModule`、`LeaderboardSelection`、`HologramLine` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/scoreboard/LeaderboardSelection.java` | 榜单格式 | 聊天选单及直接加载按钮、地图／模式／指标键和原名次行格式 | `LeaderboardModule` | 资源包、`StatMetric` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/display/HologramLine.java` | 共用悬浮文字 | 生成随服务会话管理的原版盔甲架名称牌 | `LeaderboardModule`、`GameNpcModule` | 原版 `ArmorStandEntity` | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameCatalog.java` | 游戏目录数据 | 历史地图 ID、原头颅和统计文本定义；地图实际可选范围与位置由 GameSelectionPolicy 决定 | `GameMenuModule` | 原版物品、资源包 | 此文件 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/games/GameCatalogTest.java` | 历史图与选图测试 | 验证历史统计地图仍保留以及 PL 唯一并居中 | Gradle `test` | `GameCatalog`、`GameSelectionPolicy` | 本文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameSelectionPolicy.java` | 一级选图布局 | 只允许 PL (`lab`) 且放在 27 格中央索引 13 | `GameMenuModule.openCatalog()` | `GameCatalog`、`GameCatalogTest` | 本文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameNpcModule.java` | 游戏入口 | 按地图釉陶台放置僵尸、交互入口和三行提示 | `LobbyMod` 装配、玩家右键 | `Season`、`GameMenuModule`、人数供应接口、`HologramLine` | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/games/GameDirectory.java` | 分服接口 | 存储活跃实例快照，汇总加入游戏提示人数并转发创建、加入和重连请求；房间创建可回调地图复制与启动阶段 | `LobbyServices`、`GameMenuModule`、`LocalRoomGateway` | `RunningServer`、`JoinGateway`、`CreationProgress` | 此文件 |
| `Mods/Zombies/lib/src/main/java/zb/lib/instance/InstanceCommand.java` | 子服复制／启动 | 验证 PL 模板、按地图栈分配房号、复制世界与 Mod、写端口和 MOTD、启动子服；大厅网关构造时传入 Lobby 运行根，将现有 `libraries`／`versions` 缓存复制到新实例，避免每个房间重新下载 | `LocalRoomGateway`；手动维护模式仍供 `room.cmd` 调用 | `InstanceRegistry`、`InstanceRuntime`、`RoomStatus` | 此文件及大厅部署运行缓存 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/LocalPreviewRoute.java` | 同机试玩路由 | 发布 `PL-Preview` 状态，执行点击入服 | `LobbyMod.start()`、`tick()`，`GameDirectory.join()` | 大厅本地配置和 PL 原子心跳文件 | 此文件及 `LocalPreviewLink.java` 的共享格式 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameMenuModule.java` | 游戏目录显示 | 一级地图、实时分页羊毛列表、新建房间、个人统计及重连，统一处理容器切页；创建房期间把阶段提示发回原聊天连接；菜单名称与 Lore 清除默认斜体 | `GameNpcModule`、`LobbyMod`、`MenuScreen` 按钮 | `GameCatalog`、`GameSelectionPolicy`、`GameCreationProgressText`、`LobbyTextStyle`、分服接口 | 此文件 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameCreationProgressText.java` | 建房进度文本映射 | 把 `COPYING_MAP` 与 `STARTING_SERVER` 映射到资源包现有的 `copying`、`starting` 双语键及房名参数 | `GameMenuModule.createRoom()` | `GameDirectory.CreationProgress`、Minecraft `Text` | 此文件及两份语言资源 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/LobbyTextStyle.java` | 大厅物品名与 Lore 的非斜体格式 | 复制传入的翻译文本并设置 `italic=false`，不改键、参数或其它样式 | `GameMenuModule.button()` | Minecraft `Text`、`Style` | 此文件；对话／聊天样式按各自入口处理 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/games/GameMenuModuleTest.java` | 测试 | 校验两个建房阶段映射到实际存在的翻译键并传入 PL 房名 | Gradle `test` | `GameCreationProgressText`、`GameDirectory.CreationProgress` | 改映射或资源键时同步 |
| `Mods/Zombies/lobby/src/test/java/zb/lobby/games/LobbyTextStyleTest.java` | 测试 | 保证容器翻译名称显式关闭 Minecraft 默认斜体且保留原文本内容 | Gradle `test` | `LobbyTextStyle.upright()` | 修改大厅标签文字样式时同步 |
| `Mods/Zombies/lib/src/main/java/zb/lib/games/LocalRoomGateway.java` | 同机子服网关 | 复制 PL 模板、分配栈式房号、启动子服、轮询就绪状态并向创建者转服；发送复制／启动阶段事件；创建 `InstanceCommand` 时提供大厅运行根，以预装 `libraries`／`versions` 缓存新实例 | `LobbyMod.start()` → `LocalRoomGateway.install()` | `GameDirectory.JoinGateway`、`InstanceCommand`、`RoomStatus` | 此文件；启动等待须与大厅请求上限同时调整 |
| `Mods/Zombies/lobby/src/main/java/zb/lobby/games/MenuScreen.java` | 容器界面 | 渲染按钮，接收点按，保护物品和背包 | `GameMenuModule` | Minecraft 原版容器处理器 | 此文件 |
| `Mods/Zombies/lib/src/test/java/zb/lib/settings/SettingsStoreTest.java` | 测试 | 检查 UUID 隔离和停开库后选项保存 | Gradle `test` | `SettingsStore`、临时 SQLite | 修改设置或数据库时同步 |
| `Mods/Zombies/lib/src/test/java/zb/lib/stats/StatisticsModuleTest.java` | 测试 | 检查持久化判重、地图聚合、时间和比率 | Gradle `test` | `StatisticsModule`、临时 SQLite | 修改结算或排行时同步 |
| `Mods/Zombies/lib/src/test/java/zb/lib/games/GameDirectoryTest.java` | 测试 | 检查快照替换、分服筛选和新建房间请求 | Gradle `test` | `GameDirectory` | 修改分服接口时同步 |
| `Mods/Zombies/lib/src/test/java/zb/lib/instance/InstanceRegistryTest.java` | 测试 | 检查复制失败回滚、地图编号栈及从大厅运行缓存复制 Fabric `libraries` 与 Minecraft `versions` 到新房间 | Gradle `test` | `InstanceCommand`、临时模板和运行缓存 | 修改实例复制／缓存预热时同步 |
