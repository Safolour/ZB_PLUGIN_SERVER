# Zombies 多服源码工程

`Mods/Zombies/` 是唯一的维护入口：单一 Gradle 工程按职责拆分为三个发布模块，构建出多个可独立安装的 Fabric Mod。版本为 Minecraft 1.21.8 / Fabric API 0.136.1+1.21.8；Java 编译目标 21。

| 模块 | 产物 / Mod ID | 运行位置 | 职责 |
| --- | --- | --- | --- |
| `lib/` | `zombies-lib.jar` / `zombies_lib` | Lobby 与 PL 都安装 | 跨服聊天、Tab、房间通信、身份、统计、设置、SQL 与共用接口 |
| `lobby/` | `zombies-lobby.jar` / `zombies_lobby` | Lobby，和 `zombies-lib.jar` 一起安装 | 四季大厅、NPC、菜单、玩家保护、设置、排行榜、建房入口 |
| `pl/` | `zombies-pl.jar` / `zombies_pl` | PL，和 `zombies-lib.jar` 一起安装 | PL 地图、回合、经济、装备、枪械、敌人、救援和局内系统 |

模块依赖只能由子服模块指向 `lib/`；大厅和 PL 不互相依赖。新增共享能力先定义稳定库接口，再分别接入大厅和子服；专属玩法留在对应子服模块。AttributeFix 21.8.2 与必需的 Prickle 21.8.2 是**服务端共用运行依赖**，由 `zombies-lib` 统一声明、两个服务器部署任务安装；第三方 JAR 只维护在 `Mods/Zombies/runtime/`，不复制进各自 Mod。`runtime/config/attributefix/minecraft/{max_health,attack_damage}.json` 随 `deployLobby`、`deployPl` 和单服包部署，把两项原版范围扩展到 1,000,000。远程玩家客户端无需安装 AttributeFix/Prickle：它们由服务器加载，未装客户端扩展仍可加入并按服务器真实生命与伤害战斗，客户端也能接收超过 1,024 的当前生命值。未扩展的客户端本地最大生命属性仍可能读为 1,024；这只影响依赖本地最大值计算比例的个别 HUD，不构成联机或游戏前置。唯一源、资源、构建和发布任务见 [`Mods/Zombies/build.gradle`](../../../Mods/Zombies/build.gradle)、[`settings.gradle`](../../../Mods/Zombies/settings.gradle) 及各模块构建清单。

## 运行数据与建房

大厅的玩家设置、聊天、统计与跨服对局数据由大厅根目录的 `data/zombies/players.sqlite3` 保存。大厅创建房间时使用 `Server/PL/template/`，按地图编号栈复制地图和配置；模板安装 `zombies-lib.jar + zombies-pl.jar`，并随同 `attributefix`、`prickle` 服务器运行 JAR 与 `config/attributefix/minecraft/` 属性范围配置。同一份资源包通过根 `resourcePack` 任务生成并供大厅、子服发布。客户端加载该包后原版背景音乐静音，自定义记录盘音乐继续播放。`zombies-lib` 同步空的生物群系曲目，在玩家加入时停止原有 MUSIC 声道，并禁止原版成就准则获得进度。联机房间的 PL 通过库接口把设置与成绩写回大厅数据目录；没有大厅连接的独立试玩房将本地数据隔离保存于 `data/zb_pl/`。

## 共用扩展属性运行依赖

Lobby 与 PL 服务端共同依赖 AttributeFix 21.8.2 及 Prickle 21.8.2；这是服务器 Mod 运行依赖，不是远程玩家必须安装的联机前置。服务端范围上限在统一 `Mods/Zombies/runtime/config/attributefix/minecraft/` 源维护并发布。远程客户端无需安装 AttributeFix/Prickle，仍可正常进入、游戏并接收超过 1,024 的当前生命值（与玩家实测一致）。未扩展客户端本地 `getMaxHealth()` 仍可能是 1,024；这只可能影响特定 HUD 的比例分母，不是游戏前置。第三方依赖和所有接入文件见 [共用依赖逐文件说明](FILES.md)。

## 常用任务

在项目根执行：

```text
gradle --offline -p Mods/Zombies check
gradle --offline -p Mods/Zombies build
gradle --offline -p Mods/Zombies deployLobby
gradle --offline -p Mods/Zombies deployPl
gradle --offline -p Mods/Zombies packageStandalonePl
```

`deployLobby` 更新 `Server/Lobby/mods/`、`Server/Lobby/config/attributefix/minecraft/` 和资源包；`deployPl` 更新 PL 房间模板的 Mod、属性范围配置、资源包及房间管理所需 SQLite 驱动；大厅建房模块创建和启动已有房间时同步当前共用 Mod 与两份属性配置；`packageStandalonePl` 从受校验源码直接输出 `Server/PL/PL-standalone.zip`（不依赖旧模板里是否残留配置）。单服压缩包带有 Loader 启动器、Fabric API、自研共用库及 PL、服务器端 AttributeFix/Prickle 和扩展属性配置、原 PL 地图、资源包和启动说明。仅独立包附带 `pl/standalone/` 中的 Polymer AutoHost 和配置，启动时从 `resources.zip` 生成并在游戏端口下发；`verifyStandalonePackHosting` 在打独立包时执行。它默认启用游戏作弊、不计成绩，上限 2114 人。房内全员获得 Minecraft level 2 游戏管理命令权限（不是 `/op` level 4）；候场不自动开始，普通权限 `/start` 手动开局。第一次启动需要能连接下载 Minecraft/Fabric 运行依赖。

## 功能索引

- [大厅职责、入口与资源](../Lobby/README.md) · [大厅指令入口](../Lobby/ENTRYPOINTS.md) · [大厅接口](../Lobby/INTERFACES.md)
- [PL 当前实现及原服对照](../PL/README.md) · [PL 功能入口](../PL/ENTRYPOINTS.md) · [PL 接口](../PL/INTERFACES.md) · [逐文件职责](../PL/FILES.md)
- [共用运行依赖与接入逐文件清单](FILES.md)
- [原服玩法对照](../PL/PARITY.md) · [验收记录](../PL/ACCEPTANCE.md) · [联机试玩与历史](../PL/PREVIEW.md)

旧页面中的 `Mods/PL/pl`、`Zombies.jar`、`zb-lobby.jar` 是迁移前路径或历史部署记录；新源码和发布任务以本页所列的统一工程为准。历史验证仅说明记录当时的状态，不能代替当前任务的编译与运行验收。

新版的大厅建房、聊天、Tab 和成绩入库验证见[分服接入](../Lobby/CHILD-SERVERS.md#共享显示与正式结算复核2026-12-07)。

## 2026-12-07 发布验证

| 入口 | 调用与证据 |
| --- | --- |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/VanillaMusicRegistryMixin.java` | 注册表同步时提供空的群系音乐列表，进服时 `ZombiesLib` 停止已在播放的原版音乐。共用资源同时覆盖原版的 31 个背景音乐事件。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/DisableAdvancements.java` | 拒绝成就准则进度。服务器直接执行成就命令后实测客户端无完成进度，存档也没有已授予准则。 |
| 正式房与联通 | 隔离大厅选 PL 创建、转服、聊天和回复、Tab、断线死亡与成绩入库，记录见 `%TEMP%/zb-pl-wire-qa/room-gateway-2026-12-07/settlement-network.log`。 |
| 成绩排除 | 管理员指令与非标准倍率各打一局至败局通知。结果无入库记录。记录见 `%TEMP%/zb-pl-wire-qa/official-eligibility-2026-12-07/eligibility-wire.log`。 |
| 单服启动 | 本机复现云面板将 MOTD 改成 `PL` 的设置，以 Java 21 启动得到 `Done` 和内部房间 `PL #1`。等待、手动开局、管理员、函数枪阈值、冻结／恢复／重开、装备重置以及成就进度烟测均通过，见 `%TEMP%/zb-pl-wire-qa/standalone-release-wire.log`。首启仍需联网下载官方 Minecraft 和 Fabric 依赖。 |
| 2026-12-07 独立包（历史） | ZIP SHA-256 `cb2f68e66d6415f0c69d31ad4fec9bc745cf28a6edf6453c335ee788ff2c962d`。解压后以 Java 21、`motd=PL` 和正版验证配置启动到 `Done` 并保存停服，测试复用已下载的 Fabric 与 Minecraft 启动缓存。170 项构建测试通过。 空目录首启联网下载在重试后完成。 [缓存启动日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/release-online/boot.log) · [空目录启动日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/clean-first-run/boot-retry.log) · [发布校验](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/release-checks.json) |
| 悖论 | 现役悖论进入 PL 调试武器目录，交互沿已有枪械服务。压缩包检查确认已移除奇点的代码、菜单数据及资源。 [实现和对照](../PL/PARITY.md#现役悖论) · [解压服联机记录](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/legendary-debug/server-b1og0wgs/client.log) |
| 上一版悖论包整局 | 对应发布的 Mod 和资源包从 R1 连续完成 70 回合。SQLite 对局 `5ad2d0ff-aa46-450b-bed3-90e58d82ee34` 为 R70 胜利，关联四名参战者。联机专项使用 183 TPS，辅助站位、清怪、血线和解谜。 [最终整局日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/current-r1-r70-6lhknapx/full-current.log) |
| 常速补验 | 20 TPS 和 0% 外来承伤下，R30 熔岩连续两次弹起并落到平台，R40 终端／拉杆开六扇门并从红门返回 R41。1.21.8 客户端使用原生移动，场景、走位和终端输入的辅助条件见 [PL 验收](../PL/ACCEPTANCE.md#2026-12-07-后续改动验收)。 |

## 2026-12-08 集成与文本验收

- `gradle --offline -p Mods/Zombies check deployLobby deployPl packageStandalonePl` 成功；70 个测试套件共 177 项，无失败、错误或跳过。新单服包 SHA-256：`523ec6a62d4724b1ca070d81b90ecf324c32dd4711df74ce32b6d258f3619a32`。
- 枪击反馈公共／专用路由调整后，Java 21 全工程 `check` 重新通过：71 个测试套件、178 项，无失败、错误或跳过；翻译校验通过。当前只构建验证与候场靶隔离服封包复验，尚未部署及重打最终 ZIP；上条 SHA 是旧包。
- 当前路由修订构建使用 Java 21 在隔离副本启动，以 1.21.8 协议客户端射中实际候场靶：爆头 2 次各有 1 次既有铁傀儡开火声与 1 次 pitch=1.5 确认声，身体命中 2 次各有 1 次开火声与 pitch=2 确认声，打空 2 次只有开火声。另以当前生产 JAR、真实 `AshApostle` 对象与 `GunModule.hit()` 验证锁定状态不播、解锁后播 1 次箭矢确认声；这不是原生玩家枪械操作。司令塔傀儡、中和恶魂等路由仍待逐项封包，最终 ZIP 尚未重打。记录见 [PL 枪声机制复核](../PL/PARITY.md#2026-12-08-灰烬使徒锁定解锁命中路由封包复验)。

- 大厅建房进度已按阶段显式映射到 `copying`／`starting` 两个中英文资源键；首次协议回归发现旧 110 秒限制短于子服首次联网下载依赖的耗时，已扩至 5 分钟网关就绪等待和 330 秒菜单请求期限。冷启动端到端证据、两条消息先于转服的顺序及新 PL #1 实际登录记录见 [分服建房复核](../Lobby/CHILD-SERVERS.md#建房进度端到端复核2026-12-08)。

- 冷启动子服重复下载运行库曾超出 5 分钟就绪期限，导致未转服。现由 `LocalRoomGateway` 把已启动 Lobby 的 `libraries/`、`versions/` 缓存注入每个新实例；模板自带文件优先，不存在本机缓存时仍可联网下载。`InstanceRegistryTest` 校验缓存复制；更新后的真实大厅房间从创建到可连接，无重复冷下载。当前构建重新验证了 Lobby ↔ PL 双向 Tab、聊天与回复、`(#n)`／十六进制前缀、`/start`、普通权限树、旁观直入、断线返回和大厅 SQL 结算，见 [2026-12-08 分服端到端复核](../Lobby/CHILD-SERVERS.md#运行缓存预热与共享聊天tab复验2026-12-08)。

- 根工程 `verifyTranslations` 已接入 `check`：校验 `minecraft`（1,903 键）与 `custom`（396 键）两个命名空间的中英文键集合、格式占位符和同键参数数；静态核查 317 条 Java 直引键、38 个动态前缀；旧版电击棒两行移位按跨行总参数校验。`GunModule` 对 `zb.shop.tellraw.17` 的双传参误用亦已删除。当前全工程 70 个测试套件／177 项及该文本门禁通过。

- 2026-12-08 地图复位与世界状态深审：隔离服逐格扫描源地图区块边界 16,515,072 个坐标，并比较 3,104 个持久方块实体 NBT 与 16 个候场非玩家实体签名；首局结算归 WAITING 后均无差异。第二局 R1 唯一两格 BlockState 差异为按设计重装的幸运箱，两个新空容器实体也单独核验。核弹边界警告距离实测 `5 → 1000000000 → 5`，并新增 3 项 WorldBorderWarningLease 单测。隔离审计 Mod 不在部署及发行包中。详情及限定范围见 [复位审计](../PL/PARITY.md#2026-12-08-实际地图复位扩面回归) 与 [验收项 27](../PL/ACCEPTANCE.md)。同日最终全量构建 70 套件／177 项通过，正式包解压后 Java 21 启动、停服成功；ZIP SHA-256 `523ec6a62d4724b1ca070d81b90ecf324c32dd4711df74ce32b6d258f3619a32`。

## 2026-12-08 服务端扩展实体属性

- 删除 PL 自定义 `bodyScale` 补偿。波次敌人的实际 `MAX_HEALTH`、`ATTACK_DAMAGE` 直接由 `MobSpec` 设置；未命中特效枪伤、爆破扣血、实体当前生命读取及原生血条同步一并改为实际值。R30/R40 受控首领及 R70 Eclipse 也使用真实最大血量。
- `zombies-lib` 将 AttributeFix/Prickle 声明为两个服务器的共用运行依赖；配置从 `Mods/Zombies/runtime/config/` 部署到 Lobby 根目录、PL 模板／单服包以及新建/更新的房间。客户端安装不是进入或伤害结算的条件。
- 对最终候选单服包解压启动的隔离服务：启动日志确认 `minecraft:max_health` 和 `minecraft:attack_damage` 最大值均从 1,024/2,048 提升到 1,000,000。RCON 查询真实僵尸两个属性均为 5,000；血量 NBT 从 5,000 经 1,500 指令伤害降到 3,524（实际扣除 1,476，明显超过 1,024）。
- 1.21.8 原版客户端仅装 Fabric API、NEAT、记录属性数据的临时 QA 探针，**未装 AttributeFix/Prickle**，成功连入服务器并收到实体最大生命 packet base 5,000。原版本地 `max_health` effective 值仍为 1,024，实体当前生命则为 5,000；因此无需客户端模组参与游戏逻辑／加入，但若希望客户端 NEAT 的**最大血量分母**也正确超过 1,024，客户端必须额外扩展自己的属性范围。此区分由实际 S2C 属性处理后的本地属性读取验证；不是把“当前生命数”误当成“最大生命值”。逐条记录：`%TEMP%/zb-pl-wire-qa/attribute-fix-server-only-verification-20261208.json`。
- 此小节的属性试验记录对应当时构建。最终包的实服属性、原生攻击和 NEAT 复验见下节，R1–R20 样本见 [PL 验收](../PL/ACCEPTANCE.md)。

## 2026-12-08 最终发布

统一工程 Java 21 构建、Lobby 与 PL 模板部署、单服打包均已完成。共用库承担本机房间生命周期、跨服 Tab／聊天和 SQL 接口。两个业务 Mod 各自拥有地图和玩法，在各服务器与共用库一起运行。Lobby SQL 位于服务根的 `data/zombies/`。AttributeFix 与 Prickle 作为 `zombies-lib` 的共用服务端运行依赖部署，扩展生命与攻击，两者不需要装在玩家客户端。

正式 [PL 单服包](../../../Server/PL/PL-standalone.zip) SHA-256 为 `3bfd548d0f96567f00f5ef7f9a92a656c83604effed3b9e2b9cc19f03998ff85`，和受验候选逐字节一致。构建依赖、翻译及三个模块的 179 项测试通过。PL JAR 为 `1add5db0d5b9750d0833778cfa42f82ca770901a8f5a3e1be752390f6caa1e66`，Lobby JAR 为 `c17cf563ae1114083498036b4b80f4a992bda32a109693ac7044ce346a3eb526`，lib JAR 为 `c0b7f18e1b1390d438a1ce2f4d089c21f795442a84c00039aecf87fc0b4c2069`。[构建和归档校验](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-release-verification.json>)

[双服联机复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) 记录创建、入服、跨服消息、成就与静音、普通场结算。独立包开服记录、实射、实际高血量、全程回合与逐项范围见 [PL 验收](../PL/ACCEPTANCE.md#2026-12-08-最终发布复验)。

