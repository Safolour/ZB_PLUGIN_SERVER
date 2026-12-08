# 分服接口与房间接入

大厅、PL 与共享支持库是同一 `Mods/Zombies/` Gradle 工程编出的独立 Mod。大厅服安装 `zombies-lib.jar + zombies-lobby.jar`，以及共用服务器运行依赖 AttributeFix/Prickle 和根目录属性范围配置；每个 PL 子服安装 `zombies-lib.jar + zombies-pl.jar` 及同一套共用运行依赖。远程玩家不需安装该依赖才能进服或由服务端结算；NEAT 要精准读取 >1,024 最大血量时，客户端可选装相同依赖。Lobby 不依赖 PL，PL 不依赖 Lobby；跨服能力和契约由 `zombies-lib` 提供。完整模块边界见 [Zombies 工程说明](../Zombies/README.md) 与根目录 [Agents.md](../../../Agents.md)。

## 当前实际接线

大厅 `LobbyMod.start()` 先打开大厅根目录的 `data/zombies/`，再安装 `zb.lib.games.LocalRoomGateway`。当前运行配置在 `Server/Lobby/zombies-rooms.properties`，只配置 `lab` → `../PL/template`。该网关在大厅进程内直接实现 `GameDirectory.JoinGateway`，不需要另一个“协调器”插件：菜单创建请求传入玩家 UUID、游戏 ID 与作弊选项；支持库复制 PL 模板、分配/复用房号、写入服务器名与端口、把大厅已下载的 `libraries` 和 `versions` 运行缓存复制到新实例、启动 Fabric 子服；PL 报告房间状态后，大厅将创建者转服并向目录发布快照。创建者会在聊天栏先后看到复制地图与启动子服提示，文案由 `GameCreationProgressText` 映射到语言资源包；消息绑定原登录连接，转服后不再发送。

房间模板 `Server/PL/template/server.properties` 的 MOTD 是 `PL`，房间显示名由模板地图名与分配号构成，例如 `PL #2`。编号按地图隔离，释放后优先从最近释放栈取号；实例 UUID 独立于显示号。房间文件复制到大厅数据根的 `instances/<room-uuid>/`，注册表为 `data/zombies/instances.sqlite`；大厅和所有链接房使用同一 `data/zombies/players.sqlite3` 保存玩家设置、聊天、Tab 租约与结算。

## 可复用接口

| 接口 | 实际位置与约定 |
| --- | --- |
| `LobbyServices.KEY` | `Mods/Zombies/lobby/.../LobbyServices.java` 发布键 `zb_lobby:services`。只在大厅 JVM 内通过 Fabric ObjectShare 提供，停服撤销；不能直接跨进程调用。 |
| `services.games()` | 支持外部模块发布完整房间快照、查询人数、接入 `JoinGateway`。当前本机网关由 `LocalRoomGateway.install()` 注册；PL 选项 `lab` 对应地图代码 `PL`。 |
| `GameDirectory.createRoom(UUID, String, boolean, Consumer<CreationProgress>)`／`JoinGateway.createRoom(...)` | 接受玩家 UUID、目录游戏 ID、`cheats` 与进度监听。阶段文案键由 `GameCreationProgressText` 显式映射，普通不带房名，启动阶段携带分配后的 `PL #n`。 |
| `services.statistics().recordSettlement(MatchResult)` | 以稳定 `matchId` 提交整局结果，返回 `INSERTED`、`DUPLICATE` 或 `CONFLICT`；新结果会刷新大厅统计页面和榜单。 |
| `services.settings().load(UUID)` | 异步读取玩家设置。PL 联机时从共用大厅数据库读取。 |
| `services.tabList()` 与 `SocialNetwork` | 大厅和联通 PL 通过同一 SQL 的 presence 租约互通 Tab；聊天与回复也先入库后由各服轮询。显示名使用 `(#nnn)name` 的消息服号格式，Tab 使用房间服务器名及玩家名。 |

## 复制、启动、编号与转服

- `zombies-rooms.properties` 以大厅运行目录为基准解析模板路径、客户端可达的 `transfer-host` 和端口区间。当前测试端口为 `25570..25579`；部署到多主机时需把地址换成客户端可达值，并改用适用于多主机的房间协调/传输方案。本地 gateway 不是远程主机调度器。
- 游戏选择界面当前仅显示 PL。创建菜单提供“普通房”和“作弊房”。普通房保留模板 `max-players=20`；作弊房创建时设为 `Integer.MAX_VALUE`，并在房间状态和列表提示中标成作弊房。
- `InstanceCommand` 验证模板地图、Fabric 启动器、资源包、自研 Mod、AttributeFix/Prickle 和两份属性范围配置；复制模板后补齐 Lobby 的 `libraries`／`versions` 本机缓存，再原子写入端口和 MOTD，启动时同步共用库、PL JAR、运行依赖与服务器配置。缓存源来自已经启动成功的同一 1.21.8/Fabric 运行环境；实例拥有自己的文件副本，缓存缺失时仍可按启动器正常联网下载。房间身份、运行锁、并发编号与释放写入 `instances.sqlite`，旧房号按后进先出复用。
- 链接启动参数将大厅数据根、房间 UUID 和大厅地址传给 PL。PL 通过 `InstanceRuntime` 校验预约并持有运行锁，再由 `LinkedRoom` 发布带 UUID、阶段、人数、容量和时间戳的房间状态；过期状态（15 秒）不对目录显示。网关每 500 毫秒刷新快照，等待房间就绪后给创建玩家发送原版 `ServerTransferS2CPacket`。
- 作弊标志写入房间预约。`CheatPermissionsMixin` 当前将房内玩家 Minecraft 权限级别至少提升到 2；`/round`、`/gold`、`/menu`、`/kit` 的作弊房命令可用。普通房不授予该提升。该权限级别不是服务器 `/op` 的完整 4 级权限，后续若“管理员权限”要求覆盖 `/op`、封禁等完整运维命令，需要另行确认并补测。作弊与使用高权限指令都取消成绩资格。
- 房间启动就绪最长等待 5 分钟，创建菜单最长等待 330 秒；这样允许首次联网下载 Fabric/Minecraft 依赖，仍超时或子服异常则报告失败并回收预约。超时期间聊天栏会保留已发送的两个阶段提示。大厅停服会请求子服 `stop`，并清理快照与占用状态。

## 旧固定试玩回退

若大厅没有安装 `Server/Lobby/zombies-rooms.properties` 配置对应的 `LocalRoomGateway`，`LobbyMod` 才会尝试 `LocalPreviewRoute` 并读取 `Server/Lobby/data/zb-lobby-preview.properties`。这是旧 `PL-Preview` 固定房路由，不参与当前“创建、复制、启动”流程；当前 `Server/Lobby` 存在房间配置，因此启动时会优先使用新网关。历史预览房说明见 [PL 本机试玩历史](../PL/PREVIEW.md)。

## 端到端验证（2026-12-07）

在隔离 Lobby 与由 `Server/PL/template/` 复制的 PL 房内，通过两个模拟客户端从大厅实际选择 PL、打开普通／作弊规则、创建房间并完成原版转服。作弊路径生成 `PL #2`，`max-players=2147483647`，两名房内玩家均看到四个 PL 管理命令；普通路径生成 `PL #3`，容量 20，两名玩家均未得到这四个命令。两条路径都验证了大厅收到两条共享聊天记录。记录：`%TEMP%\zb-pl-wire-qa\room-gateway-2026-12-07\smoke-room2.out.txt` 与 `smoke-official-room.out.txt`；日志在同目录 `evidence/`。复测只覆盖本机单主机及这两种房型，不代表公网／多主机传输或所有管理员权限行为已经验收。

## 结算约定

- `MatchResult` 包含 `matchId`（UUID）、`gameId`、`endedAt`（`Instant`）、`won`、`reachedRound`、`durationMillis` 、参与玩家列表和可选的 `modeId`。时长单位为毫秒，回合从零起，至少有一名玩家，玩家 UUID 不重复。
- 模式 ID 与地图 ID 一起传入。`cc`、`dd` 的历史模式 ID 仍由接口保留；当前玩家选服界面只开放 `lab`，PL 悬浮榜查全模式。保留原七参数构造器，未填模式的结算可进地图合计，指定模式的榜只收录有对应 ID 的结算。
- 每位玩家包含 `uuid`、`name`、`zombieKills`、`revives`、`knockdowns`、`deaths`、`doorsOpened`、`windowsRepaired`、`shots`、`hits`、`headshots`。这些是当局原始增量。命中可按子服规则计入一次攻击命中多个目标，爆头是命中的子集。胜负、回合和时长为本次共同对局的最终值。
- `INSERTED` 表示提交成功，`DUPLICATE` 表示同一局的相同内容已经入库，两者均可作为子服确认。`CONFLICT` 表示同一 `matchId` 对应不同内容，保留已提交数据，交由子服记录并排查。数据库或 I/O 故障由 Future 返回异常，可用原 `matchId` 和原内容重试。时间按毫秒比较，玩家列表顺序不影响判重。
- 聚合通过 `profile(gameId, playerUuid)` 和 `top(gameId, metric, limit)` 读取，`top(gameId, modeId, metric, limit)` 可以按具体模式筛选，`gameId = null` 对应全部地图。缺少有效分母或没有胜局的指标留空。榜单上限可选 1–100，界面固定取前十。

```java
var shares = FabricLoader.getInstance().getObjectShare();
shares.whenAvailable(LobbyServices.KEY, (key, value) -> {
    LobbyServices lobby = (LobbyServices) value;
    // Hook these methods up to the bridge's own authenticated messages.
    // lobby.games().replaceSnapshot(runningServers);
    // lobby.games().setGateway(gateway);
    // lobby.statistics().recordSettlement(completedMatch);
    // lobby.settings().load(playerUuid);
});
```

## SQL 存储

玩家、设置、聊天、Tab 在线租约和结算 SQL 位于大厅运行目录的 `data/zombies/players.sqlite3`，当前结构版本为 3；`ZombiesData` 会在新库不存在时迁移旧 `data/zb-lobby.sqlite3`。`zombies-lib` 的 `LobbyDatabase` 在启动时初始化表结构并为连接设置 WAL、5 秒忙等待和外键约束；房间编号注册表 `instances.sqlite` 和 UUID 房间目录也位于该 `data/zombies/` 下。大厅处理 SQL 的线程与游戏 tick 分开。当前由大厅服务集中写入，分服通过接入接口提交，提交路径会触发显示刷新。

| 表 | 内容与主键 |
| --- | --- |
| `player_settings` | 玩家变量，主键 `(player_uuid, setting)`。 |
| `settled_match` | 已结束对局、地图、模式、胜负、回合、时间及判重指纹，主键 `match_id`。 |
| `match_player` | 对局中的玩家值，主键 `(match_id, player_uuid)`。 |
| `stat_identity` | 每个有结算的玩家的最近结算名称，主键 `player_uuid`。 |

停服备份时保留整个 `data/zombies/`。运行中备份 SQLite 数据库应使用在线备份方式。`-wal` 和 `-shm` 为运行期间的附属文件，随连接创建和回收。小规模单机由大厅维护这份库。将来多个主机确有共享数据的需要时，可保留设置、结算接口并替换为集中式 SQL。见 [项目协作说明](../../../Agents.md)。

## 共享显示与正式结算复核（2026-12-07）

隔离大厅通过原四季入口和选服界面创建 `PL #1` 并发送原版转服包。大厅观察者的在线条目在 PL Tab 显示，PL 队员的条目在大厅显示为 `PL #1`。两边各发送一条聊天，验证 `(#n)name`、`<#12abcd>` 颜色、点击选择回复和回复首行的空格。普通房由普通队员执行 `/start`，参战者断线重进仍在原局并按死亡处理，所有人退出后的 R1 败局写入大厅 SQLite，各记一条参战数据和一次死亡。记录为 `%TEMP%/zb-pl-wire-qa/room-gateway-2026-12-07/settlement-network.log`。

## 建房进度端到端复核（2026-12-08）

使用当前生产 JAR，在隔离数据根用 Java 21 启动 Lobby，从冬季 NPC 创建作弊 PL 房。协议确认复制／启动两阶段聊天提示在 transfer 之前，创建房 `max-players=Integer.MAX_VALUE`。起初冷启动在旧 110 秒期限失败；当前 `InstanceCommand` 从 Lobby `libraries/`／`versions/` 缓存预置后，同一链路房间不到 2 秒就绪。使用当前版本创建 `PL #1` 后，两个独立 1.21.8 客户端均实际登录，均收到 `zb.pl.unranked.cheats` 和 `/start /round /gold /menu /kit` 命令树。记录：`%TEMP%/zb-pl-wire-qa/room-progress-20261208-52eozgqv/room-progress-wire-final-20261208.log`、`cheat-room-permissions-20261208.log`；缓存建立后的双向聊天／Tab／结算记录见同目录 `settlement-network-cache-seed-20261208.log`。

## 运行缓存预热与共享聊天／Tab复验（2026-12-08）

旧冷启动在 5 分钟网关期限内仍曾因每个新 UUID 房间重复下载 Fabric/Minecraft 运行库而超时。修订后的 `InstanceCommand` 从已运行的大厅读取 `libraries/` 和 `versions/` 并将缺失文件复制到新房间；模板已有文件优先保留，缺缓存时仍允许 Fabric 自行下载。`InstanceRegistryTest` 覆盖这两目录的复制。使用当前 `deployLobby`、`deployPl` 生产 JAR，从隔离大厅实际创建普通 `PL #1`：新房已具备两目录，约一秒内到 `Done` 并发出原版 transfer。

同一当前构建继续用 1.21.8 协议四人复核双向在线名单、双向聊天、颜色前缀、回复和结算：PL Tab 显示 Lobby 观察者，Lobby Tab 显示 PL 房名；Lobby 发往 PL 的消息保留 `(#1)`、`<#12abcd>[QA]` 和可点击回复，回复回 Lobby 时保留 `reply_line`、原文和 PL 房号。普通房玩家可执行 `/start`，提示倍率为 100/100；第三客户端直接以旁观加入，参战者离线再连入后收到下一回合返场提示。结算写入大厅 SQL，本次新增的两名玩家各有一条 R1 败局参战记录和 1 次死亡。最终协议记录：`%TEMP%/zb-pl-wire-qa/room-progress-20261208-52eozgqv/settlement-network-cache-seed-20261208.log`；服务端实例日志在同目录 `lobby/data/zombies/instances/`。

## 2026-12-08 最终发布双服复验

以发布的 Lobby、lib 和 PL JAR 在本机隔离目录验证两类房。Lobby 源码保留一份游戏目录，只展示 PL。普通房和作弊房都通过 `GameDirectory.createRoom()` 和 `LocalRoomGateway` 复制、启动。创建作弊 `PL #1` 时，先收到复制提示，再收到附带房名的启动提示，最后收到原版 transfer。两位独立客户端都成功登录，收到「启用管理员权限，无法计入成绩。」和 `/start`、`/round`、`/gold`、`/menu`、`/kit` 命令树，玩法容量为 2,147,483,647。[建房阶段](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/network-8wq9nur1/creation.json>) · [作弊权限](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/network-8wq9nur1/cheat.json>)

普通 `PL #2` 双向同步大厅和 PL 在线名单、聊天和回复。Lobby 玩家可用 `#12ABCD` 前缀，双方分别携带 `(#1)`、`(#2)`，回复引用前有空格。普通权限 `/start` 开局并播 100/100 倍率。参战者退出后重进等复活，两名参战者各累计一次死亡，同局的 R1 败局写入大厅 `data/zombies/players.sqlite3`。跨服验证覆盖本机单主机。[正式房联机与结果](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/network-8wq9nur1/settlement-network-20261208.cjs.log>)

大厅移除主动播放原版 `music.game` 的代码。原菜单的「正常」「环绕」「静音」继续经现有设置接口读写 SQL。所有选项下，`zombies-lib` 发空群系播放列表和停止 MUSIC，禁用成就授予。1.21.8 协议客户端收到 65 个静音群系，切换选项及重新进服均无原版音乐播放封包；请求原版成就也未授予。[大厅音乐及成就](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/network-8wq9nur1/lobby-music.cjs.log>)

