# Zombies 与 PL 逐文件清单

路径从项目根开始。运行房间由 `room.cmd create` 按 UUID 复制模板。联机测试的临时实例在系统临时目录中。旧同机试玩有单独的[历史运行盘点](../../SERVER-PL-PREVIEW.md)。

## 构建与入口

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/settings.gradle` | 根多项目设置，包含 lib、lobby、pl 三个独立发布模块。 |
| `Mods/Zombies/build.gradle` | 统一工程的 Java 21 / Fabric 构建、发布校验、资源包、Lobby/PL 部署与独立服打包任务。`packageStandalonePl` 输出默认启用管理员权限、手动 `/start`、上限 2114 人的独立 PL 包。 |
| `Mods/Zombies/pl/src/main/resources/fabric.mod.json` | PL Mod `zombies_pl` 的服务端入口及独立 `zombies_lib` 依赖。 |
| `Mods/Zombies/pl/src/main/resources/zombies.mixins.json` | 注册 Tab 房间名、入场提示、原版点击、玩家伤害、物品栏和通用实体钩子。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/PortalLabRuntime.java` | `PortalLabRuntime` 组装模块并注册连接、输入、命令、实体和生命周期事件。为 R21 第 1 波接入温度提示回调。接线 R40 核心拉杆、终端和支路拉杆的单次普通实体互动，以及返回门、核心门、温度表和升级机、地图伤害窗口、R20 终极紊乱僵尸原版伤害入口、R40 立即伤害、核弹伤亡、双眼光束、拉姆达的落地波、导弹、激光与近战伤害和对局左键入口。将超级大炸弹交给对局的百分比伤害入口，在主世界预先应用下一拍枪械推力。幸运箱、Monhan 和共享武器展示柜用普通实体互动封包作为右键入口。为火元素声画提供 R40 状态，并在玩家倒地和死亡回调中注销持续燃烧。注册局内 `/round`、`/gold`、`/menu` 与 `/kit`；`/menu clear` 通过 `MatchModule` 调用真实敌人的死亡处理而不重启回合。套装载入刷新 Perk 并恢复枪械 Java 状态。组装对局时传入实际独立启动标志，向 `AttributePanel` 转发准备区交互。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/CustomClickMixin.java` | 主线程把原版自定义点击交给当前地图。PL 使用 `zb_pl:terminal`。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/HandSwingMixin.java` | 转发原版挥手到枪械及近战左键输入。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/JoinNoticeMixin.java` | 登录时使用 PL 模块自己的准入提示。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/TabNameMixin.java` | 为本地玩家名单设置房间标签。 |

## 系统

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/InstanceCommand.java` | 本地创建、启动、归还和查询房间。模板 `motd` 提供地图代号，复制后领取编号。 在双锁内用新版模板迁移上一版房间 JAR。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/InstanceId.java` | 房间号、UUID 和 `PL #n` 的命名规则。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/InstanceLock.java` | 用文件锁保护启动及运行中的房间。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/InstanceRegistry.java` | SQLite 链接地图、房间编号、UUID 和端口。按地图保留后进先出的空闲编号，迁移旧 PL 库。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/instance/InstanceRuntime.java` | 管理房间及独立房间的启动入口，核对环境并持有运行锁，提供 `standalone()`。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/instance/StandaloneRoom.java` | 独立房间的标志文件与 SQLite 身份读写。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/LocalPreviewLink.java` | 试玩房心跳与返回大厅，按 JVM 参数启用。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/match/MatchLifecycle.java` | 使用地图时限和调用方配置的候场容量，管理倒计时、参战成员、直接旁观、重连、空房暂停和结算时限。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/lifecycle/MatchModule.java` | 对局受击、救援和显示。超级大炸弹使用最大生命百分比与金血，并检查复活保护。核弹命中复用同拍倒地与淘汰；观察之眼、拉姆达落地、导弹、激光和近战通过地图伤害接口在当拍结算。为 R70 机器人统计同维度附近的在线存活与倒地参战者。按参战状态推进墙购、补弹提示和掉落拾取。每拍更新侧边栏成员状态和余额，每秒更新时间。倒计时前处理等待区越界及退场。将当前回合号传给增益结算，区分 R40 火焰子弹粒子的接收档。 战斗判定使用对局名单，关闭同队的半透明隐身显示。若没有存活参战者，先由 `PlayerRecovery.hasPendingRescue()` 判断是否有点击救援仍待完成；有则暂缓失败，无则结算失败。`/menu clear` 转发至地图清场入口，保留当前回合和对局时钟。 构造、退场、停服及下局开场复位原场地。退场复用同一套子系统清理。 `/menu` 根页提供冻结、重开、清怪及补弹，物品页提供按种类领取和重置。调试枪按原菜单替换当前快捷栏位，沿既有枪械入口装满弹药。倒地、断线、淘汰和对局结束释放悖论房间。独立启动时以服务端人数上限为候场容量，加入提示只带当前人数。广播两种成绩排除原因的简短文案。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/PortalLabMap.java` | PL 出生点、传送朝向、等待区边界、倒地区域与落座点，持有原弹道可穿方块标签。玩家进场和返场使用入口方块的底面中心。定义双箱两块坐标、朝向、奖品与滚动原点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/PracticeTarget.java` | 在原方块中心生成训练僵尸及两行同轴浮字，登记原训练靶的枪械免推，开局时移除。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/window/ArenaWindows.java` | 基于地图给定窗板、方向和范围，处理拆板、维修奖励、入场导航、玩家回推及掉落归位。窗外最后一步由原版移动控制补足，停等与拆板共用同一实体碰撞框判断。 换局按原板位写回精确方块，木工加成仍只补可维修的板位。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CombatMobs.java` | 敌人调度、行为、模型、受击和奖励。MobSpec 十分之一生命值直接设置为原生 `MAX_HEALTH=health/10`，攻击属性直接设置为旧数据 `ATTACK_DAMAGE=spec.attack`；不再缩放身体生命、承伤或统计。特种技能、命中和死亡仍经本模块既有结算；未播放原版受击反馈的枪伤与爆破扣除实际生命。超大属性上限由共用服务器运行依赖及 AttributeFix 服务器配置扩展。普通敌人读取直射的头部判定，经 `CombatStrike` 扣甲及结算伤害。登记 R20 中和免疫及核子苦力怕实时血量；R20 首领死亡时以通常死亡入口清理余下敌人，房间级投弹继续推进。房间级持有魔像及拉姆达导弹和落地波管理器，登记巨人的扩大接触范围和专用头部规则，提供两类近挥采样，并向观察之眼汇总可攻击武器和敌人外壳。 登记投弹与爆裂敌人的有符号枪械抗性。复用波次追踪与碰撞规则。普通武器和其他实际生命归零共用一次性的死亡结算，释放已分配的加成、爆裂僵尸的两枚炸弹和蠕虫的单只后代。无在场射手时保留正常敌人死亡流程，个人击杀仅记在线射手。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 管理员清怪时先释放城池屏障，再对标记的注册目标调用正常命中死亡回调。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/round/RoundModule.java` | 调度波次、岩浆、场地和首领。在波次调度前推进持续中的核弹和观察之眼，按当拍伤亡更新参战者，调度出生点与等待投放的掉落，并触发爆炸恶魂的原波次预警及巨型岩浆怪的回合提示。R21 第 1 波调用温度显示刷新及入场提示。R30 在末波开启后的后续拍检查清场，再进入守卫者开幕。负责 R50 第 4 波投放双眼和 R70 第 0 波定时摧毁。转交 R40 护罩查询、实体交互类型与逃亡失利。 | 提供 `/menu clear` 的地图协调入口：调用 `FirelordEncounter.debugClear()` 清除 R40 中和恶魂及锁血首领并完成阶段收尾，再由敌人模块调用其他注册目标的死亡处理；不重置波次时钟。 `restoreArena()` 复位主厅、窗板、门户及核心逃亡地形。 维护调试冻结和重开，暂停波次计时与正常推进，已生成单位继续运行。 `jumpToRound()` 按目标回合切换门户与各阶段，先执行旧波次及场景退出，不复位玩家经济、窗板或整局地图。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/round/WaveSpawners.java` | 原标记范围选择、窗口和门户组合、巨人每波占位和随机掉落参考点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/match/WaveClock.java` | 按拍派发原波次，维护待生成计数与当前波剩余时长。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/round/WaveCatalog.java` | 读取和验证 PL 回合表。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/waves.json` | 由 `export-pl-waves.py` 生成的 70 回合和 525 波，含当前启用的 R32 六条陨星修订。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/economy/MatchEconomy.java` | 对局金币余额和支付契约。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/equipment/EquipmentItems.java` | 设置物品名、Lore 及客户端模型。提供强化物品的附魔模型光效及原稀有度名称底色。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/equipment/LoadoutModule.java` | 等待与开局物品以及原教程书。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/Gun.java` | 枪械数值、物品数据、进阶关联和交易的六行原参数。创建物品时统一使用强化外观。 `itemModel()` 向枪械装备和幸运箱展示提供同一个模型 ID。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunMagazine.java` | 弹药量、弹匣、冷却和装填计时。回音与源枪使用共享备弹对象，铜枪发生氧化时保留这组共享备弹。装填时间为零时同拍填好弹匣。悖论入梦后切换射速及装填时长，保留同一份弹匣、剩余弹药和冷却。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunModule.java` | 枪械输入、半格射线、命中注册、音效与弹药。提交霰弹原偏移和发射次序，将彩虹狙击的实际步数转为倍率。登记目标生命、护甲、浮空、中和免疫及极光碰撞范围，向命中回调提交完整接触点与头部采样。分别登记扩大碰撞和巨人头部规则。为音枪和飞行弹提供按采样点拦截城池盾、单发统计和中和恶魂接触回调。直接和范围目标查询排除带盾本体。接线金钱丢失和发射器优先的灰烬子弹拍尾结算。蓝图强化读取在线参战名单，按实际射击消耗弹药。首发及主动释放提交回音请求，射击和装填窗口中丢弃。续射拍检查蓝图主手。接收近战命中，提交近战伤害及击打棍推力。电击棒从同一目标登记中按原半格查找。电击枪从主目标脚点选择连锁对象，即时直射接触中和恶魂后继续采样。冬季枪溅射接收主弹的暴击判定。向商店提供实际在背包中的同系列枪械及剩余弹量。为幸运箱发放枪械并返回购买参数。武器命中统一提交下一拍击退，允许怪物提供原枪械抗性和视差红束的引力例外。空气枪在实体或城池护盾的原半格步登记并驱动风波。普通直射、音枪与飞行弹共用逐步磁吸选点和脚眼中点朝向。视差按已登记目标选用专用击退规则。枪械粒子跟随各步实际位置。额外伤害允许射手离线，沿用目标自身的生命和结算入口。 依据 `selectedGun()` 和存活参战状态，更新两版冲锋枪及其回音的临时移速。枪击命中由 `deliver()`／`touchContactTarget()` 按已登记的 `HitFeedbackRoute` 选择旧服公共或专用路径；普通目标默认公共路由，开火声仍由 `GunPresentation.report()` 按枪械表播放，`recordCombatHit()` 仅统计准确率与爆头，金币仍在目标奖励路径独立结算。 | 管理员清怪只选择带 `zb.pl.debug_clear_mob` 的受管敌人目标，使用高伤害的非枪械 Bonus 走原目标回调，并在回调注销目标后重扫，确保解锁后的随从也能清理。 柜内枪标记补满后，取回时按取枪者当前弹量上限填满弹匣和备弹。调度悖论的发射、缓冲生命周期、F／Q 和梦境武器面板，并按收纳状态过滤命中、向回合提供原地图锚点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/DebugTargetClear.java` | 对可能在回调内注销目标的清理操作先复制集合快照，再逐个按资格谓词分派，避免并发修改注册表。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/DebugTargetClearTest.java` | 验证清理过程中目标注销时快照分派不丢失后续有效目标，并跳过资格不符对象。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/debug/KitModule.java` | 将玩家物品、效果、经验及枪械内部状态编码为命名套装；恢复时刷新 Perk 后重建枪械，完整保留蓝图随机值、轨迹粒子及击发音。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/debug/KitStore.java` | 以玩家 UUID 和套装名为主键保存 SQLite JSON；提供列表、改名、删除及安全名称校验。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/debug/KitStoreTest.java` | 检查 SQLite 套装跨实例持久化、玩家隔离、名称校验及基础 CRUD。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/BlueprintRollTest.java` | 蓝图属性门槛、颜色、散射、轨迹及保存套装所需完整滚动状态往返验证。 |
| `Resourse Pack/assets/minecraft/lang/zh_cn.json` | 加入 `/kit` 相关玩家反馈的中文资源。 |
| `Resourse Pack/assets/minecraft/lang/en_us.json` | 加入 `/kit` 相关玩家反馈的英文资源。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/damage_type/dropship_tnt.json` | 超级大炸弹的原版客户端受击来源。 |
| `Mods/Zombies/pl/src/main/resources/data/minecraft/tags/damage_type/bypasses_armor.json` | 超级大炸弹绕过护甲。 |
| `Mods/Zombies/pl/src/main/resources/data/minecraft/tags/damage_type/bypasses_cooldown.json` | 超级大炸弹无需等待普通受击间隔。 |
| `Mods/Zombies/pl/src/main/resources/data/minecraft/tags/damage_type/bypasses_enchantments.json` | 超级大炸弹绕过附魔减伤。 |
| `Mods/Zombies/pl/src/main/resources/data/minecraft/tags/damage_type/bypasses_resistance.json` | 超级大炸弹绕过抗性效果。 |
| `Mods/Zombies/pl/src/main/resources/data/minecraft/tags/damage_type/no_knockback.json` | 超级大炸弹没有伤害击退。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/tags/block/gun_penetrable.json` | 从旧服核对的可穿射方块标签。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/MatchActionBar.java` | 对局动作栏按救援、枪械状态、枪械读数、窗口和商店的顺序逐刻提交及发送。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/MatchNotices.java` | 等待、倒计时和回合的原题字及音效，救援刷新短标题。R20 按原标题后接副标题的顺序发送放电提醒。集中构造 R40 两种转场的原字形与颜色，并维持核弹、核子苦力怕及共鸣共用的白屏优先级。两类白屏各有原持续时间。 拉姆达和场地核弹共用激光预警字形，分别显示 40 和 100 拍。另绘制巨型岩浆怪的保护色屏。掉落标题、R40 撤离提示和终端进度副标题均尊重原色屏。`directTitle()` 供日蚀、陨石和炸弹按原顺序更新标题并保留保护时钟。胜败结算清理闪屏并按原 0／2000／0 时长、标题及副标题顺序发送。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/AttributePanel.java` | 管理准备区倍率显示和按钮。应用录像相对坐标、原色表和透明度，两项倍率偏离标准时显示底部警告。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/MatchSidebar.java` | 等待与游戏计分板行、日期、每拍成员与金币更新及每秒对局时钟。独立候场行只显示当前人数。胜利清场后刷新剩余敌人数。参战者一行明确将姓名和分隔符设白色、余额设金色，并保留原千位分隔。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/presentation/MatchSidebarTest.java` | 测试 | 检查最终参与者文本组件中的白色姓名／分隔符、金币色余额、翻译键和千位分隔内容 | Gradle `test` | `MatchSidebar.participantLine()`、`Text` 样式 | 修改计分板成员行时同步 |

## 验证

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/test/java/zb/pl/instance/InstanceRegistryTest.java` | 校验栈顺序、并发、失败回滚、复制与运行锁。 |
| `Mods/Zombies/lib/src/test/java/zb/lib/instance/InstanceRuntimeTest.java` | 校验独立启动标志、房间重启身份、目录互斥、启动失败释放锁，以及管理房间对启动参数的要求。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/lifecycle/MatchLifecycleTest.java` | 校验准入上限、手动开局、120 秒、20 秒、归队旁观、暂停和恢复。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/economy/MatchEconomyTest.java` | 校验消费、重连保值和发放限制。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/round/WaveSpawnersTest.java` | 32 格范围、局部重用、重复门户坐标、激光点和巨人每波一次校验。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/round/WaveCatalogTest.java` | 校验回合总数、R1 时序、R32 六波陨星的数量与出生点、核弹的三个入口、观察之眼的零数量单次投放、拉姆达的九个投放波次及 R70 第 0 波倒计时。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/GunMagazineTest.java` | 校验开火减少总弹量和弹匣、普通和零拍装填，及铜枪氧化后回音弹匣独立、备弹仍共享。 |
| `Mods/Zombies/pl/src/test/smoke/opening.cjs` | 四个本机普通权限协议客户端以 20 TPS 自然开局，核对每回合实际刷怪数。目标回合 10 的流程包含原版移动、付费墙购、补弹和 15 声定位开门提示。 |
| `Mods/Zombies/pl/src/test/smoke/connection.cjs` | 用 Minecraft 1.21.8 协议测试等待、参战、旁观、护甲机、救援和加速回合。`--firelord` 检查 R40 开场，`--mixed-golems` 核对 R16 与 R19 并发魔像和单独清理。`--rescue-details` 验证左/右键点击救援、潜行救援覆盖并重置倒计时、停止潜行后的流血计时、区域与模型倒计时、武器动作栏优先级、救援者倒地后点击救援继续、全员倒地时不提前结算、救援链、死亡提示。协议烟测不替代真人客户端的同皮肤模型与视角视觉验收。`--idle-rejoin` 检查独立房最后一名参战者退出后败局结算、再次加入时进入新候场。`--waiting-edge` 用本机测试操作员将等待成员移过原边界，检查重叠交界和离开通知；`--kit` 需让首名测试玩家拥有管理员权限，实战执行命名套装保存、列表、改名、载入和删除；除 starter pistol 弹量往返外，还从 `/menu gun blueprint` 生成真实随机蓝图，断言武器统计 Lore 与物品数据，开火确认扣弹和随机声音，再清空该槽、载入套装并核对属性展示与备弹恢复、随机声音/音调相同且粒子轨迹仍发出；正式设置下的所有在线成员收到高级指令不计成绩提示，作弊局只在开局显示一次理由。`--debug-clear` 需让首名测试玩家拥有管理员权限，在第一波执行 `/menu clear`，断言四个首波敌人经删除回调消失、当前回合仍保持 R1 且没有调用跳回合路径；`--debug-clear-firelord` 配合 `--firelord`/`--through 40`，以管理员调试跳转直接进入 R40 并在首领开场执行清理，断言 Firelord 消失、R40 只出现一次，并跨过被原返回幕保留的 R41 标题进入 R42；锁血阶段的强制结束由 `FirelordVitalsTest` 单测覆盖。等待、直接旁观和活跃对局重连断言客户端实际到达原坐标。练习靶及两行浮字核对出生点，直向右键发射核对靶的受击包。加速过波次再检查参战者在回合边界的复活坐标。旁观测试等五路客户端收到通知后核对各一条。首波按原窗口中心与偏移核对。`--shops` 核对原补弹机、护甲机、升级机及核心门的交互位置和拒绝响应，并验证升级机、核心门的一次双包点击各只反馈一次。 `--map-reset` 检查同进程两局和倒计时后开场的复位；比对整片湖底、完整逃亡门、主厅楼层及全部窗板，并核对方块实体的 NBT（忽略 End Gateway 正常递增的 Age）、空幸运箱库存，以及实体清场／十处固定商店重新装配。全地图块状态与 block-entity 对照使用仅在隔离服务加入的临时审计 Mod；不进正式包。兼容普通子服与单服务器各自的候场加入提示键。`--shops` 检查实体机器、连续购甲、双箱方块和权限。`--showcase` 检查 Monhan 的放置声音及柜内枪的两条补满路径。`--music-health` 检查 R23 下界怪原生血量及实际枪伤后的变化、R30 守卫者 10,000 和 R40 火焰领主 5,000 的服务端属性数据，以及 R30／R40／R70 曲名和作者。`--rescue-details` 同时检查假人资料、睡眠姿势及视角锁定。 |

本机 `escape-parity/run.py` 配合 `src/NativeEscapeQa.java` 和 `src/NativeEscapeClient.java` 驱动 R40 四条逃亡路线，`fixture.gradle` 引入 0% 外来承伤的共享测试源码。复跑入口及保留证据见 [R40 四条逃亡路线复测](PARITY.md#r40-四条逃亡路线复测)。

## 服务器和导入工具

| 路径 | 职责 |
| --- | --- |
| `Server/PL/room.cmd` | 从模板插件 JAR 调用 Java 房间工具。 |
| `Server/PL/template/fabric-server-launch.jar` | 和大厅同版的 Fabric 1.21.8 启动器。 |
| `Server/PL/template/eula.txt` | 使用本机测试服务已有的 EULA 配置。 |
| `Server/PL/PL-standalone.zip` | `packageStandalonePl` 生成的单服包；含 Java/Fabric 启动器、Fabric API、`zombies-lib.jar`、`zombies-pl.jar`、AttributeFix/Prickle 服务器运行依赖、其扩展生命／攻击属性的服务器配置、原 PL 地图、资源包和独立服进服下发组件。默认 `cheats=true`、`manual-start=true`、`max-players=2114`，等待不自动超时、候场仅显示人数。远程客户端无需安装 AttributeFix/Prickle 才能加入和完成服务端战斗；若需 NEAT 在客户端使用正确的 >1,024 最大生命分母，可自行安装匹配版本。当前构建和运行证据见 `ACCEPTANCE.md`。 |
| `Mods/Zombies/pl/standalone/README.txt` | 单服包的 Java 21、首次下载、客户端资源包、服务端属性依赖、人数上限、管理员权限、手动 `/start` 与数据备份说明。 |
| `Mods/Zombies/pl/standalone/zombies-standalone.txt` | 独立服标志与默认选项：`room-name=PL #1`、`cheats=true`、`manual-start=true`；由 `StandaloneRoom` 读取。 |
| `Mods/Zombies/pl/standalone/start.cmd` | Windows 一键启动脚本，调用当前目录的 `server.jar`，使用 `JAVA_HOME` 的 Java 21。 |
| `Mods/Zombies/pl/standalone/mods/polymer-bundled-0.13.13+1.21.8.jar` | 保持原样的第三方 Polymer AutoHost，仅打入独立服 `mods/`；`verifyStandalonePackHosting` 验 SHA-512。 |
| `Mods/Zombies/pl/standalone/config/polymer/auto-host.json` | 启用进服下发、指定资源包必需、直连共用游戏端口；经代理可配置可达的 `settings.forced_address`。 |
| `Mods/Zombies/pl/standalone/config/polymer/resource-pack.json` | 以根 `resources.zip` 为输入；服务端启动生成 `polymer/resource_pack.zip`，不用手动修改输出。 |
| `Mods/Zombies/pl/standalone/THIRD-PARTY.txt` | 记录随包第三方组件的版本、许可、对应原始源码及校验值。 |
| `Server/PL/template/server.properties` | 本机绑定、正版验证、难度、视距和旁观者总容量。 |
| `Server/PL/template/mods/fabric-api-0.136.1+1.21.8.jar` | 和大厅同版的公共 Fabric API。 |
| `Server/PL/template/mods/zombies-lib.jar` | `deployPl` 部署的共用支持库。 |
| `Server/PL/template/mods/zombies-pl.jar` | `deployPl` 部署的 PL 专属游戏逻辑模块。 |
| `Server/PL/template/mods/attributefix-fabric-1.21.8-21.8.2.jar` | 共用服务器范围扩展依赖；`zombies-lib` 在 Lobby/PL 声明并加载它，允许 `MAX_HEALTH`、`ATTACK_DAMAGE` 超过原版范围。二进制原件和 SHA-512 见 `Mods/Zombies/runtime/`。 |
| `Server/PL/template/mods/prickle-fabric-1.21.8-21.8.2.jar` | AttributeFix 的必须服务器依赖；和 AttributeFix 一起由 `deployPl` 部署及创建／启动房间时同步。 |
| `Server/PL/template/config/attributefix/minecraft/max_health.json` | AttributeFix 服务器配置：`modify_range=true`，将 `minecraft:max_health` 最大值扩展为 1,000,000；源码配置为 `Mods/Zombies/runtime/config/attributefix/minecraft/max_health.json`。 |
| `Server/PL/template/config/attributefix/minecraft/attack_damage.json` | AttributeFix 服务器配置：`modify_range=true`，将 `minecraft:attack_damage` 最大值扩展为 1,000,000；源码配置为 `Mods/Zombies/runtime/config/attributefix/minecraft/attack_damage.json`。 |
| `Server/PL/template/resources.zip` | `deployPl` 生成的共享客户端资源包，包含 R40 转场字形、PL 场地贴图及模型、兼容 1.21.8 的世界标签与转场渲染及中英文夜视／其他粒子设置反馈文案；含超级大炸弹及岩浆怪中英文译名、预警和商店动作栏提示，以及消散余烬公告。含四个原细臂皮肤分支的父模型引用、额外生命值购买进度、倍率面板、独立房人数和成绩排除的中英文提示。大厅复制同一 ZIP。 |
| `Server/PL/template/world/level.dat` | 原世界生成配置、PL 世界坐标和游戏规则。 |
| `Server/PL/template/world/region/r.0.0.mca` | 旧 PL 场地的 155 个区块，含核心 6a 门模板东缘。 |
| `Server/PL/tools/sqlite-jdbc.jar` | `deployPl` 复制的独立房间命令 SQLite 运行库。 |
| `Server/tools/import-pl-world.py` | 读取旧地图、保持原坐标及有效方块，输出干净模板。 |
| `Server/tools/export-pl-waves.py` | 从指定旧函数提取波次 JSON，修正 R32 陨星投放的原字段笔误。也可从配套怪物定义提取传送门的速度范围。 |
| `Server/tools/export-pl-firelord-clips.py` | 提取火焰领主原粒子位置及方向、显示模型变换、陨石路径和援军路径。 |
| `Server/tools/export-pl-escape.py` | 导出 12 扇门、58 个终端或拉杆、109 个追逐点和机关配置。按原版命令规则居中整数 X／Z，保留小数坐标，将两条路径末点覆盖到同一终点房间中央。 |

`Server/PL/instances.sqlite` 由首次执行 `room.cmd` 创建。实际 `Server/PL/instances/<房间 UUID>/` 在用户创建本地房间时生成。当前实现的联机测试使用系统临时目录。

## 共用资源包

| 文件 | 职责 |
| --- | --- |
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

| 路径 | 职责 |
| --- | --- |
| `Resourse Pack/assets/minecraft/lang/zh_cn.json` | 中文候场、开局、旁观、装备、枪械、窗户、敌人及复活动作栏文本键，含独立房人数、原倍率面板和简短的成绩排除提示。含夜视和其他粒子设置变更提示及 R20 强力放电文本。保留原 TNT、超级大炸弹、下界炸弹和四种元素炸弹的名称。同时保留岩浆怪名称、巨型岩浆怪预警和额外生命值购买进度键 `zb.shop.tellraw.11`。 聊天预警 `zb.zombie.dropship.tellraw.0` 按旧录像同期资源包恢复。 |
| `Resourse Pack/assets/minecraft/lang/en_us.json` | 同一范围的英文文本键，含独立房人数、原倍率面板和简短的成绩排除提示。含夜视和其他粒子设置变更提示及 R20 强力放电文本。保留原 TNT、超级大炸弹、下界炸弹和四种元素炸弹的名称。同时保留岩浆怪名称、巨型岩浆怪预警和额外生命值购买进度键 `zb.shop.tellraw.11`。 聊天预警 `zb.zombie.dropship.tellraw.0` 按旧录像同期资源包恢复。 |
| `Resourse Pack/assets/custom/items/lightning_circle.json` | 终极紊乱僵尸强力放电圈的原物品模型入口。 |
| `Resourse Pack/assets/custom/models/item/lightning_circle.json` | 强力放电圈的原十六段模型。 |
| `Resourse Pack/assets/custom/textures/item/lightning_circle.png` | 强力放电圈的原贴图。 |
| `Resourse Pack/assets/custom/items/tools/knife.json` | 选中与按键条件选择两种小刀姿势。 |
| `Resourse Pack/assets/custom/models/item/tools/knife0.json` | 原小刀常态模型。 |
| `Resourse Pack/assets/custom/models/item/tools/knife1.json` | 原小刀按使用键的模型。 |

## 救援、结算和前期怪物扩展

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/MapHazardDamage.java` | 原版伤害入口与拍首汇总：按提交类型／攻击者保存显示归因，接受的差额按玩家合并并交 MatchModule。超级大炸弹走独立伤害类型。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/PlayerMotion.java` | 同步镜头方向，提供保留速度的脱液、移动确认、追加冲量、岩浆战斗弹起前的下落复位、单轴竖直速度、相对移位、门户和桥边回推及涨潮台抬升入口。`Launches` 合并同拍的发射向量，由同一入口在下一拍向客户端追加。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/AuthoredLaunch.java` | 用旧发射函数的整数强度、爆炸衰减和朝向重建合计速度。运行时只计算向量。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/player/AuthoredLaunchTest.java` | 用旧联机记录校验四组击退合计速度、零向量的最末次发射取整及纯竖直岩浆弹出的两次合计冲量。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/PlayerRecovery.java` | 致命伤切入倒地、保存与恢复装备、落座、区域提示、玩家救援和死亡转换；参战时设原脚本的零燃烧时长，退潮期间同步下移倒地座位和显示。超级大炸弹可消费一次复活受击保护。点击救援在救援者倒地后继续计时；`hasPendingRescue()` 供全员倒地保护检查。同一红色核心区域组件用于倒地聊天与副标题。 倒地独立碰撞箱交给救援路径，睡眠假人由 `SleepingPlayer` 下发，视角锁在原倒地点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/SleepingPlayer.java` | 下发独立 UUID、玩家资料、皮肤外层和睡眠姿势，按观看距离发出或销毁假人。默认皮肤沿用原档 UUID 的哈希选择。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/DownedCamera.java` | 倒地视角锁定、解锁和查询接口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DownedCameraMixin.java` | 倒地期间将旁观摄像机固定到恢复锚点，复活时释放。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DownedSpectatorTeleportMixin.java` | 倒地摄像机锁定期间拦截客户端的旁观传送。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/presentation/SleepingPlayerTest.java` | 核对假人的独立 UUID、玩家名、完整签名纹理属性和原版默认皮肤使用的 UUID 哈希。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/shop/lucky/LuckyPrizesTest.java` | 核对四季各自只加入一把当季枪且展示模型与实际装备一致。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/RecoveryTimer.java` | 倒地与救援分支计时，按被救者冷却决定持续时长，按整数截断显示十分之一秒。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/NameMarker.java` | 隐形盔甲架标签和坐标锚点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DisplayItem.java` | 设置显示实体物品和显示位置类型。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DisplayTransform.java` | 应用矩阵、动画与位移插值和独立显示视距。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/MarkerArmorStand.java` | 设置盔甲架标记和小体积。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/MatchResultDisplay.java` | 发送原胜败音效、标题和统计文本。胜利音源为 MASTER，失利为 AMBIENT。结算标题清除正在播放的闪屏。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/result/CompletedMatch.java` | 本地不可变完局快照。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/result/LocalResults.java` | SQLite 版本、结果写入、防重复和读取。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobSpec.java` | 实验室前段与通用巨人的编号与强度参数，health 以旧服 `zombie.health` 十分之一生命值记载。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobSkills.java` | 自动机血线、引信与死亡、研究员停顿、充能僵尸成长和紊乱静电、普通巨人近挥和基本投弹蓄力。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/structure/paradox_dream_room.nbt` | 现役结构 `weapon:paradox/dream_room`，第一次收纳时由 `ParadoxDreams` 在玩家的独立场地放置。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/structure/closed_core.nbt` | 原 `map:area/lab/core_door/closed` 结构，开局放置。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/recovery_swing.json` | 原摆动动画的 71 帧，`export-pl-recovery-rig.py` 生成。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/RegenerationClock.java` | 常温与高温规则下普通和快速恢复的计时。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/player/RegenerationClockTest.java` | 检查高温保留快速恢复、切换增益后收紧计时及冷却间隔。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/player/RecoveryTimerTest.java` | 普通及快速救援计时、冷却期间的再次救援、原小数截断及中断复原。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/result/LocalResultsTest.java` | 本地 SQLite 写入、重开、判重与冲突。 |
| `Server/tools/export-pl-recovery-rig.py` | 从旧服读取原 Swing 的逐帧变换。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/head.json` | 原皮肤头部物品模型索引。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/right_arm.json` | 原右臂物品模型索引和瘦臂切换。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/left_arm.json` | 原左臂物品模型索引和瘦臂切换。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/right_leg.json` | 原右腿物品模型索引。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/left_leg.json` | 原左腿物品模型索引。 |
| `Resourse Pack/assets/animated_java/items/blueprint/player_display/torso.json` | 原身体物品模型索引。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/head.json` | 原头部几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/right_arm.json` | 原标准右臂几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/left_arm.json` | 原标准左臂几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/right_leg.json` | 原右腿几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/left_leg.json` | 原左腿几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/torso.json` | 原身体几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/right_arm.json` | 原细臂右臂几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/left_arm.json` | 原细臂左臂几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/head.json` | 原细臂皮肤头部分支，继承原头部几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/torso.json` | 原细臂皮肤身体分支，继承原身体几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/left_leg.json` | 原细臂皮肤左腿分支，继承原左腿几何。 |
| `Resourse Pack/assets/animated_java/models/blueprint/player_display/slim/right_leg.json` | 原细臂皮肤右腿分支，继承原右腿几何。 |

## 前期交易、掉落和第 10 回合

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/equipment/ArmorGrade.java` | 七次护甲升级的来源数据。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/equipment/ArmorModule.java` | 按 UUID 记录护甲并装备对应物品。保留原材质、原护甲名、隐藏的缚魂诅咒、无装备声音与可见护甲属性，关闭原版受击耐久消耗。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/CoreDoor.java` | 开局核心门交互、两面标签、消费、两次降价、封门和门统计。 `reset()` 恢复门的原结构并移除局内交互，`start()` 重建锁价及标签。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/PortalStage.java` | 重放第 10 回合传送门逐层开启，共用 `ArenaSound` 从原方块中心播放开门与巨人预警。提供六个传送门刷怪源位置，发出单只与群体爆炸恶魂预警及巨型岩浆怪的回合提示。沿用桥边与门户的五个回推区域。传送门、巨人、熔岩与激光区出生点返回原标记的方块中心。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/InteractionBounds.java` | 设置门的原交互长宽和高度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/InventoryLockMixin.java` | 候场及正常参战限制挪动和丢弃装备；创造模式拦下 PL 枪械的快捷键／创造物品栏丢弃及覆盖，普通创造物品不受影响。Q／F 仍先进入地图装备技能。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobEntityHooks.java` | `LivingEntity` 的窄型混入接口；只在已登记枪械目标的实际命中回调期间抑制原版附带击退，不含生命或承伤缩放。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/MobHealthMixin.java` | 通过 `MobEntityHooks` 限定于枪击回调抑制原生推力，并将生物对玩家的目标选择交给当前地图判定；不再修改 `LivingEntity.damage()` 的伤害数值。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/PlayerHealthMixin.java` | 接入 PlayerEntity.applyDamage，在原版受击窗口接受差额后交给 MatchModule／MapHazardDamage；不重复使用旧的提前减伤与原版护甲公式。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/PlayerTeleportState.java` | 读取原版待确认的移动位置与确认号，防止迟来的弹出覆盖其它传送。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/ChaosGolem.java` | 每只紊乱魔像的原始门户出场坐标、分立状态、护甲、步态、受击与血条、42 拍死亡动画、原生跳跃与落地波、左手定位近挥、震荡波起招、六次导弹发射及自身部件清理。命中消费外壳头部采样，使用共享伤害阶段并向中和子弹提供实时血量。死亡独立推进，击杀归给在线射手。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 可命中本体使用 `zb.pl.debug_clear_mob` 标记，确保管理员清怪走原首领死亡动画。 自然击杀在 42 刻结束前仍占本轮计数；跳关先解除计数并取消旧导弹，保留死亡动画。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/GolemGroundWave.java` | 魔像砸地预警和 40 个直线落点，出场落地波 16 个方向、十圈采样及各自的声画和承伤。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/GolemMissile.java` | 魔像导弹的红色显示、初始仰角、分段运动、声画档位及拍初命中和墙面采样。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/boss/GolemMissileTest.java` | 核对先移动后变更仰角、准星参考点、近处提前追踪及第 26 拍起固定朝向。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/powerup/Powerup.java` | 加成名称、表现物和持续时间。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/powerup/PowerupModule.java` | 怪物普通和短时掉落的支撑方块探测、拾取、浮字闪烁、持续时间、计时栏与效果。 弹药满载同时触发所携枪械和展示柜的补弹入口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/powerup/PowerupSchedule.java` | 读取每局加成表和波次分配概率。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/animation/AnimationClips.java` | 把原分镜数据读取为 Java 变换。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/animation/DisplayRig.java` | 驱动整组原版物品展示实体。支持幸运箱从指定帧开始播放动画。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/ArmorShop.java` | 原盔甲机互动点、周边显示和三行购买菜单。 购买一档后在同一窗口显示下一档。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/WallShops.java` | 开局四把墙购枪、补弹机和 R40 两处核心商店的摆放、交易及三格动作栏提示。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/MeleeCombat.java` | 小刀及击打棍的输入合并、原近战探点、短暂攻击间隔和统一命中提交。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/KnifeModule.java` | 小刀及带原附魔外观的强化物品、十拍格挡、减速及攻击属性抑制。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/chaos_golem.json` | 魔像八段动画的 368 帧原值。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/powerups.json` | PL 的随机波次掉落表。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/body.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/head.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/left_arm_bottom.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/left_arm_top.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/left_leg.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/right_arm_bottom.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/right_arm_top.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem/right_leg.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/body.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/head.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/left_arm_bottom.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/left_arm_top.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/left_leg.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/right_arm_bottom.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/right_arm_top.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/chaos_golem_damage/right_leg.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/body.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/head.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/left_arm_bottom.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/left_arm_top.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/left_leg.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/right_arm_bottom.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/right_arm_top.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem/right_leg.json` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/body.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/head.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/left_arm_bottom.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/left_arm_top.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/left_leg.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/right_arm_bottom.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/right_arm_top.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/chaos_golem_damage/right_leg.json` | 魔像的受击变体模型或贴图。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/chaos_golem/chaos_golem.png` | 魔像的常态模型或贴图。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/chaos_golem_damage/chaos_golem.png` | 魔像的受击变体模型或贴图。 |
| `Server/tools/export-pl-chaos-golem.py` | 从授权旧档读取魔像八段动画。 |
| `Server/tools/export-pl-powerups.py` | 分别导出 PL 波次掉落表和共享加成头部纹理。 |

## 下界阶段与守卫者

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/ArenaTerrain.java` | 在原地图读取并缓存方块和方块实体模板；`authoredFloor*()` 跳过邻接修形以保持原克隆墙块等态，普通 `floor()` 用于复位。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/LabLava.java` | R30／R40 的真实岩浆方块取样、脱液确认、战斗中重置下落速度并使用原合计冲量、核心逃亡的固定竖直弹出、伤害序列、冷却及守卫者洞察之眼的近期接触查询。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/LabLavaTest.java` | 校验真实岩浆的 3／10 tick 独立窗口、伤害表、随机后段和第 100 tick 清除连续判定。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/LabFloor.java` | 下界各阶段地板模板、R31 五帧、玩家与怪物触发节拍、绯红／诡异／灰烬／灵魂效果、R40 四角及木板检测、32 个火圈方向和粒子档位。接触交 MatchModule 结算。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianShields.java` | 中和护盾提示、逐观察者粒子、受击反馈和反伤。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianLasers.java` | 两名首领的蓄力、绯红反射、迷离光束曲线、伤害、破台和尾段的原角度、循环及首采样点规则。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianTravel.java` | 两名守卫者的游动、横移、下潜换位、粒子、声音和沿路破台。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/PairedGuardianPlan.java` | 双守卫者两段的共享行动顺序、上浮和移动后的等待、召满备选。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/PairedGuardianPlanTest.java` | 验证首次上浮后的 20 拍等待、双方位移、飞弹备选及锁血后的行动收尾。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianInterplay.java` | 两名守卫者间距决定的护甲和头顶状态标签。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianEncounter.java` | R30 守卫者阶段、物件生命周期、波次同步和结算。定时下发开幕标题、平台轮廓、双守卫者的入场声画与相克提示。护盾先拦截，主体以中和免疫登记，并在开放承伤时调用共享头部采样和枪伤计算。驱动熔岩海喷焰、洞察之眼及同阶段背景雷光、冲击波、吸引环、飞弹、悬浮和暮光守卫者，并协调涨潮的提示、声音和回调。第二次退潮和第一次涨潮完成时通过通用掉落接口在平台上生成补弹。对主体登记原枪械免推。双守卫者主体沿用原浮空分类，不获得极光浮空加伤。共用 `CombatFeedback.hurt()`，将无普通受击动画的伤害与首领技能状态更新分开。目标死亡及退场独立于射手连接。 `restoreLake()` 转交原湖底复位。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/CrimsonMissiles.java` | 三轮飞弹的扇形发射、青色玻璃弹体、命中、穿透、音效和收尾。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/CrimsonMissilesTest.java` | 校验发射拍、三轮扇角、阶段出膛高度和瞄准角度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/CrimsonShockwave.java` | R30 绯红守卫者冲击波，包含暗红警告、三轮释放、扩张显示、命中和清理。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/CrimsonShockwaveTest.java` | 覆盖内外半径、距离边界和随着波扩张形成的中心安全区。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianPulseVisuals.java` | 复用两种守卫者环的原蓄力、粒子、声音、提示及物品显示几何。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianRingBand.java` | 按内外距离、高度和选择顺序检查首个目标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/WarpedTwilight.java` | 八条暮光守卫者航线、召唤时序、横移、扫射和清理。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/WarpedTwilightTest.java` | 覆盖暮光发射时钟、坐标、移动方向和涨潮的有效重复召唤。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/WarpedEclipse.java` | R30 月蚀球起招、原版四个物品显示的旋转和尺寸、隐形核心、枪击接触结果与爆发。核心死亡独立推进，击杀和归属提示使用在线射手。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/EclipseFlames.java` | 月蚀球飞焰的目标、灵魂火焰显示、飞行、伤害及到期清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/WarpedLabyrinth.java` | 三枚迷团核的飞行、原发光头颅、共用枪击接触结果的受击联动、触底冲击和击破碎片。核心死亡独立推进，击杀和归属提示使用在线射手。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/WarpedSkillCore.java` | 月蚀球和迷团核共用的隐形命中体、血条、共用头部采样与枪伤调用及登记清理。登记实时血量，允许中和追加，沿用原分类而不获得极光浮空加伤。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianAim.java` | 迷离守卫者投射物使用的相对坐标和瞄准运算。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/GuardianAimTest.java` | 核对水平朝向、各相对轴方向以及升高目标的角度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/WarpedAttract.java` | 诡异守卫者三次释放、环收缩、激活范围及下一拍拉力队列。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/WarpedAttractTest.java` | 核对最初隐藏、收缩半径、结束拍和正向、斜向拉力。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianEye.java` | R30 下界洞察之眼的原模型、方块中心、出场和消失效果、旋转、原版转角的逐玩家光束及灰烬子弹增伤。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/GuardianEyeTest.java` | 覆盖眼模型和背景闪电的位置、从眼原点瞄准脚底、举高 1.5 格后的半格追踪及第 51 个采样点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianFighter.java` | 两名守卫者的血量、上浮、下沉、攻击与阈值。以 Java 维护原每拍上升 0.1 格的坐标，确保固定的出水时点。将两种环、飞弹、月蚀球与迷团核交给各自技能模块推进。 | 可命中首领使用 `zb.pl.debug_clear_mob` 标记供局内清怪识别。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/GuardianTerrain.java` | R30 熔岩底层、平台几何及原 25 个喷焰候选点。开幕复位底层和上层模板，并让门户旁的观察者按原版进场状态复位。维护落脚点轨迹、迷团核破台、开场平台标记和涨退潮地形。 `restoreLake()` 随整局复位和 R30 收尾恢复实验室下方原湖底。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/SuspenseGuardians.java` | 绯红守卫者召唤的敌人、骷髅飞行、光束、可见攻击目标、共享头部采样及枪伤调用、回血和死亡。命中后通过共享的普通受击封包判断发送。个人击杀、回血和对应提示检查射手连接。 | 召唤的可命中守卫者标记为 `zb.pl.debug_clear_mob`，清怪仍走其原死亡与碎片清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/SuspenseFragments.java` | 悬浮守卫者、月蚀球和迷团核的碎片、碰撞、粒子及落脚点。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/LavaSeaMusic.java` | 熔岩海起播时的曲名、作者、停止、世界时钟循环和重连。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/LavaSeaPlumes.java` | R30 原五段喷焰的方块中心、高度、散布、角度、45 帧粒子轨迹和可见档位。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/LavaSeaPlumesTest.java` | 喷焰时钟在战斗与过渡中的推进、五段方块原点、高度和原弧线的首中尾点。 |
| `Resourse Pack/assets/custom/items/crimson_circle.json` | 绑定绯红守卫者的冲击波物品模型。 |
| `Resourse Pack/assets/custom/models/item/crimson_circle.json` | 原十六边环几何与贴图绑定。移除了原包中缺失的父模型引用。 |
| `Resourse Pack/assets/custom/textures/item/crimson_circle.png` | 原绯红冲击波贴图。 |
| `Resourse Pack/assets/custom/items/warped_circle.json` | 绑定诡异守卫者的吸引环模型。 |
| `Resourse Pack/assets/custom/models/item/warped_circle.json` | 原十六边吸引环几何与贴图绑定。移除了原包中缺失的父模型引用。 |
| `Resourse Pack/assets/custom/textures/item/warped_circle.png` | 原诡异吸引环贴图。 |
| `Resourse Pack/assets/minecraft/lang/en_us.json`、`Resourse Pack/assets/minecraft/lang/zh_cn.json` | R30 绯红冲击波、诡异吸引、悬浮及暮光守卫者、月蚀球、迷团核的原聊天警告、标题提示、敌人名称、融毁及退潮提示、移动破坏提醒、首领激光标题、中和护盾提示和两种合招护甲状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/LavaRecession.java` | 两次退潮的台面、液面、各层触发倒地移动的时点、援兵和动态结束时间。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/RecedingGuardians.java` | 退潮的融毁守卫者、悬浮守卫者、原半格光束、清台与高处伤害。出生从 `PortalStage.magmaPoints()` 直接取 X/Z 中心并设置批次高度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/guardian/LavaTransition.java` | 涨潮搭台三拍、四层岩浆、抬升玩家及阶段回调。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/guardian/LavaTransitionTest.java` | 覆盖两次涨潮共四轮的平台与岩浆时序、双点阵、重复抽选和抬升的单侧边界。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/temperature/HeatModel.java` | 温度定点累加、档位以及枪伤和回血参数。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/temperature/TemperatureDisplay.java` | 原墙面温度模型及五层数码文字。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/temperature/TemperatureModule.java` | 温度伤害、计分板数据、净化与可点击帮助。R21–R40 每回合重建墙面显示，R21 第 1 波再次重建并发送原声和提示。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DisplayBlock.java` | 设置方块显示载体内容。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/DisplayText.java` | 设置原版文字显示属性。倍率面板用 `zb$opacity(byte)` 还原录像透明度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/AircraftCombat.java` | 驱逐和影逝的导航、技能时钟、轮廓及主体坠毁。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/AircraftMissiles.java` | 驱逐紫晶和影逝导弹的推进、判碰、分档效果与爆炸。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/RemainsBombEffects.java` | 遗迹炸弹的头部模型、四种元素轨迹、落地、警示、爆炸、拆弹和印记。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/BomberCharges.java` | 投弹、爆裂、遗迹投弹怪与 R20 瞄准、散投和死亡炸弹的房间级飞行、落地、拆弹和爆炸。向观察之眼提交可攻击的已落地炸弹数量。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 已落地炸弹标记为管理员清怪目标，菜单清理触发原拆弹回调而非直接删除载体。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/DropshipFlight.java` | 爆炸恶魂循原航点巡航、进场雷击、悬停、脱钩、常规离场与击落演出。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/DropshipPayloads.java` | 超级大炸弹显示、吊挂与脱钩、爆炸声画、盲目、减速及受击提交。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MagmaGrowth.java` | 普通岩浆怪的原缩放与体型动画、场地约束、生命增长和死亡效果。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/Omegagma.java` | 巨型岩浆怪的受击退阶、视线、耐受临界、爆炸和死亡演出。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/WaveMobNavigation.java` | 普通与下界波次实体的原追踪范围、队伍碰撞规则及成员清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/WarpedTeleporter.java` | 迷离传送使的充能、受击传送、岩浆落点、动量与粒子分档。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherFlames.java` | 绯红及迷离火焰僵尸的脚边特效、火焰主体循环、魂火四片显示、受击声画和死亡范围。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherRangedAttacks.java` | 两种射手与两种守卫者僵尸的导航目标、施放、分档粒子、半格弹道、光束和伤害归因。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherArrows.java` | 灰烬射手三发散射、心灵射手弯曲弹道、半格采样、R40 护罩及原减益。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/SpiritGhast.java` | 堕落恶魂的隐身入场、悬浮、蓄力、火球小步进、护罩与爆炸、死亡近远声。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/AshMeteor.java` | 陨星寻路体、可射击的炽足兽、瞄准、斜向陨石、爆破与击退。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/ImpactRing.java` | 陨石、堕落恶魂、灰烬、灵魂和两种火焰共用的方向采样，也提供两种火焰主体的螺旋帧。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherSpirits.java` | 灰烬和灵魂主体粒子及受击和死亡效果、虚空吞噬者的范围伤害及三颗飞行头颅。复用 `ImpactRing` 的螺旋帧和环形方向。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/AshWizard.java` | 灰烬巫师的起段声画、三连发、导弹拐点与碰撞、死亡奥术爆炸及 R40 粒子档。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/LateNetherSkills.java` | 灰烬与灵魂敌人的陨石、飞行、精灵和投射物，接入灰烬巫师、两种射手、恶魂、陨星和灵魂的房间级状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherAppearance.java` | 下界波次敌人的类型、外观、护甲、装备和属性。火焰和魂火使用导航主体，魂火的可见模型由 `NetherFlames` 提供。岩浆怪原生体型变化时保留既有战斗属性。灰烬巫师和蒙汉信徒按各档选择手持武器，两档熔毁僵尸均持金剑。 通过 `ActorVisibility` 维持所管隐身主体的状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/BlazeFlight.java` | 普通与守卫者阶段烈焰人的定点飞行、朝向、攻击计时和原射击声。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherCombat.java` | 下界敌人的生命、共享伤害结算和掉落，提供已有掉落查询。为陨星启用独立寻路体，调度 `NetherFlames`、`NetherRangedAttacks` 和后期下界技能，负责主体与效果清理，接入共用追踪与碰撞规则，并推进爆炸恶魂、脱钩后的独立炸弹、两类岩浆怪与迷离传送使。直射和极光爆头读取原半格射线的头部采样，其余来源读取命中高度。致命伤可触发自灭僵尸的引信，起爆后从回合敌人列表清除。 特殊投弹和火焰类敌人登记原表的有符号枪械抗性。燃烧跳伤不额外发送本体的普通受击封包。允许在射手离线时结算余下伤害、死亡与掉落。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/AshSuicide.java` | 自灭僵尸的自然引信、50 拍倒计时、墨汁环、预警、灰烬元素和 3 格淘汰。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherProjectiles.java` | 登记与清理下界共用的方块显示，独立推进烈焰人的半格火焰弹。按 `WeaponBlocks.penetrable()` 在原拍查询地形，再结算截止时的玩家命中。原近似射手弹道已由 `NetherRangedAttacks` 接管。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NetherSpec.java` | 红、蓝、灰烬与灵魂阶段的实体编号、属性、原死亡动画及守卫者援军烈焰人的生命值。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaos.java` | R20 首领开场背景闪电、独立生命、阶段和技能调度，死亡声画和近战判伤。通过 `Charges` 调用房间的投弹入口，向 `CombatMobs` 提供中和免疫目标的实时血量。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaosElectric.java` | R20 静电、八向电击与三向远程电击，含粒子档、各拍命中、原版伤害来源和独立寿命。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaosTeleport.java` | R20 瞬移的选点、六拍动作、随机路径、画面和命中采样。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaosLaser.java` | R20 激光蓄力、后退、声音、四枚聚拢粒子和 11 段激光。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaosStorm.java` | 强力放电预警、受伤时缩圈、首领护甲和速度、原雷圈显示及后续雷击时序。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/UltimateChaosTnt.java` | R20 瞄准与散投的技能时钟、手持、发光和原半格预警。实际落地、爆炸和拆除由 `BomberCharges` 管理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/FloatingHealth.java` | 领主、守卫者及大型敌人的浮动生命条。R70 支持原向上取整、严格门槛、返场向下取整以及伤害和治疗的灰段。其他调用保留各自的门槛和时钟。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/presentation/FloatingHealthTest.java` | 校验泰坦和界蚀球的整数边界，以及起源首次出场和返场的红段不同取整规则。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/HeatModelTest.java` | 普通与首领回合的温度阈值、净化和累积。 |
| `Resourse Pack/assets/custom/items/suicide.json` | 原自爆敌人光圈的物品呈现。 |
| `Resourse Pack/assets/custom/lang/en_us.json` | Monhan 消息使用的英文名称。 |
| `Resourse Pack/assets/custom/lang/zh_cn.json` | Monhan 消息使用的名称。 |
| `Resourse Pack/assets/custom/models/item/suicide.json` | 原自爆光圈模型。 |
| `Resourse Pack/assets/custom/textures/item/suicide.png` | 原自爆光圈贴图。 |
| `Resourse Pack/assets/minecraft/font/default.json` | 温度、熔岩、终端、观察之眼、枪械读数与起源转场使用的原字形。 |
| `Resourse Pack/assets/minecraft/sounds.json` | PL 三场首领记录盘音源，压制 31 个 Minecraft 1.21.8 原版背景音乐事件。 |
| `Resourse Pack/assets/minecraft/sounds/custom/traversing_the_primordial_lava_sea_intro.ogg` | 熔岩海开场音轨。 |
| `Resourse Pack/assets/minecraft/sounds/custom/traversing_the_primordial_lava_sea_loop.ogg` | 熔岩海循环音轨。 |
| `Resourse Pack/assets/minecraft/textures/icon/fire.png` | 火焰字形纹理。 |
| `Resourse Pack/assets/minecraft/textures/fade/white.png` | 首领转场与净化等原白幕纹理。 |
| `Resourse Pack/assets/minecraft/textures/fade/black.png` | 核心终端和起源转场的黑幕。 |
| `Resourse Pack/assets/minecraft/textures/fade/red.png` | 核心终端的红幕。 |
| `Resourse Pack/assets/minecraft/textures/icon/water.png` | 核心终端水元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/ice.png` | 核心终端冰元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/electric.png` | 核心终端和武器说明的电元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/nature.png` | 核心终端自然元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/wind.png` | 核心终端风元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/neutral.png` | 核心终端普通元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/poison.png` | 核心终端毒元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/light.png` | 核心终端光元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/dark.png` | 核心终端暗元素字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/heart.png` | 生命效果说明的爱心字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/line.png` | 观察之眼状态条两侧边饰。 |
| `Resourse Pack/assets/minecraft/textures/icon/revive_essence.png` | 春季武器的复苏精华字形。 |
| `Resourse Pack/assets/minecraft/textures/icon/pickaxe.png` | 夏季武器动作栏的镐图标。 |
| `Resourse Pack/assets/minecraft/textures/icon/hoe.png` | 灰烬火焰发射器动作栏的锄图标。 |

## R40 火焰领主与核心逃亡

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/AshApostle.java` | 管理灰烬使徒、灰烬傀儡、锁血与解锁；未解锁时使用旧服专用枪击路由，解锁后切到公共路由。解锁后读取头部采样并调用共享伤害阶段并提供实时血量给中和子弹。使徒死亡放置护罩并掉落道具。 使徒保留原枪械免推。使徒与傀儡共用普通受击封包判断。使徒与傀儡死亡独立推进，击杀归属查询射手连接。 | 使徒与灰烬傀儡标记为管理员清怪目标，死亡与解锁继续由其模块处理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/AshApostleLaser.java` | 使徒蓄力、原 16 帧固定位置符文和 66 个半格射线点。先处理护罩再向立即技能伤害入口提交命中。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordArena.java` | R40 三段原地板、初次进场与日蚀三区的站位、已加载区块的候选落点和到场空间复核。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordAssault.java` | 协调普通阶段的水平连射、两或三轮落火、蓄力和移动决策。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordCircles.java` | 红蓝圈开场信号、持有人、配对、净化掉落、超时伤害和奖励。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordEclipse.java` | 按成功发球切换站位的首次与重复日蚀起招、六层显示、光球飞行与下落、通过 `MatchNotices` 直接发送原红屏字形并延迟凋零、净化响应、原定位日蚀预警，以及追踪陨石。待投放批次和已落标陨石分开推进。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordEliteCues.java` | 灰烬使徒和灵魂指令者共用的格挡、光链、解锁环与死亡声画。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordEncounter.java` | R40 周期、血线、伤害和模块组装。普通实体右键转交撤离系统，带命中位置的封包只检查归属。盾阶段先拦截，主体登记中和免疫，开放承伤时读取头部采样并调用共享伤害。协调普通攻击、红蓝圈、日蚀和太阳耀斑，优先接手可转段的血线，保留当前招式和已在场效果。汇合两次解除护盾的火焰与护甲变化。 保留火焰领主枪械免推，近战命中按原规则不传递枪击元素，技能移动由原有阶段模块控制。按命中数据决定是否发送主体的普通受击封包。 P5 枪击或近战接触只提交追逐减速，维持锁血。 | 提供 R40 调试清理：单独清除原服的无敌中和恶魂，并将锁血首领通过 `FirelordVitals.debugDefeat()` 结束后复用遭遇收尾，随后由通用目标清理处理其余敌人。 房间复位调用 `restoreEscapeTerrain()`，覆盖未进入撤离阶段时已有的地图残留。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordEquipment.java` | 火焰领主阶段的原版武器、盔甲、头颅和实体属性。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordLegion.java` | 第二轮护盾的加速援军轨迹、独立陨石时钟、复用第一轮的扫场预警、各批清场判定和炸弹切换。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordMusic.java` | 消散余烬和核心逃亡的公告、起播、停止、按世界时间循环和重连。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordNeutralization.java` | 第一轮护盾的陨石、两批灰烬援军、使徒和炸弹，并为中和恶魂分开调度巡逻、追逐时的射击和在途弹道。第二批超时引爆幸存自灭僵尸，并等爆炸结束。第一和第二次护盾共用 `warn(visuals)` 发送可覆盖色屏的原扫场预警。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordProjectiles.java` | 小火焰、大火焰和分裂的移动、粒子、命中及护罩吸收。日蚀的瞄准与随机弹沿用小火焰规则。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordBeams.java` | 光柱延时、目标、两层模型、原粒子和落点、护罩保护及伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordReinforcements.java` | 管理援军弧线、候选落点和粒子。灰烬批次每拍一帧，下界军团每拍 1.5 帧，两者均在末帧落地。灰烬援军使用独立的落地声音顺序，自灭僵尸追加落地烟迹。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordShield.java` | 火焰领主本体的每位观众视角、护盾 14 帧和格挡声画。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordShelter.java` | 中和护罩覆盖、生命条、32 帧末地烛和普通敌人的接触计时及推离。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordSunflare.java` | 太阳耀斑的预热与追击、粒子时序、水平范围和伤害或金血发放。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordTravel.java` | 火焰领主进场、普通换位、护盾返台的原粒子、到场时点、三团火焰和随动清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordVisuals.java` | 火焰领主遭遇的显示实体、音效、数据加载和清理。P2–P4 共用标题、聊天与按战区分发的个人提示音。提供原版局部朝向浮点计算。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/FirelordVitals.java` | 同一首领的阶段血量及阈值；正常伤害继续受锁血阶段保护，管理员清理使用独立的 `debugDefeat()` 跳过阶段锁并标记遭遇结束。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/LegionSouls.java` | R40 信徒死亡后的飞行、落点判定、护罩阻挡及原地面爆发。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/NeutralizationBolts.java` | 恶魂统一蓄力、无目标保留满蓄力、固定小步弹道、原粒子环、护罩拦截与爆发。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/NeutralizationBomb.java` | 两枚炸弹的显示、挂载、开场预警、倒计时、落地声画与带原文来源的技能伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/NeutralizationGhast.java` | 中和恶魂生成、巡航、单独更新的射击与弹道、灰烬援军落地预警、载弹飞行和逃亡追逐交接。登记旧服专用枪击反馈路由并保持免推；P5 撤离开始时清除蓄力和在途弹并停止攻击，追逐接触仍可请求共享减速；保留独立死亡与清理路径，不参与普通目标清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/NeutralizationMeteors.java` | R40 的格点扫场和追踪陨石、地面影子和双熔岩块、护罩采样、落点和命中。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/SpiritCommander.java` | 管理灵魂指令者、傀儡守护和光链。傀儡跟随司令塔存活状态同步旧服专用／公共枪击反馈路由。指令者及解锁傀儡读取头部采样，调用共享伤害并提供实时血量。死亡后解锁傀儡，清理幸存使徒的当前符文和图标，并掉落道具。 指令者不受枪械击退，并按守护状态切换傀儡免推。指令者与傀儡复用普通受击封包判断。指令者与傀儡死亡独立推进，击杀归给在线射手。 在司令塔出现、傀儡落地及司令塔死亡时同步真实无敌和枪械抗推。 | 司令塔与傀儡标记为管理员清怪目标；清理顺序会在控制者死亡解锁后再次扫描存活目标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeChase.java` | 按门状态和原节点顺序选路；每拍计算房间、追逐速度、火焰领域、碰门和原版相对位移。实际存活冒险参战者不超过 1 人时，仅把已开放的中转出口与下一房合并为同一区域并沿用 0.3 blocks/s 基准；多人保持原加速判定。两条分支在终点房间中央汇合，与碰关闭方块大门共用斩杀；两只追逐实体共用命中减速。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeDoors.java` | 十二扇门的开关模板、世界时间到期、碰撞、原爆炸粒子和带最小音量的开门声音。同拍到期时按排队顺序派发。 整局复位使用原模板恢复全部十二扇门。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeLayout.java` | 读取核心门、终端、路径节点和障碍坐标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeReturnPortals.java` | 红、紫门的碰撞框、20 帧粒子环、实时入场资格、通过 `MatchNotices` 发出噪点和虹膜遮幕，并播放返回提示音。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeRooms.java` | 房间范围、重叠判定、每实体支路历史，以及按开放门状态计算的中转房／下一房合并和追逐加速策略。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/EscapeRoomsTest.java` | 覆盖两组中转出口的开闭门判定、仅一名存活冒险者时的合并、多人不合并，以及空房和无关房间沿用原加速。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeShooters.java` | 23 个固定发射点和各自 50 生命，使用原四件出生缩放和 40 帧姿势。处理射线提前量、判碰、受击与击破的粒子顺序、一次性清除模型。敌人枪击、爆头与击杀计数排除机关；枪械命中声由 `GunModule` 公共命中分派播放，本目标不另行补播。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 发射器目标加入管理员清怪标记，死亡时仍由原入口清理模型。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/EscapeShootersTest.java` | 覆盖提前量分档、距离上限、水平速度千分位和每轴上限。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeTerrain.java` | 塌陷板、熔岩柱、弹射与黏液。按先扣血后复查参战状态的顺序更新熔岩柱升力，清理倒地玩家的柱效果并保留风扇的高等级漂浮。管理原地物粒子、按标记中心计算的塌陷板感应区、声画坐标和复原。 整局复位恢复全部 21 组塌陷板及支撑。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/EscapeTerminals.java` | 终端占用、故障、标牌、玩家人数阈值、独立支路进度与拉杆。每拍处理一个有效输入。控制解题提示顺序，并处理断线、倒地与关闭。 整局复位将地图上的所有支路拉杆恢复成默认关闭。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/FirelordEscape.java` | 协调核心供电、破门、追逐、机关和返回。检查撤离实体交互归属，警告副标题保留原色屏保护。碰门或抵达追逐终点复用撤离失利入口。把实时参战查询与 `CoreContactDamage.lava()` 传给 `EscapeTerrain`。 `restoreTerrain()` 归位支路门、总开关、支路拉杆及塌陷板。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/TerminalDialog.java` | 原版终端弹窗、文字组件和每格原版点击动作。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/TerminalInput.java` | 终端动作标识、尝试编号与格号的编码、解码和基本格式校验。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/firelord/escape/TerminalPuzzle.java` | 四种实际出题（颜色、铜灯、顺序、玻璃板）与未进入随机表的红石灯题的状态规则。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/EscapeTerrainTest.java` | 覆盖四处风扇高度的千分位边界、人体碰撞框边缘及塌陷板感应区 X/Z 各偏移半格。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/EscapeReturnPortalsTest.java` | 检查两色门代表帧、椭圆朝向和人体边缘触发。 校验两个追逐末点汇合于终点室中央，且中央不在玩家返回门范围内。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/presentation/ScreenTransitionResourceTest.java` | 检查共用标题颜色、两个字形在字体表中的位置、PNG 解码和对应控制像素。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/TerminalPuzzleTest.java` | 校验实际出题集合、各棋盘操作与解题条件。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/escape/TerminalInputTest.java` | 校验正常格号／退出回调的原版点击编码及非法数据拒绝。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/SkillDamage.java` | 原整数顺序结算护甲、格挡、Perk、倍率及金血优先扣除和倒地阈值；延迟与直接技能复用。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/ArenaRecords.java` | 共享音乐的两个原听音点、原范围、播报次数、停止封包及曲名与作者聊天。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/ArenaSound.java` | 观察之眼、拉姆达与堕落恶魂等的原位置音效、每人定位声音、接收距离和最低音量。幸运箱可指定单名接收者及原声源。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/firelord_clips.json` | 原火焰领主粒子、显示姿势与援军时间轴，包含中和护罩实际派发的 32 帧粒子坐标。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/firelord_escape.json` | 核心逃亡的门、路径、终端和机关。含两个按原命令解析到半格中心的返回前中转点。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/FirelordSunflareTest.java` | 回归水平范围的坐标百分位、7 格边界、斜向半径和平方前的轴限。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/firelord/FirelordVitalsTest.java` | 覆盖血线、技能阻挡转阶段、两次护盾、逃亡结束和锁血阶段的管理员强制结束；校验 P5 锁住第二条血线，即使承接极高伤害。 |

## R40 客户端资源

| 路径 | 职责 |
| --- | --- |
| `Resourse Pack/assets/minecraft/lang/en_us.json`、`Resourse Pack/assets/minecraft/lang/zh_cn.json` | R40 原英文和中文术语，包含倒地来源的 `zb.zombie.name.neutralization.tnt`。 |
| `Resourse Pack/assets/animated_java/items/blueprint/geometry/0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/items/blueprint/geometry/1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/items/blueprint/geometry/2.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/items/blueprint/geometry/3.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/items/blueprint/nova/0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/items/blueprint/nova/1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/geometry/0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/geometry/1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/geometry/2.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/geometry/3.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/nova/0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/models/blueprint/nova/1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/geometry/texture.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/nova/texture.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/firelord/crimson.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/firelord/lava.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/firelord/lava0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/firelord/lava1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/firelord/warped.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/0.json` | 灰烬使徒符文的物品入口第 0 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/1.json` | 灰烬使徒符文的物品入口第 1 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/2.json` | 灰烬使徒符文的物品入口第 2 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/3.json` | 灰烬使徒符文的物品入口第 3 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/4.json` | 灰烬使徒符文的物品入口第 4 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/5.json` | 灰烬使徒符文的物品入口第 5 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/6.json` | 灰烬使徒符文的物品入口第 6 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/7.json` | 灰烬使徒符文的物品入口第 7 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/8.json` | 灰烬使徒符文的物品入口第 8 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/9.json` | 灰烬使徒符文的物品入口第 9 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/10.json` | 灰烬使徒符文的物品入口第 10 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/11.json` | 灰烬使徒符文的物品入口第 11 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/12.json` | 灰烬使徒符文的物品入口第 12 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/13.json` | 灰烬使徒符文的物品入口第 13 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/14.json` | 灰烬使徒符文的物品入口第 14 帧。 |
| `Resourse Pack/assets/custom/items/particle/nightmare/15.json` | 灰烬使徒符文的物品入口第 15 帧。 |
| `Resourse Pack/assets/custom/items/shadow.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/firelord/crimson.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/firelord/lava.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/firelord/lava0.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/firelord/lava1.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/firelord/warped.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/0.json` | 灰烬使徒符文的原平面模型第 0 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/1.json` | 灰烬使徒符文的原平面模型第 1 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/2.json` | 灰烬使徒符文的原平面模型第 2 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/3.json` | 灰烬使徒符文的原平面模型第 3 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/4.json` | 灰烬使徒符文的原平面模型第 4 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/5.json` | 灰烬使徒符文的原平面模型第 5 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/6.json` | 灰烬使徒符文的原平面模型第 6 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/7.json` | 灰烬使徒符文的原平面模型第 7 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/8.json` | 灰烬使徒符文的原平面模型第 8 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/9.json` | 灰烬使徒符文的原平面模型第 9 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/10.json` | 灰烬使徒符文的原平面模型第 10 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/11.json` | 灰烬使徒符文的原平面模型第 11 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/12.json` | 灰烬使徒符文的原平面模型第 12 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/13.json` | 灰烬使徒符文的原平面模型第 13 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/14.json` | 灰烬使徒符文的原平面模型第 14 帧。 |
| `Resourse Pack/assets/custom/models/item/particle/nightmare/15.json` | 灰烬使徒符文的原平面模型第 15 帧。 |
| `Resourse Pack/assets/custom/models/item/shadow.json` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/firelord/crimson.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/firelord/lava.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/firelord/lava0.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/firelord/lava1.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/firelord/warped.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/0.png` | 灰烬使徒符文的原贴图第 0 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/1.png` | 灰烬使徒符文的原贴图第 1 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/2.png` | 灰烬使徒符文的原贴图第 2 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/3.png` | 灰烬使徒符文的原贴图第 3 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/4.png` | 灰烬使徒符文的原贴图第 4 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/5.png` | 灰烬使徒符文的原贴图第 5 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/6.png` | 灰烬使徒符文的原贴图第 6 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/7.png` | 灰烬使徒符文的原贴图第 7 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/8.png` | 灰烬使徒符文的原贴图第 8 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/9.png` | 灰烬使徒符文的原贴图第 9 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/10.png` | 灰烬使徒符文的原贴图第 10 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/11.png` | 灰烬使徒符文的原贴图第 11 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/12.png` | 灰烬使徒符文的原贴图第 12 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/13.png` | 灰烬使徒符文的原贴图第 13 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/14.png` | 灰烬使徒符文的原贴图第 14 帧。 |
| `Resourse Pack/assets/custom/textures/item/particle/nightmare/15.png` | 灰烬使徒符文的原贴图第 15 帧。 |
| `Resourse Pack/assets/custom/textures/item/shadow.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/minecraft/font/firelord/colors.json` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/font/firelord/copperlight.json` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/font/firelord/order.json` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/font/firelord/redstonelamp.json` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/font/screen/transition.json` | 返回门与日蚀用的控制字形表；移除未使用的 `minecraft:space` 引用。 |
| `Resourse Pack/assets/minecraft/shaders/core/rendertype_text.vsh` | 1.21.8 以投影区分世界标签和 GUI 文本。世界标签不乘环境光采样，噪点、虹膜的控制像素仍扩展到全屏。 |
| `Resourse Pack/assets/minecraft/shaders/core/rendertype_text.fsh` | 绘制原 64 像素噪点格和随淡出进度揭幕的虹膜。保留透明阈值；普通世界标签按原资源包颜色绘制，不混入环境雾。 |
| `Resourse Pack/assets/minecraft/sounds/custom/firelord_p1_intro.ogg` | R40 原音乐片段。 |
| `Resourse Pack/assets/minecraft/sounds/custom/firelord_p1_loop.ogg` | R40 原音乐片段。 |
| `Resourse Pack/assets/minecraft/sounds/custom/firelord_p2_intro.ogg` | R40 原音乐片段。 |
| `Resourse Pack/assets/minecraft/sounds/custom/firelord_p2_loop.ogg` | R40 原音乐片段。 |
| `Resourse Pack/assets/minecraft/textures/firelord/colors/blue.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/colors/gold.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/colors/green.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/colors/red.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/colors/yellow.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/copperlight/off.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/copperlight/on.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/0.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/1.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/10.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/11.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/12.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/2.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/3.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/4.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/5.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/6.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/7.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/8.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/9.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/x.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/order/y.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/redstonelamp/off.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/firelord/redstonelamp/on.png` | R40 核心终端弹窗字形。 |
| `Resourse Pack/assets/minecraft/textures/font/screen/transition/marker.png` | 校验已修复的原 16×2 RGBA 控制贴图，32 个像素内容未改。当前题字只使用编号 1、5。 |
| `Resourse Pack/assets/minecraft/textures/icon/ashes.png` | R40 原显示部件或纹理。 |
| `Resourse Pack/assets/minecraft/textures/icon/spirit.png` | R40 原显示部件或纹理。 |

## R42–R70 回合与导出工具

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/NuclearBombEncounter.java` | 管理场地核弹的原坐标、警报、粒子、最远避难点、爆炸波及即时伤亡。通过 `WorldBorderWarningLease` 临时扩大世界边界警告距离并在正常结束、中断或停服时恢复服务器原值；原落点取原熔岩中心，波前共用 `WeaponBlocks.penetrable()`。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/NuclearBombEncounterTest.java` | 回归避难的 3 格与 4 格边界、两者之间的状态保留及每人伤亡只记一次。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/WorldBorderWarningLease.java` | 幂等租用并还原世界边界 warningBlocks 原值；再次租用捕获新的基准值。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/WorldBorderWarningLeaseTest.java` | 检查零／非零初始值恢复、重复恢复幂等，以及复用租约时原值更新。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/ObserverEyes.java` | 双眼的充能状态条、共用瞄准点、原格距光束、分档粒子与定位声音，负责命中集合和 R70 雷击清理。每半格光束探点使用 `WeaponBlocks.penetrable()` 检查遮挡。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/ObserverEyesTest.java` | 回归射线起点、全开放射程和实心方块重置计数后的六个开放采样。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginCombat.java` | 起源两次入场的技能时钟、雷击／连发／激光优先级、普通近战与范围脉冲、瞬移重试、显露末拍和减速清理。每个有效战斗拍驱动一次独立的机器人召唤和支援。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginDeathRays.java` | 起源 40 条与界蚀球 50 条死亡射线各自推进和转向，检测地形并播放端点声，退场阶段继续更新。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginEffects.java` | 管理 R70 显示实体、可选固定亮度、大小碎片的原缩放、声源、显露发光／粒子及临时 15% 减速。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginEncounter.java` | R70 阶段机、场地、枪击入口、百分比血线、界蚀球预警、保护段冷却和恢复承伤、泰坦出现公告、双向场地横移和隐藏起源恢复。起源和泰坦登记中和免疫及实时生命。起源调用分数护甲。泰坦扩大可接触高度并按普通头部采样。大雷期间仍可扣除治疗后高于阈值的生命。返场在第 73 拍重置为 P3 的分段规则并推进其首个战斗拍。按命中数据决定是否发送首领的普通受击封包。首领退场和回合推进在射手离线时照常处理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginFighter.java` | 起源 9,000 生命与泰坦 7,500 生命的上限、首领实体、护甲和原分段血条。显示锚点分别为脚点上方 2 格与 13 格。返场时按 15 段的当前生命比例重置显示。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 起源及泰坦可命中实体带管理员清怪目标标记，原阶段阈值和转场仍由命中入口处理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginGeometry.java` | 读取旧服坐标和逐帧几何；按支撑、空间及离存活参战者距离筛选普通瞬移和返程的落点。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/origin/OriginGeometryTest.java` | 校验 5 格边界及三维距离、起源备选和泰坦无落点三种分支。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginLightning.java` | 起源普通与锁血雷击的预警受众、模型、原本地轴蓄力采样、两次落雷和立即伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginMusic.java` | 起源三段音乐的开场、循环和重连。播放阶段与加入的原重复次数各自保留。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginPursuit.java` | 最终起源的三趟冲刺、定位预警、逐检查点伤害和位移叠加，及寂灭斩。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginRobots.java` | 新生与篡改的召唤点、每阶段一波的上限与等待、每只 500 生命及 40 护甲。管理按个体计时的治疗、回甲、80 格召唤提示、秒杀掉落加成、命中金币和击杀归属。治疗同拍刷新血条，枪击复用共享伤害和头部采样，两种机器人保持原枪械免推。按命中数据决定是否发送机器人的普通受击封包。独立结算机器人死亡，击杀归给在线射手。 | 支援机器人标记为可由管理员菜单清理的敌方目标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/QueuedSkillDamage.java` | 每位玩家的最高待结算技能，提交时取 HurtTime，弱击／同值只刷新计时，复活保护消费时保留就绪伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginTargeting.java` | 起源与泰坦共用的选人、普通近战的方块拦截及身体三层采样，以及本地朝向。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginTools.java` | 连发时钟、持镐和恢复原主手，独立更新已在场的投掷武器与激光模型。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginShovels.java` | 每把铲子的散布、瞄准、后撤、前冲、碰撞、出粒与音效。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginPickaxes.java` | 追踪镐上限、定点引力、原 30° 逐拍自转、每人接触冷却和定位音效。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginSwords.java` | 巨剑起升、悬停、三次坠落、显示及影子、标题与原分区判伤。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginLaser.java` | R70 起源激光的前三拍瞄准、深红发光、蓄力、五层缩放、脚部探点与排队伤害。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/map/origin/OriginLaserTest.java` | 验证半格之间的接触空隙、竖直距离与第 96 个样点的末端。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginTransition.java` | 双向转场时间表、暗屏与线网、去程爆发和微粒、回程落点、横移前后的音效。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/TitanCombat.java` | 泰坦普通近战和七格扫击的独立冷却、瞬移与显露、连招计时，调度双眼散射、投剑和落雷。落雷及两种近战的冷却跨界蚀球保护段持续推进。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/TitanScatter.java` | 泰坦 25 帧双眼扫射、不同粒子档、触墙、一次施法的共享命中与减益。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/TitanEclipse.java` | 界蚀球相对泰坦出生、四层模型、尺寸、核心上方 2 格的 120 段血条、随球壳移动的半秒音效、归属缓慢、判伤、撞墙和爆裂。以中和免疫登记，使用共享头部采样与 75 点护甲结算受击。球体击破独立推进，击杀和归属提示使用在线射手。 | 界蚀球加入管理员清怪目标注册，击破效果仍通过原回调处理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/TitanStorm.java` | 两批延迟落雷与独立警告圆，维护雷接触盒、最终爆炸、即时伤害、减益与 35 点烟花环。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/TitanSword.java` | 40 拍充能、出手姿势、首拍抬升、一次锁向和落地爆发。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/CreeperCharge.java` | 供苦力怕显示切换蓄电视觉状态的接入。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaBoss.java` | 每只拉姆达的门沿导航、跳跃、招式、受击、首击红模、30 段浮动血条、击杀归因和 42 拍死亡。消费接触点携带的头部结果，调用共享伤害并向中和子弹提供实时血量。致命时立即注销命中体，双实体计数持续到演出结束。冲刺前方方块探点使用 `WeaponBlocks.penetrable()`。死亡演出独立推进，击杀归给在线射手。 通过 `ActorVisibility` 维持所管隐身主体的状态。 | 可命中本体使用 `zb.pl.debug_clear_mob` 标记，确保清怪调用首领死亡结算。 自然击杀本体计数保持到死亡结束，手动跳关解除旧计数但继续动画。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaOrdnance.java` | 由 `CombatMobs` 持有的房间级拉姆达发射效果管理器。导弹和冲击波在发射者离场后仍继续推进。导弹按弹体前方原探点查询 `WeaponBlocks.penetrable()`。回合与对局清理统一清除显示实体。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaEffects.java` | 区分命中外壳的红模、受击声音／粒子与首领主体的死亡演出声音／粒子。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaLaser.java` | 每只拉姆达的 40 拍预警、三轮定向火花、激光模型与伤害判定，负责独立清除。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaPose.java` | 拉姆达导弹、冲刺、激光和近挥的原版位置、朝向和局部坐标计算。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaMelee.java` | 根据同场模型的左臂定位逐个检查两次挥拳，提交状态效果、定位声音、分档粒子、伤害和下一拍击退。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/boss/LamdaArm.java` | 保存每只拉姆达上次发布的左臂定位和各段动画的游标，按旧每拍顺序更新，缺帧沿用上一值。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/boss/LamdaMeleeTest.java` | 校验第 20、25 拍采用的原左臂定位、固定点击退坐标与动画切换时的定位持有。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/boss/LamdaLaserTest.java` | 校验火花环 35 个粒子的首尾角度和数量。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/boss/LamdaMissileTest.java` | 回归左右手炮的 24 个发射时点、最后转向拍和下一拍直飞。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationCombat.java` | 创造物的调度、受击铁件和损毁引信。向枪械和观察之眼提供武器状态，组合各独立造物技能，并调用 RGB 巨人的快速染色周期。 | 暴露管理员清怪用的城池护盾解除入口，不重置其他创造物技能。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/RampartShields.java` | 城池蓄力、相邻护盾检查、五格屏障、分档粒子和击中后缩短时限。 | `debugReleaseAll()` 按正常护盾解除流程释放屏障、无敌状态和抗性，随后敌人才走原死亡回调。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CollapseLaser.java` | 坍缩的死亡之眼预警、延迟发射、墙体与玩家采样。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationSwords.java` | 样本和灾祸的直线投剑、原模型和乘客命中体、碰撞与击落。 通过 `ActorVisibility` 维持所管隐身主体的状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationShovels.java` | 挣脱和遮蔽的原版物品飞铲、滞空命中、枪击与近战偏转和落地。 通过 `ActorVisibility` 维持所管隐身主体的状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationPickaxes.java` | 捍卫和恩赐的回旋镐蓄力、原模型及命中体、返航、到期和掉血。 通过 `ActorVisibility` 维持所管隐身主体的状态。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/CreationPickaxesTest.java` | 回归原整数血量门槛、累计与满蓄力等待。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/ItemBallistics.java` | 两类造物飞铲、普通与遗迹投弹、R20 瞄准炸弹共用的物品初速度计算。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationGear.java` | 加载旧服装备组件快照并分发独立物品堆。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationResonance.java` | 共鸣的房间时钟、逐只打断、蓝色提亮、原提示和单次伤害或金血奖励。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationElectrification.java` | 感电充能、定位、持续光束、分档粒子与原地图伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationCradle.java` | 摇篮的目标蓄力、双坐标锚、原光束画法、触墙余光和伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationQuell.java` | 终局的三格导航目标判定、随机俯仰、19 点横扫、定位声与伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreationSupport.java` | 共鸣、病毒、融噬、感电、摇篮和终局等后期敌人的状态。病毒在拍尾叠加减速，融噬生成时施加隐藏粒子的原版隐身，管理近身扣金血及红血门槛。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CreeperCombat.java` | 普通和闪电苦力怕的外壳、引信、爆炸与原发射向量。核子苦力怕的推进、血条、警报、解除枪械命中和辐射发射。普通与闪电变体向观察之眼提供可见外壳计数。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NuclearRadiation.java` | 三十六束核子辐射的寿命、分档外粒子、判墙、减速、白屏及伤害合并。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/GiantLasers.java` | 激光与突变巨人的独立双束、粒子、判碰与放电归因。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/GiantSwords.java` | 钻石与突变巨人的一次性飞剑、模型姿态和单次双雷爆炸。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/RainbowArmor.java` | 提供普通彩虹巨人 1,531 拍、彩虹枪手 306 拍及 RGB 12 拍的原皮革颜色周期，保留枪手和 RGB 的出生颜色及清染色拍。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/RainbowArmorTest.java` | 核对普通彩虹巨人、RGB 和彩虹枪手三种颜色变化的阶段端点与复位。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/RainbowRockets.java` | 七种彩虹敌人火箭的移动、两套爆炸锚、声画和命中效果。 通过 `ActorVisibility` 维持所管隐身主体的状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/RainbowCombat.java` | 彩虹远程敌人的装备、计时、原枪弹和直接扣红血。房间转交火箭推进，调用彩虹枪手与 RGB 僵尸各自的护甲染色周期。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/tags/block/origin_dash_pass.json` | 起源冲刺可穿行的旧服方块标签。 |
| `Mods/Zombies/pl/src/main/resources/data/zb_pl/tags/block/p5_projectile_pass.json` | 泰坦散射使用的旧服射线路径标签。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/creation_gear.json` | 创造物、巨人、后期敌人及 R70 的原物品组件快照。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/lamda.json` | 拉姆达八部件动作数据。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/lamda_left_arm.json` | 与原动画顺序一致的稀疏左臂定位表，`LamdaArm` 逐拍读取。 |
| `Server/tools/export-pl-lamda-locators.py` | 从只读 Animated Java 原目录提取左臂定位、发布顺序与停止帧，输出插件内部数值文件。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/origin_geometry.json` | R70 原瞬移候选、散射帧、机器人点、雷击位置、巨剑螺旋及坠落粒子、两组死亡射线。 |
| `Server/tools/export-pl-creation-gear.py` | 从应用中的旧数据包导出后期装备组件。 |
| `Server/tools/export-pl-origin-geometry.py` | 从只读旧数据包导出 R70 坐标、动画和巨剑粒子数值。 |

## R42–R70 客户端资源

| 路径 | 职责 |
| --- | --- |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/body.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/head.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/left_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/left_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/left_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/right_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/right_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda/right_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/body.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/head.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/left_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/left_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/left_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/right_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/right_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/items/blueprint/lamda_damage/right_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/body.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/head.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/left_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/left_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/left_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/right_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/right_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda/right_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/body.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/head.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/left_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/left_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/left_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/right_arm_bottom.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/right_arm_top.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/models/blueprint/lamda_damage/right_leg.json` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/lamda/lamda.png` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/animated_java/textures/blueprint/lamda_damage/lamda_damage.png` | 拉姆达原角色部件模型或贴图。 |
| `Resourse Pack/assets/custom/items/block.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/block0.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/block1.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/block2.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/laser.json` | 拉姆达发射模型使用的物品定义。 |
| `Resourse Pack/assets/custom/items/laser0.json` | 拉姆达预警模型使用的物品定义。 |
| `Resourse Pack/assets/custom/items/line.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/line0.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/line1.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/line2.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/origin_circle.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/items/slash.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/block.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/block0.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/block1.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/block2.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/laser.json` | 拉姆达发射的原光束模型。 |
| `Resourse Pack/assets/custom/models/item/laser0.json` | 拉姆达激光预警的原模型。 |
| `Resourse Pack/assets/custom/models/item/line.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/line0.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/line1.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/line2.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/origin_circle.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/models/item/slash.json` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/textures/item/laser.png` | 拉姆达激光发射模型的原贴图。 |
| `Resourse Pack/assets/custom/textures/item/laser0.png` | 拉姆达激光预警模型的原贴图。 |
| `Resourse Pack/assets/custom/textures/item/line.png` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/textures/item/origin_circle.png` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/custom/textures/item/slash.png` | 起源和泰坦的原地形碎片、线网、雷圈或武器模型及纹理。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p1_intro.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p1_loop.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p2_intro.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p2_loop.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p3_intro.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/sounds/custom/origin_p3_loop.ogg` | 起源原战斗音乐片段，由 `OriginMusic` 调度。 |
| `Resourse Pack/assets/minecraft/textures/icon/laser.png` | PL 后期激光区标识。 |

## 火元素与升级机

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/element/FireElement.java` | 绯红、诡异、灰烬、灵魂的内部枚举和原文案颜色。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/element/FireCharge.java` | 两印记、四 tick 接受冷却与印记失效。玩家到期丢弃第二印记并保留第一印记四拍，怪物在第二印记冷却时延迟到期。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/element/FireReaction.java` | 按目标和来源排列的十种原组合效果。生命恢复数值驱动对应的原红心。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/element/ElementalReactions.java` | 地板和命中的接入，管理反应、直接点燃、范围怪物印记、净化、持续伤害与无金币。按回合发送两档粒子及定位声，灵魂视角变化保留速度。提供倒地、死亡时的持续燃烧注销入口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/UpgradeMachine.java` | 升级机用原互动体和浮字锚点，负责价格、强化、进阶反馈和转场。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/element/FireReactionTest.java` | 校验组合顺序、阵营分支和印记时序，并覆盖玩家、怪物第二印记冷却时的不同到期规则。 |

## Monhan 与幸运箱武器

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/Monhan.java` | 聊天页、价格、资料和服务调用。使用普通右键驱动商贩和展示柜，并将回合号和维护时钟交给展示柜。 向 NPC 传递现有存活参战判定。 购买队伍补弹时调用柜内枪械补弹入口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/MonhanActor.java` | 原交互位置、转头、浮动和眨眼。 转头目标取存活参战者。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/MonhanDialogue.java` | 聊天组件、原版 trigger 桥接、按页和选项校验。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/MonhanTips.java` | 加载原建议与技能资料。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/WeaponShowcase.java` | 核心门旁共享展示柜的存放、领取、交换和清空。用原方向发送末地烛粒子，R40 按粒子设置筛选。柜内枪械状态供展品恢复和实际转交，原聊天与声音按玩家位置或柜体位置发送。 将弹药满载及 Monhan 付费补货应用到柜内实际枪械状态。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/lucky/LuckyAwards.java` | 连接枪械、击打棍及能力发放。发送领取音、领取通知和新枪参数，补弹通知使用实际型号。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/lucky/LuckyChest.java` | 原位置的两块原版双箱方块、双盖开合、桌面奖品展示、支付与领取时序。地形替换箱位后补回箱体。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/lucky/LuckyGuarantee.java` | 维护普通抽数、定向选择、免费改选、付费及取消退款。购物狂潮不消耗保底。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/lucky/LuckyPrizes.java` | 按地图给定顺序和回合／季节限制解析奖池，持有共享奖品识别码、物品模型与文案。 滚动奖品读 `Gun.itemModel()`，春冬模型与实际发放一致。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/AirGunWaves.java` | 普通版和终极强化版空气枪的固定风波起点、三帧原弧线及末帧范围。对范围内的已登记敌人刷新漂浮和提交次拍击退。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/StatusEffectDuration.java` | 提供在原版效果实例中更新时长的访问器，由空气枪风波保留当前较强漂浮并写入原剩余拍数。界蚀球沿效果链清除自身添加的缓慢。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/AirGunWavesTest.java` | 验证 5 格和空间扇区边界，以及原探点产生的三轴速度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/AuthoredGun.java` | 武器原始数据解码。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/CombatStrike.java` | 枪、技能和范围近战共用的命中数据及枪伤计算。分开基础追加、扣甲、合并百分比与温度、两级暴击和绕甲伤害，提供金币倍率后的奖励调整。 提供枪击的原推力值，并标识可传递火元素及冻结的远程伤害。`Bonus` 分开生命追加和普通受击反馈标志。默认仍使用普通受击动画，燃烧明确关闭。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/CombatStrikeTest.java` | 验证扣甲、合并增益及温度、逐级暴击、起源回甲小数和绕甲伤害的独立取整。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunPresentation.java` | 原枪声、后续连发与挽歌治疗环。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunKnockback.java` | 按照来源与受击起点的方向逐轴取整，使用原有符号抗性和推力计算速度。直击用敌人脚和射手眼，空气枪风波用末拍探点和固定源。视差忽略普通目标抗性，保留首领和明确免推对象的原抗性。击打棍用脚点方向和明确免推标记。保存同拍最后一次结果，于下一拍主世界更新前写入。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/GunKnockbackTest.java` | 核对斜射和低处敌人的三轴速度、全抗性与零推力、半抗性以及负值和超上限抗性。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/MusicGunRay.java` | 普通与终极强化音枪的半格推进、轴向反射角度、单发侧面采样状态、公共磁吸转向和重复命中。城池挡弹和伤害复用枪械模块。 普通目标接触沿用共享队列，最后一次枪击设定新速度。中和恶魂只调用现有的反馈入口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunHitbox.java` | 按旧普通、小型及巨人选择范围检查指定弹道采样点。独立检查头部区域与命中范围，供直射和极光采样。为音枪按原侧面偏移提供各自两半选择范围。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunRayAim.java` | 重建首次接触和之后推进的两次原版朝向换算。普通直射使用前向，三类霰弹加入各颗的相对视线偏移。音枪沿用同一朝向换算，并在反弹中保留原角度和方向。 击退计算复用原朝向换算。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/GunHitFeedbackRouteTest.java` | 校验公共／特殊伤害路由与枪械／非枪械命中反馈的组合。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/GunHitboxTest.java` | 核对普通、小型和巨人选择范围的各轴边界及泰坦扩大范围和普通头部规则的组合。校验成人及小僵尸的头部采样、仰射角度例外和直射两次方向换算，用原版仰射记录校验霰弹的烟雾坐标，校验音枪侧面探查和三个轴的反弹取整，也覆盖子弹跨方块角、两端方块与起始格的遮挡。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunTrails.java` | 按原半格步进、稀疏度和颜色绘制路径，接受反弹区段。直射按整数采样序号调用 `renderSamples()`，电击枪仅提交主弹道。 普通粒子按原版注册表解析，带参数粒子走专用解析；载入时校验目录，不到实射才暴露无效粒子。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunItemText.java` | 解码枪械原名称和物品说明组件。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/gun_sounds.json` | 含悖论在内的原枪声音源、音量、频率、随机和连发条件。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/gun_trails.json` | 弹道粒子的采样间隔、样式、可见距离和随机条件。普通与终极马格南叠加原整格烟雾和现役服 `crit`。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/gun_text.json` | 原物品名称和说明，含悖论常规与梦境两套说明。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/Puncher.java` | 击打棍装备、原升级、范围攻击、单体冷却伤害及两档时钟。两档的重复领取都返回原近战提示 `13`。物品说明按原件数、强化差值及冷却单位构造。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/RangedSkill.java` | 技能名称、物品和冷却的原数值与样式。复制枪械时保留原说明并添加回音两行说明。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/RangedSkills.java` | 幸运箱领取检查技能槽、同项刷新及冷却重置。 分发技能和持有槽，合并同拍输入。负责治疗范围、电击棒瞄准、引力方块探点及技能冷却显示。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GravityVortices.java` | 法杖和引力子弹的缩圈、吸引、音高、飞散方块和清理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/FallingVisualBlock.java` | 构造不会从地图取走实际方块的抛射视觉实体。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/LightningStrike.java` | 电击棒、闪电子弹共用范围命中，电击棒按命中数发消息，随后结算一次金币并生成装饰雷击。 单目标反馈读取服务端保留的原怪名。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/CosmeticLightningMixin.java` | 仅让装饰标记的雷击在客户端播放，阻止服务端原版伤害、点火、除锈及激活避雷针。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/lucky_prizes.json` | 共享奖品 ID、物品载体、模型和奖励类型。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/monhan_tips.json` | 从旧数据包导出的 38 条建议和 12 张敌人卡片。 |
| `Server/tools/export-pl-lucky-chest.py` | 导出 PL 的解锁表与奖品目录，并以 `guns.json` 校正枪械奖品模型。 |
| `Server/tools/export-pl-lucky-guns.py` | 导出奖池武器数值、物品模型和进阶序列，可通过 `--rainbow-burst`、`--resonance`、`--function-charge` 和 `--copper` 导出火箭、共鸣、函数枪蓄力与铜枪表现。 |
| `Server/tools/export-pl-monhan-tips.py` | 导出原 Monhan 建议和悬浮说明。 |
| `Resourse Pack/assets/custom/items/monhan/0.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/items/monhan/1.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/items/monhan/2.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/items/tools/emerald_hoe.json` | 奖池枪械、技能或近战沿用的客户端物品模型及依赖。 |
| `Resourse Pack/assets/custom/models/item/monhan/0.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/models/item/monhan/1.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/models/item/monhan/2.json` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/models/item/tools/emerald_hoe.json` | 奖池枪械、技能或近战沿用的客户端物品模型及依赖。 |
| `Resourse Pack/assets/custom/textures/item/monhan/0.png` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/textures/item/monhan/1.png` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/textures/item/monhan/2.png` | Monhan 原三帧头部模型或贴图。 |
| `Resourse Pack/assets/custom/textures/item/tools/emerald_hoe.png` | 奖池枪械、技能或近战沿用的客户端物品模型及依赖。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/MonhanLuck.java` | 幸运箱定向、改选、退款与两栏可点击奖池。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/BeamGunSkills.java` | 视差按半格判定目标和城池，首个有效接触点决定模型长度，并呈现蓝束减速、红束削甲与造物伤害。实际伤害拍参与金钱丢失，蓝束与红束提交各自推力和引力反转规则。共鸣在此类管理蓄力、每波连锁转向、完整同名传播和伤害回调，首波提交回音复制请求。 原名分组使用 `ActorVisibility.customCombatName()`。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/BlueprintRoll.java` | 蓝图随机参数、三段品质颜色、原物品说明、六项领取参数、开火声、逐弹散射、整轮准星偏移与分档轨迹；提供完整滚动参数保存恢复及从物品 Lore 还原动态说明。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/BlueprintRollTest.java` | 固定品质和角度抽样验证强化阶段、说明数值、品质色表关键点、粒子尺度和散射单位。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/FunctionLaser.java` | 函数枪毁灭激光蓄力、视角和跳跃控制、五层显示、物品释放阈值、四格方体取样及命中。毁灭激光实际释放时提交回音复制请求。 实际释放阈值与满充能 Q 提示分离，动作栏仅在 1000 才显示 Q。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/FunctionLaserEffects.java` | 函数枪和起源激光共用的原收拢螺旋、爆炸、闪光和光束沿线粒子。提供多类原技能共用的朝向和局部坐标计算。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/function_laser_charge.json` | `export-pl-lucky-guns.py --function-charge` 导出的 28 拍逐帧螺旋局部坐标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/ParadoxProjectiles.java` | 悖论圆形散射、三子步弯曲、半步判中、每弹去重、公共磁吸和原粒子。命中通过 `GunModule` 提交，实际扣血后通知侵蚀标记。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/ParadoxDreams.java` | 玩家标记、F 冷却、收纳、Q 转场、属性和归还锚点。放置现役梦境结构并持有临时区块票。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/ParadoxVisuals.java` | 14 帧原斩痕、四种侵蚀爆发粒子和梦境反面天空盒的显示实体。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/MovingGunShots.java` | 飞行弹逐半格推进、转向、遮挡、命中和溅射。雪球前探前逐格检查其路径。极光、共鸣和灰烬弹保存各自的目标记录。雪球保存物品速度和反弹次数，用弹体位置播放命中声画，向碎片传递开火时的磁吸和费用。城池沿各弹型的命中间隔和穿透规则结算，中和恶魂接触由公共枪械入口处理。各形态提交原击退及减速。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/SeasonalCombat.java` | 春季精华的物品年龄、原掉落和拾取声源及标签清理，冬季范围冻击、主弹暴击与普通金币、射速冻结计时及原粒子。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/SummerBurst.java` | 拆分蓄热总伤害，保持每束的原整点与首束小数。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/SummerBurstTest.java` | 验证 60 束上限、整点分配和小数余量。 |
| `Resourse Pack/assets/custom/items/laser1.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/parallax.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/parallax0.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/revive_essence.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/copper_hoe.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/copper_hoe_exposed.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/copper_hoe_oxidized.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/copper_hoe_weathered.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/function0.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/function1.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/function2.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/function3.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/items/tools/lapis_pickaxe.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/laser1.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/parallax.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/parallax0.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/revive_essence.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/copper_hoe.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/copper_hoe_exposed.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/copper_hoe_oxidized.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/copper_hoe_weathered.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/function0.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/function1.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/function2.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/function3.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/models/item/tools/lapis_pickaxe.json` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/parallax.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/revive_essence.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/copper_hoe.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/copper_hoe_exposed.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/copper_hoe_oxidized.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/copper_hoe_weathered.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/function0.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/function1.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/function2.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/function3.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |
| `Resourse Pack/assets/custom/textures/item/tools/function3.png.mcmeta` | 原函数枪 `function3` 的两帧循环动画配置。 |
| `Resourse Pack/assets/custom/items/slash0.json` | 悖论侵蚀斩痕物品模型入口。 |
| `Resourse Pack/assets/custom/models/item/slash0.json` | 原斩痕网格及贴图绑定。 |
| `Resourse Pack/assets/custom/textures/item/slash0.png` | 原斩痕贴图。 |
| `Resourse Pack/assets/custom/items/color/8.json` | 原梦境天空盒的物品定义。 |
| `Resourse Pack/assets/custom/models/item/color/8.json` | 梦境天空盒网格及色样绑定。 |
| `Resourse Pack/assets/custom/textures/item/color/1.png` | 梦境天空盒的原颜色贴图。 |
| `Resourse Pack/assets/custom/items/tools/paradox0.json` | 原悖论 物品入口 0。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/items/tools/paradox1.json` | 原悖论 物品入口 1。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/items/tools/paradox2.json` | 原悖论 物品入口 2。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/items/tools/paradox3.json` | 原悖论 物品入口 3。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/models/item/tools/paradox0.json` | 原悖论 模型 0。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/models/item/tools/paradox1.json` | 原悖论 模型 1。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/models/item/tools/paradox2.json` | 原悖论 模型 2。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/models/item/tools/paradox3.json` | 原悖论 模型 3。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/textures/item/tools/paradox0.png` | 原悖论 贴图 0。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/textures/item/tools/paradox1.png` | 原悖论 贴图 1。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/textures/item/tools/paradox2.png` | 原悖论 贴图 2。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/textures/item/tools/paradox3.png` | 原悖论 贴图 3。调试悖论实际使用第 3 组模型。 |
| `Resourse Pack/assets/custom/textures/item/tools/paradox3.png.mcmeta` | 悖论第 3 号贴图的原双帧动画，随贴图发布。 |
| `Resourse Pack/assets/minecraft/textures/gui/sprites/tooltip/paradox_background.png` | 原悖论提示框贴图。 |
| `Resourse Pack/assets/minecraft/textures/gui/sprites/tooltip/paradox_background.png.mcmeta` | 原悖论提示框动画元数据。 |
| `Resourse Pack/assets/minecraft/textures/gui/sprites/tooltip/paradox_frame.png` | 原悖论提示框贴图。 |
| `Resourse Pack/assets/minecraft/textures/gui/sprites/tooltip/paradox_frame.png.mcmeta` | 原悖论提示框动画元数据。 |
| `Resourse Pack/assets/custom/textures/item/tools/lapis_pickaxe.png` | PL 特殊武器的原物品模型、特效模型或纹理。 |

## 对局设置、增益与承伤

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/EntityVisualFire.java` | 武器和增益所用的实体可见火焰开关。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CombatArmor.java` | 出生护甲、当前护甲、削甲下限、回甲小数及伤害换算。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/perk/PerkCatalog.java` | 原增益物品、价格、分档、等级、嵌套翻译与样式、堆叠上限和头颅皮肤。生成售货、替换及购买回执。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/perk/PerkCombat.java` | 增益命中数据、灰烬火焰发射器自身红血交换、灰烬子弹的拍尾扣血及额外金血、特殊子弹、金钱丢失的击杀掉落及倒地触发。拆分基础追加、倍率和中和追加，并在目标第一次实际承伤时记录中和所需血量。 击退转换依原百分比向下取整，再处理引力方向。近战复用伤害增益。电击棒和闪电子弹共享远程命中中的冻结入口。每次火焰子弹命中刷新 60 拍燃烧，每 20 拍提交固定绕甲伤害，保留射手击杀归属，不再次计入命中与奖励；R40 按其他粒子档分发，其余回合用原普通粒子距离。燃烧按射手 UUID 查找实时连接，射手掉线时继续伤害和粒子。中和恶魂的特殊命中绕过这些增益。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/perk/GoldThrower.java` | 维护金钱丢失的弹体归属、发射费用、齐射累计、倍率后扣减、金质枪型和左键合并。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/perk/GoldThrowerTest.java` | 核对倍率后扣减、齐射舍入、母弹与碎片的扣款及掉落概率和枪型。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/perk/PlayerPerks.java` | 三个增益槽、模式切换、效果时序及清理。灰烬子弹切换更新第四行及百分比提示。提供全主背包查询，供洞察之眼判断额外伤害。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/PlayerAbsorption.java` | 管理有效金血、扣减、上限和衰减，提供核心承伤和融噬所用的原百分位夹值。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/player/CoreContactDamage.java` | 核心熔岩柱和追逐火焰直接扣减金血及生命。追逐火焰记录显示为 1 时的实际剩余生命。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/CombatFeedback.java` | 原命中及暴击金币文案、倍率后的奖励调整及齐射汇总通知。为登记实时生命的敌人提供可按命中标志跳过的普通受击封包。射手离线时跳过依赖当前连接的反馈。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/settings/LocalPlSettings.java` | 房间设置 SQLite 的初始化、读取和按字段保存。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/settings/PlParticles.java` | 按接收者处理普通与枪械粒子；支持指定半径、按档精确计数、仅全量或不筛选档位的原地图提示。R40 持续燃烧可按普通粒子距离分发。支持普通距离且可指定 XYZ 扩散值的其他粒子计数。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/settings/PlPreferences.java` | 默认夜视与两类粒子偏好值。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/settings/PlSettings.java` | 设置聊天菜单、按钮、夜视和异步房间存档；夜视／其他粒子改值时按旧提示键发送反馈和 pling，其他粒子触发值 0..2 以外回退到原默认档。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/shop/PerkVending.java` | 售货机显示、交互、菜单、购买升级和 R70 横移。替换保留原槽物品图标，购买播放唱片与环境声并发送原回执。 购买使用与护甲机相同类型的单个小型互动实体。 当前原机正面的小型交互点为 `(311.3625,93,144.5)`，与护甲机使用同一基准偏移。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/monhan/MonhanPerks.java` | Monhan 的满槽替换和可补买增益选项。R41 补买按原顺序发送买家环境音、个人购买回执、全体购买播报和买家唱片提示音。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/origin/OriginLanding.java` | 起源活动期间采样落地并生成原 26 向末地烛粒子。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/perks.json` | 17 项增益的原分档、价格、完整文本组件、头颅皮肤及装备配置。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/CombatArmorTest.java` | 削甲边界、回甲分数及起源护甲上限回归。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/MobHealthViewTest.java` | 回归大于 1,024 时最大生命与当前生命按真实绝对值保持，不恢复比例缩放。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/settings/LocalPlSettingsTest.java` | 旧设置的默认值、玩家隔离和重开读取。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/settings/PlSettingsTest.java` | 校验旧夜视与粒子触发值归一化，并确认中英文设置反馈文本键均随资源源提供。 |
| `Resourse Pack/assets/custom/items/minecarttext/vendingmachine.json` | 增益售货机原显示物品。 |
| `Resourse Pack/assets/custom/models/item/minecarttext/vendingmachine.json` | 增益售货机原显示模型。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/RainbowBurst.java` | 彩虹火箭筒爆炸声、七组颜色过渡与独立的六帧粒子。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/WeaponSlows.java` | 光束及雪球分开计时的移速减益，按乘法叠加且保留现有状态效果。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/rainbow_burst.json` | 彩虹火箭筒原爆炸六帧坐标与过渡色，由奖池武器导出工具生成。 |
| `Server/tools/export-pl-perks.py` | 使用 `nbtlib 2.0.4` 从旧服提取增益菜单、等级、价格、物品模型、皮肤及完整文本组件。输出 `perks.json`。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/ResonanceEffects.java` | 共鸣起手的 23 帧粒子、光线和 53 点治疗环。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/resonance_effects.json` | 共鸣起手和治疗环的原相对坐标。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/CopperShotEffects.java` | 铜枪各氧化阶段的分束、射击声、效果与粒子。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/copper_shots.json` | 从原脚本导出的四阶段铜枪表现。 |
| `Resourse Pack/assets/minecraft/atlases/blocks.json` | 将已有 PL 动画和幸运箱使用的 `blueprint/` 贴图加入客户端方块图集。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/PortalMotion.java` | 按旧敌人范围、初始化时序和门户坐标处理推出速度，由普通敌人和下界敌人共用。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/mob_portal_motion.json` | 原 PL 波次中 119 种可推出敌人的速度范围，由 `export-pl-waves.py` 生成。 |

## 单包入口与共用实现补充

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/ActorVisibility.java` | 在原版状态刷新的前后维持有生命的模型载体及受击外壳隐身。起源和泰坦露面时清除状态。新生怪物通过 `setCombatName()` 直接存服务端原名，旧实体载入时清除客户端名字组件。发光与 NEAT 血条沿用各自接口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobHealthView.java` | 下界普通怪、R30 守卫者、R40 火焰领主等共用的受控生命同步入口。对拥有地图自定义血量池的实体，设置真实的 `MAX_HEALTH=maximumTenths/10` 和当前绝对生命 `currentTenths/10`。R70 锁血、核子苦力怕枪击及爆炸扣血也通过此入口同步。 |
| `Mods/Zombies/runtime/attributefix-fabric-1.21.8-21.8.2.jar` | 项目服务器共用的第三方 AttributeFix 1.21.8 发布二进制（LGPL 2.1）；运行于 Lobby/PL 服务器，不打进自研 Lib JAR；SHA-512 由根 Gradle 发布门禁校验。 |
| `Mods/Zombies/runtime/prickle-fabric-1.21.8-21.8.2.jar` | AttributeFix 必需的 Prickle 21.8.2 运行二进制；仅作为 Lobby/PL 服务器共同运行依赖部署。 |
| `Mods/Zombies/runtime/config/attributefix/minecraft/max_health.json` | AttributeFix 共用服务器配置源码；允许最大生命属性达到 1,000,000。 |
| `Mods/Zombies/runtime/config/attributefix/minecraft/attack_damage.json` | AttributeFix 共用服务器配置源码；允许攻击伤害属性达到 1,000,000。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/Zombies.java` | 从房间 `motd` 提取地图代号，注册地图逻辑、核对房间身份及管理运行锁。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/instance/RoomName.java` | 读取 `server.properties`，解析 `<地图> #n` 并分别提供地图代号和数字编号。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/MapRuntime.java` | 地图注册口，适配入场、点击、物品栏与玩家承伤的原版事件。 提供原版生物目标资格接口。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/map/MapRuntimes.java` | 按完整代号分派地图运行逻辑，目前注册 `PL`。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/BossHealth.java` | 首领十分之一血量单位结算，支持阶段最低血线。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/NuclearCreeperBody.java` | 核子苦力怕本体血量、浮动血条、受击和近身效果；将自有血池的最大／当前生命同步到实际实体属性供客户端血条读取，移动和辐射由 PL 管理。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/presentation/ParticleAudience.java` | 按观察者档位发送普通粒子、枪口粒子与弹道采样。为其他粒子的精确档位提供带扩散值的普通距离重载。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/WeaponBlocks.java` | 统一读取枪械和场地技能的穿透方块标签，并提供探点之间的逐格遮挡检查。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/WeaponPerks.java` | 枪械请求地图增益修改伤害、击退和命中处理的接口。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/guns.json` | 共享枪型的原数值、显示、升级和弹种目录。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/powerup_skins.json` | 秒杀、修窗掉落物的原头部皮肤。 |
| `Mods/Zombies/pl/src/main/resources/zb_pl/lucky_pool.json` | PL 原箱位的分回合、季节奖品解锁顺序。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/instance/RoomNameTest.java` | 校验完整地图名、数字编号、无效格式和未注册地图。 |

## 本机旧构建运行文件

旧 `Mods/Zombies/pl/.gradle/` 已按 [清理名单](QA-CLEANUP.md#第二轮清理结果)移除；默认构建仍会按需重建缓存，当前验收使用系统临时目录。以下仅列本机保留的旧运行日志。

<details>
<summary>展开已盘点的文件路径</summary>

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/logs/2026-12-03-1.log.gz` | 原工程本机运行日志。 |
| `Mods/Zombies/pl/logs/latest.log` | 原工程本机运行日志。 |

</details>


## 2026-12-09 新增的生产与测试入口

| 路径 | 职责 |
| --- | --- |
| `Mods/Zombies/pl/src/main/java/zb/pl/debug/DebugMenu.java` | 七个原样式聊天菜单的分行、翻译键、点击链接，绑定现役悖论和原武器／技能分组。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/match/MatchEligibility.java` | 管理开局倍率快照和固定优先级、一次性提示及成绩资格。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/CheatPermissionsMixin.java` | 房间作弊的服务端命令检查，复用统一权限等级。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/CheatPermissionStatusMixin.java` | 同步原版状态包的权限等级，使原版 F3+F4 与服务端判断一致。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/match/MatchEligibilityTest.java` | 测试开局倍率、作弊及高级指令的优先和单次提示。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/player/SkillDamageTest.java` | 测试整数承伤步骤、吸收与倒地、延迟攻击的 HurtTime 和强弱归因。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/weapon/GunTrailsTest.java` | 验证普通和参数粒子样式解析、当前武器弹道路由。 |
