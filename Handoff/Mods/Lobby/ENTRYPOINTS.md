# 修改入口索引

此表回答「要改某个行为，先打开哪个文件」。功能落地后按需求登记，用功能名、命令、配置键或常见报错来检索。

首查位置写实际项目相对路径和符号。如果它只负责转发或加载配置，要指出实际改动的文件。涉及已有接口时，写明应该复用哪一项，并指向[已有接口](INTERFACES.md)中的具体记录。

| 需求 / 搜索关键词 | 所属模块 | 首查位置（路径 + 符号） | 实际改动位置 / 可复用接口 | 验证方式 |
| --- | --- | --- | --- | --- |
| 日期、在线人数、当前时间、底部地址、移除运行中游戏 | 计分板 | `Mods/Zombies/lobby/src/main/java/zb/lobby/scoreboard/ScoreboardModule.java` → `Row`、`Row.render()` | `ScoreboardModule.refresh()`；控制调用频率见 `LobbyMod.tick()` 的每 20 tick 分支；翻译改资源包 | `ScoreboardModuleTest`；本地进服检查只有六行，第二人上下线观察人数 |
| 时间获取、时区、跨月 | 时间 | `Mods/Zombies/lobby/src/main/java/zb/lobby/time/TimeModule.java` → `fromServerSettings()`、`now()` | `zb.lobby.time-zone`；各显示格式留在其所属模块 | `TimeModuleTest` |
| 四季月份和出生坐标／朝向 | 出生点 | `Mods/Zombies/lobby/src/main/java/zb/lobby/spawn/Season.java` → `fromMonth()`、`spawnPoint()` | `SpawnModule.updateSeason()` 更新主世界出生并传送；地图区块见 [SERVER.md](../../SERVER.md) | `SeasonTest`；检查每季地面和站立空间 |
| 进服和重生出生点 | 入口／出生点 | `Mods/Zombies/lobby/src/main/java/zb/lobby/LobbyMod.java` → `onInitialize()` | 登录和死亡后重生共用 `SpawnModule.teleport()` | 登录和重生落在当前季大厅 |
| `/l`、`/lobby`、回本大厅出生点 | 指令 | `Mods/Zombies/lobby/src/main/java/zb/lobby/command/CommandModule.java` → `register()`、`returnToSpawn()` | 复用 `SpawnModule.teleport()`，离开时清理排行榜聊天选单 | 普通玩家执行两条命令，应回当前季出生点 |
| 樱花、夏厅音爆和旋转粒子、冬厅飘雪 | 特效 | `Mods/Zombies/lobby/src/main/java/zb/lobby/effect/EffectModule.java` → `tick()`、`renderSummer()` | `LobbyMod` 每 tick 驱动。夏厅发射中心由 `SUMMER_ORIGIN_BLOCK` 的水平中心确定 | 检查客户端粒子包，和原服标记对比音爆位置 |
| 冬厅粒子钟、刻度、指针、时间 | 特效 | `Mods/Zombies/lobby/src/main/java/zb/lobby/effect/WinterClockEffect.java` → `tick()`、`render()`、`ensureLabels()` | 复用 `TimeModule.now()` 时间快照，刻度走资源包翻译 | 检查钟面、三根指针、四个刻度及离开后的刻度清理 |
| 客户端显示原始键、改中英词条 | 资源包 | `Resourse Pack/assets/minecraft/lang/zh_cn.json`、`Resourse Pack/assets/minecraft/lang/en_us.json` | 新增或移除键检查相应模块和两份语言文件；`resourcePack` 产物安装或分发见[资源包](README.md#资源包) | 解包检查语言键集合；游戏内切换客户端语言 |
| 四季大厅彩色玻璃的透光和边框 | 资源包 | `Resourse Pack/assets/minecraft/textures/block/` 的 18 张玻璃及玻璃片贴图 | [玻璃清单及来源](README.md#资源包)。运行 `resourcePack` 生成客户端包并更新 `Server/Lobby/resources.zip` | 解包逐文件对比旧资源包的贴图，客户端加载新版查看 |
| 重新提取大厅存档 | 地图工具 | `Server/tools/import-lobby-world.py` → `CHUNK_X`、`CHUNK_Z`、`main()` | 导出到新目录；只读旧服，生成 `level.dat` 与区域文件 | 比对大厅地面与出生区块，再用临时服测试 |
| 构建、部署、Windows 开服 | 构建／服务端 | `Mods/Zombies/lobby/build.gradle` → `deployLobby`；`Server/Lobby/start.cmd` | `Server/Lobby/server.properties` 设置运行参数；停服再部署 | `deployLobby` 通过；控制台 `Done` 后本机直连 |
| 饱食度 20、饱和度 5、关闭摔伤和 PvP | 大厅规则 | `Mods/Zombies/lobby/src/main/java/zb/lobby/rules/LobbyRules.java` → `apply()`、`lockFood()` | `LobbyMod` 启动应用世界规则，登录与重生设置数值，`LobbyHungerMixin` 在原版饥饿更新前固定数值。`Server/Lobby/server.properties` 使用 `pvp=false` | 两名玩家施加强饥饿效果，核对数值并分别测试摔落与玩家伤害 |
| 多段跳、空中加跳、跳跃特效 | 玩家移动 | `Mods/Zombies/lobby/src/main/java/zb/lobby/movement/LobbyJumpModule.java` → `tick()`、`boost()` | 读取原版双击跳跃产生的飞行切换，按旧服概率、着地与速度参数处理。服务端直接发速度、音效和粒子 | 模拟客户端核对首次加跳、随机续跳、耗尽、着地、创造和重生 |
| `/setting`、玩家变量、返回大厅 | 设置和指令 | `Mods/Zombies/lobby/src/main/java/zb/lobby/command/CommandModule.java` → `register()` | 调用同插件 `SettingsModule.open()` / `set()`，界面由 `menu()` 生成，变量写入 `SettingsStore` | 普通玩家打开选项，保存，重连核对 |
| 原版背景音乐静音、禁用成就 | 共享客户端表现 | `Mods/Zombies/lib/src/main/java/zb/lib/mixin/VanillaMusicRegistryMixin.java`、`ZombiesLib.java`、`mixin/DisableAdvancements.java` | 两服同步空群系播放列表，进服时停止 MUSIC，阻止授予成就；大厅设置只保存音乐偏好 | 1.21.8 测试客户端收到 65 个静音群系，切换两种设置和重登均无原版音乐包，成就命令被拦截 |
| 夜视应用与续期 | 设置效果 | `Mods/Zombies/lobby/src/main/java/zb/lobby/settings/NightVisionModule.java` → `tick()`、`clear()` | `LobbyMod` 注入已提交的夜视偏好，设置值由 `SettingsStore` 持久化 | 普通玩家开启、关闭和重连验证 |
| Tab、服务器名、跨服接管 | Tab | `Mods/Zombies/lib/src/main/java/zb/lib/tab/TabListModule.java` → `serverName()`、`format()`、`setLocalDisplayEnabled()` | `ServerPlayerTabListMixin` 应用本地格式，接管见[分服接入](CHILD-SERVERS.md) | 两位普通玩家 Tab 显示，模拟桥接切换 |
| 武器粒子、其他粒子 | 玩家设置及显示 | `Mods/Zombies/lib/src/main/java/zb/lib/settings/PlayerSettings.java`、`SettingsModule.java`、`effect/ParticleAudience.java` | 通过 UUID 读取，余下的武器表现由分服根据偏好实现 | `SettingsStoreTest`，检查对应粒子包 |
| 僵尸、地图入口、录像目录 | 游戏目录 | `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameNpcModule.java`、`GameCatalog.java`、`GameMenuModule.java` | `GameNpcModule.tick()` 和 `NpcPoint.forSeason()` 管各季入口位置与朝向。`refreshLabels()` 更新三行提示。`openCatalog()` 采用 `GameSelectionPolicy` 的三行容器，唯一地图 PL 位于中心 | 实点大厅 NPC，确认索引 13 单击进入房间列表 |
| 运行中分服、羊毛、返回、重连 | 游戏目录 | `Mods/Zombies/lib/src/main/java/zb/lib/games/GameDirectory.java`、`GameMenuModule.java` | 快照来自 `replaceSnapshot()`，路由来自 `JoinGateway` | `GameDirectoryTest`，临时发布快照验证列表 |
| 本机 `PL-Preview` 入房 | 游戏目录 | `LocalPreviewRoute.install()`、`refresh()`、`join()` | `Server/Lobby/data/zb-lobby-preview.properties` 指向试玩实例的 `preview.status`，沿用 `lab` 分服列表 | 实服玩家进大厅后进入试玩等待区，参见 [试玩房验证](../PL/PREVIEW.md#验证) |
| 菜单切页、返回、光标回中 | 游戏目录 | `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameMenuModule.java` → `open()` | `MenuScreen.onSlotClick()` 处理点击后，旧大厅容器只在服务端清理，客户端直接打开目标容器 | 隔离服核对切换前后窗口与页面内容，并验证主动关闭后可以再打开 |
| 新建房间、工作台按钮 | 游戏目录 | `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameMenuModule.java` → `ServerPage.refresh()` | 复用 `transfer()`，调用 `GameDirectory.createRoom()`；`GameCreationProgressText` 将两阶段回显给创建者，`LobbyTextStyle` 统一去除容器标签默认斜体 | 1.21.8 实际选择 PL 创建；协议核对进度消息先于转服。`LobbyTextStyleTest` 验证物品翻译组件明确为非斜体 |
| 个人统计、结算后刷新 | 统计和游戏目录 | `Mods/Zombies/lobby/src/main/java/zb/lobby/games/GameMenuModule.java` → `renderProfile()`、`settlementChanged()` | `StatisticsModule.profile()` 按地图和玩家查询，成功入库后由 `LobbyMod` 通知 | 玩家点击纸并悬停，结算后核对展示 |
| 加入游戏提示人数 | 分服目录和游戏入口 | `Mods/Zombies/lib/src/main/java/zb/lib/games/GameDirectory.java` → `activePlayerCount()` | 桥接用 `replaceSnapshot()` 更新房间人数，`LobbyMod` 将读取方法注入入口 | 发布及清空两台模拟分服快照，观察入口人数 |
| 排行榜、右键聊天选单、上升动画 | 排行榜 | `Mods/Zombies/lobby/src/main/java/zb/lobby/scoreboard/LeaderboardModule.java` → `BoardTarget.interact()`、`choose()`、`Board.render()` | `LeaderboardSelection.menu()` 提供地图、模式、榜种和直接加载。`StatisticsModule.top()` 返回结果后，移动 `HologramLine` 播放上升 | 两个客户端核对一键加载、结算更新和各行起止位置 |
| SQLite、迁移、接入入口 | 存储和装配 | `Mods/Zombies/lib/src/main/java/zb/lib/storage/LobbyDatabase.java`、`LobbyServices.java` | `LobbyMod.start()` 创建和发布，`stop()` 撤销 | 启动日志、SQLite 表结构与接入示例 |
