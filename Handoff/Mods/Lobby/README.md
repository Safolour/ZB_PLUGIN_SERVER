# 大厅实现（Zombies 统一工程）

[修改入口](ENTRYPOINTS.md) · [接口索引](INTERFACES.md) · [逐文件清单](FILES.md) · [分服接入](CHILD-SERVERS.md) · [历史与验证](HISTORY.md)

## 插件架构

大厅源码位于统一 Gradle 工程 `Mods/Zombies/lobby/`，编译目标为 Java 21、Minecraft Java 1.21.8、Fabric Loader 0.19.5、Fabric API 0.136.1+1.21.8。大厅安装 `zombies-lib.jar + zombies-lobby.jar` 及共用的服务端 AttributeFix／Prickle，`zombies-lobby` 依赖 `zombies-lib`。大厅拥有运行目录下的 `data/zombies/players.sqlite3`；SQLite、聊天／Tab、统计、设置和房间通信实现归共享库维护。统一模块规则见 [Zombies 工程说明](../Zombies/README.md) 与根目录 [Agents.md](../../../Agents.md)。

| 模块 | 职责与边界 |
| --- | --- |
| `LobbyMod`、`LobbyServices` | Fabric 生命周期和模块装配。大厅通过共享库 `ZombiesData.openLobby()` 初始化 `data/zombies/` SQL，再组装设置、统计、菜单、NPC、房间网关、社交网络及显示组件，并以 Fabric ObjectShare 发布 `LobbyServices`。每 tick 驱动多段跳、装饰、夜视、社交同步；每 20 tick 检查季节、侧边栏、NPC、悬浮榜、房间目录和外部结算。停止时撤销服务、关闭房间子进程／状态与 SQL。 |
| `time/TimeModule` | 从 Java `Clock` 读取真实日期和时间，默认 `Asia/Shanghai`，可用 JVM 参数 `-Dzb.lobby.time-zone=<IANA 时区>` 覆盖。输出 `ZonedDateTime` 快照。 |
| `spawn/Season`、`SpawnModule` | 管四季月份、出生坐标和朝向。季节变化时更新主世界出生点并传送在线玩家。进服、死亡重生和回大厅命令复用同一入口。 |
| `rules/LobbyRules`、`mixin/LobbyHungerMixin` | 使用原版服务端 API 关闭大厅的 PvP 和摔落伤害，在登录、重生和原版饥饿更新时固定饱食度与饱和度。 |
| `movement/LobbyJumpModule` | 根据原版双击跳跃键的能力包处理空中加跳、随机续跳、落地恢复和跳跃反馈。 |
| `command/CommandModule` | 注册 `/l`、`/lobby`、`/setting` 及聊天按钮回调。`/hub` 的职责归分服。 |
| `scoreboard/ScoreboardModule` | 更新共享主大厅侧边栏 `lobby.scoreboard` 六行。 |
| `zb.lib.tab.TabListModule`、共享库 `TabNameMixin` | 本大厅显示名为 `Lobby`；挂接房间网关的大厅与 PL 子服通过共享数据库租约同步跨服 Tab，格式由共享库统一。 |
| `scoreboard/LeaderboardModule`、`LeaderboardSelection` | 在四季原榜位维护悬浮前十、右键判定箱、聊天选单、共享榜单加载及上升动画。 |
| `display/HologramLine` | 复用原版盔甲架名称牌，负责排行榜与入口僵尸的临时悬浮文字。 |
| `zb.lib.storage.ZombiesData`、`LobbyDatabase` | 共享库负责创建大厅 `data/zombies/players.sqlite3`、升级 SQL 结构并串行执行 JDBC 读写；首次启动时可从旧 `data/zb-lobby.sqlite3` 安全迁移。 |
| `zb.lib.settings.PlayerSettings`、`SettingsStore`、`settings/SettingsModule` | 管玩家变量、聊天选项、SQL 读写及会话快照。音乐选项保留原 SQL 枚举和菜单位置。原版背景音乐由 `zb.lib` 在进服和同步生物群系时静音。 |
| `settings/NightVisionModule` | 在游戏线程读取已提交的夜视偏好，应用、续期或撤下大厅夜视。 |
| `stats/MatchResult`、`StatMetric`、`StatisticsModule` | 接收子服一局完整结算，按玩家、地图及模式聚合个人数据和排行榜。 |
| `games/GameNpcModule`、`GameMenuModule`、`MenuScreen`、`GameCatalog`／`GameSelectionPolicy`、`zb.lib.games.GameDirectory` | 管四季入口僵尸、录像来源的菜单、运行中分服快照及新建房间、入服和重连请求。当前玩家选服界面只显示已接入的 PL；旧目录条目仍保留源码以兼容历史统计／文本，但不会出现在可选列表。 |
| `zb.lib.games.LocalRoomGateway`、`zb.lib.instance.InstanceCommand` | 当前大厅读取根目录 `zombies-rooms.properties`，从 `Server/PL/template/` 复制房间、按归还栈分配 `PL #n`、启动子服并使用原版转服包；`LocalPreviewRoute` 仅为未配置本地房间网关时的固定试玩回退。 |
| `effect/EffectModule`、`WinterClockEffect`、`ParticleAudience` | 管春、夏、冬厅装饰、冬厅粒子钟和刻度，根据每位玩家的其他粒子设置发送特效。 |

详细的定义、调用者和线程约定见 [接口索引](INTERFACES.md)。

## 大厅玩家规则和多段跳

`LobbyRules.apply()` 启动时通过原版 API 关闭 PvP，并设置世界规则 `fallDamage=false`。`Server/Lobby/server.properties` 的 `pvp=false` 与运行规则一致。大厅玩家的饱食度固定为 20，饱和度固定为 5。`LobbyMod` 在登录和重生时设值，`LobbyHungerMixin` 在原版饥饿更新前清零消耗并恢复固定数值，原版自然回血继续使用这些数值。

原服的多段跳逻辑来自 `fzb-lobbyjump-1.0.0.jar`，发布包与旧源码目录下的构建产物校验一致。对应源码和 `mainlobby:jump/effect` 路径见 [项目协作说明](../../../Agents.md)。操作方式和参数如下。

- 冒险或生存玩家连按两次跳跃键触发空中加跳。空中首次加跳可用，之后每次成功加跳以 40% 概率再获得一次。连续着地 2 tick 后恢复首次加跳。
- 加跳将当前水平速度乘以 1.4，竖直速度设为每 tick 0.777 格。跳跃位置播放玩家类别的末影龙扇翅声，脚底发出半径 1 格的 24 个末地烛粒子。
- `LobbyJumpModule` 通过原版的飞行切换信号识别连按，处理后清除飞行状态。创造、旁观使用各自的原版移动规则。跳跃状态存在玩家会话内，由 `LobbyMod` 在重生、断开和停服时清理。客户端使用原版 1.21.8 即可操作。

## 玩家设置

普通玩家执行 `/setting`，聊天栏按旧服 `system:setting/menu` 的文本键、原空行、顺序、颜色显示背景音乐、夜视效果、武器粒子、其他粒子及返回大厅。参考录像 `2026_09_28_18_03_16_1.mcpr` 中的聊天组件核对可点击的音乐选项。按钮调用 `/setting <选项组> <值>`。夜视及粒子行为对照旧服 `system:tick2`。玩家变量按 UUID 存入 SQL，重进和重启后恢复。登录时从 SQL 读取会话设置。选项修改先异步写入 SQL，写入成功后才替换同一会话的设置快照并更新菜单。

| 选项组 | 可选值 | 默认及生效范围 |
| --- | --- | --- |
| `music` | `normal` / `surround` / `muted` | 默认静音。三个选项仍可保存和读取。所有选项下，大厅背景音乐均静音；共用库送出空生物群系播放列表并停止客户端已在播放的原版音乐。见[最终联机复验](CHILD-SERVERS.md#2026-12-08-最终发布双服复验)。 |
| `night-vision` | `on` / `off` | 默认关闭。`NightVisionModule` 每 tick 读会话中的已提交布尔值，开启时应用并续期，关闭时撤下由大厅授予的夜视。 |
| `weapon-particles` | `fewer` / `all` / `off` | 默认全部。写入与读取接口已就绪，分服武器模块消费此值。 |
| `other-particles` | `fewer` / `all` / `off` | 默认全部。少量时降低大厅装饰粒子密度，关闭时跳过发给该玩家的装饰粒子。钟面四个文字刻度为世界显示实体。 |

夜视模块通过只读 `Predicate<UUID>` 取偏好。登录和设置写入的 SQL 读写由 `SettingsStore` 的工作线程处理。

音乐同步作用于大厅所在的生物群系音乐，登录时同时给客户端发一次音乐类别停止包。当前大厅入口均在主世界；末地的原版特殊音乐属于游戏客户端的独立逻辑。返回大厅按钮调用 `/lobby`。

## 分服目录与游戏入口

一级目录采用本机参考录像 `2026_10_20_12_56_35.mcpr` 的三行无标题容器。`00:00:03.904` 打开，`00:00:03.929` 发出物品，左上第 0 格为原 `custom:minecarttext/playzombies` 模型。地图说明、图标及资源键按录像核对。录像路径见 [项目协作说明](../../../Agents.md)。

| 当前可选地图 | 游戏 ID | 一级目录格位，起始为 0 | 图标 | 行为 |
| --- | --- | --- | --- | --- |
| 函数工厂-传送门实验室（PL） | `lab` | 16 | 录像中的玩家头颅 | 打开 PL 房间列表 |

`GameSelectionPolicy` 明确只开放 `lab`，放在三行 27 格的正中央（零起索引 13／第二行第五格）；实际进大厅点 NPC 进入目录再点 PL 已验证。`cc`、`dd`、`ee` 的旧目录定义暂留作兼容历史文本与统计查询，不会显示在选服界面。`GameCatalogTest` 锁定该策略。

右键僵尸进入一级目录。四季入口站在釉陶台上，表中为实体脚底坐标。春、夏、冬使用旧服台面。秋厅使用用户指定的新台面，位于 `(803, 101, 654)`。实体面向对应出生点。

| 大厅 | 入口脚底 `(X, Y, Z)` |
| --- | --- |
| 春 | `(161.5, 101, 670.5)` |
| 夏 | `(482.5, 103, 668.5)` |
| 秋 | `(803.5, 102, 654.5)` |
| 冬 | `(1135.5, 102, 649.5)` |

僵尸上方三行沿用 `zb.mainlobby.npc.3`、`.2` 和 `.1`／`.4`。盔甲架的实体锚点从下至上为脚底 `+2`、`+2.5`、`+3` 格，参考原测试服 `npc/joingame/spawn.mcfunction` 和秋厅保存实体。最下方人数由 `GameDirectory.activePlayerCount()` 汇总完整分服快照而来。玩家接近 64 格且大厅区块加载后创建，离开范围后清理。大厅使用简单难度。

可玩的地图项进入二级目录，按地图显示运行中的分服。绿色为可加入的等待房，黄色为进行中的房，红色为已满或关闭，灰色为正在结算。物品说明显示状态及当前人数。每页最多 45 台分服，底栏提供翻页、返回一级目录和「新建房间」。新建按钮用工作台显示，占第六行第七格（从零数为第 51 格），空列表和后续页也保留此按钮。打开的二级页随快照更新，空列表显示「暂无运行中的分服」。目录第 18 格的「查看统计」打开个人统计，第 26 格的「重新加入僵尸末日」发送重连请求。

一级目录、房间列表和个人统计共用 `GameMenuModule.open()`。在大厅菜单内点击地图、翻页或返回时，服务端清理旧容器处理器，客户端直接显示新的三行或六行容器，保留当前光标位置。首次右键僵尸打开目录及按 Esc 退出时，使用原版客户端的光标行为。

当前使用共享库 `LocalRoomGateway`：`Server/Lobby/zombies-rooms.properties` 的 `template.lab=../PL/template` 将大厅的 PL 选项接到 PL 原地图模板。点击新建后可选普通／作弊；网关复制模板、按 PL 编号栈创建 `PL #n`、启动子服，等待状态就绪后向客户端发送原版转服包，并周期刷新房间快照。普通房沿用模板人数上限（当前 20）；作弊房写入无限人数上限并将该房的所有玩家提升到 Minecraft 命令权限级别 2，成绩资格关闭。大厅和已连接房间共享大厅根目录 `data/zombies/`，跨服聊天与 Tab 由 `zombies-lib` 读写同一数据库。`LocalPreviewRoute` 与 `PL-Preview` 配置仅在本地房间网关未安装时作为旧固定试玩回退。详细配置、生命周期及限制见[分服接入](CHILD-SERVERS.md)。

## 统计与排行榜

「查看统计」按原服 `mainlobby:npc/joingame/menu_item/menu2` 显示三行容器。元素反应、传送门实验室、综合数据分别在第 12、14、26 格。第 18 格为返回箭头。悬停物品显示原样九项数值和空行。新结算提交后，受影响玩家正在打开的页面会重新查询并刷新数值。

排行榜在大厅中悬浮展示。顶部按原版顺序显示地图和榜种，随后是 10 行排名，底部显示「点击切换！」及选定模式。空位补 `N/A`。原服四季各有两处榜位。坐标为底座方块，X/Z 实际加 `0.5`。秋厅沿用两个榜的 X/Z，底座由 `Y=102` 降到木板地面的顶面 `Y=101`，文字行和右键区随底座更新。春、夏、冬的底座与各自地图的台面或地面吻合。

| 大厅 | 生存总回合数 | 最速胜利 |
| --- | --- | --- |
| 春 | `(172, 100, 657)` | `(172, 100, 663)` |
| 夏 | `(490, 102, 657)` | `(490, 102, 663)` |
| 秋 | `(809, 101, 657)` | `(809, 101, 663)` |
| 冬 | `(1133, 101, 672)` | `(1136, 101, 669)` |

右键某处悬浮榜，聊天栏显示录像中的地图、模式、类型和「加载排行榜」。点击选项只更新自己的选择，点一次「加载排行榜」就为在场玩家加载该位置的共享榜单。聊天按钮经 `/lobby leaderboard <当次令牌> <选项>` 回调，由 `LeaderboardModule` 校验玩家、位置和当次选单。地图选项为诅咒洞穴、黑暗地牢、传送门实验室。诅咒洞穴有录像里的四种模式，黑暗地牢有普通和无尽，传送门实验室使用地图合计。两块榜开服时默认展示传送门实验室，各榜位置的选择在本次运行期内有效。

查询期间展示当前榜，新数据就绪后切换到上升动画。地图名从底座上方 `1.625` 格升到 `5` 格，榜种从 `1.25` 格升到 `4.625` 格。十行排名从 `0.875` 格展开，最终每行间隔 `0.375` 格。底部提示、模式和交互区固定在底座对应高度。`Board.render()` 复用现有 `HologramLine`，先生成起点实体，再同步最终位置，由原版客户端做平滑移动。手动加载时播放一次，结算后的榜单数据变化也播放。录像 `2026_10_20_12_42_03.mcpr` 的 `00:00:22.444` 和 `00:00:36.115` 可核对起点和终点。

选单按 `2026_10_06_11_48_36.mcpr` 开头、`2026_09_28_18_03_16_1.mcpr` 开头及 `2026_10_20_12_42_03.mcpr` 的 `00:00:17.331` 至 `00:00:33.734` 的聊天包核对。榜位与行间距以原服 `mainlobby:load` 和 `hologram/round/` 为基准，秋厅按上表做高度校准。排行榜查询在 SQL 线程执行。结算提交后，只标记匹配地图和模式的榜刷新，每秒检查一次，数值由 `StatisticsModule` 提供。

支持结算场次、胜场、最高及累计回合、最快通关、总游戏时长、击杀、救援、倒地、死亡、开门、修窗、开枪、命中、爆头、命中率和爆头率。胜场据最终胜负，最快通关只考虑获胜结算且按耗时升序。命中率用累计命中除以累计开枪，爆头率用累计爆头除以累计命中；分母为零时留空。有并列项时按玩家名和 UUID 稳定排序。参考 `system:game_stat/get/3` 的字段及含义，历史原服统计未导入。

数据库将一场结算及其所有选手写在同一事务内。由分服提交完整结果并保持每局的 `matchId` 稳定，重试不会重复累计。SQL 表布局、返回值和接入示例见 [分服接入](CHILD-SERVERS.md)。

## 侧边栏

标题「主大厅」沿用原键，原行权重依次为 `8, 7, 6, 4, 3, 1`，呈现灰色日期（`yy/M/d`）、空行、在线玩家数（绿色数值）、当前时间（绿色 `HH:mm:ss`）、空行和原版底部地址。按此前要求省略「运行中游戏」。

## Tab 玩家列表

本大厅服务器名为 `Lobby`，PL 房间名为 `PL #n`。共享库的 `SocialNetwork`／`TabListModule` 在联通房间间同步在线名单，并在 `zombies-lib` 的 Tab 名称注入点呈现服务器名；仅本地未联通的运行模式不会伪造远程玩家。聊天、前缀设置和回复同样走大厅共享 SQL，具体接线及轮询租约见[分服接入](CHILD-SERVERS.md)。

## 四季地图

从 `Agents.md` 指定的 FZB 地图提取主世界区块 X `0..80`、Z `31..51`（1701 区块、6 个区域文件），保留大厅方块和原坐标，按 Minecraft 1.21.8 的标准高度重新整理区块，启动时重算需要的光照和高度图。未复制旧服玩家、旧实体、方块实体数据、玩法数据包、计分板、设置房或对局地图。旧存档中的 NPC 和排行榜数据留在原服。大厅入口与排行榜由 Java 单独维护。提取脚本只读旧世界，目标必须是源外的新目录。运行中的地图会被 Minecraft 保存，重新导入前先停服并留存已有地图。

| 月份 | 大厅 | 主世界方块坐标 X, Y, Z | 朝向（yaw, pitch） |
| --- | --- | --- | --- |
| 3–5 | 春 | `161, 101, 660` | `0, 0` |
| 6–8 | 夏 | `482, 101, 660` | `0, 0` |
| 9–11 | 秋 | `803, 101, 646` | `0, 0` |
| 12、1–2 | 冬 | `1113, 101, 671` | `-135, 0` |

传送落在方块中心（X/Z 加 0.5）。日期和切季共用同一时区；有玩家时无需重启，切季由下一次周期检查生效。空服暂停时若跨季，下次有人登录即重新判断。当前范围只有大厅，不启动或调度子服。

## 大厅特效

从原服 `system:system_tick` → `decoration:tick` → `decoration:lobby/tick` 追到春、冬、夏三条动态装饰入口。对照四季区块的命令方块和装饰实体记录，秋厅使用静态布景。原设置点粒子环属于 `mainlobby:setting_particle` 的独立设置点逻辑。

| 大厅 | Java 实现 |
| --- | --- |
| 春 | 有玩家靠近 `(161.5, 95, 660.5)` 20 格时，每 tick 发出 10 个樱花粒子。 |
| 夏 | 有玩家靠近 `(482.5, 100, 660.5)` 33 格时，以 `(482.5, 117, 660.5)` 为中心发出辉光、每 20 tick 的音爆、四路内收振动粒子及反向旋转的两路末地烛粒子。 |
| 秋 | 静态地图布景。 |
| 冬 | 飘雪以 `(1124.5, 106, 660.5)` 为中心。靠近 `(1124, 100, 660)` 50 格时显示 `(1124.5, 127.5, 660.5)` 的粒子钟，包含两个圆环、时分秒三根指针、秒针尖端脉冲和四个罗马数字。 |

夏厅中心以原存档两个标记的实际位置为准。Java 对旧命令中自动居中的整数 X/Z 补 0.5，其中冬厅刻度保留旧命令里带小数的坐标。季节装饰按空间条件显示，当前月份决定玩家出生的大厅。粒子钟每 10 tick 直接按 `TimeModule` 的时间快照算三根指针，秒数变化时绘制秒针脉冲。粒子和时钟运行状态由 Java 维护。四个刻度使用短期存在的原版文字显示实体，最后一位玩家离开效果范围时清理。

## 资源包

| 项目相对路径 | 职责 |
| --- | --- |
| `Resourse Pack/pack.mcmeta` | Minecraft 1.21.8 资源包元数据（格式 64）。 |
| `Resourse Pack/assets/minecraft/lang/zh_cn.json` | 大厅侧边栏、冬厅钟盘、玩家设置、统计和游戏目录的简体中文词条。 |
| `Resourse Pack/assets/minecraft/lang/en_us.json` | 大厅侧边栏、冬厅钟盘、玩家设置、统计和游戏目录的英文词条。 |
| `Resourse Pack/assets/custom/lang/zh_cn.json` | 设置聊天开头的原 `zb.dialog.monhan.n1` 换行文本。 |
| `Resourse Pack/assets/custom/lang/en_us.json` | 原 `zb.dialog.monhan.n1` 的英文资源条目。 |
| `Resourse Pack/assets/custom/items/minecarttext/playzombies.json` | 一级目录左上格的原物品模型声明。 |
| `Resourse Pack/assets/custom/models/item/minecarttext/playzombies.json` | 原目录标题在容器中的模型及位置。 |
| `Resourse Pack/assets/custom/textures/item/minecarttext/text.png` | 原目录标题模型贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/cyan_stained_glass.png` | 青色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/light_blue_stained_glass.png` | 淡蓝色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/orange_stained_glass.png` | 橙色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/red_stained_glass.png` | 红色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/white_stained_glass.png` | 白色玻璃片侧面的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/white_stained_glass_pane_top.png` | 白色玻璃片顶部和边缘的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/yellow_stained_glass.png` | 黄色玻璃及玻璃片侧面的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/yellow_stained_glass_pane_top.png` | 黄色玻璃片顶部和边缘的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/black_stained_glass.png` | 黑色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/blue_stained_glass.png` | 蓝色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/brown_stained_glass.png` | 棕色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/gray_stained_glass.png` | 灰色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/green_stained_glass.png` | 绿色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/light_gray_stained_glass.png` | 淡灰色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/lime_stained_glass.png` | 黄绿色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/magenta_stained_glass.png` | 品红色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/pink_stained_glass.png` | 粉红色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/purple_stained_glass.png` | 紫色玻璃的 FZB 贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/bamboo_mosaic.png` | 泰坦场地的黑色竹嵌板贴图，楼梯和台阶共用。 |
| `Resourse Pack/assets/minecraft/textures/block/bamboo_planks.png` | 泰坦场地竹板构件的原贴图，楼梯和台阶共用。 |
| `Resourse Pack/assets/minecraft/textures/block/black_stained_glass_pane_top.png` | PL 黑色玻璃片的顶部及边缘原贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/brown_stained_glass_pane_top.png` | PL 棕色玻璃片的顶部及边缘原贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/orange_stained_glass_pane_top.png` | PL 橙色玻璃片的顶部及边缘原贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/red_stained_glass_pane_top.png` | PL 红色玻璃片的顶部及边缘原贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/end_portal_frame_top.png` | PL 末地传送门框架的顶部原贴图。 |
| `Resourse Pack/assets/minecraft/textures/block/redstone_torch.png` | PL 实际放置的红石墙上火把使用的原贴图。 |
| `Resourse Pack/assets/minecraft/models/block/redstone_wall_torch.json` | 红石墙上火把的原模型入口，读取墙上火把的公共模板和红石火把贴图。 |
| `Resourse Pack/assets/minecraft/models/block/template_torch_wall.json` | 原墙上火把的模型几何及角度。 |

计分板使用 `zb.mainlobby.scoreboard.0`、`.1`、`.3`、`.4`。设置用原 `zb.settings.tellraw.*`，入口与统计页用原 `zb.mainlobby.npc.*`，悬浮榜和聊天选单用原 `zb.mainlobby.leaderboard.*`，加载按钮使用 `zb.mainlobby.leaderboard.dialogue.6`。新增的分服列表与请求回执使用 `zb.lobby.games.*`，设置读取提示使用 `zb.lobby.settings.*`，Tab 格式用 `zb.lobby.tab.player`，内置回退为 `%1$s | %2$s`。冬厅钟盘使用 `zb.mainlobby.effect.winter_clock.12`、`.3`、`.6`、`.9`，带对应的罗马数字回退文本。服务器发文本键，客户端资源包提供字样与原版颜色；日期、人数和时间的动态数值由插件填充。建房进度使用 `zb.lobby.games.create.progress.copying` 与 `.starting` 两键描述地图复制和服务器启动，后者填入分配后的 `PL #n`。修改可见文案应同时核对两份语言文件，从 `resourcePack` 任务重新打包，不手改部署 ZIP。

上述 16 种彩色玻璃贴图和两张玻璃片边缘贴图来自原 FZB 测试服的 `world/resources.zip`，用于还原四季大厅的玻璃透光和边框。玻璃贴图按原版方块类型生效，任何大厅出现同类型方块时都会使用这些贴图。夏厅四种粒子沿用原版粒子素材。

大厅与 PL 测试模板使用同一来源的客户端资源包。R40 转场附带 1.21.8 的文字渲染扩展，普通大厅文字仍走原版分支。PL 地图资产、转场和文本的逐文件记录见 [PL 资源清单](../PL/FILES.md#共用资源包)。

本机测试可在 Minecraft 客户端的资源包页面打开目录，安装并启用 `Server/Lobby/resources.zip`。本地配置采用手动安装。未加载资源包时，侧边栏显示原始键，钟盘显示回退数字。公开部署时可把同一 ZIP 放在客户端可下载的位置，以 `server.properties` 的 `resource-pack` 和 `resource-pack-sha1` 配置下发；每次换包同步更新 SHA-1。本项目目前未配置公网地址或部署云服。

### 2026-12-09 选图发布说明

构建的大厅 JAR 已在隔离大厅实测 NPC、居中 PL 按钮和房间列表。本轮已更新 PL 建房模板及独立 ZIP，未热替换或重启现有大厅。大厅下次维护时用统一工程 `deployLobby` 更新大厅 JAR、共用依赖及匹配的资源包，启动后生效；不改大厅地图及数据。实测见 [本轮验收](../PL/ACCEPTANCE.md#2026-12-09-本轮追加问题验收与交付)。

## 本机运行

1. 用 Java 21（Windows 启动脚本优先取 `JAVA_HOME`），运行 `Server/Lobby/start.cmd`。首次启动时，Fabric 会下载缺少的依赖；阅读 Minecraft EULA 并自行确认后再启动。
2. Minecraft Java 1.21.8 启用上面的资源包后，连 `127.0.0.1:25566`。项目配置启用正版验证，且只绑定本机，不占用旧服的 `25565`。
3. 开发时先在大厅控制台执行 `stop`，再在项目根运行 `gradle --offline -p Mods/Zombies deployLobby`（已验证 Gradle 9.5.1、JDK 21）。此任务构建、跑测试，将插件和资源包部署到 `Server/Lobby`；运行文件清单见 [SERVER.md](../../SERVER.md)。

大厅游戏目录容器的物品名称与 Lore 由 `LobbyTextStyle.upright()` 显式覆盖 Minecraft 的默认斜体，同时保留翻译键与参数；回归测试 `LobbyTextStyleTest` 防止后续按钮重构丢失这一表现。
