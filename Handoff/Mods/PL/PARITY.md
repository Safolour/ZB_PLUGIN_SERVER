# PL 实现与对照记录

以 `D:/FZB PL Revive/测试服务器` 的现役地图、已启用的数据包和资源包为 PL 对照基准。2026 年 12 月 5 日从现役世界确认 Minecraft 数据版本 4440，并核对启用的 `function_zombies`、`fzb_test` 与 `player_motion`。PL 指定改动按各专项记录验收。

2026 年 12 月 5 日完成两轮旧测试运行文件清理。首轮的 196 个历史路径已全部复查不存在，其中删除 181 项，清理前已不存在 15 项；D 盘专项根目录保留旧房间索引及 175 场结算摘要。第二轮归还 14 个临时退役房号并移除对应目录、15 个旧客户端副本及 1 处 Gradle 缓存，保留 21 场归档结算及客户端对照日志。12 月 6 日第三轮删除旧编号栈专项目录、R40 跑酷客户端编译产物和 R70 画面对照客户端副本，保留 `PL #12`、`PL #14`、`PL #17`、对照源码、截图和结算。部分专项原始附件随早期清理移除，历史测试结果保留在本页。具体路径及复查结果见 [测试数据清理名单](QA-CLEANUP.md)。

## 2026-12-10 R40 P5 恶魂停火与单人中转房追逐

- `FirelordEncounter` 在 R40 进入 `ESCAPE`（P5）阶段的首拍调用 `FirelordNeutralization.stopAttacks()`。该入口清除中和恶魂当前蓄力和已发射弹体，并保持后续 tick 停火；恶魂本体仍留在场上供破门追逐、接触减速和灼热领域使用。P2、P3、巡逻以及其他阶段行为未改。
- `EscapeChase` 的人数取当前仍存活且处于冒险模式的参战者，倒地／旁观玩家不计入。人数不超过 1 时，只有在门已实际开放后，第一中转房与下一房（1a／1b）或第二中转房与下一房（4a／4b）才视为同一区域；同一区域不触发房间加速，按原单人 0.015 格／tick（20 TPS 下 0.3 blocks/s）基准。多人、关闭的门及非相邻房间继续按原逻辑。
- 新增 `EscapeRoomsTest` 覆盖四个出口、开关门、单人／多人、空房和无关房间；Java 21 执行 `gradle --offline -p Mods/Zombies check packageStandalonePl` 通过，共 188 项测试（lib 18、大厅 7、PL 163），0 失败、0 跳过。单服包为 29,883,637 字节，SHA-256 `A430EDB22126BB591930780DC305296DB44CB477750706367070BD064B603F95`。本次未改客户端文案或美术资源；资源包源保持不变，独立包仍包含由该源生成的 `resources.zip`。本记录是构建与单元测试结果，不代表已完成无辅助客户端 R40 实战回归。

| 内容 | 旧服依据 | 当前状态和校验范围 |
| --- | --- | --- |
| 房间编号 | 新项目差异 | 从 `#1` 起发，最近归还优先；并发分配、防重复端口回滚、过期 UUID 无权归还、运行时锁有测试。 |
| 等待和旁观 | `map:waitlobby/tp_waitlobby`、`1s`、`quickstart`、`mainlobby:spectator/join`、`map:game/spectator` | 准入、加速倒计时、直接旁观和两种原重连分支已接通，旁观入场使用原聊天键。空房暂停对局计时，旁观者可以继续保持连接。原战斗中的音乐进入行为随音乐模块处理。等待区边界已复用床的退出入口。 |
| 地图和装饰 | 原世界区块、`map:game/start_lab` | 已导入区块，等待靶和主厅四窗按原坐标生成。旧服临时实体与领域状态逐项由 Java 重建。开局恢复原核心门封闭结构和交互点，设置原始价格。第 10 回合按旧服节奏逐层复制传送门。核心门按炸弹阶段降价，拉杆联动封门，返回后恢复初始价格。`ArenaTerrain` 从地图模板恢复主厅地板与守卫者底层。 |
| 背包和枪 | `inventory:inventory/wait_lobby`、`lab_start`、旧武器 `load`／`tick`／`slot` 函数 | 现有槽位、说明书、枪械射击、换弹、背包锁、起始刀和四把墙购枪已接通。72 种枪械数值／升级／模型目录、67 种枪声和 56 种弹道目录已用项目导出工具与只读旧源逐项 JSON 对比，三组完全相同。起始手枪已完成普通僵尸命中专项。其余枪械的穿透、反弹、散布和实战组合逐项验收。 |
| 刷怪 | `zombie:mob_spawn_list/lab`、`map:round/start_round`、`next_wave` | 游戏直接读取原 70 回合表。加速联机已在同一局由 R1 连续推进至 R70 胜利。窗口、传送门、巨人、熔岩和激光出生点按源波次选择。R32 按追加要求修正六条陨星投放的字段名并采用原定熔岩出生点。有 `spawner` 而数量为零的记录，旧递归在递减前执行一次，Java 保持一次。 |
| 战斗和经济 | `zombie:zombie/normal_zombie/0`、`electric/researcher/0`、`weapon:range/gun/damage/damage`、`map:window/` | 初始变体使用旧服生命、外观配方、伤害和通用命中金币。起始手枪已对照命中边界、挡墙、暴击、金币和同拍击杀结算。窗的移动和其他武器继续分项对照。已接通倒地、潜行救援、失利结算和本地 SQLite 结果。主厅商店、补弹、护甲机及胜利结算已接入。 |
| 倒地模型与救援 | `player_stat:revive`、`animated_java:player_display/animations/swing` | 六部件皮肤模型重放原导出的 71 帧矩阵；保留 `2.5` 格范围、`500` tick 等待及 `30`／`10` tick 两种救援速度。最近 `100` tick 内复活过的玩家用普通速度。空中倒地先找落座点，核心区标题为原红色，浮字计时先减刻再截断到一位小数。 |
| R10 魔像 | `zombie:skill/chaos/chaos_golem`、原 `animation_model_*` 数据 | 门开启动画和魔像出场已联机核对，动画包含 368 帧及八部件。导弹、震荡波、左手挥击、出场跳跃、步态、受击和死亡均有常速专项。专项分开触发动作，不等于 R10 无辅助整场；见后文。 |
| 掉落加成 | `map:round/powerup/lab`、`map:powerup` | 四项随机表和逐回合概率已接到怪物掉落。拾取统一发标题音效并应用持续计时、击杀、金币、修板、弹量和基础净化。净化同步降低实验室温度。购物狂潮已接入幸运箱折扣和滚动时序。 |
| 主厅交易 | `map:shop/summon/portal_lab`、`buy`、`interact/armor` | 按原坐标、价格、空槽顺序与回购关系处理。正常购买、持错枪拒绝、补弹、装备更新、余额不足和护甲屏幕均有联机验证，见商店专项。 |
| 熔岩阶段 | `map:area/lab/temperature`、`map:area/lab/floor/nether` | 温度采用万分之一度以下的定点累加，以 `100000` 单位表示 `1°C`。五层显示、档位、净化、枪伤、自然回复和地板计时已接入。R40 岩浆块地板根据核心门及阶段采用 12、20、5 点伤害，四角采样和十 tick 接触间隔。独立的岩浆液机制见下方专项。 |
| R30 守卫者 | `zombie:skill/nether/guardian` | 五场战斗、两次退潮、两次涨潮及音乐已接入。两个单独阶段合计 23 个动作，两个合招阶段合计 31 个动作，均在常速隔离房跑完整周期。移动、激光、中和护盾和召唤见专项。完整实战和逐帧画面仍在核验。 |
| R31–R39 | `nether/ashes`、`nether/spirit`、`remains` | 使用旧波次数据，已加载灰烬、灵魂敌人及地板转换。加速联机已走过 R31–R39。灰烬巫师、两种射手、陨星、堕落恶魂、灰烬、灵魂和虚空吞噬者已有专项对照。 |
| R40 火焰领主 | `zombie:skill/nether/firelord`、`map:music/firelord`、原角色及场景资源 | 阶段血线、同实体换段、旅行火焰、连射、光柱、色环、陨石／日蚀、耀斑、援军、灰烬使徒、灵魂指令者、护盾、两枚中和炸弹及 P5 逃亡均已有代码入口和分阶段常速／协议专项；后续发布记录覆盖较少／关闭粒子档、旁观声道、转场及撤离。相关证据见下方 R40 分项。**未宣称四条路线均由真人无辅助完成；压力下真人跑图仍待补。** |
| R40 核心逃亡 | `zombie:skill/nether/firelord/p5`、`map:door/portal_lab/core` | 20 秒撤离期、拉杆、50 台终端与 8 处支路拉杆、12 扇门、按原 XZ 界线判定并携带独立支路记忆的四种追逐路径、熔岩柱、塌陷板、弹射风扇、发射器和返回门已接通。灵魂火焰发射器按旧服当前配置同时在两处出售。终端和两种返回门已作常速联机对照。[四条路线](#r40-核心逃亡的原版客户端走位)均从全门关闭开始，用原版客户端按键走到 R41。 |
| R41 波次 | `machine/bionicszombie`、`worm/delta`、`worm/gamma`、`map:area/lab/floor/laser` | 原激光区地板的第 0 号版、仿生僵尸和两种蠕虫接到实际波次。伽马死亡时原位产生一只德尔塔。 |
| 升级机 | `map:shop/interact/upgradable`、`map:shop/upgrade`、原武器 `load` 和物品发放函数 | 使用原交互位置、1,500 金币价格、失败与成功文本。已接入六类枪械及小刀，按原弹量填满，保留同局回购。幸运箱装备的进阶随各装备实装。 |
| 火元素反应 | `map:area/lab/reaction/fire` | 四种元素使用原十种无序组合和来源规则。已接入地板、下界敌人、现有投射物和玩家枪击传递。可加元素的其他装备、技能和特殊机关随各入口接入。十种反应在 R39、R40 的粒子与声音，以及两回合的持续燃烧，已有成对联机对照。 |
| Monhan | `map:area/lab/monhan` | 角色、聊天、资料、补弹、复活、温度及展示柜已接到对局。武器存取共用枪械状态。定向及其维护已共用幸运箱的状态。错过的增益已有四人联机补买验证。 |
| 幸运箱模块 | `map:luckychest` 和原双箱动画 | 五档奖池及季节枪按原配置开放。双箱保留动画、购物狂潮、持有人领取和倒计时。奖品实装和联机对照见下文。其余枪械声画及首领交互见各武器条目。 |
| 高级地图机制 | 原 PL 场地、窗口、商店、区域、技能和 Boss 函数 | 增益、玩家设置、粒子档位和后期特殊武器已接入。验证明细见下方，四人加速连续回归覆盖 70 回合和胜利结算。指定场景已另作常速联机或客户端渲染专项，逐招画面和无辅助整局仍按下文分项核对。 |
| R42–R69 波次及后期敌人 | 激光区轮换地板，核子苦力怕、造物、巨人、彩虹敌人、观察之眼、核弹与拉姆达 | 525 波次及投放表静态对照；普通／衍生敌人、造物分支、R45／55／65 核弹、R50 观察之眼和 R60 拉姆达入场、双手弹幕、冲刺、激光、近挥、受击、血条及死亡分别有实现和专项，详见本页对应小节。R42–R69 的连续过关覆盖来自辅助推进；各专项目标布置和时序推进方式见各节。**仍缺完整无辅助 R1–R70 真人战局及若干高阶组合／场景压力下的输入手感复验；不能把波次表覆盖当成全部实战验收。** |
| R70 三段战斗 | `creation/origin`、`creation/titan`、`map:music/origin` 和 `map:round/win/0_0` | 起源／泰坦血线、锁段、转换与返回实体复用、支援机器人、界蚀球、五铲连发、追踪镐、三段巨剑、回旋激光、冲刺、寂灭、散射、落雷、掷剑、死亡射线、音乐和转场均有实现，源波次与多技能专项见 R70 小节。四人 R1–R70 胜局来自加速并辅助站位、清怪及首领血线，R70 各项战斗招式另有专项；**仍未进行完整真人无辅助 R70 战斗验收，专项组合外的所有可能碰撞／技能叠加也不应从单招通过推定通过。** |

## 独立服候场倍率面板与成绩提示

- 布局采用现役 `2026_10_27_20_56_04.mcpr` 的 `00:58:24.305–00:58:24.449`。标题为相对基准，抗性及伤害标签低 0.70 和 1.50 格，读数和同排按钮低 0.95 和 1.75 格。面向面板时 `<` 在左、`>` 在右，各离读数一格。红字居中，比标题低 2.90 格。录像中的按钮交互框为 `0.25 × 0.25`，与图标同坐标。准备区面板保留练习靶后方的位置，并将录像的相对布局转到当前朝向。 [原录像](</D:/FZB PL Revive/参考资源/Replay Mod资源/Replay_dx/replay_recordings_1/raw/2026_10_27_20_56_04.mcpr>)
- `AttributePanel` 使用原 `color.mcfunction` 的 20%–180% 共 161 个色值。标签及按钮透明度为 210，读数和红字为 185，均使用透明背景及文字阴影。任一倍率偏离 100% 显示红字，两项回到 100% 时移除。`show()`、`click()`、`hide()` 在游戏线程工作，开局仍由 `MatchModule` 读取 `MatchMultipliers`。中英文走现有资源键，面板有简体中文与符号兜底。 [联机坐标与色值](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/panel-evidence.json)
- `InstanceRuntime.standalone()` 把启动模式传给游戏，独立服等待人数上限读取服务端 `max-players`。包默认设为 2114，候场加入消息和计分板只显示人数。成绩广播的两条简体中文分别为「启用管理员权限，无法计入成绩。」和「使用了高级指令，无法计入成绩。」。`MatchEligibility` 继续按权限模式与实际指令处理是否写成绩。 [作弊独立服](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/cheats-wire.log) · [关闭默认管理员权限后的指令专项](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/normal-wire.log)
- 本轮用 Java 21 构建并部署两份 Mod 和共用资源包。从解压目录启动、联机及停止。正版验证配置下复用缓存启动成功。空目录首次下载在重试后补齐依赖并启动成功。联机覆盖单人和双人候场、离开后计数、双排左右按钮、潜行步进、红字出现与消失、手动开局和成绩排除。1.21.8 实机用随包中文资源渲染了 `100/100` 与 `50/160` 两种状态。2114 为软件配置上限，本轮的并发验证范围为两名等候玩家。 [标准倍率画面](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/visual/screenshots/panel-default.png) · [非标准倍率画面](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/visual/screenshots/panel-changed.png) [发布检查](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/release-checks.json) · [独立包](/D:/ZB_PLUGIN_SERVER/Server/PL/PL-standalone.zip)

## 20 TPS 常速分段

- `PL #12` 预置终极马格南，从 R14 清完 R14、R15 的 27、35 只怪，进入 R16 后团灭。另以同一正式包预置铁甲和终极马格南单跑 R16，四名客户端通过正常射击清完 32 只怪，其中有两只魔像，并收到 R17 标题。此两次使用常规受伤结算。[R14–R16 联机记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/mid-portal-client.log) · [R16 联机记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/paired-golems-client.log)
- 后续常速分段按用户指定使用 0% 承伤。`passability-probes.py zero-damage-waves` 在隔离房运行正式游戏包，再临时加载 `StageDamageQa` 和独立的测试兼容层。进入指定回合前只给四名测试角色设置 0%，护甲、原版受击动作、击退、状态、出怪和计时走正常入口。护盾保护原版和 Java 技能两路的红血及金血，也覆盖核心接触、彩虹擦伤、超级大炸弹和融合怪扣血。核弹和追逐等直接淘汰机制依各自的目标条件运行。
- `PL_QA_FIRST` 为起跑回合，`PL_QA_TARGET` 为脚本等待的下一回合标题。复用该目录原有的 `fixture.gradle` 编译 `src` 下的测试源码，脚本退出后移除隔离房测试 JAR。开跑验证原版命中进入受击计时，并与 Java 伤害分别确认红血、金血保持原值。[测试入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py) · [第一个 0% 受击自检](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r17-r20.log)

- 0% 分段使用同一发布包从 R17 清完 R20。四轮客户端分别收到 37、35、38、49 只怪，R19 的三只魔像与 R20 终极紊乱僵尸都通过正常枪械战斗。四人均以 20 点红血进入 R21，期间实际付费补弹四次。服务端共拦截 392 次原版伤害结算、379 次 Java 技能或场地结算，计数含开跑自检。[客户端](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r17-r20-client.log) · [服务端](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r17-r20.log)
- 第二次从 R20 起跑，读取首领状态确认 75% 血线后的激光、50% 血线后的强力放电均由实战枪击触发，最后归零并清场接到 R21。随后清完 R21、R22 的 36、40 只怪，收到 R21 运输机预告。R23 实际接收了全部 39 只怪，采完出场后结束这轮。后续常速从需核验的片段直接起跑。整局流程继续沿用加速回归。[客户端](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r20-r23-client.log) · [首领时序](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r20-r23.log)

## R70 支援机器人与大雷血线

2026 年 12 月 6 日发布 `54FE80532280EF7D3D3FA3A5E7C4AF50A93FB208FF0AE9F1DA5F58763CDFBBD9`。139 项 Java 测试通过。地图区块与大厅、PL 资源包的原哈希均通过复核。
[发布和 SQLite 校验](/D:/ZB_PL_QA_20261203/r70-origin-robots/release.json) · [构建记录](/D:/ZB_PL_QA_20261203/r70-origin-robots/deploy.log)

- 以现役 `origin/robots/tick`、`spawn`、`resume`、`support_tick`、`heal`、`armor_regen`、`armor_apply` 和 `lightning/lock_health` 为基准。P1 从出场次拍计时，1,500 拍时检查首波。P3 接续 P1 自首次成功召唤起的拍数，P1 未召唤则从战斗开始计数。返场显露当拍计作 P3 首拍。每阶段各最多一波，每种机器人按 80 格内存活、倒地参战者人数加二计算，最多五只。两种各 41 个原抽样坐标逐项匹配，每只 500 生命、40 护甲。
- 大雷锁住 6,750／2,250 的生命下限。新生每只每 20 拍恢复 13.5 生命，篡改每只回 0.04 护甲，枪击照常扣除阈值以上的生命。原普通敌人的秒杀掉落加成也作用于机器人，实际击杀结算 50 基础金币。
- `PL #12` 以 20 TPS、0% 承伤、两名参战者和两名旁观者直接测 R70。P1 含一名倒地者，每种四只，清场后等满 1,500 拍仍只出一波。P3 继承 675 拍等待，显露当拍剩 674 拍，一名有效参战者得到每种三只。两段大雷都复现正常治疗、分数护甲、实际步枪打掉超出血线的生命和血线拦截。P3 实际拾取秒杀并一枪击杀满 500 生命的新生，到账 50 金币；下一秒只剩两只新生治疗 27 点。P3 另通过立即重查召唤资格核对清场后的上限。[Java 场景](/D:/ZB_PL_QA_20261203/r70-origin-robots/origin-robots.log)
- 四个客户端收到的包核对了标题停留 60 拍、标题与副标题顺序、中文和英文资源包对应文本键、聊天参数及个人位置的提示音。80 格内旁观者正常接收，范围外参战者和旁观者都跳过。中英文六个相关键与原语言源的值一致。 两波累计 36 个生成音效封包的位置也与各机器人脚点一致。[客户端封包](/D:/ZB_PL_QA_20261203/r70-origin-robots/origin-robots.json)
- 专项辅助了站位、临界血量、泰坦战斗和清场。P1 首波、P3 继承等待和机器人的支援周期使用实际时钟，血线以上的扣血及秒杀最后一枪由客户端输入。通过 `passability-probes.py origin-robots` 复跑，同目录 `fixture.gradle` 编译探针，测试版仅装在隔离房。[专项入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)
- `PL #14` 用同一发布包通过四人加速 R1–R70，辅助清怪、站位、解题和血线，SQLite 保存一场四人胜利。`PL #17` 用正式包通过商店、旁观、重连、救援、失利和重开。[加速回归](/D:/ZB_PL_QA_20261203/r70-origin-robots/PL-14-full.log) · [正式房流程](/D:/ZB_PL_QA_20261203/r70-origin-robots/PL-17-client.log)

## R70 界蚀球实战与泰坦冷却

2026 年 12 月 6 日发布 `EA3126FF63C907628EF7CDB2546FE377CEF8375AC8B27FF38F32095CF0321754`。139 项 Java 测试通过，地图区块与两份共用资源包未变。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-release.json) · [构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-release-build.log)

- 现役 `titan/tick`、`melee/ordinary_tick` 和 `melee/tick` 在进入界蚀球的保护分支前消耗落雷与两种近战的冷却。`OriginEncounter` 在 68 拍蓄力及收招期调用 `TitanCombat.tickCooldowns()`，只推进这三个计时。就绪的落雷在泰坦恢复后的首拍施放，仍由原独立控制器处理分批落点。
- `PL #12` 的三个 20 TPS 场景使用客户端右键实际射击，检查半血锁定、第 8 拍暗红发光和可见缓慢 II、第 48 拍发球以及发球后 20 拍恢复承伤和行动。冷却从 30／60／32 推进到 −38／−8／−36，恢复后下一拍生成四个首批落雷点。实际射中飞行中的球扣 2 点生命，并给射手 20 拍缓慢 256。实际射中已恢复的泰坦扣 2 点生命。[修复前冷却](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-before.log) · [实战比较](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-comparison.json)
- 同一脚点发球的六个声音与 2026 年 10 月 20 日的录像匹配。脚点四声，球的出生点两声。录像中最先三次低音信标声相对发球为 494／995／1,484 毫秒，Java 在对应的第 10／20／30 拍从相同球壳位置发声。两个客户端分别核对三个场景的 1／4／21 次飞行声。[原录像声音采样](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-replay-sounds.json) · [长距离飞行封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-wall.json)
- 球在恢复前第 14 拍或恢复后第 47 拍被击破时，泰坦当拍解除缓慢并发出 50 条爆裂射线。提前击破时仍按原时钟在第 20 拍恢复承伤。放任球飞行时，第 214 拍自然撞墙，两名 0% 承伤参战者进入 R70 失利并各记一次死亡。测试预置临界血量、站位和瞄点，击破分支为最后一枪设置球的剩余生命。[提前击破](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-early.log) · [恢复后击破](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-broken.log) · [撞墙结算](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-wall.log)

- `PL #14` 用发布包完成四人加速 R1–R70，复查起源 9,000 生命、P1／P3 每种 500 生命及各自一次召唤、泰坦界蚀球、起源返场和胜利入库。整局辅助了清怪、站位、解题及血线。`PL #17` 不带测试插件，通过商店、直接旁观、重连、救援、失利及重开。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-release-PL-14-full.log) · [正式房流程](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/titan-eclipse-release-PL-17-client.log)

## R40 终端反馈与追逐判定

2026 年 12 月 6 日发布 `310FD13D9AFB10DADD64991D293270FEE70C5935A40C34777A0E0C8DBB1B5175`。139 项 Java 测试通过。已复核地图区块、PL 与大厅共用资源包及单一游戏入口。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-release.json) · [构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-handoff-release-build.log)

- 现役终端的 `interact` 和 `finish`、`lever`、`doors/queue` 与 `doors/open` 作为对照。一次原版右键给实体发出带命中位置的交互和普通交互。核心拉杆、终端和支路拉杆消费这两条输入，只用普通交互执行操作。原先一次点击可能重复提示未供电、忙碌或已拉动，打开空闲终端时也会立即收到一条忙碌提示。
- `EscapeTerminals` 解题或拉杆成功时，先发 60 拍的空主标题，再发成功音、聊天进度和副标题。撤离预警和进度副标题都通过 `MatchNotices.replaceSubtitle()` 尊重正在生效的全屏色屏。`EscapeDoors` 保留 100 拍倒计时，同一拍排队的门按排队顺序打开，各支路独立。
- `PL #12` 用两名 1.21.8 协议客户端和现役原函数在 20 TPS 对照。一次右键只发一次锁定、别人占用或拉杆已完成的反馈，空闲终端只打开一次。两名客户端共比较 116 条按序反馈，覆盖解题、提示音、空标题、聊天与副标题、近远开门声音、爆炸粒子及全屏色屏保护。第一扇门在第二台终端解完后排队。第 99 拍恶魂触门会失败，第 100 拍开门后可以通过。同一拍排队的 `1b`、`2b` 依次打开。测试布置题型与测试位置，并在门边采样追逐判定。[逐项比较](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-handoff-comparison.json) · [修复前封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-handoff-before.json) · [现役原函数封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-handoff-reference.json) · [Java 修复后封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-handoff-java.json)
- 两次隔离房从核心供电推进到恶魂追逐末步，分别从 `601`、`701` 的末节点前布置恶魂。0% 承伤下两局仍通过正式对局逻辑进入 R40 失利，四个客户端视角各收到失利标题并进入旁观，SQLite 记录每位参战者恰好一次死亡。`701` 局中已有的一次倒地被保留。[追逐终点结算](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-endpoints-results.json)

- `PL #14` 用发布包加速跑完四人 R1–R70。R40 从闪光弹及 23 个 50 生命的发射器检查推进到返回，接入 R41。四人胜利已写 SQLite。此局辅助了站位、清场、解题与首领血线。`PL #17` 用发布包通过开局、交易、旁观、重连、救援、失利与重开。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-release-PL-14-full.log) · [正式房流程](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/escape-release-PL-17-client.log)

## R40 锁血、在途陨石与第二枚炸弹

- 现役 `zombie:tick` 先执行 `firelord/phase_lock`，之后才推进首领技能。Java 的 `FirelordEncounter.beginShieldIfReady()` 在发起新招和生成下一批追踪陨石前读取血线及当前动作。首次护盾血线和红蓝圈同时到期时，修订前额外开启了红蓝圈，修订后直接返台。已开出的红蓝圈仍按原规则配对，实测两名持有人各获得 20 点金血，下一拍开始护盾转场。太阳耀斑第 200 拍完整播放，护盾在下一拍启动。各次交接沿用同一个首领。
- 第三阶段已落标的追踪陨石由 `FirelordEclipse.tickEffects()` 继续推进，新投放由 `tickMeteorClocks()` 独立调度。进入第二次护盾当拍就清空尚未释放的批次。调用实际开火入口的对照中，旧 Java 在交接拍额外落标 4 个，修订后为 0。交接前已落标的一颗在两版均落下，按原罩伤扣除 24 点生命。
- 第二次护盾到场后第 80 拍开始军团，第 300 拍发第一条扫场陨石预警。两份 Replay 导出从护盾聊天到首条陨石预警的接收间隔分别为 14.502、15.066 秒。隔离房直接执行现役 `p2/warn` 并核对第四阶段的实际封包。修订后四名客户端按原序收到 60 拍时长、主标题、副标题、聊天及最后的音效。此前 Java 会先清屏，先发副标题，并在聊天前播放预警音。 [现役录像导出](</D:/FZB PL Revive/replay分析/tmp/r40full/full_meteor_titles.txt>) · [第二份录像导出](</D:/FZB PL Revive/replay分析/tmp/r40full/1023_meteor_titles.txt>)
- 第二枚中和炸弹实际下落期间仍有扫场陨石。爆炸时清空该批未完成的陨石并移除护罩，同一个中和恶魂解除载弹并接入核心逃亡。四名 1.21.8 客户端在 20 TPS、0% 外来承伤下验证。专项布置血量、目标、兵团波次与部分时钟，由正常枪击压到血线。 [修订前封包](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/r40-phase-flow-before.json) · [修订后封包](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/r40-phase-flow.json) · [已有红蓝圈与转场复测](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/r40-phase-flow-pairing.log)

- 2026 年 12 月 6 日部署正式包 `FF3399F0EE2090D4A22265C3EDDF7FE63364FB7D93F0FA52EA89B28D57EE58AD`。140 项 Java 测试通过。地图区块及大厅、PL 两份资源包通过哈希校验。`PL #14` 四人加速 R1–R70 胜利并入库，使用清怪、站位和首领血线辅助。`PL #17` 通过开局、商店、直接旁观、重连、救援、失利及重开。SQLite 核实两场均有四条参战记录。 [发布校验](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/release.json) · [四人整局](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/PL-14-full.log) · [正式房流程](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/PL-17-client.log)
- 复跑使用 `passability-probes.py r40-phase-flow-pairing`，`PL_PASSABILITY_FIXTURE` 指向 `r40-phase-flow-fixture.jar`。夹具载入原扫场陨石预警函数作对照。专用测试插件在停服时移除。 [复测包](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/r40-phase-flow-fixture.jar) · [复测入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)

## R40 预警与色屏覆盖顺序

- 对照现役 `p3/eclipse/arrive`、`p3/eclipse/redscreen`、`p3/meteor/warn`、`p2/bomb_begin`、`p2/warn` 和 `p4/meteor/warn`。日蚀到场和炸弹标题停留 100 拍，扫场与追踪陨石停留 60 拍。日蚀到场依次发送时长、主标题、副标题、聊天、首领位置的唤魔者音、战区内的个人提示音。其余战斗预警按相同标题顺序，聊天后播个人提示音。
- `MatchNotices.directTitle()` 按原脚本顺序写标题，并保留色屏计时。战斗预警和日蚀红屏直接更新标题。原服 P5 撤离函数按 `title.color.enable` 筛选，P4 预警覆盖标题后仍保留该筛选。日蚀红屏与追踪陨石在同一拍时，先发红屏再发陨石标题。三名符合资格的冒险参战者于第 12 拍收到 100 拍凋零 III，含一名在战区外的玩家。旁观者仅收到相应预警。
- `PL #12` 用四个 1.21.8 协议客户端、20 TPS 和 0% 外来承伤核对上述旧函数和正常 Java 技能入口。第一枚炸弹复查七段爆发声、单次护罩扣 4,777 点及战区内无罩冒险玩家的技能伤害队列，保留原中和炸弹来源。场景布置了目标站位、阶段和临界时钟。 [修订前封包](/D:/ZB_PL_QA_20261203/r40-warnings-qa/r40-warnings-before.json) · [修订后封包](/D:/ZB_PL_QA_20261203/r40-warnings-qa/r40-warnings.json) · [场景日志](/D:/ZB_PL_QA_20261203/r40-warnings-qa/r40-warnings.log)
- Java 21 部署到 PL 模板，包 `B143D96E663809588DC2A999F79C73144340B45C31FE96CD045638885FE9EAE7` 通过 140 项测试。两份资源包和地图区块通过哈希核对。同包 `PL #14` 四人加速从 R1 连续到 R70 并获胜，R1 标题到胜利约 6 分 43 秒，使用清怪、站位和首领血线辅助。`PL #17` 复测开局、交易、直接旁观、重连、救援、失利及重开。SQLite 两场各有四名参战者。 [部署日志](/D:/ZB_PL_QA_20261203/r40-warnings-qa/deploy.log) · [四人整局](/D:/ZB_PL_QA_20261203/r40-warnings-qa/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r40-warnings-qa/PL-17-client.log) · [发布校验](/D:/ZB_PL_QA_20261203/r40-warnings-qa/release.json)
- 用 `passability-probes.py r40-warnings` 复跑。`PL_PASSABILITY_FIXTURE` 指向本轮保留的 `r40-warnings-fixture.jar`，`PL_PASSABILITY_REPORT` 指向记录目录。脚本从现役旧服读取原函数，退出时移除隔离房测试插件。 [复测入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py) · [现场测试源码](/D:/ZB_PL_QA_20261203/r70-floats-visual/src/R40WarningsQa.java)
- 本轮按现役波次表、运行入口及既有实测建立 31 项 [PL 交付验收清单](ACCEPTANCE.md)。当时按现役结果逐项核对 525 个波次条目、1,360 条原投放记录，六条原漏拼记录跳过。交付后按追加要求恢复，见 [R32 恢复陨星投放](#r32-恢复陨星投放)。其余投放覆盖 160 个初始 ID，154 项映射到配方、6 项走独立事件。明写的生命、速度、暴击倍率和抗击退，以及 15 个变体速度、两条恶魂宏生命已对照。护甲、模型、掉落和衍生行为的剩余证据登记在第 15 项。 [波次对照](/D:/ZB_PL_QA_20261203/r40-warnings-qa/wave-source.json) · [配方对照](/D:/ZB_PL_QA_20261203/r40-warnings-qa/mob-source-map.json)

## R40 常速战斗至核心追逐

- `PL #12` 使用发布包 `D5C1116249372F64D04E7D81184913D3489D2CADDA2D427675BA23D983376951`。四个 1.21.8 客户端以 20 TPS 和 0% 外来承伤从 R40 第 0 波走到 P5 追逐。测试布置队员站位，经武器命中入口压首领血线及击杀援军，通过正式大门和主开关的交互入口进入核心。五个阶段的时钟自然推进。[阶段和位置记录](/D:/ZB_PL_QA_20261203/r40-chain-qa/firelord-chain-server.json) · [场景日志](/D:/ZB_PL_QA_20261203/r40-chain-qa/firelord-chain.log)
- 从现役 `grid_init`、`grid_order_init`、`volley1` 取样，对照 91 个候选点及向南扫场的行间交错规则。旧函数、P2 三轮实战和 P4 首轮各产生 51 个不重复影子。第 62 拍起每 3 拍一批，前七批各 7 个，末批 2 个。P3 实收 54 个按三名战区内参战者实时站位生成的追踪影子。四个客户端核对标题、时长、聊天、战区内的提示音和爆炸交接音。[旧落点记录](/D:/ZB_PL_QA_20261203/r40-chain-qa/firelord-sweep-reference-server.json) · [封包记录](/D:/ZB_PL_QA_20261203/r40-chain-qa/firelord-chain.json) · [核对摘要](/D:/ZB_PL_QA_20261203/r40-chain-qa/comparison.json)
- P4 护盾到场后第 80 拍开启军团，第 300 拍发出首轮陨石预警。两枚炸弹各自落地，第一枚把门价降到 1,073,741,824，第二枚使核心门免费。P5 在破门第 550 拍让同一只中和恶魂载上火焰领主。恶魂在 P2、P3、P4、撤离及载人追逐时共发出 12 枚闪光弹，载弹期间保持停火。 [对照摘要](/D:/ZB_PL_QA_20261203/r40-chain-qa/comparison.json)
- `passability-probes.py firelord-chain` 复跑整段。`firelord-sweep-reference` 单独采现役扫场。隔离房复用测试源码和小型测试包。[场景源码](/D:/ZB_PL_QA_20261203/r70-floats-visual/src/FirelordChainQa.java) · [复跑入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py) · [隔离测试包](/D:/ZB_PL_QA_20261203/r40-chain-qa/firelord-chain-fixture.jar)

## R40 四条逃亡路线复测

2026 年 12 月 6 日，`PL #12` 使用正式包 `8FEFC2BE204477BB617EB1414BF12CB2BDBAAEF5CB1272395E9487D77331CD04`，以 20 TPS 和 0% 外来承伤直接进入 R40 核心逃亡。1.21.8 客户端加载同版中文资源包。测试布置起始阶段和队友站位，三名队友通过实际终端和拉杆交互解谜，主跑者按录像轨迹引导使用原版移动和跳跃。从十二扇大门全部关闭开始，每场实际穿过六扇门，解锁至各门开启均为 100 拍，恶魂在破门第 550 拍载上火焰领主。四场均从相应颜色的门回到 `(300.5,100,132.5)` 并进入 R41。每场结束时四名参战者均为 20 点生命。原版、Java 技能和核心接触三个承伤入口合计记录 2,208 次归零，追逐淘汰仍走正式逻辑。 [结构化结果](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/current-route-results.json) · [追逐终点专项](#r40-终端反馈与追逐判定)

| 路线 | 实际通行的方块大门 | 返回门 | 联机记录 |
| --- | --- | --- | --- |
| 东→东 | `1a–6a` | 红 | [服务端记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-aa/result.log) |
| 东→南 | `1a–3a → 4b–6b` | 紫 | [服务端记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-ab/result.log) |
| 南→东 | `1b–3b → 4a–6a` | 红 | [服务端记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-ba/result.log) |
| 南→南 | `1b–6b` | 紫 | [服务端记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-bb/result.log) |

东→南和南→南从 `5b` 前的岩浆沟分别升至约 Y=93.79 和 Y=93.74，均实际落脚在西侧的 Y=92 踏板。静态对照现役服的 21 处塌陷板、18 个熔岩柱的升力范围及 36 层模型、4 处风扇的高度与 24 帧粒子偏移、3 处黏液块的坐标与 36 帧尘粒偏移，均与 Java 定义一致。真人分工解谜和连续追击的节奏继续单独验收。 [东→南位置采样](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-ab/native-route.csv) · [南→南位置采样](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/route-bb/native-route.csv) · [地物对照](/D:/ZB_PL_QA_20261203/r70-floats-visual/r40-current-routes/terrain-source-compare.json)

使用 `escape-parity/run.py aa ab ba bb` 复跑。`PL_QA_ZERO_DAMAGE=1` 激活 0% 外来承伤，隔离房启动前清除四个测试账号本场沿用的存档，停机后恢复原件。`PL_NATIVE_REPORT` 指定证据目录。运行器使用同版模板 JAR 和资源包，测试类独立装入隔离服及复用客户端，退出时清除。源码改动后用同目录的 `fixture.gradle` 编译，`PL_ESCAPE_QA_SRC` 指向该目录的 `src`，另从 `r70-floats-visual/src` 引入 `StageDamageQa` 与受伤兼容层。 [复跑入口](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/escape-parity/run.py) · [夹具配置](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/escape-parity/fixture.gradle) · [清理记录](QA-CLEANUP.md#2026-年-12-月-6-日清理结果)

## R30 熔岩海开幕与双守卫者起手

2026 年 12 月 6 日部署 `5EAE47911CCD73B9C5237298028E82D08F8D5DBBE311E949D33060601F84F90E`。139 项 Java 测试通过。地图区块和大厅、PL 共用资源包的校验值与上次发布一致。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-release.json) · [构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-opening-release-build.log) · [部署记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-release-deploy.log)

- 现役 `map:round/tick0` 与 `map:round/trigger/wave0` 在第 11 波派发后，等常规敌人清完再接入守卫者。`RoundModule` 保留末波已结束的拍首状态，确保无残敌时下一拍才发出警报，有残敌时继续等待。`GuardianTerrain` 先用原 Y=185 和 Y=140 模板复位下层与地面。门户旁观察者调用原版放置逻辑，清掉克隆模板上的持续供电状态。
- `GuardianEncounter` 按原顺序派发主标题、副标题和提示音。开幕第 200 拍揭开熔岩海、播放音乐并标出四座平台，第 220 拍的聊天提示与平台轮廓在同一拍派发，第 400 拍升起岩浆，第 440 拍迎来首只守卫者。
- 三次双守卫者同台使用现役 `zb.zombie.spawn.0`，每次四道背景闪电。初次合招第 60 拍播放提示音及相克说明。`GuardianFighter` 用 Java 坐标推进原本由乘载实体控制的每拍 0.1 格上浮，液流和碰撞不会拖偏上浮高度。两个合招段上浮完成后由 `PairedGuardianPlan` 等满 20 拍再起手。
- `PL #12` 在 20 TPS 下对照现役原函数和 Java。第 11 波后六批主要声文提示按第 1、61、201、221、401、441 拍发出，四座平台共 20 轮、5,440 个轮廓粒子包。两段首攻都在第 46 拍浮出、第 66 拍开始移动。专项留下一只怪至第 12 拍，经枪械伤害入口打掉后第 13 拍才触发警报。开幕从末波起测，双守卫者从各自登场点起测，核对到首次移动。[逐拍比较](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-opening-comparison.json) · [现役原函数](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-opening-reference.log) · [Java 场景](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-opening-java.log) · [最后一只怪](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-opening-last-enemy.log)

- `PL #14` 用包含上述开幕和起手调整的候选包 `09AB7174` 走完四人加速 R1–R70，并保存胜利和四条参战记录。本次发布包保留双锁阶段原有的下沉判定顺序，重复通过 20 TPS 开幕与起手比较。`PL #17` 用发布包验证商店、旁观、重连、救援、失利结算和重开。[加速回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-release-PL-14-full.log) · [正式房验收](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/guardian-release-PL-17-client.log)

## R30 常速五场战斗与两次平台补弹

- 2026 年 12 月 6 日，`PL #12` 四名 1.21.8 客户端以 20 TPS 和 0% 外来承伤从 R30 开幕走到 R31。开幕后 440 拍进入首战，两次涨潮各 1,056 拍。四批平台验证了搭台相对上移，两名预置倒地队员分别在涨潮交接时进入旁观并于 R31 复活。四个客户端收到开幕和潮汐提示、前奏、循环及 R31 标题。岩浆处先上移一格，再收到 `+1.25028` 的竖直速度。测试预置站位、从末波开始，并通过武器伤害入口加快守卫者血线。 [阶段与移动封包](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/guardian-chain.json) · [现场日志](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/guardian-chain.log) · [原版客户端落点](#r30-r40-与武器时序回归)
- 现役 `warped/1/end` 和 `crimson/3/platform/26` 各从存留平台选一点，在其上方两格掉补弹。第二次退潮结束时在双守卫者入场后掉落，第一次涨潮结束时在下一组双守卫者入场前掉落。`GuardianEncounter.dropPlatformAmmo()` 复用正常加成入口。本场两个落点分别为 `(301.5, 85, 138.5)` 和 `(301.5, 89, 155.5)`，两处都在对应交接拍生成，其他交接未额外生成补弹。 [发布记录中的阶段与坐标](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/release.json)
- 两块新台在每层共用一个边角。采用旧 `floor/platform/0` 和 `floor/platform/clear` 对照 Java 搭台及回收，验证全部 172 个方块。退潮层和两层低台共转为 123 格熔岩，49 格新上层完整保留。 [重叠平台对照](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/guardian-platform-overlap.log)
- 同一发布包 `D5C1116249372F64D04E7D81184913D3489D2CADDA2D427675BA23D983376951` 通过 141 项 Java 测试、`PL #14` 四人加速 R1–R70 胜利和 `PL #17` 正式房流程。两场各在 SQLite 保存四名参战者。模板地图及两份资源包通过哈希校验。 [发布与结算](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/release.json) · [四人整局](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r30-chain-qa/ammo-matched/PL-17-client.log)
- 从隔离房运行 `passability-probes.py guardian-chain guardian-platform-overlap`。`PL_PASSABILITY_FIXTURE` 指向本轮单独保留的测试包。 [运行脚本](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py) · [场景源码](/D:/ZB_PL_QA_20261203/r70-floats-visual/src/GuardianChainQa.java) · [复跑测试包](/D:/ZB_PL_QA_20261203/r30-chain-qa/guardian-chain-fixture.jar)

## R21 温度提示时序

2026 年 12 月 6 日部署 `7D3240391349CC8BF29F66404C5F5BDD8252A10F5FD36F69BCD30DD112066917`。139 项 Java 测试通过。[构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/nether-entry-build.log) · [部署记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/nether-entry-deploy.log)

- 现役 `map:round/start_round/temperature` 在 R21–R40 各回合开始时重建温度表。`map:round/trigger/nether/temperature` 在 R21 第 1 波再刷新一次，播放一声环境音和 `zb.area.nether` 聊天提示。`RoundModule` 使用原波次分派该提示，`TemperatureModule` 负责重建显示及发送声文，延续现有温度状态。
- `PL #12` 从同一场景分别启动前后两版。旧 Java 包的提示和声音比 R21 标题早约 16 毫秒，且温度表只刷新一次。修正后标题出现时可见温度表，约 5.02 秒后收到一次提示、一声环境音和第二个交互实体。[修复前](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r21-r21-cue-before-client.log) · [修复后](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/zero-damage-r21-r21-cue-matched-client.log)
- `PL #17` 用发布包验证了开局、枪械、交易、直接旁观、重连、救援、失利与重开。SQLite 记录本局四名参战者。原地图与两份资源包校验值一致。[正式房联机验收](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/nether-entry-PL-17-client.log) · [发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/nether-entry-release.json)

## 核心门与温度说明的右键

2026 年 12 月 6 日部署 `B0B6080D6646CA30A6218E269DCA5348F499E81EFA8572D3C5950B29949DC127`。139 项 Java 测试通过。[构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-final-deploy.log) · [发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-final-release.json)

- 核心门和温度表对照现役 `interaction:detect/right_click`、`map:door/tick0` 和 `map:area/lab/temperature/tick0_0`。`PortalLabRuntime` 在普通实体互动时分别调用 `CoreDoor.use()` 与 `TemperatureModule.help()`，同一次实体右键只给一次反馈。
- `PL #12` 用原版右键的两个互动包验证核心门锁定、第二枚中和炸弹后免费开启和 R21 温度说明。锁定时一条拒绝，免费时开门统计加一、广播一次，温度表发出原八行说明。并复查升级机的成功、满级和余额不足三个分支。[修复前](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-interactions-before.json) · [修复后](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-interactions.json)
- 本版 `PL #14` 四人加速通关 R1–R70，`PL #17` 完成正式房流程，额外检查升级机及核心门一次右键各收到一条拒绝提示。两局分别记录 R70 胜利与 R1 失利，均有四名参战者。全关测试使用站位、清怪和血线辅助。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-final-PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-final-PL-17-client.log) · [SQLite 摘要](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/lab-final-results.csv)
- `PL #12` 预置金甲、终极马格南和金币，从 R11 开始以 20 TPS 推进三个完整回合。四个客户端实际接收 30、27、34 只怪物，在 R13 打掉第二只魔像后进入 R14。夹具只负责开局预置，初始门户按原序列开启，战斗由客户端的走位、枪械、救援和商店交互推进。[常速分段](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-waves-client.log)

## PL 等待、练习靶与返场坐标

- 现役 `map:waitlobby/tp_waitlobby`、`map:game/spectator`、`rejoin_0` 和 `tp_back` 同用 `tp @s 300 92 168 180 0`。`PL #12` 的实际客户端先接到旧 Java 的 `(300,92,168)`，再执行原命令接到 `(300.5,92,168.5)`。两者朝向均为 `180°`、仰角为 `0°`。`PortalLabMap.enter()` 现在从同一 `BlockPos` 取底面中心，覆盖等待、直接旁观、等待下回合的重连及 `MatchModule` 的复活入口。 [修复前位置记录](/D:/ZB_PL_QA_20261203/entry-position-qa/entry-position-before.json)
- 原 `tp_waitlobby` 在 `positioned 300 92 158 rotated 0 0` 调用 `zombie:zombie/train/0`。练习靶按 `(300.5,92,158.5)` 出现，两行浮字与靶共用 X/Z，分别高出 `2`、`2.5` 格。客户端在进场角度直接开火时实际收到该训练靶的受击事件，并走正常左键装填。 [修改入口](ENTRYPOINTS.md#pl-修改入口)
- `PL #12` 以实际客户端验证四人等待、首波、直接旁观单条提示、参战者中途重连、R2 复活再传回该位置及保留枪械。R1 到 R2 辅助清怪以触发复活，等候和训练用默认 20 TPS。 [联机检查](/D:/ZB_PL_QA_20261203/entry-position-qa/entry-phase-client.log) · [服务端记录](/D:/ZB_PL_QA_20261203/entry-position-qa/entry-phase-server.log)

- 2026 年 12 月 6 日正式包 `30F2D9E57FA8F86393FFF9382461375C3CD69A860F50D954475E171B25D086BF` 包含返场、练习靶、幸运箱与击打棍修正。139 项 Java 测试通过，原地图区块及大厅、PL 资源包通过哈希校验。`PL #12` 同包复测四季枪及击打棍领取。`PL #14` 四人加速完成 R1–R70 并保存胜利，测试辅助清怪、血线及站位。`PL #17` 通过开局、交易、旁观、重连、救援、失利及重开，两场均核对到各自四名参战者。 [发布摘要](/D:/ZB_PL_QA_20261203/entry-position-qa/release.json) · [装备复测](/D:/ZB_PL_QA_20261203/entry-position-qa/lucky-rare-after.log) · [四人整局](/D:/ZB_PL_QA_20261203/entry-position-qa/PL-14-full.log) · [无测试插件的房间](/D:/ZB_PL_QA_20261203/entry-position-qa/PL-17-client.log)

## 升级机单次右键反馈

2026 年 12 月 6 日部署 `D1D3E6D7C05BC35C319332D2A1433FBCA9787349B6F6C69D4E2BEEF73A6E75C8`。正式包通过 139 项 Java 测试。[构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-final-deploy.log)

- 现役服在 `interaction:detect/right_click` 读取一次普通实体互动并清除记录。原版客户端一次右键升级机包含命中位置和普通互动包。`PortalLabRuntime` 现在只在普通互动时调用 `UpgradeMachine.use()`，扣费、装备上限及弹量沿用同一交易入口。
- `PL #12` 用一次完整的右键验证三个分支。基础马格南支付 1,500，升级后弹量为 120。对已达上限和余额 1,400 的拒绝各显示一次。修正前成功升级多一条满级提示，两个拒绝分支各提示两次。[修复前封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-click-before.json) · [修复后封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-click.json)
- `PL #17` 正式房在 `connection.cjs --shops` 中验证同一次原版双包点击只收到一条余额不足提示，随后完成救援、失利入库和重开。[正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-final-PL-17-client.log)
- 同版四人按 20 TPS 从等待区出发，清完 R1–R12。三次升级用原版双包交互，付实战金币把马格南升至 120 发。首次混合波次中的投弹与爆裂怪进入正常战斗，队伍在 R13 失利，SQLite 记录四名参战者。脚本按客户端收到的实体数据瞄准，并操作预设走位。[常速记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-final-natural-client.log) · [服务日志](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/upgrade-final-natural-server.log)

## R20 首领开场闪电

2026 年 12 月 6 日部署 `19DA6CBAC1CAD34E57822A154B7F555A834AB24E38F67D52355FC414F1058967`。单个 `Zombies.jar` 通过 139 项 Java 测试。[构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-deploy.log) · [发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-release.json)

- R20 最后一波调用现役 `zombie:zombie/chaos/ultimate_chaos_zombie/0spawn`。隔离房触发完整原召唤与 Java `CombatMobs.spawn()`，确认开场闪电位于 `(300.5, 110, 120.5)`，Java 原偏差各半格已修正。专项固定的首领生成位置在两边均为 `(301.5, 92, 150.5)`。同一测试复核 R10 魔像出生与背景闪电。[修复前](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-spawn-before.log) · [修复后](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-spawn.log)
- `PL #17` 使用本版正式包通过等待、训练、商店、直接旁观、重连、救援、结算和重开。`PL #14` 用本版完成 R1–R70 四人加速回归，辅助站位、清怪和血线。SQLite 核对 R1 失利和 R70 胜利分别入库，每局四条参战记录。[正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-PL-17-client.log) · [全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-PL-14-full.log) · [结果摘要](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-results.csv)
- 同版 `PL #17` 以 20 TPS 连接四名普通权限的协议客户端。使用客户端走位、开枪、装填和互动清完 R1–R10，实际生成 227 只怪，R10 的 31 只含一只魔像。队伍实战赚金买到一把步枪、四把马格南、三套皮甲，并补弹一次。收尾存活玩家绕场打掉魔像，正常推进至 R11。联机脚本自动瞄准及走位，在 R11 标题后结束。[常速记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-natural-client.log) · [服务日志](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/ultimate-final-natural-server.log)

## R10 魔像出场坐标

2026 年 12 月 6 日部署 `92BFE1FB8B8FA3B2A0B80E3C2B6A23FF009D2675C6D424998C8761D9D5756D86`。139 项 Java 测试通过。[构建记录](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-final-deploy.log)

- 在 R10 原入口 `zombie:zombie/chaos/chaos_golem/0portal` 对照到现役导航体、可受击外壳和模型初始位置均为 `(300.5, 100, 126.5)`，背景闪电为 `(300.5, 110, 120.5)`。修正 Java 的出场锚点，并让外壳从实际初始脚点生成，后续更新按原时序上移 0.3 格。R13、R16 和 R19 复用该出场入口。
- `PL #12` 以现役函数和 Java 的真实召唤函数分别比对上述四处坐标及八件模型的生成。修正前复现差异，修正后逐项一致。[修复前](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-spawn-before.log) · [修复后](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-spawn-matched.log)
- `PL #14` 用包含 R10 出场修正的包加速通关 R1–R70，正式 `PL #17` 在同包验证开局到重开。四名普通客户端另在 20 TPS 实战打到 R10 魔像，队伍在首领战中失利，SQLite 保存 R10 失利和四名参战者。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-final-PL-14-full.log) · [常速 R10](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/golem-final-natural-client.log)

## R10 开门与巨人预警定位

2026 年 12 月 6 日部署 `ECD0C094E2328993479684EB778994F15D880F8D26F13D897F58BB6B898ABC53`。139 项 Java 测试通过。正式模板使用已导入的地图区块及同一套共享资源包。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-final-release.json)

- 现役服的整数 `playsound` 坐标 `(300, 99, 131)` 在客户端收到的是 `(300.5, 99, 131.5)`。`PortalStage` 使用现有 `ArenaSound.at()` 发送这两个原版定位提示。开门声按原函数顺序在当拍门面复制前发出。`RoundModule` 沿用 R10 启动开门及各巨人波次触发预警的入口。
- `PL #12` 用现役 `map:round/trigger/open` 和 `map:round/trigger/giant` 对照 Java。逐拍比对 181 个画面状态，每拍 36 个门面方块，四次复制的状态完全相同。客户端逐拍核对 15 声开门与 6 声巨人预警的位置、顺序、频道、音量和音高。专项从已知时钟启动两套流程。[门面核对](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-cues.log) · [声音封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-cues.json)
- `PL #17` 使用四个普通权限的 1.21.8 协议客户端，以 20 TPS 自然清完 R1–R9。实际出现的 196 只怪物逐回合与表一致。R3 用实战金币走到墙购拿步枪，之后四次付费补齐手枪至 300 发。四名玩家满血进入 R10 并收到原位置的 15 声开门提示。此场景使用预设走位和自动瞄准，在开门结束时收尾。R10 魔像常速整场及后续阶段的无辅助验证继续逐段推进。[常速客户端](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-final-opening-client.log)
- `PL #14` 的四人加速 R1–R70 再次胜利，`PL #17` 用正式包复测开局、直接旁观、重连、商店、倒地救援、失利和重开。SQLite 核对 R70 胜利、R1 失利各四名参战者。全关测试辅助站位、清怪和血线。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-final-PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-final-PL-17-client.log) · [SQLite 结果](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/portal-final-results.csv)

## 主厅四窗导航与常速开局

2026 年 12 月 6 日部署含窗口导航修正的 `863583E280BC6C1E82F22337777BEE3A10081708EACAB8B615D886428D80658D`。单个游戏包、139 项 Java 测试、两份共享资源包与地图校验均复核。[本版构建](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/window-final-deploy.log) · [发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/window-final-release.json)

- 常速开局暴露回归：Java 用与拆板范围不同的距离条件停下导航。怪物停在窗外后不计入拆板，前厅窗口敌人可长时间妨碍回合结算。[修复前的 R1](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/before-normal-input-client.log)
- 对照现役 `map:window/detect_mob` 与 `map:path/in_window/tick1`，保持原窗外实体碰撞框的拆板范围、每 30 拍的拆板时钟、固定石台阶和室内通路。不使用现役数据包的辅助骷髅。`ArenaWindows.route()` 只在同一个相交判定内让敌人停等并计入破板；末端寻路节点仍在范围外时使用原版移动控制走完最后一段，不挪坐标或放宽拆板范围。窗板清空后仍按原逻辑走入厅内。
- 最终包在 `PL #12` 用正常 20 TPS 验证四窗、三种最外侧刷怪偏移、普通僵尸与幼年研究员，共 24 次均自然拆完 6 块窗板后走进主厅。每扇窗的固定石台阶保留，199–251 拍通过。该专项固定怪物种类和起点，客户端不清怪。[四窗专项](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/windows.log)
- 最终包在 `PL #17` 用四个普通权限 1.21.8 协议客户端，从正常等待倒计时开始以 20 TPS 只发普通视角、开火与装填输入，不用命令、测试 Mod、传送、增血或手动清怪。清完 R1–R5，原计划的 16／18／18／20／23 只共 95 只均生成，服务器日志有 94 条明确归因到玩家手枪的死亡，四人存活进入 R6。此回归是固定开局点自动瞄准，没有覆盖玩家走位、购枪或完整画面。脚本停在 R6 入口，不记对局胜利。[常速客户端日志](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/normal-input-client.log) · [服务日志](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/normal-input-server.log)
- 最终包在 `PL #14` 重跑四人加速 R1–R70，实际保存 R70 胜利和 4 名参战者。`PL #17` 无夹具复验等候、开局、交易、旁观、重连、救援、失利写库与重开。整局加速仍辅助站位、清怪和血线，不替代四人常速真人完整对局。[全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/window-final-PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/window-final-PL-17-client.log) · [SQLite 结果](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/window-final-results.csv)

## R30 R50 客户端与场地碰撞回归

2026 年 12 月 6 日部署 `509DAFA72E6B5399D9B04613C706D523D0E0B5401ACF5902D256A799201CEEAE` 到 PL 模板。正式包保留单个 `Zombies` 入口，139 项 Java 测试通过。两份共享资源包及地图区块的校验值与上一版一致。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/release.json)

- R30 洞察之眼及熔岩喷焰用两套资源包分别实拍 8 张 960×540 截图。眼球生成、绕身、光束、退场和喷焰三段均有画面。固定参与者在两边光束结算拍各实际扣血 40。[R30 画面对照](/D:/ZB_PL_QA_20261203/r70-floats-visual/guardian-render-comparison.jpg)
- R50 实拍发现光束在空气中提前截断，原因是单包合并后五处技能仍读取旧 `zb_pl:gun_penetrable` 键。观察之眼、场地核弹、烈焰人火球、拉姆达冲刺及导弹改用 `WeaponBlocks.penetrable()`，各自原探点、伤害与步进时序单独维护。正式包内共用标签与现役 `weapon:gun_penetrable` 规范化后的 178 个方块值相等。[R50 修复后画面](/D:/ZB_PL_QA_20261203/r70-floats-visual/observer-render-comparison.jpg)
- R50 双眼休眠、充能、暂停、恢复、两侧警告及光束和复位共 10 对客户端画面，状态条文字与坐标逐一相同。两种选眼顺序各推进 575 拍，四端汇总 58 次实际扣血、24,316 条粒子、564 条声音。共享判定修复后冲刺专项的 32,312 条粒子和 88 条声音逐拍一致。导弹首轮对照覆盖 24 发、153 个轨迹样本，固定站位未触发直接命中。[眼状态](/D:/ZB_PL_QA_20261203/r70-floats-visual/observer-label-comparison.json) · [观察之眼封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/eye-compare.log) · [冲刺封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/sprint-compare.log) · [导弹封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/missile-compare.log)
- 正式包另在 20 TPS、参战者可正常承伤的站位复测拉姆达导弹。四端 183 个轨迹样本、24 发和 13 次命中一致。两边首发都穿过旁观者，随后命中冒险模式玩家，实扣 16 点并施加 60 拍缓慢 III，弹体当拍移除。后续固定站位的粒子与声音逐拍匹配。[导弹命中实测](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/missile-contact.log) · [逐拍对照](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/missile-contact-compare.log)
- 场地核弹和 R30 退潮守卫者直接使用 `PortalStage.magmaPoints()` 的原中心，修正重复偏移的半格 X/Z。原召唤函数核对 23 个中心和两次退潮的 7／3／7／3 只守卫者各批高度。烈焰人使用同一瞄准指令在旧函数和正式火球队列对照，玻璃板可穿、实墙第 8 拍截停。档位两次在第 11 拍分别实际扣 8／5 点。核弹同落点专项覆盖 369 拍和四端 66,113 条粒子，每端 236 次声音，避难保护及 R45 失利入库均核对。[退潮与火球](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/hazards.log) · [核弹封包](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/nuclear-compare.log)
- `PL #14` 四人加速通关 R1–R70。`PL #17` 用正式包复测等待靶、开局、首波、交易、直接旁观、参战重连、潜行救援、失利、重开。三个回归房的 SQLite 核对 R45 失利 3 人、R70 胜利 4 人、R1 失利 4 人。加速回归辅助了站位、清怪及血线。四人常速无辅助整局及剩余客户端逐项验收待完成。[整局](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/PL-17-client.log) · [SQLite 结果](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability/results.csv)

## R70 连续转场与胜利画面

- `PL #12` 使用 Java 发布包 `363FDBB73B496068A687A5103786813074AA5FAC022D2ECF409914B1944C5E05`。一名加载共享资源包的 1.21.8 中文客户端和三个协议客户端以 20 TPS、0% 外来承伤从 R70 第 0 波走到胜利。两次大雷及界蚀球均经过正常技能时钟，测试预置站位并经武器伤害入口推进血线。七帧记录起源、往返暗屏、泰坦、界蚀球、返场和胜利。两次各在第 60 拍横移 48 格，第 72 拍显露泰坦，第 73 拍复用原起源实体。两个转场和三段曲目的参考见 [转场验证](#核心终端与起源转场专项) 与 [音乐](#r30r40-与-r70-音乐)。 [客户端画面](/D:/ZB_PL_QA_20261203/r70-chain-qa/matched/origin-chain/frames.jpg) · [场景日志](/D:/ZB_PL_QA_20261203/r70-chain-qa/matched/origin-chain/server.log)
- 对照现役 `map:game/scoreboard/tick0` 在结算期间读取敌人总数。旧 Java 在获胜时停止普通回合刷新，侧边栏停留在最后一拍的 1。`MatchModule.victory()` 现在在清理首领后通过 `MatchSidebar.remainingEnemies()` 更新该行，结算时为 0。三路封包核对 R70 胜利声量 5、音高 0、`MASTER` 声道、长标题和回合副标题，截图确认显示。 [更正前胜利画面](/D:/ZB_PL_QA_20261203/r70-chain-qa/origin-chain/screenshots/07-victory.png) · [更正后胜利画面](/D:/ZB_PL_QA_20261203/r70-chain-qa/matched/origin-chain/screenshots/07-victory.png) · [封包](/D:/ZB_PL_QA_20261203/r70-chain-qa/matched/origin-chain/wire.json)
- 该包通过 141 项 Java 测试。`PL #14` 四人加速从 R1 连到 R70 获胜，`PL #17` 的正式房流程通过。R70 专项与整局胜利及正式房失利各有独立 SQLite 对局 ID 和四条参战记录。地图区块和两份共享包的 SHA-256 均与上次发布一致。 [发布证据](/D:/ZB_PL_QA_20261203/r70-chain-qa/release.json) · [四人整局](/D:/ZB_PL_QA_20261203/r70-chain-qa/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-chain-qa/PL-17-client.log)
- `run.py origin-chain` 复跑该段。`PL_ORIGIN_VISUAL_FIXTURE` 指向小型复跑包，`PL_ORIGIN_VISUAL_CLIENT` 指向可复用的隔离客户端，`PL_ORIGIN_VISUAL_OUTPUT` 指向输出目录。 [复跑入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/run.py) · [测试包](/D:/ZB_PL_QA_20261203/r70-chain-qa/origin-chain-fixture.jar)

## R70 血条和场地画面对照

- R70 共用 `FloatingHealth` 的分段文本。对照现役 `zombie:bossbar/tp`、`if_health0`、`tick0` 与起源返场函数，起源、泰坦、界蚀球的锚点分别是脚点上方 2、13、2 格；泰坦和界蚀球按比例向上取整。起源 P1 使用原严格整数阈值，P3 重建当前生命的红段，半血为 7 红、0 灰、8 暗。颜色变化后灰段保留 20 拍，从第 20 拍起每 2 拍移一段；新生治疗时灰段先填充恢复量，再由灰转红。实际血量、阶段门槛和召唤限制未变。
- 隔离房 `PL #12` 中，基准组执行现役血条和泰坦界蚀球的原函数并加载原资源包。两组 Java 使用同一地图、固定站位、同样的生命值及球龄。33 个血条及球位置采样修正后全部与基准相同。三组各截 9 张 960×540 客户端画面，覆盖泰坦及球的满血、灰段、预警、出生、10／20／30 拍飞行。两次泰坦和球第 30 拍的红段采样与现役色值及位置一致，第 10 拍仍有相邻渲染帧的少量位移。专项未覆盖整场战斗的逐帧图像。[画面对照](/D:/ZB_PL_QA_20261203/r70-floats-visual/render-comparison.jpg) · [33 个采样](/D:/ZB_PL_QA_20261203/r70-floats-visual/comparison.json)
- 原地图资源审计按实际区块方块状态补回 10 个使用中的资源。泰坦场地的竹嵌板、竹板及其楼梯和台阶恢复原黑色纹理；另外补齐 PL 用到的四色玻璃片边缘、门框顶面及墙上红石火把贴图和模型。未携入旧服整包。普通世界标签在兼容的 1.21.8 文字渲染路径使用现役的非环境光着色。修正前黑暗场地的血条发暗，修正后对照泰坦、球体的客户端实拍。地图区块 SHA-256 未改变。[资源逐项校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/texture-assets.json)
- 同一客户端复拍两套资源包下的 R40 红门、紫门、日蚀及普通标题，一共 13 对 960×540 截图。普通标题的 3,776 个亮色像素位置一致，红紫门遮满、虹膜揭幕和三色噪点走原路径；不同插值拍的噪点覆盖略有变化。两门在第 72 拍回厅。测试单独触发各门及日蚀，不代表完整 R40 画面验收。[转场画面对照](/D:/ZB_PL_QA_20261203/r70-floats-visual/veil-render-comparison.jpg) · [画面采样](/D:/ZB_PL_QA_20261203/r70-floats-visual/veil-comparison.json)
- 此轮 PL 游戏包 SHA-256 为 `E4462161E2D33091DECC3C6C823564CAA4FE3E34C93708E334E1EA105AFFA0E8`，PL 和大厅共用资源包均为 `30E4F1863EB18470B94B0A67C6526BDF25402061740004E8149951C26BFAEB73`。139 项 Java 测试通过。`PL #14` 四人加速 R1–R70 胜利并实际击破界蚀球，`PL #12` 验证计数及球自然撞墙的 R70 失利，`PL #17` 通过开局、交易、直接旁观、重连、救援、失利、重开。三场结算分别核对四人、三人和四人记录。加速测试辅助站位、清怪、关键血线；其余地图逐段画面和四人常速无辅助整局未验收。[发布校验](/D:/ZB_PL_QA_20261203/r70-floats-visual/release.json) · [全关回归](/D:/ZB_PL_QA_20261203/r70-floats-visual/PL-14-full.log) · [R70 撞墙](/D:/ZB_PL_QA_20261203/r70-floats-visual/PL-12-origin-edges.log) · [正式房](/D:/ZB_PL_QA_20261203/r70-floats-visual/PL-17-production.log) · [SQLite 结果](/D:/ZB_PL_QA_20261203/r70-floats-visual/results.csv)

## R30 R40 与武器时序回归

- R30 洞察之眼的位置是 `(300.5,102,150.5)`，背景闪电位置是 `(300.5,110,120.5)`。旧命令先从眼原点瞄脚底，升高 `1.5` 格后沿原版转角每半格推进。命中两声与爆发粒子使用光束采样点。四个协议客户端对照现役函数和 Java，记录眼模型、背景闪电、普通 40 点和携带灰烬的 120 点原始伤害，以及五段共 125 个喷焰原点。全量档单条喷焰的 45 拍粒子位置完全一致。原版普通受击声另有随机声调。固定对称站位时，原服两道光束的同拍顺序随迭代顺序变化。[封包对照](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/guardian-center/comparison.json)
- R30 熔岩海的原版客户端轨迹记录了旧函数两次和 Java 两个采样时点的实际落地。四组都回到 Y=92 的平台，Java 两组轨迹相同。原服一次结果摘要因测试脚本漏记短时入液标记而显示未弹出，移动轨迹完整记录了落地。早期旧服复跑还出现一次异常高空坐标，Java 使用现有脱液和冲量流程。[落点统计](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/r30-lake-landings.json)
- R40 火焰领主初始落在传送门侧 `Z=131..142`。日蚀球先在传送门侧瞄 `Z=164`，再在核心侧 `Z=159..170` 瞄 `Z=138`，第三次站 `Z=143..158` 瞄 `Z=150`。从第四次起循环。选不到净空且远离玩家的位置时留在当前顺序，成功发球后才推进。隔离房验证进场落点、四次按序发球、原 45 拍蓄力。军团三波分别验证粒子每拍推进 1.5 帧、保留落点、末帧只生成一次。该场景调整了首领所处阶段与时钟。[首领专项](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/boss.log)
- 中和恶魂在 P5 追逐时继续蓄力和发射，闪光弹按原每拍 `0.25` 格飞行，载弹期间暂停新发射。两个独立末节点 `601`、`701` 各从最后一步前开始，另让恶魂碰到 `1a` 倒数中的方块大门。三种情况共用斩杀，各写入一场四人 R40 失利。节点 `601` 的场景特意选择紫色返回门，转场只剩一拍时，同拍先结算追逐。末节点与红紫返回门的选中状态无关。两座返回门从供电起同时可触发，使用相同的回正厅流程。专项预设最后步位置及转场时钟。[方块大门](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/door.log) · [节点 601](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/red.log) · [节点 701](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/purple.log)
- 灰烬火焰发射器先独立扣 `1` 点红血加 `2` 点金血，随后拍尾按灰烬子弹自己的百分比和潜行规则判定 `2` 点红血。灰烬火焰发射器作为来源时，灰烬子弹成功再加 `2` 点金血。验证 80% 血线、潜行、发射器原 1 点红血下限、终极型号、普通枪及溢出储量。回音用实际发射请求立即换枪，验证连发首颗、视差、夏季释放、函数枪毁灭激光、共鸣首波、空枪、忙时丢弃及共享备弹和独立弹匣。该场景预设背包、血量和部分冷却。[武器专项](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/weapons.log)

- 枪械阻挡沿实际线段逐格检查，沿用原穿透标签和实体接触边界。对照修订前后的隔离服，在枪口与目标间布置实墙、可穿透玻璃板和斜过方块角四种场景。手枪在开放和玻璃板场景各命中一次，实墙后的贴边目标和斜角墙后的目标从各一次降为零。雪球前探及极光斜过单格角的两组误中也从一次降为零，开放场景继续命中。数据包直射先检测前方目标、后检查当前方块，Java 在命中前裁切墙后的采样。[直射](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/ballistics.log) · [飞行弹](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/moving.log)

- R40 四条原版键位路线以每秒 20 拍从全部方块门关闭开始，分别走入两座同时可用的返回门并进入 R41。每条经过六扇倒数满 100 拍的方块门，恶魂在破门时钟第 550 拍骑乘。原版客户端加载同一资源包，测试辅助初始阶段、红血和队友解谜。四路采用三次先后发布的同一套 R40 逻辑，东→南使用当时的正式包。复跑发现东→南和南→南在熔岩落脚点容易卡住，调整测试的起跳与空中转向后走通。[四路线数据](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/native-route-summary.json)

- R30、R40 与武器修订后的模板游戏包 SHA-256 为 `E471F51CFAE46DBBECBD78513AF208831160F4836A8BD223E289348EF8A5192D`。137 项 Java 测试通过，正式包保留一个游戏入口。四人加速闯关从 R1 连续通过 R70，SQLite 核对胜利和四名参战者。隔离服另复核两条追逐末节点、倒数中的方块大门，以及正式房的训练、交易、直接旁观、重连、救援、失利和下一局。加速回归辅助站位、清怪和血线。完整客户端画面对照及四人常速无辅助整局仍在验收范围。[构建与校验](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/release.json) · [全关日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/PL-14-full.log) · [正式房流程](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/PL-17-production.log) · [SQLite 结果](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/balance-refinement/results.csv)

## 2026 年 12 月 5 日 PL 发布回归

- 塌陷板修正前的游戏 JAR 为 `Zombies.jar`，使用原 `Mods/Zombies/pl` 构建。共 133 项 Java 测试通过，正式包内只有一个游戏入口，没有联机测试夹具。游戏 JAR SHA-256 为 `29AAE3ABF3E2961F9E089D5487CC6C0C1997E2E2705968B66F7B232D6831076C`。PL 与大厅资源包 SHA-256 均为 `EEA237874105D115005F55BA528F89F2EE60E69F2AEF184AB031FD277E9BFBBF`。
- `PL #14` 用当时的发布包由四名 Minecraft 1.21.8 协议客户端在同一局完成 R1–R70。SQLite 记录 R70 胜利和四名参战者。`PL #17` 用同一正式包核对房名、Tab、直接旁观的单条提示、重连、交易、倒地救援、R1 失利和重新开局，SQLite 记录四名参战者。全关使用加速、站位、清怪和首领血线辅助。[全关日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-release-PL-14-R1-R70.log) · [正式房日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-release-PL-17-production.log) · [SQLite 结果](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-release-sql-results.csv)
- 全关回归中，R40 中和恶魂的 P2、P3 和巡逻均从实际蓄力发射，没目标时保持 250 满蓄力。P5 的 23 个可破坏发射器都登记 50 生命。打掉 49.9 后仍能接收命中，最后 0.1 移除命中体与四个显示部件。源脚本有 23 个发射点、40 个动画帧。常速专项按现役服核对四个模型的出生缩放、命中碎片、击破粒子顺序和声音。着色、瞄准提前量、穿过蜘蛛网、撞墙和玩家承伤也通过。[发射器专项](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-12-rays-client.log) · [配置核对](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-release-data-compare.log)
- R70 起源使用 9,000 生命，并在 6,750、4,500 和 2,250 推进阶段。新生与篡改在 P1、P3 各至多一波，每只 500 生命、40 护甲。核对五只新生一秒合计恢复 67.5 点生命，以及一至三名附近参战者、倒地与旁观筛选和 P3 最短等待。界蚀球核对泰坦实际脚点、上移 7 格和前移 3 格、四道脚点音和两道球初始位置音、每 10 拍球壳信标音、发球 20 拍后重新可受击及击破解除缓慢。`PL #12` 让球实际撞墙，SQLite 记录 R70 失利和三名参战者。[发球音包](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-14-titan-eclipse-sounds.jsonl) · [撞墙专项](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-12-origin-edges.log)
- 普通马格南和终极马格南实际右键均各耗 1 发，验证主目标和两名近邻承伤。验证站位的全量档每款收到 10 组 `crit` 与烟尾，较少档各 4 组，关闭档为 0。两版均收到原 `lava` 和 `large_smoke` 命中特效。幸运箱实测四次普通抽取后的定向、改选、退款和蓝图领取。窗户实测拆板顺序、单人维修、金币和窗／传送门掉落坐标。加成实测拾取、叠加显示和净化。[马格南](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-12-magnum-client.log) · [幸运箱](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-12-lucky-client.log) · [窗口与加成](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-PL-12-windows-client.log)
- 完整画面验收仍待用原版客户端与资源包逐段完成，重点包括 R30 熔岩海多次弹起后的落点、R40 的真人手动解谜和追击节奏，以及全程无辅助的 R1–R70。R40 射线与箭的 6 点伤害采用现役测试服当前配置，该旧脚本将数值标为暂定。

修正塌陷板后的模板通过 134 项 Java 测试。四人协议回归完成 R1–R70 并记录胜利。正式房仍通过直接旁观、商店、重连、救援、失利和重开。两场的参战记录均为四人。此次发布 JAR SHA-256 为 `994EB66FB2FF386FB70164AF55414D06BDDA6C487EAF44D6DAC94BF6E1C4A22D`。[构建摘要](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/centered-floor-release.json) · [全关日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/centered-floor-PL-14-full.log) · [正式房日志](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/centered-floor-PL-17-production.log) · [结算摘要](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/centered-floor-results.csv)

当前模板资源包覆盖 Java 中直接写入的 280 个 `zb.*` 文本键，中英各有 278 个键与现役服一致。其余两个用于本项目的设置不可用提示和房间 Tab 名。对照覆盖 `minecraft`、`custom` 等语言命名空间。运行时拼接的键由各功能的专项记录覆盖。[中英文对照](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/direct-text-key-compare.json)

## 验证方式

- 对照现役 1.21.8 资源包，Java 直接传给 `Text.translatable()` 的 276 个固定项目文本键中，275 个原键的中英文值逐项相同，另一个是本项目的大厅设置不可用提示。另把三个方块标签的命名空间规范化后对照现役，枪械穿透表 178 项、R40 机关及泰坦散射表 7 项、起源冲刺表 6 项均一致。其他以拼接键或数据读取的文案见各专项。

- `gradle -p Mods/PL/pl test` 检查房间、倒计时、金币、弹药和波次数据。R1 的波次派发相对 tick 为 `0 / 200 / 300 / 400 / 500`，前三个非零间隔和最后一波都来自源表。
- `src/test/smoke/opening.cjs` 在本机空测试房连接四个普通权限客户端，通过等待、视角、右键开枪和左键装填推进开局，按 PL 波次表核对实际生成计数。使用 `node Mods/Zombies/pl/src/test/smoke/opening.cjs <端口> [目标回合]`，默认到 R4，可选 R2–R6 或 R10。R10 模式再检验走到墙购、使用实战金币购买步枪、补弹至 300 发和开门声。测试房需以 20 TPS、临时离线模式运行。
- `src/test/smoke/connection.cjs` 用 Minecraft 1.21.8 客户端协议连临时的测试房间，核对服务器名、开局倒计时、出装、射击和换弹反馈、旁观及初始刷怪。临时房间仅绑定本机，关闭正版验证以便使用脚本测试账号。Node 端用 `minecraft-protocol` 的 1.21.8 支持，模块由测试环境安装，运行产物不进入项目文件树。
- 临时联机实测已覆盖 `#1`、`#2` 归还后先复用 `#2`，同一编号使用新的 UUID，已占用房间拒绝归还。同进程实测开局、旁观、训练枪反馈、重连与 R1 首批四只怪物。带 `--recovery` 的协议测试覆盖倒地六个显示实体、潜行救援、失利界面和房间重开；SQLite 复查取得四条参战者记录，共五次倒地、四次死亡、一次救援。
- 加速联机检查实测 R1 到 R10，校验最后一段传送门与源方块一致，魔像发出原出场文本并生成八个显示实体。测试通过清除首领检查 R10 结束横幅。护甲机在原展示点打开 27 格菜单并在槽 13 拒绝无余额购买。
- 加速实服连续运行到 R29，验证 R21 的文本和实际温度显示实体。另一轮加速运行到 R30，验证常规波次后的开幕、熔岩方块、警报及第一名守卫者生成。
- 加速协议测试走到 R40，核对 R30 的分阶段推进。测试玩家在洞察之眼启用前移到低处，保留正式伤害判定。R40 开场最初出现两处墙和一处楼梯重算形状，改用保留模板状态的放置选项后，在排除核心门覆盖范围的检查区逐块一致。
- 临时测试房从 R40 开场进入真实周期。探针压过两条血线，其他阶段由服务器 tick 推进。观测到同一火焰领主、51 个同时生成的陨石标记、日蚀飞行与蓄力、太阳耀斑、两枚炸弹、两段音乐、核心门降价、58 个终端或拉杆和核心地板机关实体。操纵终端让 1a 开门，等到破门挂载后用传送触发红色返回门。此方法只覆盖这些事件，不包含四条逃亡路线的跑图验证。
- 视觉等价还需要带共享资源包的原版客户端和旧服录像逐段核对。协议检查覆盖发出的组件、场景实体和消息。
- 加速检查覆盖 R41 地板与首波、R42 六种敌人、R43 核子苦力怕生成、R45 核弹避难点与边界复位、R50 观察之眼以及至 R69 的分段波次。R60 实测拉姆达进场、弹幕、冲刺和激光，再由枪击处理进入死亡动画。探针清除常规敌人以走完波次。
- 隔离服四人测试从 R69 推进至 R70，核对 R70 的四种地板、观察之眼销毁时刻、阶段血量、横移与原起源实体复用。测试看到了起源工具与机器人、泰坦散射、落雷和掷剑，以及最终起源的冲刺与寂灭。探针通过已注册的枪击入口触发阈值及击杀，分别走完击破界蚀球的胜利和自然撞墙的失利。协议客户端收到结果标题和统计，胜利声音使用 `MASTER`。两局结果均复查到四名参与者，随后同一进程重新进入 R1。这项探针加速、清场并设置临界血量。常速联机和渲染结果另有记录。
- 四人隔离服已核对地板印记与绯红攻击触发凋零、枪械传递后怪物扣 16 单位血量并获得虚弱、友方驱散和吸收、灰烬反应屏蔽击中奖励。R40 加速回归确认岩浆档位、追逐、核心商店和进入 R43。
- 四人测试通过升级机交易入口核对无余额、无效物品及满级处理，手枪与小刀升级、步枪回购保留进阶、R70 东西移动及重开复位。固定装备悬浮说明与进阶枪开火的后续测试见各专项。
- 使用四个协议客户端站在 Monhan 旁进行实际右键，再执行聊天选项携带的原版触发指令。通过补弹付款、队伍复活、升温、净化、武器展示柜存取、持有同类武器时的拒绝、过期选项和离开告别。敌人卡片包括技能名和悬浮说明。
- 四人隔离服实际右键打开幸运箱，覆盖买家与他人点击、滚动、奖品过期和领取。经过四次常规抽取后，通过 Monhan 原版聊天按钮操作定向、改选、退款，并在下一次领取了有随机参数的蓝图。独立探针验证治疗着色和回音的独立弹匣及共享备弹。

## 倒地皮肤的细臂模型引用

- 在 1.21.8 客户端资源加载中发现头、身体及双腿缺少原资源定义的四个细臂皮肤分支。从旧服只读包逐件补回，对应分支沿用原几何父模型。重新加载中文资源包后，四条缺失模型告警消失，方块图集完成。实测覆盖资源加载和模型引用，倒地模型随动作的画面对照沿用前次专项。原包的其他材质索引告警仍单列，确认同一原模型也使用这些索引。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/recovery-pack-reload/verified.log` 和同目录的 `client.log`。

## 玩家设置的提示反馈与触发值

- 对照旧 `system/setting/action`、`system/trigger/nightvision`、`system/trigger/particle` 与 `system/tick2`。`PlSettings` 保留现有 `/trigger setting` 和设置菜单入口；夜视或其他粒子档位实际改变时发对应原文案并播放 `block.note_block.pling`（RECORDS，音高 2）。点设置聊天选项时仍先刷新同一设置菜单，再发旧改变提示；重复选择当前值不产生改变提示。枪械粒子档按旧逻辑只刷新菜单，不额外发送其他粒子的提示。
- 旧粒子触发值小于 0 或大于 2 均重置为默认高档；Java 先前的 `Math.clamp` 会把大于 2 的值错误映射到低档。本次改为与旧触发一致的越界重置，增加 `PlSettingsTest` 覆盖粒子 `-1/0/1/2/3/MAX_VALUE` 和夜视 `-1/0/1/2/MAX_VALUE`。从旧只读语言源仅移入夜视提示、其他粒子提示和三个粒子档位名，在 `zh_cn` 与 `en_us` 各补六个键，没有整包迁入。`PlSettings` 不会把加入时的 SQLite 偏好加载误报成玩家刚改设置；`gradle test` 与 `gradle deployPl` 成功。中英文资源包各补同一组六个原设置反馈键，部署资源包确认可读取；本次补齐英文键后再次部署，正式模板与构建 ZIP SHA-256 均为 `536fccad1d78fce05a51e6098d491d12d310372bf727d95edf3cb4904606ce87`。`PlSettingsTest` 检查越界档位回退及中英文六个反馈键。最终 `gradle deployPl` 通过，83 项测试零失败；本次未做设置菜单的现场多人视觉专项回归。

## 枪械旧源目录一致性（静态）

- 使用 `Server/tools/export-pl-lucky-guns.py` 从只读旧源 `weapon/function/range/gun` 分别导出武器目录、枪声和弹道到 `D:/ZB_PL_QA_20261203/combat-reference/`，没有覆盖项目资源。导出 `72` 种武器定义（含升级链与物品模型引用）、`67` 套射击声效和 `56` 套弹道配置。
- 三组 JSON 与 `Mods/Zombies/pl/src/main/resources/zb_pl/lucky_guns.json`、`gun_sounds.json`、`gun_trails.json` 结构及顺序完全相同，逐项深比较均为 `True`。这些表覆盖配置数值和资源引用。联机手枪命中与粒子、声音的验收见下段。

## 装备悬浮说明、强化名称与护甲

- `GunItemText` 加载原物品组件，`EquipmentItems.enchantedAppearance()` 为有隐藏附魔的枪械、小刀与击打棍保留原光效及名称底色。击打棍补齐原冷却显示，其中原中英文语言键和数据包宏都带时间单位，旧服显示 `5.0s秒`／`5.0ss` 或强化后的 `3.0s秒`／`3.0ss`，此次按原画面保留。
- `ArmorModule` 保留原装备材质、护甲名、隐藏缚魂诅咒、无声换装和护甲数值。旧服通过伤害类型绕过原版护甲耐久消耗，Java 继续由对局计算护甲、并关闭装备受击磨损。移除之前额外的无法破坏悬浮行。
- `PL #11` 用加载共享资源包的 1.21.8 中文及英文实际客户端，以原装备发放函数生成参考物品并与 Java 发放物品逐件读取客户端最终排版。每种语言核对 72 件静态枪械形态、4 件近战形态和 16 种独立护甲部件，共 184 件次。两种语言的名称、全部悬浮行、颜色、斜体、模型和附魔光效零差异。蓝图的随机属性、其它物品与回音分别见对应专项。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/equipment-qa/zh_cn-tooltips.txt`、`en_us-tooltips.txt`、客户端日志及原件提取表。

## 手枪、普通僵尸与直射判定

- `GunModule` 每半格推进直射，按下一采样点检查目标，沿两采样点间的方块裁切可达范围，使用原穿透标签。普通目标的横向判定外扩 `3/16` 格，保留小型目标的原偏移、巨人额外的向上范围和最后半格的判定。`GunRayAim` 重建直射开局两次朝向换算，`GunTrails` 按相同采样序号绘制。枪械弹药、统计、金币与波次仍从既有入口结算。
- `GunHitbox` 沿击中方向检查前方 1 格，每 `0.125` 格试一个点。普通头部从脚底 `1.5` 格开始，小僵尸从 `0.72` 格开始。`CombatMobs` 读取直射附带的头部结果，两支枪同拍命中分别累计。原服让一只带 `badheadshot` 标签的敌人影响整房的仰射爆头。Java 对实际击中的对象使用对应角度例外。`global-tag-bug` 专项复现旧端爆头奖 15 金币、Java 按实际几何奖 10 金币。
- `PL #330` 的 1.21.8 联机专项运行旧手枪射线及命中函数，Java 侧单发由联机端实际右键触发。同拍和击杀测试直接给正常的枪械输入入口排队。17 组正常情形的血量、金币、开火、命中、爆头与击杀计数一致。普通伤害 `6` 点得 `10` 金币，爆头伤害 `11.2` 点得 `15` 金币。还核对同拍双人合计 `12` 点伤害、第四发爆头带来的单次击杀、石墙阻拦、玻璃板可穿、最远擦边和小僵尸。4 个客户端上，18 组共 785 条弹道粒子的位置逐条相同。组内 106 条开火／命中声音和 18 条金币消息的对照包含旧全局标签差异。证据在 `D:/ZB_PL_QA_20261203/normal-gun-parity-qa/sampled-final.log` 和同名 JSON。
- 该专项固定敌人和射手位置，老侧关闭与手枪无关的增益和击退。其他枪械的散布、反弹、穿透数量、远距及不同首领的爆头判定继续分别验收。
- `deployPl --offline` 的 103 项测试通过。正式模板新房 `PL #331` 通过训练与开局、首波、开火与换弹、商店、旁观、重连、救援、失利和重开，SQLite 成功保存对局。`PL #332` 逐件装备 73 种枪械形态（含运行中生成的蓝图），检查物品模型和说明存在，并以 1.21.8 客户端右键验证消耗弹药或启动持续枪束。日志分别为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-331-stdout.log` 和 `D:/ZB_PL_QA_20261203/arsenal-sampled-qa/PL-332.log`。`PL #333` 复测视差蓝束与回音红束、极光重复命中、彩虹火箭撞墙溅射、雪球反弹分裂及挽歌按有效命中回血，均通过。日志为 `D:/ZB_PL_QA_20261203/weapon-sampled-regression/PL-333.log`。

## 电击枪及中和恶魂接触

- 原版与终极强化电击枪从主目标脚点取 5 格内最近的三个有效目标，闪电子弹增益将上限改为五个。连锁先按身体命中结算，再结算主目标的爆头或身体伤害。光线粒子使用主弹道的半格采样和原粒子档位，连锁不另画光线。中和恶魂作为连锁目标时占一个名额并触发受击反馈。直射接触它后继续推进，命中后方敌人时正常结算。
- `PL #16` 对照两把电击枪的五组实际射击。测试覆盖五格边界、实体墙后的连锁目标、爆头、闪电子弹五目标、中和恶魂占位、直射穿过恶魂及单独命中恶魂。对照四名客户端的 212 条枪械粒子和 20 条开火音，逐目标伤害、金币与单发统计一致。测试固定敌人站位并隔离了闪电子弹额外的随机落雷。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/zapper-wire.log`、同名 JSON 与 `zapper-wire-client.log`。

## 春季枪的复苏精华

- 沿用原版与强化各 8% 和 15% 的命中生成率，生成时按原三轴速度范围发射物品。精华随原版物品年龄更新，第 10 拍起由 1.5 格内最近的可参战玩家拾取，恢复 4 或 6 点生命。掉落声在敌人处播放，拾取声从精华位置发给拾取者。400 拍到期、拾取和结束对局时回收物品及其乘客标签，加载时清理缺少活动记录的遗留实体。
- `PL #11` 四个联机端验证两档恢复、10 拍拾取门槛、400 拍到期、旁观排除、最近参战者优先级、模型和原三轴速度范围，以及物品声源与单人收声。专项固定掉落和玩家位置，另模拟无活动记录的实体加载。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/spring-wire.log`、同名 JSON 和 `spring-wire-client.log`。

## 夏季枪的蓄热散射

- `PL #11` 对照普通、终极强化和空蓄热的丢弃键动作。普通枪的 6 发、强化枪的 61 热量压为 60 发，以及空蓄热提示音均对照了旧函数。发射不额外耗弹，四位客户端听到的对应声源、分类、音高和音量一致。
- 旧 `burst_spread` 写好方向后，后续 `loop` 又把射线的朝向转回原命令的视线，实际所有弹丸叠在一条线上。Java 按原配置保留 5° 圆形角度范围。固定站位实测普通版 6 条、强化版 60 条不同轨迹，两侧各核对每发 31 个粒子采样点。日志见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/summer-wire.log`、同名 JSON 和 `summer-wire-client.log`。

## 秋季枪的命中与金币

- `PL #11` 通过实际右键对照普通及终极强化各自的身体命中和爆头。两种型号分别给 30 和 45 金币。两侧核对生命变化、每发命中统计、65 条染色落叶粒子与 16 条开火声。位置与装备由测试布置，较少粒子档按旧随机抽样独立运行。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/autumn-wire.log`、同名 JSON 和 `autumn-wire-client.log`。
- 原 `replay分析/秋季经济加成_录像核对.md` 将原始金币值修订为 30／45，并说明录像同时存在其他金币增益。说明文字提到击杀可额外生成金钱加成。当前只读旧源未找到秋季枪自身的额外掉落条件。两份录像解析结果只记录通用拾取公告、当时手中的武器及同时活动的增益，无法把掉落归因到秋季枪。

## 冬季枪的溅射与冻结

- 原版在主目标 3 格内溅射，终极强化扩大到 4 格，溅射继承主弹的暴击伤害并按普通伤害金币结算。主区及溅射对火元素目标的原始伤害翻倍。免冻结目标仍按规则承伤，火焰领主的中和恶魂不进入冬季枪溅射名单。冻结依射速计时，持续粒子按原东、西、南、北顺序派发。
- `PL #11` 以实际右键对照原版身体命中、原版爆头、终极强化搭配快速射击和火元素目标。四组逐敌人的生命、金币和每发命中统计均与旧函数相同。两种范围边界及 12、10、7 拍冻结窗口按实际生效时长核对。粒子对照覆盖命中时的雪花和冰块碎屑，声音覆盖开火和玻璃碎裂。测试固定站位和火元素状态。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/winter-wire.log`、同名 JSON 和 `winter-wire-client.log`。

## 带护甲目标的枪伤、灰烬扣血和中和免疫

- 旧服命中函数依次处理灰烬基础追加、扣甲、合并百分比与温度、目标暴击倍率、全局 125% 和中和追加。普通射击的灰烬代价按旧服每拍先结算枪击、再结算射手生命的顺序。盾和阶段无敌由目标处理。
- `PL #340` 使用四名 1.21.8 客户端对照 20 组。旧侧运行复制的枪击函数。Java 侧使用正常枪械发射及目标受击入口。两侧的剩余血量、金币、发射、命中、爆头及射手红血均一致。13 组手枪在四名客户端记录的枪线采样、所选开火／命中声音及金币消息逐组相同。
- 20 护甲的起始手枪爆头在常温、21°C、61°C 分别余 `160`、`189`、`215` 个十分之一生命单位。射手初始血量 `15.75` 时，灰烬爆头使目标余 `130`，射手发射后余 `13.75`。40 护甲的两发火焰枪附中和后目标余 `226`。
- 彩虹狙击在 7、31、62 格对照每发的实际步数与扣血，覆盖无增益、伤害吸收转化、以及灰烬加金钱丢失的叠加。旧侧专项用记录的实际步数输入原伤害公式。R10 魔像和 R20 终极紊乱僵尸分别核对可受中和与免疫中和，R70 起源核对 80.05 护甲的爆头血量。首领旧侧固定原生命、护甲和目标标记，Java 侧命中真实首领对象。
- 联机记录为 `D:/ZB_PL_QA_20261203/armored-shot-qa/stage-final.log`、`stage-final.json` 与 `stage-final-summary.json`。专项固定站位和属性，枪击动作与按拍伤害由客户端连接的临时房间执行。其他武器的散布、全套首领攻防和真人整局仍分项验收。

- `deployPl --offline` 的 107 项测试通过。正式模板新房 `PL #341` 验证训练、首波、枪械操作、商店、直接旁观、玩家重连、救援、失利、重开和 SQLite 结算。服务端启停及结算记录位于 `D:/ZB_PL_QA_20261203/qa-production-release-PL-341-stdout.log`。

- `PL #344` 复测视差蓝束与回音红束、极光重复命中、彩虹火箭撞墙溅射、雪球反弹分裂及挽歌空弹匣回血。记录为 `D:/ZB_PL_QA_20261203/armored-shot-qa/weapon-regression-PL-344.log`。

## 普通、双管及彩虹霰弹的散布

- 旧侧普通、进阶及双管的各级使用相同次序的 10 个局部偏移。彩虹各级使用相同次序的 5 个局部偏移。Java 逐颗还原原版两次朝向换算，沿用统一半格射线和命中入口。
- `PL #348` 对照 9 组，包含普通和彩虹平射、仰射、俯射、目标居中和边缘擦中。4 名客户端的高档和普通霰弹中档合计 780 条粒子坐标逐条一致。彩虹中档各自抽样，所有收到的位置都来自本方重放的高档。关闭档没有这些粒子。联机旧侧以相同间隔补发彩虹的第二组五颗，颜色各自随机。
- 两侧发射、命中、爆头、目标血量和金币均一致。普通霰弹中心目标命中 7 颗，爆头 3 颗，领到 68 金币。边缘命中 2 颗，爆头 1 颗，领到 20 金币。固定站位、关闭击退，实际 Java 目标经常规受击入口结算。记录为 `D:/ZB_PL_QA_20261203/shotgun-spread-qa/target-facing.log` 和同名 JSON。

- 霰弹修正部署后通过 108 项 Java 测试。正式模板新房 `PL #349` 通过训练、开局、首波、交易、枪械、旁观、重连、救援、失利、重开和 SQLite 结算。记录为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-349-stdout.log`。

## 下界敌人的直射爆头

- `NetherCombat` 将实际枪击接触交给 `GunModule.criticalHit()`。下界模块的敌人统一从这一入口结算枪击，窗口或传送门出怪也使用同一入口。
- `PL #350` 复现绯红守卫僵尸在脚底上方 1.495 格被旧服判定为普通命中、Java 曾判爆头。`PL #351` 的身体、头部边缘和头部三组血量、金币、发射／命中／爆头数一致。1.495 格命中余 380 个十分之一生命单位、奖励 10 金币，1.54 格爆头余 350、奖励 15。四个客户端记录的枪线、枪声、命中声和金币消息一致。记录在 `D:/ZB_PL_QA_20261203/nether-hitbox-qa/baseline.log` 和 `sampled-head.log`，另有同名 JSON。

- 最终模板通过 108 项 Java 测试。正式新房 `PL #352` 使用同一模板通过开局、首波、枪械、商店、直接旁观、重连、倒地／救援、失利和重开，SQLite 对局结算及停服均核对通过。记录为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-352-stdout.log`。

## 首领和附属目标的枪击与爆头

- 旧服将弹丸与身体接触和爆头分开检查。常规头部起点为碰撞框底部以上 1.5 格，命中后沿弹道前探 1 格。泰坦属于碰撞范围向上延伸 4 格的目标，在范围内仍按普通规则查头。普通巨人保留旧向上检查身体的专用爆头规则。
- `PL #354` 的 24 组手枪测试复现 11 处差异。改用完整接触结果后，`PL #355` 的 24 组伤害、金币、命中和爆头一致。覆盖 R10 紊乱魔像、R30 双守卫者、R40 火焰领主、拉姆达、R70 起源和泰坦、常规巨人。魔像外壳 1.6 格处爆头的伤害为 11 个十分之一生命单位。泰坦在身体内 1.54 格处爆头，在碰撞框以上 1 格和接近额外范围上沿的位置判为普通命中。
- `PL #359` 对照手枪打中悬浮守卫者、迷团核、月蚀球、灰烬使徒与傀儡、灵魂指令者与傀儡、起源机器人、泰坦界蚀球和撤离射线机关，共 24 组。核对使徒护盾挡弹、机关命中不增加准确率，以及矮目标的近距和远距仰射。旧侧仰射测试把角度筛选限定到实际受击目标，与既有的目标单独判定一致。两次手枪专项在四个客户端合计对照 688 个粒子位置、239 条开火和命中音及 39 条金币消息。首领技能本身的受击声画另用对应阶段专项。
- `PL #356` 对照普通和强化极光对魔像、拉姆达和泰坦的 6 组射击。两侧在目标上发生的重复命中、爆头、扣血和金币一致。每次开枪的两个有效命中相隔至少 4 个半格。相同边界实测水平与仰射，使用静止射手；极光各档速度与粒子的对照范围见原极光专项。
- 以上对照均为固定站位。旧侧使用带实际实体类型、尺寸和护甲的目标及原枪击函数。Java 侧使用实际目标的登记和受击回调。对照日志及同名联机记录在 `D:/ZB_PL_QA_20261203/boss-hitbox-qa/sampled-bosses.log`、`D:/ZB_PL_QA_20261203/boss-attached-hitbox-qa/sampled-attached-target-angle.log` 和 `D:/ZB_PL_QA_20261203/aurora-head-qa/sampled-aurora.log`。

- `PL #361` 复测拉姆达同一外壳的受击、最终击杀、浮动血条、红模、播放的受击及死亡声音和第 42 拍清理。正式模板通过 109 项单元测试。`PL #360` 验证开局、首波、枪械、商店、直接旁观、重连、倒地救援、失利、重开和 SQLite 结算。日志为 `D:/ZB_PL_QA_20261203/lamda-defeat-qa/PL-361.log` 及 `D:/ZB_PL_QA_20261203/qa-production-release-PL-360-stdout.log`。

## 小刀和击打棍

- 小刀与击打棍使用同一近战入口。直接实体攻击和挥手同拍只结算一次。挥手保留旧服从眼部开始的十二个 0.25 格双框探点与可穿方块表。有效命中应用原 20 拍攻击间隔、6 点基础伤害和 10 金币。
- 两种小刀格挡十拍，原移速减 70%，原攻击修饰按武器档位应用。普通伤害先算护甲再减半并扣金血或红血，地图技能由现有技能伤害接口同顺序处理。
- 两种击打棍以直接目标为中心，在 3 格内各取最近 3／5 名目标，冷却为 100／60 拍。冷却内可继续单体近战。用脚点和旧服取整计算三轴推力，复用击退转换并按原免推标记处理特殊目标。只在有效范围攻击时开始击退冷却，避免旧共享点击标记导致无目标或另持其他武器时误开冷却。说明保留原小数精度，秒单位由客户端语言键绘制一次。
- `PL #10` 通过 1.21.8 实际攻击、挥手及右键信号验证六组。检查同拍去重、连续受击、墙体、普通与强化小刀的受击时钟及无甲／有甲减半、击打棍两档数量和冷却。12 个三轴推力用旧伤害选择器和 `punch` 函数比较，金币和目标血量使用实际战斗模块。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/melee-qa/melee-final.log` 与同名 JSON。

- `PL #10` 的第七组联机专项检查吸收转化防御。普通攻击先处理护甲，再处理格挡及防御。8 点原始近战打中铁甲后为 4.48，60 点金血对应防御取整为 37%，实际消耗约 2.8224 点金血。另回归原六组近战用例。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/melee-qa/melee-defense-final.log`。

## 主动治疗、电击棒与引力法杖

- 电击棒沿玩家眼部朝向推进 40 个半格采样。每次先检查五格内目标，再检查原可穿方块表。命中以目标脚点为中心，范围内提交定位雷击、原伤害、可用冻结和玩家来源火元素。电击棒先发送命中报告，再发一次金币。
- 引力法杖以半格探测第一处阻挡，裂缝中心设在探点前一格。治疗为自己恢复 16 点、五格内队友恢复 8 点，并使用原冷却或满血反馈。`RangedSkills` 对同拍左右键只处理一次，冷却图标和秒数沿用原格式。
- `PL #10` 八组联机用 1.21.8 实际点击测试。对照覆盖偏轴吸附、方块拦截、最后半格边界、电击棒的火元素与冻结、法杖固定点和空放、治疗及满血。核对 11 条带原键的聊天及 6 条个人错误声音。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/skill-targets-qa/skills-contact.log` 和同名 JSON。

## 音枪、终极强化音枪与城池护盾

- 普通与终极强化分别推进 40 和 60 个半格，旧枪表的反弹计数起点都是 32。X、Y、Z 轴依原顺序处理，各轴使用原角度取整和侧面选择范围。每发保留对应目标的侧面结果，可反弹后再打同一敌人。计数耗尽后墙面仍可反弹。下一次目标命中后结束。准确率每发只加一次命中和一次爆头，金币按每次结算的伤害发放。
- 音枪的磁吸在距当前采样点 3 格内选最近目标，瞄向脚和眼之间的点。保留相对转向的角度取整。音枪接触城池护盾时用前方半格取样，音爆、末地烛和玻璃声从当步起点发出。全量可见音爆和末地烛，较少只显示末地烛。
- `PL #362` 的旧服对照复现原 Java 版本漏判 7 组带怪命中，并存在折返位置偏差。`PL #370` 的 23 组固定站位对照全部匹配，覆盖平射、斜射、墙、地板、天花板、墙角、窄廊、普通玻璃、不同体型、回头重复命中、磁吸和城池盾。四位连接者合计对照 1,044 条音符粒子、10 条城池受击粒子、48 条命中／护盾声音、40 条金币提示。92 条开火音来源与音量相同，各自在原五种长笛音高内随机。协议记录为 `D:/ZB_PL_QA_20261203/musicgun-parity-qa/sampled-all-levels.log` 和同名 JSON，固定生命和站位且将验证目标的击退抗性设为 100。
- `PL #371` 使用两发连续旧服流程复现射程末端撞墙后残留的 Z 轴状态。近距离目标在独立开火时受 24 点伤害并发 16 金币，受前一发残留状态影响时受 12 点伤害并发 8 金币。Java 每发从独立状态起算。证据在 `D:/ZB_PL_QA_20261203/musicgun-shot-isolation-qa/last-step-carry.log`。

- 正式模板通过 111 项测试。`PL #373` 用正式房部署产物复测开局、商店、枪械、直接旁观、重连、救援、结算和重开。SQLite 对局记录及停服日志均检查通过。日志为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-373-stdout.log`。
- `PL #375` 的独立击退基线在受击速度上确认另有差异。旧服按下一次怪物速度更新写入三轴速度，例如手枪打低处目标给出 Y `-0.235`，修正前 Java 的同组当拍水平推力给出 Y `0`。音枪重复命中、击退转换和引力子弹也分别留下了旧效果与 Java 当前数据。击退未计入上面的音枪通过项。记录见 `D:/ZB_PL_QA_20261203/gun-knockback-qa/motion-baseline-authored.log`。

- `PL #13` 用普通和终极强化音枪对照中和恶魂的正向击中、反弹后命中普通怪和斜向击中。两边逐发命中数和金币一致（反弹组后方目标受伤并获得 24 金币）。四位联机端核对 136 条音符粒子和 12 条长笛定位音。恶魂本体只反馈受击，反弹面继续按原采样结算，受击反馈本身不另外扣反弹次数。测试固定恶魂和普通敌人的位置，三次 Java 发射均实际接触三次。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/music-ghast-wire.log`、同名 JSON 与 `music-ghast-compare.log`。

## 枪弹和光束的击退

- 旧枪械命中按敌人脚部指向射手眼部的方向逐轴向下取整，再乘枪械推力和目标抗性。`GunKnockback` 保存对该目标同一拍最后一次枪击的三轴结果，在下一拍世界实体更新前覆盖速度。原版枪伤自带的推力在目标回调期间受抑制。普通近战、环境伤害和独立持续效果保留自己的调用入口。
- 投弹僵尸和遗迹投弹怪保留 `-400` 的原抗性，爆裂僵尸的 `200` 会使推力反向。训练靶、守卫者、火焰领主、中和恶魂、灰烬使徒、灵魂指令者和起源支援机器人使用原枪械免推状态。引力子弹反转普通弹丸和视差蓝束，自带吸引的视差红束只结算一次方向。击退转换乘 150% 后向下取整。
- `PL #377` 使用手枪和音枪对照 12 组，涵盖斜射、低处敌人、同一发反复击中、同一拍两名射手从两侧击中、完全免推、50% 抗性及三类投弹／爆裂目标。前一次枪击照常扣血，第二次枪击覆盖下一拍速度。`PL #378` 对照极光飞行弹和视差单双模式下的 5 组击退转换及引力交互。两次共 17 组的开火当拍、下一拍速度及随后四拍位置和速度匹配，共 102 对移动记录。伤害和金币也匹配。专项采用固定射手站位、停用敌人 AI 和受控触发，资料为 `D:/ZB_PL_QA_20261203/gun-knockback-qa/signed-and-same-tick.log`、`D:/ZB_PL_QA_20261203/gun-event-motion-qa/projectile-and-parallax.log`。

- 正式模板通过 114 项测试。新房 `PL #380` 使用正式产物验证训练靶、开局、首波、枪械、商店、直接旁观、重连、倒地救援、结算和重开，SQLite 记录及停服检查通过。日志为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-380-stdout.log`。

## 空气枪与终极强化空气枪的风波

- 风波出生在发生接触的半格步起点后方一格，保留入射方向的高度以及射手开火时的水平朝向。普通版在第 1 至第 3 拍播放三帧，终极强化版第 1 拍等待并在第 2 至第 4 拍播放同样三帧。可见弧线分别有 15、17、19 个末地烛粒子，原三帧的半径为 1、1.25、1.5 格。全量档收到各帧所有粒子，较少档依原 50% 抽样，关闭档无风波粒子。城池护盾命中保留风波。
- 末拍使用以风波为中心的 5 格范围和原三维扇区。普通版漂浮时长 5 拍，终极强化版 8 拍，已有较高等级保留并更新时长。末拍选中目标的探点参与三轴计算，使用 `GunKnockback` 于下一拍写入。既有免推会抵消速度，仍保留旧漂浮效果。
- `PL #381` 复现现有 Java 的风波坐标和推动差异，且确认旧终极强化版因读错粒子方向而没有风波粒子。专项另在旧逻辑的测试副本修正这一处路径，作为终极强化版三帧原配置的音画基准。生产 Java 使用旧参数，照常显示风波。两侧记录位于 `D:/ZB_PL_QA_20261203/airgun-wave-qa/wave-baseline.log` 与 `wave-verified.log`。
- `PL #385` 的 12 组对照覆盖普通与终极强化、斜射、扇区和高度边界、已有漂浮、免推和反向推力、城池盾、空枪、射手转身以及临时停止枪击的目标。两侧的金币、扣血和命中数一致。420 对逐拍速度、坐标和漂浮记录全部一致。4 名协议客户端共核对 1,022 条末地烛、223 条直射云粒子、2 条护盾音爆、61 条声音和 9 条金币提示。较少档的末地烛分别为各自全量的有效子集。联机用固定站位与无 AI 目标。资料见 `D:/ZB_PL_QA_20261203/airgun-wave-qa/wave-verified.json`。

## 普通枪弹的直射磁吸

- 普通直射与音枪共用 3 格内的最近目标选择。距弹道每个半格分别测量目标脚部距离，以脚和眼之间的千分位坐标为转向点。当前碰撞沿入射方向检查，实际前进使用转向后的朝向。墙面、空气枪风波以及枪械粒子分别使用实际经过的各个采样点。
- `PL #388` 复现手枪磁吸在取样前朝目标眼部转向，导致额外爆头、超出 3 格仍命中，以及绕开了挡住直线的窄墙。`PL #389` 的 9 组对照覆盖侧向目标、范围两侧、墙、小僵尸、两候选、枪口附近以及空气枪带磁吸的风波。两侧的命中目标、伤害、金币和 220 对移动记录一致。4 名协议客户端另比对了 166 条爆击粒子、16 条云、102 条全量末地烛、11 条记录声音和 7 条金币提示。较少档末地烛按原概率独立抽样。资料为 `D:/ZB_PL_QA_20261203/magnetic-hitscan-qa/steering-baseline.log`、`steering-per-probe.log` 与同名 JSON。
- `PL #392` 复测共享转向后的两种音枪。23 组枪击结果和先前的 1,044 条音符、48 条命中与护盾音、10 条城池粒子和 40 条金币提示对齐。日志为 `D:/ZB_PL_QA_20261203/musicgun-parity-qa/shared-magnetic-regression.log`。
- `PL #393` 测得极光飞行弹的磁吸尚有 5 组差异，包括同一侧向目标的重复命中，范围边界、墙后目标、小僵尸及弹体身后的近距离目标。旧飞行弹同样逐半格瞄准 3 格内的目标，并在相同目标上保留四个半格的重复命中间隔。资料为 `D:/ZB_PL_QA_20261203/magnetic-projectile-qa/aurora-steering-baseline.log`。
- 带风波和直射磁吸的正式模板通过 116 项测试。`PL #391` 从正式模板创建，跑通开局、商店、直接旁观、重连、救援、结算和重开。SQLite 与停服记录一致。日志为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-391-stdout.log`。

## 飞行弹的磁吸与雪球

- 极光、共鸣、灰烬火焰弹和彩虹火箭在每个半格先检查当前方块与轨迹，再朝 3 格内最近目标的脚眼中点转向。头部沿该步的入射方向检查，随后按新的朝向推进。极光每隔四个半格才能再次命中同一个目标，每个飞行拍使用独立的命中统计。普通和终极强化极光的浮空伤害分别为 2 倍和 3 倍。双守卫者主体、月蚀球和迷团核依原分类计算。共鸣每束对同一目标结算一次，灰烬弹按每颗弹丸分别记录。彩虹火箭撞墙使用 4 格溅射，直击以目标为中心使用 5 格溅射，爆炸从弹体位置播放六帧。
- 雪球保留原版物品的移动与碰撞。反弹依据转向前的逐轴速度，磁吸在 3 格内写入 0.6 格每拍的速度。磁吸后的探点为当前位置、前方 0.5 格与 1 格，其余情况沿物品实际速度在前方取样。头部检查从物品位置作水平采样。母弹直接命中或寿命、反弹到限时播放原爆炸并分裂，命中音效在实际位置播放。普通及终极强化各有 3／4 枚碎片。它们继承开火时的磁吸及收费凭据。碎片有独立伤害和减速，无额外命中率计数。灰烬火焰弹对火焰敌人使用一半伤害，保留原命中扣金。
- `PL #401` 用同一个 16 拍观察窗口核对 13 组。极光侧方、小型和身后目标对照重复命中，另测范围边界、挡墙和两种浮空倍率。共鸣对照五束方向、弯折和挡墙。两组彩虹火箭均包含第二发，覆盖直击、近处溅射、超出半径和墙上引爆。射击数、命中数、爆头、金币、存活血量和击杀结果一致。全量档收到 1,924 条极光末地烛、425 条共鸣轨迹和 960 条火箭爆炸粒子。极光连续折返的粒子最大坐标差小于 0.007 格，共鸣和火箭的所测坐标一致。证据为 `D:/ZB_PL_QA_20261203/magnetic-projectile-qa/projectile-families-verified.log` 和同名 JSON。
- `PL #400` 的 11 组包含雪球直射、侧吸、幼体、落地反弹、挡墙、碎片继承，以及灰烬普通目标、火焰目标和三颗同时命中。对照固定了碎片速度与灰烬弹散布随机种子。除下列两处旧服缺陷，其余 9 组伤害、金币和射击统计一致。雪球所测落点、碰撞音效、爆点和尾迹坐标一致。灰烬火焰弹两种单弹丸对照的粒子坐标一致。证据为 `D:/ZB_PL_QA_20261203/magnetic-projectile-qa/snow-ashes-verified.log` 和同名 JSON。
- 原 PL 的雪球掉落物朝向在非磁吸状态固定为 0°，雪球向东直射会漏掉弹道上的敌人。Java 沿弹体实际速度检查。旧灰烬弹用目标的单个临时值跟踪上次击中它的弹丸，三个弹丸覆盖同一目标时可结算 9 次。Java 保留各弹丸自己的命中记录，该组结算 3 次。
- `PL #402` 使用同一转向入口回归手枪和空气枪 9 组，伤害、金币和命中统计一致。`deployPl --offline` 通过 116 项测试。大厅资源包从共享源重打包，补齐此前旧副本缺少的夜视和粒子设置键，中英均更新，两份 ZIP 的 SHA-256 一致。这些场景使用固定站位与无 AI 目标。真人无辅助整局仍待验收。

- `PL #408` 核对 8 组城池、中和恶魂及彩虹火箭颜色。城池使用各弹体原先的命中间隔及穿透上限，原五格护罩照常提供音爆、末地烛和玻璃声。火箭和雪球命中护罩时以护罩中心计算溅射。射中中和恶魂只触发现有反馈，弹体继续前进并能击中后面的敌人。全量档核对火箭颜色、两种颜色过渡、六帧爆炸、所测命中声和粒子位置。声音、伤害、金币和射击统计一致。隔离测试以普通体型目标承接中和恶魂回调，固定了碎片速度并逐拍推进护罩反馈间隔。`PL #414` 复测这 8 组，全量粒子和声音的字段与坐标逐组一致，含雪球白色和青色的完整颜色值。证据为 `D:/ZB_PL_QA_20261203/magnetic-projectile-qa/projectile-final-color-packets.log` 和同名 JSON。
- `PL #410` 由正式模板创建，核对服名、训练靶、开局、首波、枪械、补弹、护甲机、直接旁观单条提示、重连、倒地救援、失利和重开。SQLite 核对一局及四名参战者，停服保存完成。日志为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-410-stdout.log`。

- 旧城池脚本把伤害写入了护罩持续时间以外的计分项。反馈冷却读取的是护罩标记的分数，递增的却是僵尸主体的分数。Java 由护罩所属的状态统一管理时限和四拍受击冷却。专项旧侧按这个间隔推进标记的冷却，以便核对同一受击点的声画。
- `PL #409` 使用飞行弹和护罩修正的模板，四个 1.21.8 客户端以 183 tick/s 连续推进 R1 到 R70。SQLite 验证同一局胜利和四名参战者，日志包含撤离、核弹避难、起源最后枪击和停服保存。测试辅助站位、清怪及首领血线。运行脚本在客户端自动退场时先检查了连接，之后独立核对了数据库和完整回合记录。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-projectiles-PL-409-stdout.log`。

## 视差光束的接触点与击退

- `BeamGunSkills` 从眼前一格用原方向逐半格采样，墙面和未加载区块终止光束。普通、小型、巨型目标使用共享枪击碰撞规则。光束到达第一个有效采样点即确定显示长度，该点重叠的真实目标都送入枪械伤害回调。城池按同一采样点的五格球处理，使用现有护罩反馈。中和恶魂收到既有接触反馈。蓝束的减速和红束的削甲、造物倍率仍通过已有接口执行。
- 视差伤害拍沿接触方向检查头部。非首领通常使用零击退抗性，登记为首领的目标和地图固定免推的对象保留其既有抗性。蓝束仍可由引力子弹反转，红束使用自身的吸引方向。
- `PL #411` 复现了普通及小型目标边缘漏判、护盾后的敌人被照到、以及普通敌人抗性压低推力。`PL #413` 的 13 组覆盖这三项、成人与幼体头部、墙、同点多目标、首领抗性、红束对造物、引力和击退转换。13 组模型长度、血量、金币和准确率统计，以及 14 对次拍速度一致。旧城池对照采用固定站位和隔离护罩。日志为 `D:/ZB_PL_QA_20261203/parallax-sample-qa/beam-geometry-and-boss.log`。

## 共鸣主动技的连锁转向

- 共鸣主动技的光线从眼部开始，在 60 个半格的总行程内逐点检查墙面和实际枪械碰撞区。光线第一次接触某个敌人后，在 30 格内寻找最近的未接触敌人，向其眼部继续。每波分别记录已接触目标与已承伤目标。完整名称一致的敌人共用伤害传播，原名称的译文参数仍区分变体。已承伤的同名敌人仍能成为后来实际经过的转向点。
- 每次脉冲使用原枪械伤害声、金币和抗性接口。正常对同一波至少一次有效击中增加一次命中统计，每个承伤目标分别提供原奖励。脉冲沿用无枪械爆头和无推力，发射数由普通子弹的入口维护。
- `PL #416` 测出旧 Java 漏掉侧方和幼体目标，伤害声及一次命中也未记入。`PL #420` 的五组单波逐条核对转向、撞墙、幼体边缘、远处同名及同键不同参数、空放。在完整施放中，Java 客户端实际发送 Q 键，两侧均发出 14 次脉冲，三名目标各扣 7,000 单位生命并共发放 2,100 金币。全量收到 2,353 条一致的轨迹、起手及治疗粒子、42 条命中声及 42 条金币提示。较少档分别执行原随机抽样，关闭档无对应粒子。日志为 `D:/ZB_PL_QA_20261203/resonance-pulse-qa/resonance-live-verified.log` 和同名 JSON。
- 视差和共鸣主动技均已进入正式模板。`PL #421` 通过服名、开局、首波、枪械、交易、直接旁观、重连、倒地救援、结算与重开，SQLite 保存一局和四名参战者。日志为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-421-stdout.log`。

## 函数枪的毁灭激光

- 按 Q 后锁定千分位视角、限制跳跃并推进 28 拍蓄力。沿用原 20 组收拢螺旋的五点坐标与各组的出现拍数。切槽或失去参战资格时取消，撤销自身施加的移动限制。正常释放恢复跳跃，已施加的缓慢按原剩余时间结束。Java 在取消时恢复仍有效的既有缓慢，避免取消蓄力清除其他来源的效果。
- 眼部播放原爆炸和闪光，五层模型从眼前 1.25 格伸出。显示沿原整数厚度时间表扩张再收束。每段伤害射线检查一道半格宽度的推进点，在实方块前停止。每点以对称的 4 格方体捕捉目标，每个目标只受击一次。伤害、推力、爆头、奖励和盾的处理复用已登记目标的枪械入口。
- 充能由射手维护，上限为 1,000。释放前从手上枪械读取阈值，实际发射扣除。每次有效触及让该件物品的阈值降低 2，最低 200。阈值数据随原 `ItemStack` 存取，Monhan 使用已有的物品复制接口保留它。读取时兼容 `laser_threshold` 和 `laser_cap`。
- `PL #423` 的 6 组使用实际客户端的 Q 键，覆盖体积边界、墙前三维范围、斜射、近处头部、切槽取消及两件独立枪械。双方伤害、收益、各枪阈值及恢复后的跳跃值一致，逐拍核对 285 个模型宽度、位置和朝向。全量与较少粒子档分别核对 2,302 条粒子，关闭档仍收到相应的声音。旧隔离对照在斜射组给实际目标带上正常实体循环分配的角度标记。日志为 `D:/ZB_PL_QA_20261203/function-laser-qa/function-laser-verified.log` 和同名 JSON。

## R70 起源激光

- `OriginLaser` 在前三拍朝向最近的存活参战者，随后保持方向。蓄力期间使用深红发光，复用函数枪的收拢螺旋。第 29 拍发射，第 39 拍恢复原队伍、发光和 AI。模型有五层，按各层对应的厚度缩放与移除时点独立推进。沿线粒子分布在发射点起的 31 个原位置。
- 击中检查从枪口下方 1.2 格开始推进 96 个半格，每点用 1.2 格球判定参战者脚部。同一玩家一束只提交一次 350 单位伤害，缓慢 II、失明 I 用原配置。伤害及倒地归因沿用 `QueuedSkillDamage`。
- `PL #426` 对照正常释放、锁定后目标移位与中止三组。双方核对 112 个逐拍模型位置、旋转、缩放和亮度，36 对伤害与状态记录。两个可见档和旁观者各收到 991 条一致的粒子，关闭档的声音按原范围正常发送。靶位覆盖半格之间的擦过、末段命中及旁观免受伤害。中止后恢复原队伍和 AI，后续原版寻路动作分别由独立测试实体执行。日志为 `D:/ZB_PL_QA_20261203/origin-laser-qa/origin-laser-baseline.log` 和同名 JSON。

## R70 起源五铲、追踪镐和巨剑

- 起源持镐时在第 0、5、10、15、16 拍分别发出一把铲子。铲子保存发射点与瞄准方向，每拍推进自身预备后撤、停顿和前冲，绘制原红黑轨迹。前冲时先查离碰撞中心最近的参战者，再查实际方块。击中发出原爆炸和钻石铲碎屑。第 60 拍回收。连发第 19 拍检查追踪镐上限，成功发出即恢复原主手，未发出于第 20 拍恢复。
- 追踪镐最多两把。各自以 0.75 格每拍出手，按附近参战者的眼部坐标叠加引力，通过原厘米取样和百万分位速度推进。每把镐独立维护对同一玩家的 5 拍接触冷却，延后 4 拍在原命中位置播放碎裂声。推进前后都检查 25 格范围。伤害仍由 R70 的共享队列按原优先级结算。
- 巨剑从原目标上方升起，沿地图原采样范围选取三个落点。铸剑显示与影子分别移动，按原帧递增大小、悬停、下落和移除。落地时在 1.25 格中心和 5 格外圈提交原伤害，击退转换阻止抛出。三次落地分别放出 2、2、7 条装饰雷电。首个预警设置原标题时长，后续悬停只改内容。
- `PL #429` 对照铲子的玩家命中、墙面碰撞和到期，共 99 个模型记录，两个可见粒子档与旁观各收到 321 条一致的粒子。`PL #431` 对照追踪镐的多源轨迹、连续接触及离开范围，共 65 个模型记录。连续接触在窗口内结算五次，实测粒子与两种命中声一致。记录在 `D:/ZB_PL_QA_20261203/origin-shovel-qa/origin-shovel-conformance.log` 与 `D:/ZB_PL_QA_20261203/origin-pickaxe-qa/origin-pickaxe-verified.log`。
- `PL #432` 复测巨剑三次完整起落，固定落点并把参战者分别放在中心、外圈和 5 格之外。核对 205 拍模型、12 条判伤与原击退向量、三个雷电数量。全量、较少档和旁观各有 771 条一致的所测声画及标题封包，关闭档仅收到对应声音和标题。旧侧测试重用原落点命令并注入固定坐标，真实对局由地图原抽样范围决定。日志为 `D:/ZB_PL_QA_20261203/origin-sword-qa/origin-sword-verified.log`。

## R70 起源冲刺与泰坦散射

- 最终起源冲刺分三趟。每趟追踪目标 30 拍，在第 40 拍沿锁定方向立即开始推进。每拍依次走三个一格检查点，按原两层方块标签截停，保留同一拍多次接触的位移累加。冲刺末尾接一轮小雷或起源激光。
- 两个冲刺专项场景覆盖直线、目标移位和撞墙。原脚本与 Java 的 269 对坐标及姿态记录、382 对伤害与击退记录一致。粒子、标题、声音及其位置在协议层核对一致，多个同时接触目标时音效的可交换顺序单独处理。日志为 `D:/ZB_PL_QA_20261203/origin-dash-qa/origin-dash-verified.log`。
- 泰坦散射从各自的眼位沿 25 帧推进。全量档额外收到四分之一格采样，较少档保留每半格粒子。撞墙的三个粒子仅在全量档发送，爆炸声按原距离发送。白色发光结束时恢复技能轮转。双眼共用同一次施放的目标记录，命中经相同 R70 伤害队列。
- 两个散射专项对照覆盖水平朝向、倾角、地板、侧墙和多目标。24 对伤害与状态记录、各粒子档数量及所测声音一致。正向样本中旧指令朝向经浮点转回零度，Java 取千分位后产生小于 0.007 格的出粒偏差。日志为 `D:/ZB_PL_QA_20261203/titan-scatter-qa/titan-scatter-conformance.log`。

## R70 泰坦投剑与落雷

- `TitanSword` 保存充能与独立飞行状态。持剑 40 拍后，从泰坦实际手位创建原尺寸与青色轮廓的显示，清空主手并进入 20 拍缓慢 IV。下一拍按最近参战者脚点锁定朝向，原位抬升 1.5 格。之后每拍按固定方向走 1 格。碰到非空气方块时对 5 格内的存活参战者提交 250 单位伤害，播放原爆响和两道雷电。
- `PL #4` 以原脚本核对直向、偏角以及发射后无目标三个分支，共 29 个逐拍模型记录、24 个蓄力与状态记录、12 个伤害记录。所测释放声、落地声及粒子一致。证据为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/titan-sword-verified.log` 及同名 JSON。
- `TitanStorm` 连续放出两批四处预警，间隔 10 拍。每个预警结束前两拍以雷电接触盒即时结算 50 单位，最后一拍以 3 格范围即时结算 200 单位，附加凋零 III、缓慢 I、失明 I。两次使用护甲和金血自身的共享判定。终结烟花环使用原 35 个方向点。`PL #5` 核对批次容量和时间，另以固定落点对照 39 个模型记录与 12 个伤害状态记录。分别实测圆心能受到两次结算、圆外方盒及上方只受到一次接触。预警声画、碰撞粒子、固定姿态下的 35 个烟花方向一致。证据为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/titan-storm-final.log` 及同名 JSON。

## R70 起源与泰坦近战

- `OriginTargeting.meleeHits()` 从首领脚点上方 1.3 格朝最近近战目标眼部推进。每 0.25 格先按原可穿方块检查遮挡，再探测参战者的头、躯干和脚部。起源和泰坦的普通攻击在 AI 可用且目标位于 2 格内时尝试，共用原 20 拍间隔。起源脉冲和泰坦扫击分别维护自身范围与时钟，通过相同的排队承伤模块提交。
- `PL #7` 用开阔、隔墙、起源禁用 AI、泰坦开阔与泰坦隔墙五组固定站位核对 60 对伤害请求。每组包含直接旁观者。起源脉冲的 1,416 条粒子和 240 条声音按每次同拍命中的目标配对一致。较少和关闭档接收相应声音。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r70-melee-wall-verified.log` 及同名 JSON。

## R70 死亡射线

- `OriginDeathRays` 用 Java 状态推进起源 40 条、界蚀球 50 条原角度射线。各自维护速度、曲率、墙面和回收，按原全量粒子档绘制，端点声沿用旧落点。退场等待与这些射线共用同一更新方法。
- `PL #8` 的两组固定位置，分别核对 105 拍的存活条数，起源最后一拍仍有射线在第 86 拍，界蚀球在第 65 拍。合计 17,018 条粒子及 454 条声音的数据和坐标一致。三名参战者分别使用全量、较少、关闭粒子档，另有一名全量档旁观者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r70-rays-verified.log` 及同名 JSON。

## R70 起源大小雷

- 小雷第 2 至 51 拍蓄力，大雷第 2 至 101 拍。按原本地轴顺序发送四个轴向采样点。大雷的斜角只使用 5 和 10 格两组偏移，内圈按蓄力进度加入至四层。标题与聊天在起招坐标 80 格内，叮声与粒子按各自的声源和指令位置筛选。标题保留 60／100 拍停留、10 拍淡出及原文字键。
- `PL #12` 对照小雷近处、大雷近处和大雷预警边界三组。四个 1.21.8 协议端逐条核对 14,480 个粒子、58 个声音、30 个标题及 10 条聊天记录。服务器核对 346 拍的首领状态和预警圈数量、7 项预警圈变换、950 个落雷坐标与 24 对判伤记录。小雷使用第 56／66 拍，大雷使用第 111／121 拍，原半径和同拍叠伤沿用立即结算。固定血线与站位用于专项对照。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/origin-lightning-verified.log` 及同名 JSON。

- 同房另测四类连招交接。第 5 拍发出第二把铲后，大雷当拍结束连发并恢复主手，普通雷与连发继续各自计时。瞬移前恢复主手，锁血大雷会等已经开始的激光结束。四类均保留已发出的铲。日志为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/origin-lightning-and-cast-order.log`。

## 起源生命、机器人上限、界蚀球与中和恶魂

- 2026 年 12 月 5 日核对 9 月 30 日及 10 月 14、20、22 日的原录像包。界蚀球发射时四声定位于泰坦脚点，另外两声定位于球出生点。以 10 月 20 日为例，可见球壳处低音 `block.beacon.power_select` 相对出生为 494、995、1,484 毫秒，音量 5、音高 0。其他三段同样每约半秒随球移动。
- 当前起源生命上限为 9,000，首次大雷、转场／返场、末次大雷分别为 6,750、4,500、2,250。P1 与 P3 分别最多召出一波新生与篡改。每波每种按场内在线存活与倒地人数加二，最多五只。每只 500 生命、40 护甲。P3 的等待按 P1 自第一波或阶段开始以来的时长折算。新生每只每秒恢复起源最大生命的 0.15%，当前为 13.5 生命。篡改每只每秒恢复 0.04 护甲。
- 界蚀球的预警、释放和恢复分别由同一技能时钟推进。预警施加可见缓慢 II，发球位置取当时的泰坦脚点，再上移 7 格和向走廊正 Z 移 3 格。球出生拍保留四层外壳与交互核心的初始位置。下一拍核心先前移 1 格，其后每拍移动 0.14 格。每 10 拍在外壳处播放一次低音信标音并续缓慢。发球 20 拍后泰坦原地撤除暗红发光、重新可承伤并恢复 AI。球被击破或清理时解除归属泰坦的缓慢 II，保留重叠的其他缓慢。
- 中和恶魂的 P2、P3、巡逻和 P5 追逐共享一个蓄力与发射入口。载弹期间暂停蓄力，已发射的弹体保持逐拍推进，充满而无在场有效目标时蓄力保留，找到符合条件的冒险参战者并实际生成弹体后才重置。
- 2026 年 12 月 5 日较早的 10,000 血版本在 `PL #1` 以 183 tick/s 从 R1 连续走到 R70。P2、P3 与巡逻均观察到弹体发射声和每拍 0.25 格的实际移动。无有效目标时保持 250 的满蓄力。R70 依次核对 7,500／5,000／2,500 血的阶段、每波五只新生与五只篡改、每只 500 血与 40 护甲、到点后的支援量，以及清光后 P1、P3 都维持各自上限。实测把泰坦移到另一脚点后发球，音包确认 6 个发球声分属脚点与球出生点，随后信标音随球壳前进。发球后 20 拍恢复 AI 与可受击，击破球立即解除缓慢。SQLite 保存 R70 胜利及四名参战者。
- 同批 `PL #2` 核对 1–3 人各角色的 3／4／5 只、旁观者排除、附近倒地者计入、P3 等待最短一拍。随后让界蚀球飞到地图墙面，SQLite 保存 R70 失利与三名参战者。这两房使用定位、阶段血线和局部计时辅助。`PL #3` 由正式模板创建，通过开局、商店、单条旁观提示、重连、倒地救援、失利和新一局。证据在 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/`。

## 设置、增益与已核对的细节

- 增益售货机的联机验证覆盖购买、升级、满槽替换及从 Monhan R41 补买。独立回合的设置验证覆盖夜视、两名玩家独立的粒子设置、停服重启后恢复 SQLite 存档。治疗及回音分别在联机房测试，回音弹匣独立且使用原枪备弹。
- 起源落地采样覆盖第一阶段、去泰坦时的转场和最终起源。玩家在起源 48 格内从腾空变为落地时才发送粒子。粒子在 40 格内发送给设置为全量或较少的玩家，26 个点包括起点和闭合点。起源大雷按 8、13、18 格先内后外叠加立即伤害，小雷半径为 5 格。探针校验四个不同半径位置的实际生命以及已有受击时间时的扣血。其他延迟技能继续由同一待结算队列处理。
- R40 两个返回口均通过四人联机阶段探针。收到两套原字体、颜色、淡出时长及返回位置的音效，确认同时进入时红口优先。R41 播放开场声、恢复倒地者并按原坐标复活，激光地板和波次继续推进至 R43。
- 隔离服逐条驱动恶魂走完东→东、东→南、南→东、南→南四条追逐路径。每条路径的六扇门均核对了 100 tick 的开启、原方块状态，以及在选路之后关门能否拦住恶魂。玩家轨迹也通过同一地图的四条路线。测试按原规则生成可用按钮，完成各路线六组解谜和拉杆，再用原录像采样驱动碰撞移动，四条都穿过六个门区。东→南由同一走廊的两段录像拼接。末段缺失时测试将玩家放到返回口。常速手动解谜、跳跃手感和完整压迫节奏仍需带包实测。
- 视差按 0.5 格采样光束。蓝束每 tick 刷新可受减速目标的 25% 移速削减，隔刻结算伤害。红束在这一击前削甲，对普通怪最低削到出生护甲的一半，对起源最低保留 75% 并向上取整。回甲机器人使用目标自己的护甲和独立小数。单元测试覆盖两种边界、到达下限后回甲并继续削减及达到 100 时清理小数。
- 四人协议测试用实际右键和潜行验证了视差蓝束、回音红束、同点重叠目标、减速免疫、停火清理、削甲后伤害和快速射击。极光命中同一个大目标时每两格允许再次命中。两枚彩虹火箭在墙上总共发出 480 个原粒子位置，墙面溅射在 4 格处截断。实测原版掉落物雪块反弹并碎成三个不可拾取的小雪球。挽歌在空弹匣五 tick 后只为有效命中恢复 1.5 生命，并发出 53 点脚底光环。
- 联机实测通过丢弃键发动真实共鸣，核对首次前摇的减速与耐久条、20 tick 时恢复跳跃、14 次同名联动、治疗半径内的金血，结束后保留发动前的速度效果。协议客户端收到 1,431 个治疗环粒子和 1,240 个起手及光线粒子。测试探针给枪预充能，保持正常的技能时序。
- 铜枪四阶段通过四人联机，实测从第 150 发氧化并按新上限保留备弹。核对了 1／1／8／10 束、八种枪声、五种弹道粒子，以及最终阶段射手的缓慢和失明。斑驳和锈蚀的稀疏粒子采用旧服现行的逐束记录。
- 使用 Minecraft 1.21.8 的实际客户端渲染等待区、R1 标题和开局后侧边栏。验证期发现共有资源包缺少 `blueprint/` 图集配置。补入后在客户端确认幸运箱、魔像、拉姆达及其他动画的七个相关原贴图均已入图集。PL 与大厅测试包 SHA-256 相同。原版计分板的对局行分值原本可见，等待区留空。
- 四人隔离服连续跑完第 1 至第 70 回合，SQLite 中记录同一局的胜利和四名参战者。期间保留原派发、地图转换和避难轮次，探针加速服务器、清除常规敌人并用枪击入口触发首领阈值。第 16、19 回合的魔像共存也重新用正式插件验证，先出现的魔像清理后其他首领仍在场。同一局已带包渲染起源和泰坦时段的中文消息及回合显示。
- 核心受击和机关的隔离探针覆盖塌陷板第 16 tick 移除及第 76 tick 复原，熔岩伤害优先扣金血、超过原脚底高度停止浮升，风扇应用漂浮 VIII，两种机关弹同一受击窗口只结算一次 6 点伤害。6 点沿用旧源当前实现，旧源记录实际早期录像的独立伤害仍未证实。
- 冻结子弹在可减速的目标上减少 25% 移速并按原窗口清理。中和子弹只对火焰枪族的可用目标记录首次有效血量并计算额外伤害。隔离服核对了火焰子弹持续三次跳伤并绕开护甲、金血转化防御计入灰烬储量。
- 刷怪专项验证覆盖激光桥点精确坐标、自动机推出速度区间及计时、离开门户停止推出、熔岩首领在主厅固定中心。源文件重新导出 70 回合的信息与现有波次 JSON 逐字节相同。
- 窗口联机探针验证两只怪物同周期拆两块板、单名维修者获得奖励、修窗限制、窗口和传送门掉落归位、普通掉落长计时与净化。高血量巨人承受 1,200 点原玩法伤害后存活，另受 49 点原版通用伤害也按比例扣除，最终按真实生命阈值死亡。
- 常规枪械加载 67 套声音、56 套弹道及 72 件物品的原名称和说明。联机实射手枪、进阶手枪、霰弹枪、音枪和彩虹霰弹枪，客户端收到对应声音和粒子，确认音枪在阻挡面前折回。新建房在正式构建中通过已选手枪的文案解码、等待、开火和换弹、旁观、重连、首波、交易提示和重开。
- 四人按 20 tick/s 在同一对局连续推进 R1–R70，R40 通过核心返回并进入 R41，R45、R55、R65 三处核弹检查覆盖避难，R70 获胜。SQLite 确认同一对局 UUID 下的 70 回合胜利和四条参战者记录。探针对普通怪做清场，通过枪击入口触发首领血线，带包客户端旁观并渲染起源与泰坦。该局启动时使用当时构建，后续改动已分别验证。
- 正式插件新房实测已有队友在线时重连显示旁观和下一回合复活提示，回合边界保留原手枪。另一局只剩旁观者时，重连玩家保留离线前状态。救援专项通过快速救援、二次倒地的恢复冷却、撤销后的 24.9 秒、半血及生命上限恢复、核心标题和等待重生动作栏。同时装填时救援进度独占动作栏，结束后装填提示恢复。
- 常速渲染时发现缺少观察之眼边饰、激光区和起源转场字形。已按实际引用从原资源包补齐 17 个字体提供项，其中激光已有贴图。客户端重新载入当前包后通过协议标题和聊天渲染检查。大厅与 PL 包的 SHA-256 一致。
- 四人专项验证 41°C 时仅「快速恢复」持有者在 60 tick 内获得 2 点生命。空弹在动作栏立即显示，补弹聊天等满原 100 tick 才出现。
- 四人分项通过注册的武器入口给出 73 种 Java 枪械形态，包括升级、蓝图和视差。客户端逐件触发右键，服务端确认有效开火或启动光束，并检查真实物品的模型字段与说明。该试验未逐发核对全部穿透、远距命中或客户渲染细节。
- 联机引力专项验证法杖命中与吸引、固定怪物免疫、引力子弹的 3 格范围；客户端收到法杖 30 次声音、引力子弹的十级音高及旋转粒子，服务器确认全尺寸／缩小飞散方块随原版物理移动且结束后清除。
- 联机落雷专项验证电击棒同时击中三个目标仅给 50 金币；闪电子弹使用命中时的位置，受双倍加成后仅给 100 金币。服务器确认铜块保留氧化、避雷针未通电，客户端收到两次雷击及原金币消息。原地爆炸在秒杀加成期间仍对可命中目标各扣 50 生命，统一发放受金币加成影响的奖励。
- 在救援、重连、引力、范围落雷改动后的构建上，再次做四人加速 R1–R70 胜利回归。SQLite 再次核对胜利和四名成员。普通敌人由测试探针清场，首领由探针从原枪击入口推进血线。此回归早于随后独立验证的四季武器细节调整。
- 四季专项以实按右键和丢弃键验证夏季枪蓄热 61 时释放 60 发、备弹不变、冷却重置与火焰音效。冬季枪同时命中主目标和两个溅射目标，核对基础／范围伤害、免疫者仍承受伤害、12 tick 冻结解除与冰尘。春季进阶精华验证随机发射速度、随身标签、原粒子及拾取恢复 6 生命。夏季总伤害分配由单元测试独立核对。
- 旧生产包新建房回归通过等待区、首波、交易、两种入场身份、救援、失利结算和重开；该测试早于以下专项。

## 火元素反应与持续燃烧的声画

- `ElementalReactions` 按当前回合读取原粒子规则。R40 以外的反应反馈仅发给全量档，持续燃烧的普通火花仍对附近三个档位发送。R40 中较少档的反应火花按原数量发送，允许随机追加的效果另发一个粒子。持续燃烧的较少档逐拍抽取。恢复生命的反应发送原红心，净化、灵魂震动、攻击强化和持续火伤使用各自的原声源与收听范围。
- 灰烬的四个怪物同阵营分支在原函数内直接登记 `nogold`，保持静默。原独立的金块碎屑和敲铁门音没有从这些分支调用。联机触发的元素组合沿用现有四拍印记间隔和十拍反应间隔。
- `PL #11` 对照了 82 组原函数和实际 Java 元素入口。涵盖 R39、R40 的 10 种无序元素组合，玩家／怪物目标、两种来源，以及两组持续燃烧。四个 1.21.8 联机端逐条核对 938 条确定性粒子与 192 条定位声，R40 较少档另验证随机粒子的有效数量。怪物扣血、同阵营灰烬的无金币标记亦与原函数数据相符。专项固定位置，旧侧将玩家伤害停在交接入口以隔离声画，整局实际受击走正式伤害模块。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/elemental-qa/fireeffects-wire.log`、同名 JSON 和 `fireeffects-wire-client.log`。

- 补验印记到期边界，玩家在第二印记接收时钟尚未结束时丢弃最新印记并延长第一印记四拍，怪物保留两印记并在冷却结束后处理组合。实测怪物在第四拍后发生原 16 单位伤害。倒地、淘汰和救援测试均确认旧持续燃烧不再续伤，印记状态沿用原独立时钟。该专项复跑上述全部 82 组，日志包含 `ELEMENT_QA EXPIRY` 和 `ELEMENT_QA RECOVERY`，构建通过 128 项测试。

## 增益物品、售货机及技能冷却

- `PerkCatalog` 使用从旧物品命令导出的完整文本组件，保留嵌套参数、颜色、斜体、空白行和击退转换的头颅皮肤。额外生命值等级进入持有名、升级名和回执。菜单保持顺序、价格和已启用状态。满槽替换沿用原 11／13／15 格，复制对应持有物的模型、皮肤与件数。购买依次播放唱片和环境声，发送原增益名称或生命值等级回执。
- 使用加载共享资源包的 1.21.8 真实客户端逐项对照。每种语言覆盖 106 个场景，包括 17 项增益的可买、余额不足和持有状态、十级额外生命值、四组满槽替换及四种主动技能的物品和冷却。中英文两组的悬浮行样式、物品模型、堆叠上限、头颅配置与药水颜色全部一致。
- 四人协议房通过实际互动和菜单点击完成购买、生命 II、两次满槽替换、双倍储弹、速度切换和 R41 Monhan 补买。核对购买两道声音、原购买翻译参数、灰烬子弹 `1→80→60→40→20→1` 的说明与聊天。侧边栏实际收到 `35,000→34,500→33,500` 金币。测试借助固定资金、站位和部分回合跳转。证据位于 `%TEMP%/zb-pl-wire-qa/r70-r40-revision/perk-presentation/` 的 `zh_cn-tooltips.txt`、`en_us-tooltips.txt` 和两份 `transaction` 日志。

## R41 三种补买子弹增益与实战

- 核对现役 `monhan/page/perk`、`shop/_get_item/perk`、`perk/flame_bullet/burn`、`perk/hit/base` 和 `perk/hit/after`。Monhan 补买在 R41 开放，火焰、中和、灰烬各为 10,000 金币。拒绝重复购买、余额不足及满槽无可替换时不扣费；成功沿原顺序发送环境音、买家收据、全体公告及买家唱片提示音。中英文各 24 条实际键的值对照现役服务器资源 ZIP 全部一致。
- 火焰子弹使用 60 拍状态。每 20 拍固定绕过护甲、温度及秒杀倍率，普通敌人损失 1 点，火焰类 0.5 点。每次普通枪击刷新时钟和归属。持续燃烧不产生普通受击封包，不增加枪命中、金币奖励或额外发射。R40 采用其他粒子档，全量 5 个、较少两个并以 50% 概率再发 1 个、关闭无；其余回合在原普通粒子可见范围内不筛选档位。
- `PL #12` 四名 1.21.8 客户端按 20 TPS 和 0% 外来受伤进入测试。修正前关闭枪粒子的客户端未收到 R41 燃烧粒子，四个客户端各收 4 次受击封包（1 枪及 3 次跳伤）。修正后 R41 四人各收三组 5 个粒子和一次受击封包，R40 较少档本场每组为 2+1，关闭档为 0；可见火焰在结算后清除。使用原枪、80 护甲敌人、火焰类敌人验证三次跳伤，并用真实击杀验证归属及没有多计金币和命中。[修复前封包](/D:/ZB_PL_QA_20261203/retired-perk-qa/retired-perks-before.json) · [修复后封包](/D:/ZB_PL_QA_20261203/retired-perk-qa/retired-perks-after.json)
- 三人分别通过正常聊天菜单真实购买三种增益，核对拒绝分支、扣费、满槽换入和灰烬档位右键。中和以初次 137 点生命为基数追加 2.7 点，50 护甲下两次火焰发射器命中各扣 3.7，R20 终极紊乱僵尸免疫追加，手枪不触发中和。灰烬 80% 档用实枪确认普通发射器从 17 红血到 16 红血、2 金血；终极从 19 红血到 16 红血、4 金血；手枪从 18 到 16 红血且不加金血，损失血量产生的伤害先计入基础再扣护甲。测试预置回合、资金、其他待替换增益、武器、站位、靶位及部分目标血量；购买、档位操作、命中、燃烧计时和结算均走正式入口。[逐拍记录](/D:/ZB_PL_QA_20261203/retired-perk-qa/retired-perks-after.log) · [复测脚本](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)

- 此专项首版 `5503DE1383A1E02F90610B4A990FB3842EA214C67A43662EF3037BDBD64E2265` 通过 139 项 Java 测试。地图区块、两份资源 ZIP 哈希通过。`PL #14` 用同包完成四人加速 R1–R70、写入胜利；辅助清怪、站位、解题及血线。`PL #17` 使用正式包通过首局、商店、旁观、重连、救援、失利与重开。[发布校验](/D:/ZB_PL_QA_20261203/retired-perk-qa/release.json) · [整局回归](/D:/ZB_PL_QA_20261203/retired-perk-qa/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/retired-perk-qa/PL-17-client.log)

- 对照现役 `flame_bullet/burn` 和 `perk/kill_credit`，燃烧用目标自己的时钟，按射手 UUID 查找当前连接。中和恶魂命中沿用自身的特殊处理并跳过子弹增益。
- 20 TPS 断线场景用实枪点燃 8.5 血仿生僵尸，射手离线后第 20／40／60 拍各扣 1 点，最后一跳击杀时个人计数为 0。另用 7.1 血火焰僵尸核对三次各扣 0.5 点，原射手在最后一跳前用同一账号重连，个人计数增加 1。两组的在场观察者均收到三次燃烧火苗和首次命中的受击封包。测试预置回合、站位、装备和目标生命，上下线、补买、开火和计时使用实际入口。[断线逐拍记录](/D:/ZB_PL_QA_20261203/retired-perk-qa/retired-perks-disconnect.log) · [断线封包](/D:/ZB_PL_QA_20261203/retired-perk-qa/retired-perks-disconnect.json)
- 随后的发布包 `8FEFC2BE204477BB617EB1414BF12CB2BDBAAEF5CB1272395E9487D77331CD04` 通过 139 项 Java 测试、地图和资源校验。`PL #14` 再次完成四人加速 R1–R70 并写入胜利。`PL #17` 复核首局、商店、旁观、重连、救援、失利与重开。[发布校验](/D:/ZB_PL_QA_20261203/retired-perk-qa/disconnect-release.json) · [加速整局](/D:/ZB_PL_QA_20261203/retired-perk-qa/PL-14-disconnect-full.log) · [正式房](/D:/ZB_PL_QA_20261203/retired-perk-qa/PL-17-disconnect-client.log)

## 蓝图物品、强化与连发

- 品质色表从红色经黄色、绿色到青色。击退值、准星和逐弹偏移的显示按旧函数取整，连发间隔显示原刻数，连发数量包含首发。额外说明在 50% 与 75% 阶段开启，外观在 25%、50% 与 75% 更换。重铸走现役售货机实际调用的单条属性重置消息，累计强化数来自物品说明。
- 验证房运行现役测试服的原蓝图生成函数，固定同组品质输入。两种语言的 1.21.8 客户端分别核对 9 组模型、全部悬浮行、颜色和属性。覆盖品质 1／25／49／50／51／60／75／76／100、负击退与三次模型分界。
- 五个联机端进入 `PL #12`。一名已死亡的参战者计入四人门槛，额外的旁观者不计入。实际支付 1,500 金币从第 298 次完成重铸，第 400 次换为装满弹药的函数。固定高档蓝图的实际右键消耗三发，产生 9 条弹道和三次原定位枪声。全量档及旁观全量档各收 576 条粒子，较少档在前 10 个采样点收到 49 条，关闭档为零。另一组在首发后切走，消耗一发并停止两次续射。对照使用固定资金、装备参数和开阔站位。记录在 `%TEMP%/zb-pl-wire-qa/r70-r40-revision/blueprint-presentation/`。

## 胜败标题与回合完成

- `MatchResultDisplay` 在结果声后交 `MatchNotices.resultTitle()` 清除闪屏，发送原 0／2000／0 拍长标题、胜败标题、回合副标题，随后按原顺序发 13 行结算统计。普通回合完成保留 3 行聊天。`PL #11` 三个 1.21.8 协议客户端核对胜利、失利及完成回合的 117 条有序显示与定位声记录，均一致。证据见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/result-qa/result-wire.log`、同名 JSON 和 `result-wire-client.log`。
- 同期房间编号专项新建及归还 `#1`、`#2`，再次创建先取 `#2` 再取 `#1`，四次创建使用四个不同房间 UUID。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/result-qa/room-stack-wire.log`。

## 核心终端与起源转场专项

- 四人联机经实际右键开主开关，分别完成颜色、铜灯、顺序、玻璃板。快速连续答题不经过聊天防刷；同 tick 重复点击只处理一次，忙碌由原提示拒绝，旧尝试编号不能操作新题，断线后可由另一人接手。两台同侧终端达到首间门槛，核实排队至开门相隔恰好 100 tick、门方块与模板一致、近远音量为 2／1、开门爆炸粒子及重复拉杆反馈。另从旧脚本静态核对全部十二扇门的开门模板、尺寸、目的地和音粒子坐标。该试验由探针直接安排核心阶段及各题，不代表四条路线均已走通。
- 用同一 1.21.8 中文客户端、相同棋盘状态和当前资源包拍摄旧 `terminal/show/0` 宏与 Java 界面。逐对核对原标题、题面、分隔线、棋盘位置和退出区域；题面／上分隔线的亮像素及退出区域在配对画面中相同，世界背景的光照仍随机变化。第五个红石灯样式只用于画面对照，旧 `spawn` 对局实际只从 0–3 取题。四套字体、贴图及中英文文本键已核对，未动资源包。该客户端另用实际画面点击格子、按 Esc，服务端确认棋盘更新且尝试释放。
- 四人隔离服按 20 tick/s 驱动 R70 两次转场。逐帧核查原发射点、四帧共 500 个红转黑尘粒发射点、两次各 550 线、45 tick 暗屏、两次 60 tick 横移与前后声源；核查去程的大碎片和指定颜色／坐标的微粒、全量以外两档不发这些微粒，以及第 72 tick 泰坦显露。回程在第 54／66 tick 从西侧格点选两次隐藏位置，发原三件小碎片批次和到达音，第 73 tick 恢复同一实体及 40,500 血量。对照旧 `creation/origin/transition` 和 `creation/titan/transition`；探针压血进入阶段，此项未复核完整 R70 战斗或转场录像逐帧渲染。
- 同一版 Java 实现再次通过四人加速 R70 胜负双路线：胜利线击破界蚀球、泰坦与最终起源，失利线由界蚀球自然撞墙；两个结果都在 SQLite 记录四名参战者，退场后重开第 1 回合。测试使用了首领血线探针，不是无辅助整局。
- 当前生产包从全新构建目录执行 `deployPl`，35 项 Java 单元测试通过；确认包内没有辅助联机与渲染夹具。用这个正式包另建隔离房，复查房间名、练习枪、倒计时、直接旁观、参战者重连、首波、交易、救援、失利结算和重开。完整无辅助对局、逃亡四路线和各件高阶武器／少见招式的逐项客户端验收仍未完成。此为仅包含前次核心终端与 R70 转场改动的构建记录。

## 红紫出口、破门与战斗瞬移专项

- 从旧 `p5/return_portal/tick` 复原两色门的 40 个原坐标、颜色、尺度，供电后两门各每 tick 一点。两次四人常速联机（另有一名中途加入的旁观者）使用正常右键开启核心门和主开关，从各返回门附近以实际移动封包进门。逐帧确认全量与较少档一致、关闭档无粒子，旁观者和倒地玩家在门内不会触发。第 70 tick 换淡出，第 72 tick 送仍参战者、播原有两声并开始 R41；观战者不跟随，已死亡者等 R41 复活，倒地者转移倒地位置后恢复。存活成员的原定向前冲与同 tick 灵魂镜头震动并存。此专项布置了各角色的测试位置，不等于整条路线跑通。
- 旧 `p5/breach/impact` 与 `finish` 对照：墙上爆炸点为 `(300.5,93,172.5)`；较少档为每次爆炸共同抽样，最后在恶魂上方加原火焰、把火焰领主骑上恶魂。两次锁血结束的火焰数量分别对全量和较少档为 30／15。
- 普通战斗瞬移、返程共用旧坐标筛选，只把存活参战者当阻挡条件。起源无任何合法选项会留在原处逐 tick 重试（不会提前播消失音）；泰坦完成出发提示后取消，但不抹掉已经抽取的双连招。四人隔离服实际按战斗时钟测试两组格点：活人恰距 5 格时拒绝，移开后选中唯一的合法点；起源最后一拍改白色发光，起源／泰坦分别在 8／7 tick 后移除 15% 临时减速。客户端核对仅全量档看见墨汁及到达粒子，粒子范围、数量和非强制显示标志均匹配。该专项通过测试布置制造无落点情况，不代替 R70 全战斗无辅助验收。
- 四人隔离服按正常时钟比较全部 24 帧风扇和 36 帧黏液环。地板按第 16 tick 崩塌、第 76 tick 复原、仍有人站立则同 tick 再感应；清理一个再次塌掉的板时也看到原复原粒子。三档设置都收到了原未过档位过滤的地物粒子，石屑、云、末地烛和闪光的数量、偏移、速度均由服务器封包对照。风扇高度切分另有千分位和人体边缘单元测试。
- 瞬移调整后，四人加速 R70 胜负双线再次回归：胜利与界蚀球撞墙失利分别写入 SQLite，均有四名参战者，随后能回到 R1。各轮血线由探针辅助，不视为无辅助整局。
- 四条逃亡组合 `1a–3a → 4a–6a`、`1a–3a → 4b–6b`、`1b–3b → 4a–6a`、`1b–3b → 4b–6b` 均从全门关闭开始。联机测试员通过原版实体交互、终端回调与支路拉杆现场解锁，逐门核对此支路 100 tick 开启、对支路仍关闭。主跑者用旧录像路径经过实际方块碰撞箱移动、过六门，从两种返回门进入 R41。恶魂在 550 tick 骑乘接手，五次破门爆炸的坐标和四类声音、最后三声恶魂伤声及火焰均从客户端收到的封包确认。该组合测试加速时钟，操作者由探针在各已进入的房间内布置，沿用旧路线的移动采样并补上录像缺失的紫门最后一段；主跑者起步后没有跨门传送，但这不是常速真人／无辅助验收。东开局两条录像复走在 `(337,89,212)` 塌陷板附近出现约 9.87 格的最大偏差，仍通过对应门；该跳跃段后续应以实际客户端原生移动复核，不把走通等同于路径完全一致。
- 新构建的生产模板通过 `deployPl` 及 42 项 Java 单元测试，包内未含任何联机夹具，PL 和大厅共享资源包哈希不变。以无夹具正式包新建房复查房名和 Tab、倒计时、入场枪与换弹、参战者重连、直接旁观、首波、交易、救援、失利和重开。下一阶段仍需无辅助整局，以及追逐实跑、少见武器和高阶技能的客户端逐项对照。

## R20 散投、死亡和残敌清场

- `UltimateChaos` 在第 20–30 拍逐拍散投，共 11 枚，第 80 拍恢复剑。死亡在首领脚点生成三道表现闪电、三段末地门声音及五类粒子，由同一房间级模块抛出 15 枚炸弹。死亡八格范围应用缓慢 II、失明 I 和 8 点基础近战伤害。R20 首领死亡后，`CombatMobs` 经过正常的怪物死亡分支处理残敌和已落地的炸弹。刚抛出的炸弹继续飞行。此清场行为见旧项目 2026 年 11 月 3 日的 R20 修复记录。
- `BomberCharges` 使用原生物品飞行和枪械可穿方块判定落地，保留每拍旋转的红尘、红白闪烁和 30 拍引信。散投炸弹爆炸半径为 3 格，基础伤害 12 点，附带失明 I 与缓慢 IV。`MapHazardDamage` 按原版近战受击窗口及终极紊乱僵尸归因结算。普通枪击或近战能拆除命中体。首次被炸时提示原文并播放两次叮声。
- `PL #10` 的死亡、爆炸和枪击拆弹三组固定场景核对 589 条粒子、112 条声音、两条聊天记录和 12 对伤害及状态。对照覆盖三档粒子、3／8 格半径边界、直接旁观和引信颜色。Java 侧通过已注册的枪械入口击杀首领，观察到接着清理两名残敌及保留 15 枚飞行炸弹。旧侧伤害入口记录原发出的数值，Java 侧读取实际扣血。证据为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-scatter-final.log` 及同名 JSON。

## R20 瞄准投弹

- `UltimateChaosTnt` 处理首领手持、减速、青色发光和冷却。第 20–50 拍跟随原版 AI 当前目标，绘制半格预警线和目标脚下的火花圈。第 50 拍从手部抛出 TNT，使用原脚点与目标躯干及 25 拍弹道参数。第 100 拍恢复剑。
- 房间的 `BomberCharges` 推进单发 TNT。落地看到红白闪烁和七格预警，30 拍后结算半径 7 格、6 点基础伤害及原失明和缓慢。单发炸弹登记为无金币，散投炸弹保留命中奖励。目标在发射前消失时只播放抛出声画，避免旧服复用上一次储存的投掷速度。
- `PL #10` 的五组协议对照合计核对 8,527 条粒子、168 条声音和四条聊天。两组瞄准投弹共比对 102 个手持、发光和减速状态，以及爆炸和枪击拆除共 72 拍模型状态。切换目标后发射，初速度与旧服最大轴偏差约 0.00000051 格／拍。单发、散投分别验证手枪命中奖励 0 和 10 金币，拆除后无法命中第二次。落地点和半径测试布置使用固定坐标。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-aimed-and-scatter-verified.log` 及同名 JSON。

## R20 近处电击、远程电击与静电

- 近处从首领脚点发出八个方向，远程沿当前朝向发出三束并向左右各偏 15 度。已经发出的电击由房间推进，首领离场后保留剩余拍数。每段在移动后的两格范围内提交 6 点原版 `generic` 基础伤害，声音取移动前的采样点。静电每 59 拍检查首领三格内的存活参战者，应用失明 I、缓慢 II 和 2 点 `mob_attack` 基础伤害。
- `PL #10` 核对 6,079 条粒子、256 条声音、34 拍首领状态和 208 对原始伤害及状态。两种主动电击逐条一致，静电同一拍多个目标的粒子和声音按声源配对。远程场景在第 17 拍移除首领，继续核对余下电击。固定站位覆盖三档粒子和旁观。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-electric-final.log` 及同名 JSON。

## R20 短距瞬移

- `UltimateChaosTeleport` 从脚点往八邻格展开六轮，使用枪械可穿方块对应的同高度格点。六格以内只有离存活参战者三格以内的点能入选。第 2 拍绘制路径和检查经过的一格范围，第 3 拍传送，第 4 拍播放到达声画，第 6 拍恢复。路径保留前进步幅和八种随机偏移。地形与站位使候选为空时结束本次动作。
- `PL #10` 固定唯一合法落点，核对 7 拍主体坐标、朝向、AI 和勾边。用同一偏移方向抽查六个路径采样点，坐标偏差小于百万分之一格。两版的预警、到达、目标闪光和 4 对原伤害调用一致。固定偏移只用于采样，正常战斗随机选偏移。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-teleport-verified.log` 及同名 JSON。

## R20 终极紊乱僵尸激光

- `UltimateChaosLaser` 管理四枚聚拢粒子、第 35 拍声画和独立发射点。发射点每 6 拍发一段，共 11 段。每段以 3 格／拍推进 15 拍，按每拍前、后两个采样点提交各 15 点 `mob_attack` 伤害。首领在原时点轻微后退并于第 112 拍持剑恢复。后退检查实际身后方块。旧脚本把检查留在首领原地，可能向墙后退。
- `PL #10` 在无障碍的倾斜方向核对 29,180 条粒子、430 条声音、118 拍主体及激光段数和 472 对伤害调用。挡墙单独核对后退被截住。联机对照用固定站位。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-laser-open.log` 及同名 JSON。

## R20 强力放电

- `UltimateChaosStorm` 跟随首领更新 150 拍范围圈及原蓄力。第 1 拍升至 99 护甲，第 160 拍恢复原 30 护甲。蓄力时按原受伤数值的一半缩小范围，过低的结果保留旧半径。第 151 拍按当时范围的整数半径放电，命中先结算 10 点近战基础伤害并施加原减益。被击中的参战者收到原抬升、镜头转动和声画，20 拍后再结算 40 点近战基础伤害。按旧服可见速度，每拍推进两步镜头时序。房间继续维护已命中的雷击。
- `PL #10` 逐拍对照 202 拍首领护甲、范围变换、速度和发光，核对 212 对玩家位置、镜头及伤害状态、54,000 个地面圈粒子坐标、350 个声音、70 个标题和 16 条聊天。固定数值覆盖缩圈成功、缩过下限、半径边界、命中后的收尾和旁观免伤。随机蓄力及火花环对照数量，两侧分别取随机方向。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r20-storm-final.log` 和同名压缩封包。
- 雷圈模型、原贴图及中英文八个文本键来自原测试包。两份部署资源 ZIP 内容一致，SHA-256 为 `D55FA5EDB3D0C5D37E25FB6B37E8505943B4C50086DF865E4F3D15FB8A1A5B65`。

## 灰烬巫师

- `AshWizard` 使用原 200 拍蓄力周期及第 100／110／120 拍出弹，起段保留随机加快。导弹为亮度 15/15 的原黑色玻璃，每拍移动半格并逐步转向，独立保留旧拐点及 400 拍寿命。碰撞在移动前检查两格内的参战者与半格下方的方块。爆炸施加原失明、凋零及灰烬印记，走公共近战承伤窗口。死亡奥术爆炸的原四格范围和 R40 三档粒子独立处理。
- `PL #10` 的六组对照覆盖三连发、移动、玩家与墙同时接触、R40 死亡、R40 飞行和超时。核对 44 项弹体变换、24 拍发射记录、20 对伤害及状态和 112 条声音。固定粒子逐条对照，R40 较少档的 50% 附加粒子分别抽样。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/ash-wizard-verified.log` 及同名 JSON。

## 灰烬射手与心灵射手

- `NetherArrows` 使用原导航目标、蓄力与发射。灰烬射手从 1.9 格高处沿当时朝向发正中及左右 10° 三发，每拍三个半格采样，20 拍回收。心灵射手从 1.5 格高处朝目标脚点发一发，每拍两个半格采样，按原拍点左右转向，40 拍回收。范围判定用弹道点下移 1.5 格，半径 0.8 格。R40 对每个小步前后先检查中和护罩，拦截扣罩血并终止弹道。灰烬箭附加原凋零及灰烬，心灵箭附加灵魂印记并在承伤时使用临时原免推值。
- `PL #10` 的灰烬、心灵、灰烬被罩拦截、心灵被罩拦截四组，核对 105 对坐标和朝向、32 对伤害及状态、4 对护罩生命、1,157 条确定性粒子和 40 条声音。R40 较少档的附加粒子独立抽样。`PL #14` 的整局在 R31 和 R38 分别触发了正常来敌的两种射击。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/nether-arrows-verified.log` 及同名 JSON。

## 堕落恶魂

- `NetherCombat.ghostColumn()` 先尝试当前列，再尝试 40 格内的原岩浆点和四个 4 格偏移。列需已加载，上端和落点的三格内都需空出其他堕落恶魂。第 3 拍落到 Y=95，第 20 拍解除隐形，保留原 80 拍悬浮曲线、水平追踪与魂火。蓄力满时如无有效目标则等待，出现目标后发射。
- `SpiritGhast` 的火球使用原每拍三个 0.1 格采样，先检查 R40 中和护罩，再检查方块和参战者。命中在三格范围提交 8 点近战伤害并附加减益及灵魂印记。一次碰撞只处理一轮爆发。夹具发现旧服已删除的火球会在同拍继续跑子步，在玩家距离和墙面案例分别调用三次及两次爆炸。Java 保留首次的坐标、声画和伤害。死亡音效在 24 格内走原声源，80 格内的远处听者收到原方向上的较轻音效。
- `PL #10` 五组覆盖入场悬浮、无目标满蓄力、命中玩家、碰墙、护罩及距离分层的死亡声。验证 201 拍主体、23 拍弹道、12 对玩家状态与伤害调用、一条护罩扣血及新版 683 条粒子和 43 条声音。接触比较保留首次爆发，罩内不留下下一采样点粒子。证据为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/spirit-ghast-verified.log` 及同名 JSON。

## 陨星与陨石

- 隐形僵尸负责寻路、过窗及取得导航目标。无 AI 的炽足兽同步位置和朝向，并在既有命中入口登记生命及伤害。击杀炽足兽同步回收寻路体，已投出的陨石由房间继续推进。
- `AshMeteor` 从敌人上方 17 格朝目标脚点发射，每拍推进 1 格。第 5 拍起检查原位置下方一格，触地对三格内冒险参战者提交 8 点 `generic` 伤害并施加失明、缓慢与绯红印记。击退沿用原坐标采样与 `PlayerMotion.Launches`。未命中时第 101 拍回收模型。
- `PL #10` 普通回合落地、R40 落地与飞行到期三组核对 39 次位置和模型变换、12 对伤害、状态及击退记录、365 个确定性粒子和 28 个声音。R40 较少档保留原随机分支。专项另走枪械登记击杀炽足兽，验证寻路体移除。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/ash-meteor-verified.log` 及同名 JSON。

## 灰烬、灵魂及虚空吞噬者

- 灰烬和灵魂的主体粒子按旧计数循环。受击与死亡使用原粒子、声音和三格范围，分别提交 6 和 10 点近战伤害及对应元素。蒙汉信徒的受击与死亡音效同步接到普通敌人模块，R40 的信徒另触发自身灵魂落地回调。
- 虚空吞噬者死亡时在 100 格内提交 8 点 `generic` 伤害及原失明、缓慢和灵魂印记，并生成三颗蓝色飞行头颅。每颗由隐形蝙蝠和原比例的幼年僵尸共同承载，保持原尾迹及 95–130 拍寿命。房间回收两件实体。`PL #10` 四组核对 655 个确定性粒子、81 个声音、16 对伤害和状态以及三组原载体。寿命结束用固定三拍触发，随机寿命范围另查。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/nether-spirits-verified.log` 及同名 JSON。

## R30、R40 与 R70 音乐

- 场地使用实验室 `(281.5, 93, 125.5)` 和核心 `(369.5, 93, 269.5)` 两个原声音位置。起播前按原顺序停止该场旧曲。原回合的前奏、循环长度及曲名公告同旧函数。R70 随阶段广播时每处播放一次，原旁观或重连入口每处播放两次。退出原声范围时按旧距离跳过音源。
- `PL #10` 对照 15 组起播、循环、重连及远距离情形。四位观众逐条对比 232 条停止、164 条播放与 12 条原公告，时序和内容一致。长循环的边界通过推进受控时限验证。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/arena-records-qa/paired-records.log`、同名 JSON 与 `records-compare-result.log`。

## R30 熔岩海与洞察之眼、R40 岩浆与机关

- 核对新旧 `(337,89,212)` 塌陷板周围的方块，发现板下真实岩浆液漏接。原 `guardian/floor/lava/tick` 在 R30 与 R40 运行。Java 现在共用脚底 `+0.025` 采样和两套计时。每 3 tick 可重新脱液，每 10 tick 才进入下一次伤害，间隔 100 tick 重置。前五次伤害为 3、3、6、9、15，之后随机 10–20。原地图和导入地图均设 `fireDamage=false`，参战玩家按原值把燃烧时长设为零。用三人房测试了原版受击窗口、原版 lava 伤害被地图规则拒绝、3 点原始伤害经铁甲取十分位整数后扣 1 点金血与 0.3 点红血。
- 1.21.8 客户端从 `(338.33,87.65,214.385)` 自然下落，以原生前进键越东侧内沿。修复前会沉入液体。旧函数隔离测试首跳最高取到约 Y=91.27、92.18，结果受位置更新和旧高空传送时序影响。Java 用短间隔、确认移位、再加向上的速度，在同坑 R40、R30 分别取到 Y=92.83、92.75，均跨出。这是早期的同坑验证。后续单独对照了 R30 主厅熔岩海的两次弹出，见本节下文。
- `PL #12` 在原 R30 主厅熔岩海的平台旁，用 1.21.8 原版客户端于第一次和第二次弹起分别按前进。此次修正将旧两次爆炸矢量的合计量追加到原版当拍速度。对照第一次弹起，旧服原函数与 Java 分别到 Y=100.15 与 97.67。等待第二次弹起时分别到 Y=94.60 与 92.81。此前直接设定竖直速度时第二次会升到 Y=101.60。两组新旧均实际回到平台，首次高度、再入液的相位和落地时点仍有差异。隔离房固定开幕后的地图平台与下落位置。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r30-lake/` 的原函数、修订前与修订后的客户端轨迹。
- 后续原版客户端捕获位置、速度、两次爆炸和游戏模式事件，确认旧 `/tp` 的后续速度包将竖直速度清零，再追加 `0.80014166 + 0.45014166`。额外的高空临时爆炸偶尔跨越客户端的移动拍，导致旧第一跳峰值 `100.15045` 或 `101.11194`，后续实测还有 `94.60405`、`99.88282` 和 `94.28638` 的峰值。Java 战斗岩浆在抬升确认后直接发送原合计速度，保留原生液体阻力。`PL #12` 固定原场景用真实按键分别完成首次、第二次返回平台，首次峰值 `101.11194`，第二组首次 `100.78564`、再次 `98.68119`。核心逃亡继续使用此前四条实跑路线验证的独立竖直速度与抬升。旧高空临时实体在客户端的短暂位置跳跃不进入 Java，峰值仍受本机网络拍边界和接触深度影响。
- 2026 年 12 月 5 日用同一主厅地形和平台，等待两次弹出后实际按前进。两侧均落回 Y=92 的平台。原脚本的两次高空爆炸在相邻弹出中偶尔被客户端合到一次移动更新，出现撞到 Y=111.20 的天花板，另一组只升至 Y=98.64。Java 两组最高 Y=98.66／102.57。旧脚本瞬时上移 10,000 格并可能叠加的异常已在客户端记录，服内保留现有确认抬升和原合计速度。各次落点和落地拍数仍有差异。[原脚本轨迹](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/lake-reference-repeat/client-trace.csv) · [Java 轨迹](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/lake-java-repeat/client-trace.csv)
- `LavaSeaPlumes` 使用守卫者的 25 个原候选点和五段高度。每 21 个战斗 tick 生成，第 45 帧结束，过渡期保留尚未结束的喷焰。三人常速隔离房比对首帧烟、最高点和第 45 帧收尾，核对坐标、数量、速度、偏移及粒子档位。
- 洞察之眼专项用四名联机玩家核对。在高处的两人各收到一次提示，脚底低于 93 和近期落入岩浆的两人跳过。背包普通槽中的灰烬子弹触发 120 点，普通目标为 40 点。核对全尺寸眼模型、速度 II 与失明时长、发射及消失声源。全量档收到半格与中间四分之一格火焰，较少档收到半格火焰，关闭档跳过。该专项布置了测试位置与近期岩浆计时。
- R40 射线发射器瞄准最近目标，提前量由 32 格内最远的存活参战者所在档决定，水平速度按千分位采样并每轴限 0.6。四人隔离联机核对蜘蛛网穿透、实墙拦截、命中粒子与音效的位置，机关在关闭粒子档仍发送原地图提示。射线与箭同一窗口只结算一次 6 点，使用现役服当前值。
- 加速复跑四条逃亡组合，全部进入 R41。东开局两条在同一塌陷板采样仍有约 9.87 格差，西开局两条最大偏差为约 2.65 与 1.75 格。该复跑使用录像位置采样、测试加速及支路交互辅助，路径误差与原生客户端下落测试分别记录。
- 从全新 Java 21 构建目录执行 `deployPl`，50 项单元测试通过。实机验收模板含当前 Java 代码，辅助联机类都位于临时构建。验证两个资源包 SHA-256 一致，并核对模板地图文件。用正式包新建隔离房复查房名、练习枪、交易、救援与重连、直接旁观、首波、失利结算和重开。

## R30 绯红守卫者冲击波

- `CrimsonShockwave` 由守卫者起招，在第 40、65、90 tick 发出三道独立扩张的环。每道环使用原十六边模型和贴图，200 tick 后移除。三个联机客户端核对暗红发光、原聊天和跳跃标题，验证 64 个方向火花、五组爆发粒子及图腾音。全量档播放粒子，另外两档仍收到标题和声音。
- 在隔离房运行旧 `shockwave/tick0`、`range` 和命中函数，核对未初始化的内圈半径按零处理，高度差超过 1 格的首个候选会消耗本次命中检查，合格目标承受 6 点原始守卫者攻击。Java 的独立常速试验覆盖相同的高度、半径、三次释放及收尾。测试以布置玩家站位重现命中条件。
- 共享包补入绯红环的三个资产和中英文两条原文。1.21.8 中文客户端启动检查模型、贴图和原提示键。新旧模型几何与贴图保留原值，模型清除了原包中无法解析的父级引用。
- 四人加速测试在同一局顺序完成 R1–R70，结束于胜利标题与四人 SQLite 结算。R40 的两台终端逐 tick 提交实际答案后进入 R41。测试使用波次、首领血线和部分站位辅助。
- `deployPl` 从全新 Java 21 构建目录通过 51 项单元测试并更新正式模板。模板地图文件校验一致，正式插件包只含生产入口。PL 与大厅共享资源包 SHA-256 为 `92B2E5D2110F661300B15BC51E6CA66BAA8CAEFFC33E55A47897AC0692F95EDB`。
- R30 其他招式的单人和组合节奏、常速无辅助 R1–R70 仍待真人验收。R40 东侧机关见后文走位记录。

## R30 诡异守卫者吸引环

- `WarpedAttract` 在第 40、65、90 tick 释放三道原模型吸引环。旧脚本的初始半径参数前 8 tick 无法形成合法命中范围，显示保持为零。第 9 tick 首次显示，半径从 142 收缩到 0，第 80 tick 用原粒子和声音收尾。沿用首个候选耗尽的高度检查及每 5 tick 一次的吸引检查。拉力在下一拍作用，按两者实时位置计算水平量和固定 `+0.02` 向上速度。早期测试版的固定近身拉拽已由该流程替代。
- 使用隔离房执行旧吸引函数，核对第 8／9 tick 的模型状态、第 80 tick 消失、首位高目标消耗检查，以及直向和斜向的移动量。三人 Java 专项核对三次释放、暗青发光、警告文字、音效、无额外伤害和下一 tick 的移动包。平台连招与实际原生走位仍待对照。
- 共享包补齐诡异环的几何、资源绑定、贴图及原中英文警报。1.21.8 中文客户端成功加载两色模型、贴图和四条提示键。重跑绯红环的常速联机测试，确认共用显示和命中检查后的结果。
- 吸引环接入后再次完成单局四人加速回归。R1–R70 依次推进，原胜利提示和四人 SQLite 结算通过。此项使用波次、首领血线、站位和终端辅助。
- 另用两人常速房验证正常调度。R30 收尾波次后由回合模块开启守卫者战斗，绯红守卫者三次释放冲击波，血线辅助后进入诡异守卫者段。客户端按原顺序收到绯红冲击波、洞察之眼及吸引环提示。
- 当前新建房模板使用 `deployPl` 全量构建，53 项单元测试通过。正式包新房复查等待区训练枪、交易、直接旁观、重连、首波、救援、失利和重开。模板地图一致，两个共享包的 SHA-256 均为 `1A630EDE147199C37B3E5E23C490C24D1E6026A7D7DA8F1527325F4282599875`。

## R30 绯红守卫者飞弹

- `CrimsonMissiles` 在第 20、40、60 tick 分别释放 3、4、5 枚飞弹。旧单守卫者段出膛高 1.25 格，两段双守卫者战高 0.7 格。逐枚使用原青色玻璃、发光色、半格缩放和旋转。飞弹按释放方向前进 0.35 格/tick，在移动前的坐标出轨迹并检定。
- 两人隔离服在同坐标运行旧函数和 Java。核对三轮数量、旋转、模型缩放、受击半径、原始 14 点主厅伤害、穿过染色玻璃板、实墙爆发、第 100 tick 到期，以及全量和关闭两档的音效与粒子。飞弹同一拍撞到玩家和墙时播出两套原提示，到期与碰撞同拍则按旧服的顺序结算。
- 两人常速房通过实际 R30 调度触发飞弹，并确认下一段没有残留旧弹体。含飞弹的正式构建通过 55 项单元测试及新房基础流程。

## R30 悬浮守卫者与岩浆落脚点

- 旧 `crimson/0/skill/suspense` 的三只悬浮守卫者使用原版骷髅承载的飞行规律。Java 复用骷髅导航、浮空和缓降，按原坐标同步可见守卫者。初始旋转固定为旧数据，追击转向时保留原版接地摩擦。召唤数量超过各战斗段阈值时转飞弹。
- 两人常速隔离房复用同一初速和地形记录原、新飞行，130 个位置样本一致。对照光束的半格粒子、碰撞范围、6 点原始伤害及显示关闭。用枪械命中入口验证击破不发金币、恢复 4 点生命并散出碎片。碎片下落前 13 个位置样本和原盔甲架一致，在同一熔岩面落下时生成原海晶石及下界岩十字。测试固定了初速、站位和落点，平台交叠、组合招式及长期随机飞行仍待对照。
- 含悬浮守卫者的版本通过四人加速 R1–R70 回归，确认胜利及四人的 SQLite 结果。全新正式构建通过 55 项单元测试和基础联机，两份共享资源包同步补齐两条原语言键。

## R30 暮光守卫者与涨潮时序

- `WarpedTwilight` 实现八种边角开场路线、小型暮光守卫者、三次警告、静止扫射前置及从第 36 tick 开始的相对横移。光束使用原半格采样、穿透表、缓慢 II 和 13 点原始伤害。暮光按旧可命中规则不注册为枪械目标。其寿命上限为 400 tick，第 150 tick 后开始检查上方障碍。
- 两人隔离服同场执行旧函数与 Java，核对出生位置、比例和朝向，逐个核对首束光、跳拍、墙面截断、全量和较少粒子档，并验证缓慢和伤害。两个涨潮段使用旧实际调度时点。旧脚本对同一函数的第二次 `schedule` 替换第一次，Java 保留立即召唤与最终安排的重复召唤。
- 含暮光守卫者与四层岩浆时序的上一构建通过四人加速整局，R1–R70 连续推进，SQLite 同一场胜利中有四条参战记录。正式新房另复查了直接旁观、重连、训练枪、首波、交易、救援、失利及重开。

## R30 涨潮平台

- 原 `crimson/3` 和 `crimson/5` 各有两轮搭台。四轮底层高度分别为 83、85、87 和 89，交替使用原来的两个 25 点阵。`GuardianTerrain` 按站位移除最近候选，再按旧抽选次数标出队员附近的点。重复抽选可指向同一处，最后从其余点选一处。
- 每轮分三拍搭成蛙明灯、磨制凝灰岩、凝灰岩砖和凝灰岩平台。在第二、三拍按原对齐的脚底坐标查一格范围。原选择器对标记的边界有方向差异，东、南和上方超出一格的站位按原结果处理。保留触发者的原相对位移和朝向。
- 每轮涨潮结束时逐格将旧平台、旧碎片落脚点及新台低两层还原成熔岩。仍倒地的参战者通过原有死亡结算进入旁观。两个过渡各为 1056 tick，原有告警、岩浆声和暮光出场按旧时序衔接。烈焰人使用旧波次时点及数量，飞行及攻击核验见本页末尾。
- 四人隔离房执行旧函数和 Java 的两次涨潮，逐轮核对搭台和升岩浆时点、中心及边缘抬升、原相对移动包、提示与音效、沉没的台块及倒地结算。测试固定了站位，随机抽选范围另有单元测试。含涨潮的构建通过四人加速 R1–R70 胜利回归，SQLite 查询返回 70 回合胜利和四名参与者。

## R30 月蚀球

- `WarpedEclipse` 接入守卫者起招，复用原警告、三种出膛音，以及两枚蛙明灯和两枚淡蓝玻璃旋转外壳。隐形核心会扩大，可用枪或刀击破，发出原受击音和击杀消息，金币为零。
- 月蚀球贴近玩家时使用原 12 点伤害与 40 tick 缓慢 II。`EclipseFlames` 独立飞行并造成原 3 点伤害。球体涉墙或击破时按旧次数爆开，每次抛出 10 枚碎片，在对应液面生成中心去皮苍白橡木及四邻紫水晶。
- 两人隔离房在固定发射坐标逐拍核对 150 tick 到期、四个显示的坐标、角度、缩放与着色，以及核心尺寸和位置。核对撞墙时同拍双爆和 20 枚碎片、原始命中伤害、缓慢、近战击破与方块落脚点。同一功能的常速回合测试通过正常 R30 调度和枪械目标入口核对核心击破与无金币。固定轨迹与命中已核对，合招进度见下文。
- 含月蚀球的构建通过 62 项单元测试、正式新房和四人加速 R1–R70 胜利回归。SQLite 对应胜利含四名参与者。地图区块通过校验，PL 与大厅资源包同步月蚀球四条原语言键。

## R30 迷团核

- `WarpedLabyrinth` 从原岩浆区坐标选三处目的地，三条曲线分别生成带原头颅的发光核心。核心有 250 点生命。枪刀命中时自身抬升 0.3 格，另两枚下降 0.2 格，命中奖励金币为零。
- 击破散出碎片并共用液面落脚点。触实体方块时产生 36 道冲击。触岩浆时原穿透与岩浆判定同拍各产生 36 道冲击，平台方块经集合去重，在下一拍清除。
- 两人隔离房用固定起点与三个落点对照旧函数，733 个位置样本通过。验证外壳头颅和旋转、原版提示与声音、独立血量与击破、命中时三核心高差、触岩浆双组冲击、首拍 504 个对应粒子、持续时长与台块清除。迷团核版通过 64 项单元测试和正式新房。四人加速回归在连续 R1–R70 对局中获胜，SQLite 同局存有四人的参战记录。

## R30 两名单独登场的守卫者

- 只读核对原 `crimson/0/plan/tick` 与 `warped/0/plan/tick`，Java 动作序列分别与旧 12 项和 11 项索引一致。`PL #16` 用本轮春季精华发布对应源码，在每秒 20 拍下让两名守卫者各自走完一轮。核对最后一次移动结束、下一轮从首项开始、主要提示到达两位客户端，以及两次退潮后进入合招。测试跳过常规波次并辅助站位、存活和血线。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r30-solo-normal.log`、`r30-solo-normal-client.log` 和 `r30-solo-source-compare.log`。

## R30 双守卫者合招

- 原 `crimson/2/plan` 与 `crimson/4/plan` 的共同出招表由 `PairedGuardianPlan` 维护。共享冷却结束后进入下一拍，移动拍等两名守卫者的当前移动结束，再等待 20 tick。悬浮守卫者满额时切换飞弹，保留另一名守卫者的动作。
- `GuardianInterplay` 按两名首领的间距设置 0 或 50 护甲，并显示原顽强或虚弱状态。距离 12 格时保留绯红护甲，15 格时迷离仍为虚弱。双守卫者锁血后等当前组合结束，再进入下降过渡。
- 两人隔离房通过正常回合状态运行。完整检查两段 31 拍正序施放、警告文案、12／15／15.25 格三处实际枪伤值，并通过两次涨潮和尾段进入 R31。探针加快服务器时钟、跳过 R30 常规波次并控制血线及护甲测试站位。该构建通过 67 项单元测试、正式新房及四人加速 R1–R70。SQLite 复核胜利及四名玩家。

- `PL #16` 以每秒 20 拍从 R30 开幕运行到 R31，用时 9,501 拍。两段共 31 个合招按原次序完成，两次退潮和两次涨潮依次执行，尾段两束激光各推进到 270 拍后进入收尾。两位联机端确认主要技能提示。测试跳过常规波次，辅助存活、站位和首领血线。首轮夹具把开幕状态误写为 `OPENING`，修正预期为 `WARNING` 后完整复跑通过。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r30-normal-confirmed.log` 和 `r30-normal-confirmed-client.log`。

## R30 守卫者移动

- `GuardianTravel` 接管绯红守卫者的直游和迷离守卫者的直游与左右横移。剩余台块低于 80 或 60 块时切换下潜换位。按原 25 点阵选择 10 格之外的目的地，使用原火焰、声音和破坏范围。
- 下潜换位保留 75／76 tick 的动画与血条显隐，首领亮相和退场另按原阶段高度和 60 tick 下降时钟推进。
- 两人常速对照固定起点和终点的六条路径，363 个移动位置及结束时刻一致，验证下潜时的血条显隐及离开时每次 64 个火焰方向。随机目的地与完整画面仍以实地游玩继续核对。该版本的正式新房和四人加速整局通过，SQLite 复核 70 回合胜利及四名参战者。

## R30 退潮与融毁守卫者

- `LavaRecession` 恢复旧 `crimson/1` 与 `warped/1` 退潮的两批平台和四层液面。筑台先按存活队员附近旧平台定位，再选原错列点阵，并保留额外随机落脚点。
- `RecedingGuardians` 的融毁守卫者从第 51 tick 发出半格光束，清除旧台方块，最后一个待清目标消失 100 tick 后进入下个阶段。退潮悬浮守卫者自第 41 tick 向符合高度的玩家发射原 10 点伤害光束。第二次退潮还恢复暮光、道具及援兵时点。
- 两人隔离房对照原、Java 两种光束，核对单块平台消失的时刻、半格画面、命中与伤害。另一间加速房通过正常回合串起两段退潮、两段涨潮和 31 个双守卫者动作后进入 R31。退潮专项固定站位及单块旧台。下方专项另核对倒地者跨阶段持续下移。退潮版正式新房及四人加速整局通过，确认 R70 胜利和四条参战记录。

## R30 两名首领的激光

- `GuardianLasers` 按原时间表执行瞄准、蓄力提示和多拍发射。绯红逐格反射并播放原彩色火焰轨迹，迷离依照整数曲率产生弯曲扩散、发光轨迹和落水粒子。每束独立推进 15 个采样点，命中交到原版受击窗口，附近落脚台块按原半径进入下一拍破坏。
- 两人隔离房用旧函数逐拍对照，核对 56 个完整位置与朝向样本、反射、粒子色值和位置、光束到期、迷离的 10 点伤害、受击窗口及破台。两种标题到达客户端。固定环境覆盖前段脉冲和两种光路。下方专项逐拍覆盖尾段双束扫射。激光构建通过正式新房和四人加速 R1–R70，SQLite 核对同一胜利及四名参战者。

## R30 开场平台和中和护盾

- 从揭开岩浆池的当拍开始每隔 10 tick 显示平台轮廓，每座平台按原四边发出 68 个向上末地烛粒子。护盾按旧整数百分比触发，保留拒绝后续伤害、原警告、音效、受击粒子及三点近战来源反伤。当前动作的等待结束后转入下沉。
- 两人隔离房对照开场单台的 68 个发射点及封包，另以两个固定观察角度检查护盾 16 拍。通过枪械注册入口核对 68,000 和 67,999 边界、锁血值、金币和同一拍反伤次数。该版本正式新房通过。各难度完整游玩另待核对。

## 烈焰人定点飞行和火焰弹

- 普通波次和 R30 援军烈焰人共用 `BlazeFlight`，按原坐标范围选择空中落点。普通档每拍移动 0.1 格，R30 第一次退潮每拍移动 0.4 格，飞到一格内停住。原攻击抖动决定投放时点，后续由 `NetherProjectiles` 推进火焰模型、粒子、实墙碰撞及玩家命中。
- 固定起讫点的两人隔离房对照旧函数与 Java，109 个烈焰人或火焰弹／显示位置通过，验证两个飞行档的到达时点、烟火提示、撞墙、R30 5 点伤害和援军的 100 点生命。含烈焰人版本的正式新房和四人加速 R1–R70 均通过。SQLite 复查 70 回合胜利与四名参战者。

## R40 普通火焰与落火

- `FirelordAssault` 到场 4 tick 后按原角度发射 3 或 5 枚水平火焰。普通阶段按第 32、53 tick 落火，第三阶段增加第 74 tick。各发射位置独立选 40 格内的最近参战者。
- `FirelordProjectiles` 使用原三段半格采样和 0.65 格脚底命中范围。小火焰被移除后，同拍剩余采样仍按其落点检查，每次 6 点伤害，附加的原版 1 点走受击窗口。大火焰以原 0.3 格单步、粒子环及 0.9 格范围结算，在原脚下位置检测防护罩吸收。撞墙时按原方位分裂，防护罩内直接扣防护罩生命。
- 两人隔离服对照固定站位下的普通与第三阶段连射、独立落火目标、65 个弹体位置、原动画变换和粒子、同拍三次接触以及无参战者时的防护罩扣血。两种落火节奏由回合的技能模块推进并复核。

- 火焰构建通过正式新房和四人加速 R1–R70。SQLite 复核 R70 胜利及四名参战者。

## R40 蓄力光柱

- `FirelordBeams` 在蓄力火焰发射后第 10 拍，从首领原位置按 60 格范围锁定最近的参战者。地面固定在 Y=92，动画有两层原版物品显示和 40 帧姿势。光柱内保留 378 条粒子记录，落点保留 63 个方向和五种原声。
- 防护罩内的光柱粒子按点裁切，落点爆发上移至罩面。命中前先记录 3 格内受保护的参战者，再让 8 格内的防护罩承受 16 点。罩破当拍保留此前记录的保护。未受保护者使用现有立即技能伤害。
- 两人隔离房对照原函数和 Java 的 234 帧显示采样、移动后锁定、首帧和落点粒子、声音及三个命中场景。固定站位覆盖直击、有玩家且罩破、无玩家但罩在范围内。正式包已确认包含光柱动画数据，67 项单元测试通过。
- 含光柱的模板通过正式新房和四人加速 R1–R70。SQLite 核对同一场 R70 胜利和四名参战者。

## R40 红蓝圈

- 开场使用原 53 个火焰粒子点并跟随实际持有人。持有人失效后允许转交。成对结算按千分位求中点并生成净化，仍持有圈的玩家各得 20 点金血和 200 tick 速度 II。
- 单人发出两组配对。两个配对都超时会按原伤害通道提交 24 点原始伤害，升温 6°C，并施加失明、缓慢和凋零。第三阶段开圈另行排程追踪陨石，该轮结束后进入 1,200 tick 的重复日蚀等待。
- 三人隔离房对照原开场与跟随粒子、音效、持有人转交、净化掉落坐标和单人两组超时结果。含红蓝圈的模板通过正式新房和四人加速 R1–R70。SQLite 核对同一场 R70 胜利和四名参战者。

## R40 日蚀与太阳耀斑

- 第一枚中和炸弹后等待 130 tick 挑选传送门侧日蚀落点，到场蓄力 45 tick。此后按核心侧、中段、传送门侧的顺序继续。日蚀球的六层显示保留原发光配置和 240 帧时间轴。每拍发出两档滴岩浆粒子，第 20 拍起每拍发出一枚瞄准和一枚随机小火焰。旧 `fire_push` 没有调用方，日蚀飞焰走普通小火焰轨迹。
- 光球先沿起飞方向移动，到达旧高度后按千分位加速下落。红屏按实际冒险参战者派发，12 tick 后依当时参战资格施加凋零 III。每个光球独立计净化，第三次在当前点提前引雷并爆开。
- 首次日蚀发球后排程太阳耀斑。预热 100 tick 内推进普通攻击，飞行未结束则等落地。实际起招撤销当前普通动作并恢复首领移动，第一拍开始播放原粒子。共 200 tick，按水平坐标百分位每五拍判一次 7 格范围。圈内提交 1 点原始技能伤害和原版附带受击，无视中和防护罩。圈外每次增加 1 点金血。
- 已核对 Java 数据中日蚀的 240 帧 × 6 层姿势与太阳耀斑的 200 帧 × 8 粒子位置。两项均与旧函数逐值一致。
- 三人隔离房执行旧函数与 Java。逐拍核对 116 个球体位置、696 层模型姿势、190 次火焰生成、自然下落和第三次净化的红屏与凋零。模型对照包括橙色玻璃使用环境亮度，另外五层固定全亮。三个客户端在全量档核对了原粒子、声音、红屏适用对象和 1,600 个太阳耀斑环位置。固定站位穿越 7 格边界，并对照整段 200 tick 的 40 次脉冲。原版受击窗口及金血走现有代码，隔离旧函数仅记录进入此通道的值。
- Java 21 构建的 69 项单元测试通过。正式新房检查了原房名、训练、旁观、交易、重连、首波与救援。四人加速局通过 R1–R70，确认普通攻击在太阳耀斑预热时已推进，SQLite 复核同一场 R70 胜利和四名参战者。

## R40 扫场及追踪陨石

- 第二及第四阶段共用扫场逻辑，从 91 个原点中选 51 个，按南北行号与原随机权重排序。第 62 至 83 拍分八批建立影子。第三阶段的追踪陨石每轮在第 700 拍警告，第 745 至 1,000 拍每隔 15 拍，对有效范围内每名冒险参战者的脚下 XZ 各发一枚。
- 两种影子都从第 1 拍至第 33 拍扩大。第 20 拍生成两块模型，扫场当拍移动，追踪从下一拍移动。两块熔岩的自转错开四帧，保留两档火苗、大烟和红金渐变粒子。每拍沿原距离做防护罩采样。命中会消耗该陨石和对应影子，只扣罩一次。
- 未被拦截的陨石在第 35 拍播放原爆发及双声音。落点按 2 格水平半径和原高度盒与玩家碰撞框的相交判定。先结算 6.6 格内护罩的 24 点伤害，再对未受罩保护的冒险参战者提交 24 点原始技能伤害，由原版受击窗口处理附带 1 点。
- 三人隔离房通过 147 个原动画姿势和位置、51 个格点影子的分批时序、两种首拍区别、落点高度边界和护罩采样的逐拍对照。三名客户端在全量粒子档核对 57 条坠落渐变粒子和其余粒子、警告音、爆发及护罩拦截音。两种陨石各用一个原落点并额外布置一次护罩碰撞，完整随机扫场的画面还需实战对照。
- 第三阶段连续测试以两名冒险参战者和一名旁观者验证首次日蚀与太阳耀斑、同拍配对的红蓝圈、等待后的第二次日蚀，以及三轮共 108 个按玩家位置生成的追踪标记。测试进入第三阶段时设定血量、站位并加速服务器。含陨石构建也通过正式新房及四人加速 R1–R70，SQLite 复核同一场胜利及四名参战者。

## R40 进场、换位和护盾返台

- `FirelordTravel` 保留三套起飞粒子、飞行中每拍 0.4 格的移动和三团火焰各自的 45 帧位置。到场判定在当拍位移之前执行，以 0.7 格和 100 tick 为界。到场爆发在飞行当前位置播放，火焰粒子与首领落在实际目的点。遗留的三团火焰随后逐拍追随首领的眼睛。
- 首次进场到达前复核预定落点的两个方块，受阻时当拍重选。无有效候选时每隔 20 tick 重试。开场地板由 R40 第 0 波布置。
- 三名测试客户端对照了三种飞行的粒子、到场声音、182 个飞行位置与 776 个火焰位置。专项还覆盖第 100 tick 强制到达及首次落点受阻的清理。正式新房和四人加速 R1–R70 通过，SQLite 复核胜利与四名参战者。

## R40 中和恶魂及炸弹

- 中和恶魂首段从北侧入口向竞技场内 18 格的原扇形区域飞行。巡航和载弹用两套整数惯性，位置逐拍按千分位存储。巡航触发原速度重分配，并限制 Y=91 至 112。载弹保留此前的整数惯性，抵达 0.3 格内时开始投放倒计时。
- 恶魂蓄力在第 210 至 249 拍发出原尘粒，第 230 拍播放两道警告音，第 250 拍瞄准最近的冒险参战者眼睛。弹道每拍移动 0.25 格，播放原 12 拍三向末地烛。移动后检测护罩，按移动前位置检测方块和到期。爆发保留原声画、玩家减益、非首领敌人伤害和防护罩扣血。
- 第一枚和第二枚炸弹共用 46 tick 到场倒计时、300 tick 后备释放时限与每拍下落 1.2 格。两次爆发保留原粒子数量、范围和声音顺序，伤害使用房间的最高待结算值，倒地文案带原中和恶魂和大炸弹名称。共用资源包补入原中文与英文键。
- 三人隔离房核对 214 个恶魂位置、12 个弹道位置、40 拍蓄力、方块与防护罩两种爆发位置，以及 130 个挂载或下落位置。客户端全量档核对蓄力、弹道和两次爆发粒子与音效。位置专项使用固定目标，并在每拍对照前将两个测试实体对齐。四人加速局另实测两枚炸弹依次进入后续阶段。
- 中和恶魂与炸弹的正式新房和四人加速 R1–R70 通过。SQLite 复核同一场胜利和四名参战者。PL 与大厅使用同一份资源包，SHA-256 为 `C74244E9A727A91B949002F7E3BEB17381389C64A138FC93E35C39B205DFC50D`。

## R40 火焰领主护盾

- 血线转场开始时立即设定护盾属性，返台后才播放护盾。护盾按每位观众的眼睛计算局部平面，每拍在该平面发三点，14 拍循环。较少档逐点抽样，关闭档略去粒子。
- 平台上的格挡保留原末地烛、闪光和铁砧声，同一拍多次命中只播放一次。火焰领主保持阶段血量，命中不给金币。旧 `reflect_damage` 未发现调用入口。炸弹解除护盾后恢复 80 点护甲和攻击命中。
- 四客户端隔离房对照 17 拍中两个视角的 102 个全量粒子点，以及其余粒子档位的接收范围。用正式枪械注册和小刀入口检查两拍多次格挡、返台途中受击、格挡时玩家未掉血、金币未增长、第一枚炸弹后的解除及恢复伤害。
- 含火焰领主护盾的构建通过正式新房和四人加速 R1–R70。SQLite 复核胜利和四条参战记录。

## R30 尾段双束扫射及退潮倒地

- 尾段双守卫者保留原瞄准、入场声画和循环发射。常规绯红光束每拍都从第一采样点开始检查反射。尾段绯红光束在该拍只有第二至第十五个样本检查反射，后半沿用原反射、伤害和破台代码。迷离保留原弯曲光路。
- 两人隔离房用旧函数逐拍对照 530 拍的起招与扫射，核对 1,060 个首领朝向、47 次双束发射、94 个光束起点及朝向，并逐包检查固定墙位的反射和扫射粒子。墙位和玩家走位均由专项预设。
- 退潮的下降检查与战斗阶段分别推进。下降时每隔 10 tick 检查仍倒地的队员，直到无倒地队员或首领清场。前轮定时检查与下一层结束在同拍时，先执行原检查，再用新场地状态检查一次。遇实心方块时座位停住，满足条件时重启移动。
- 三人隔离房将旧座位与 Java 座位分别放在等同的方块上，得到 51 项逐拍一致的高度样本。核对同拍两次下降、转入下一战斗段后的继续下降、实心支撑、恢复移动及无人倒地后取消检查。专项通过固定地图段和提前进入其战斗状态测试。
- 含尾段扫射及退潮倒地的构建通过正式新房和四人加速 R1–R70。SQLite 复核胜利和四条参战记录。

## R40 东侧塌陷板的原版走位

- 2026 年 12 月 5 日重新对照 21 处塌陷板的原 `summon marker`。绝对整数 X/Z 在原版命令里自动加 0.5。Java 现按该中心计算冒险参战者的感应区。东侧 `(337,89,212)` 的感应盒由 `(337.5,90,212.5)` 到 `(339.5,91,214.5)`，两次提示都在 `(338.5,90,213.5)`。每块板继续使用感应后第 16／76 拍拆复和原 2×2 方块坐标。
- `PL #12` 使用同版地图、1.21.8 客户端、共用资源包与原版前进键做对照。此前发布包在一次测试中落到 X=337.38、Z=214.63 的侧边。修正后两次均越过 X=336.85。捕获专项中现役服原函数与修正版均完成出坑，四条粒子封包和两条声音封包的位置、顺序、数量或音量／音高一致，两次板面变化相隔 60 拍。原函数的最高点为 Y=94.62，Java 为 Y=93.88。探针固定了进场位置，伤害和完整跑图另按对应专项验收。[东侧封包对照](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/east-cue-compare.log)

- 1.21.8 客户端从板东侧进场，使用原版前进键经过 `(337,89,212)`，触发坠落后从西侧内沿越出。专项使用原地图碰撞、两个固定起步输入，以及隔离的旧塌陷和岩浆函数。新旧测试均在放行后的第 20 拍塌陷，第 80 拍复原。
- 这次较早的 `LabLava` 构建在脱液当拍保留下落速度，收到移动确认后直接设定竖直速度。水平动量和镜头沿用原版客户端现有状态。这版保留原先的低弹出与后续高弹出。两种输入的旧与 Java 出坑峰值分别为 Y=93.94／93.88 及 Y=93.82／93.84。
- 本次原版走跑覆盖塌陷板、板下岩浆和西侧内沿；四条完整路线仍保留上方加速录像回放的覆盖范围。含岩浆弹出修正的四人加速 R1–R70 通过，SQLite 复核胜利及四名参战者。

## R40 第四阶段援军与信徒灵魂

- 第二次护盾后，独立援军时钟在第 80 拍发出第一批提示和粒子。前两批同取 13 至 15 名的原数量。首只落地满 20 拍后可在该批清完时推进。第二批还等在途及已落地的信徒灵魂。第三批要等灵魂指令者和 15 名傀儡。各批首只落地经过 600 拍可超时推进，上一批的残存敌人可继续战斗。
- 援军共用 83 个原落点及每点 13 个轨迹。直接对照旧函数得到 67,516 个一致的路径粒子坐标以及各自的落地时长。五种轨迹保留各自的粒子颜色和较少档抽样。
- 两人隔离房使用已注册的枪械命中入口清三批敌人，确认等待 15 个飞行与落地的信徒灵魂、清掉指令者后余下的 15 名傀儡，以及进入第二次投弹。另在弓箭手存活时验证首只落地后的第 600 拍推进，幸存者仍在场。
- `LegionSouls` 在信徒原死亡点上方 1.5 格开始飞行。每轴按千分位移动，挡住的水平轴停住，下降撞地时在落点生成灵魂。落点有防护罩时吸收灵魂，60 拍仍未落地时走原后备处理。落地保留原 25 方向末地烛与其余粒子。
- 信徒灵魂专项对照原函数的 105 个坐标和速度样本，覆盖触地生成、撞墙停轴、护罩阻止和第 60 拍后备路径。正式新房 `PL #137` 通过。含 `LegionSouls` 的四人加速回归完整走完 R1–R70，SQLite 核实同一局 `won=1`、`round=70` 和四条参战记录。

## R40 灰烬使徒、灵魂指令者与庇护罩

- 使徒援军的第 60、80、90 拍分别充能、放出符文、发射射线，其后每 60 拍重复，最后一发在第 510 拍。到第 537 拍投弹后，幸存使徒使用自己的后续时钟。符文固定在施法时的位置，第 0 至 15 帧每拍换模，资源包逐帧使用旧服模型和贴图。射线再次选择近处冒险玩家，按原 `0..32.5` 的 66 个半格点发出红黑过渡尘、岩浆及滴落粒子，并在粒子点下 1.3 格检验脚底。
- 射线与护罩相交时先扣罩血一次，再检查各命中玩家是否仍受覆盖。罩击破当拍可伤到原罩内玩家，立即结算 120 并施加三秒凋零 III 和缓慢 III。护罩覆盖 5 格，剩余护罩从第 1 帧开始循环 `1..31,0`。原 148 个边界粒子在关闭档仍可见。普通敌人每连续接触满 20 拍扣有效攻击值。球面推离复刻同拍两次位移共用起点。普通伤害保留领主 4 格近身穿透，延迟技能用结算当拍的位置。
- 灰烬傀儡与使徒之间、灵魂傀儡与指令者之间，以原半格间距显示各自的火焰光链。两种精英共用原解锁的五次音效及 189 个方向的末地烛、三次雷击和两层死亡粒子。使徒死亡是庇护罩的创建入口。指令者死亡保留原光效、傀儡解锁和道具掉落。
- 两人隔离房依原函数逐拍核对 16 帧符文、三次射线的各 66 个尘点、32 帧护罩共 1,036 个粒子点、关闭档边界、43 次接触位置与速度和护罩扣血。同场使用正式的立即伤害入口验证受击窗口内扣血，并检查护罩完好或被打破时的分支和两种精英的释放。旧函数的伤害交接在专项中记录原值，Java 使用真实玩家生命。较少档沿用原随机抽样，专项逐包记录覆盖全量与关闭档。
- 灰烬使徒和护罩构建通过正式新房 `PL #144` 与四人加速 R1–R70。另在一座护罩和一名使徒同时存活时击败指令者，确认护罩血量未变，使徒当前符文和图标清除，且下一轮仍可放出符文。

## 自灭僵尸与 R40 灰烬援军落地

- 自灭僵尸自然引信 200–300 拍，致命伤也会点燃引信。引燃后停止行动，隐藏并变为不可命中，保持登记为未清场的敌人。第 50 拍移除光圈，给三格内可接受火元素的敌人叠加灰烬，并使三格内的冒险参战者倒地及立即死亡。第 501 拍仍存活的 R40 第二批援军强制点火，阶段等它们结束后再进入使徒。
- 自灭僵尸两轮逐拍封包共核对 7,600 个全量档墨汁点及 315 个关闭档保留的普通回合墨汁点。覆盖实际枪械登记入口、自然及强制引信、三格边界、死亡统计、音效和警告标题顺序。灰烬援军核对两批首只落地的恶魂警告、同时多只落地的粒子顺序、自灭僵尸追加落点烟迹。正式新房 `PL #148` 通过。包含灰烬援军和两种精英显示清理的构建通过四人加速 R1–R70 并写入 SQLite。

## R40 逃亡失利、承伤与恶魂路线

- 未在 400 拍内拉动核心开关和恶魂碰到尚未开启的门分别触发失利。三名参战者与一名旁观者的两场专项均覆盖死亡标题、共享结算、原倒地归因和计数。SQLite 的两条对局各记录 R40 失利及三名参战者。已倒地的一人保留一次倒地和一次死亡，两个原存活者仅记录一次死亡。
- `CoreContactDamage` 分别处理核心熔岩柱和追逐火焰。金血读取与扣减按原百分位和十分位，保留追逐火焰在界面显示为 1 时的实际剩余量。两人隔离房依照原伤害函数与 Bookshelf 扣血函数核对 52 个样本，覆盖金血扣减、补血、生命显示和倒地边界。该版本通过正式新房 `PL #157`；同构建的一次加速整局在第 46 回合连接中断。
- `EscapeChase` 依原路径段顺序更新目标，保留原角度和相对位移。返回前的两个整数目标按原指令解析到 XZ 半格中心，末段保留固定步长，中段才会对齐落点。两人隔离房与旧脚本核对 12,692 个位置、朝向和路径状态，覆盖四种分支、关门接触同拍失败、空房加速、人数切换和受击减速。此专项固定玩家与门的场景，用原函数作为逐拍对照。
- 修正恶魂轨迹后，四条玩家路线用原录像轨迹、实际终端点击和分支拉杆重新联机走通。每条都经过六扇按原 100 tick 解锁的门，并从对应返回门进入 R41。测试以录像采样驱动玩家移动与碰撞，保留各路线的最大偏移记录。
- 同构建在新房 `PL #165` 完成四人加速 R1–R70，SQLite 中同一局为 R70 胜利并有四条参战记录。此局用了清怪、站位、血线辅助及关闭粒子档。正式新房 `PL #170` 正常启停，`deployPl` 的 69 项单元测试通过。PL 与大厅包的 SHA-256 均为 `887174074AFBBB4F6D285E82FC21D43E34A7F92483077BC5A2AC3BD3DCA53D34`。

## 主厅墙购、补弹与护甲机

- 四把墙购枪和补弹机使用方块中心。护甲机接收原胸船交互位置，展示盔甲、名称和说明同步原锚点。升级机恢复原互动体和浮字坐标。三格内的购买和补弹提示复用动作栏并排在窗口提示之后。资源包内的两条提示来自原中英文键。
- 原墙购提示套用手持物品的宏参数，缺少相应字段时可能没有提示。Java 按实际附近报价读取该系列装备。回购继续取对局登记的进阶型号，通知使用发下的型号，六行交易参数沿用原报价数据。
- `PL #10` 实际发送互动及菜单点击，核对 13 种成功和拒绝路径、13 条个人声音、七处交互坐标和对应文本。测试覆盖补齐总弹量及弹匣、原空槽和替换、回购、动作栏及护甲菜单第 13 格。固定资金和站位用于控制输入。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/wall-shops-qa/shops-wire.log`、同名 JSON 及 `shops-compare-result.log`。

## 幸运箱的领取、补弹和动画

- 主厅两半箱体沿用原交互点。一次右键按原版普通实体交互处理一次。开关箱声来自箱体根点，滚动提示音来自箱体中点。箱盖关闭过程中再次开箱，按原关门帧衔接到对应开门帧。
- 普通开箱扣 1,000 金币，滚动 200 拍并播放 20 声。购物狂潮开箱扣 100 金币，滚动 76 拍并播放 10 声。打折状态在支付时确定，打折结束后正在滚动的箱子按打折时序播完。两种抽取均从 10.0 秒开始显示领取倒计时。折扣抽取保留定向。领取、超时和退款仍各走原入口。
- 领取新枪按原顺序选择空枪位或替换手持枪，重新发放已解锁的型号。聊天先发领取通知，再列奖池中基础型号的六项参数。蓝图报告刚生成的随机参数。补给手中同系列枪械只发实际型号的通知，铜枪保留当前氧化阶段。原滚动函数会产生越过奖池末尾的索引，Java 只从实际奖品中选择，相邻两帧不重复。
- `PL #16` 三名参战者和一名旁观者使用 1.21.8 实际右键覆盖余额不足、买家重复点击、两半箱体、他人等待、领取升级音枪并实际开火、锈蚀铜枪补给、蓝图替换及折扣中奖超时。账本、蓝图实发数值、两档滚动音高与位置、关盖期间再次开启均通过。测试固定资金、站位和部分定向结果。旧函数和 Java 的 28 条奖池记录以及每种语言 51 个相关文本键逐项一致。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/lucky-wire.log`、`lucky-wire.json` 和 `lucky-source-compare.log`。

## 幸运箱坐标、击打棍与四季枪

- 现役 `map:luckychest/summon/portal_lab/portal_lab` 在开局生成两半交互实体，并把整数坐标召唤出的箱标记沿 X 轴移动半格。用本机 1.21.8 实际执行原坐标命令，模型根点为 `(307.5,92,130)`，奖品、浮字、滚动声和重复领取的拒绝声以 `(308,92,130.5)` 为原点，左右交互为 `(307.5,92,130.5)` 与 `(308.5,92,130.5)`。`PortalLabMap` 通过 `LuckyChest.Site` 分别传入这些位置。修正后首个普通开奖的原点、20 声提示、两个半箱体的实际点击均通过。 [原命令与修复前实测](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-before.log) · [修复后运行记录](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-after.log)
- 现役 `pickup_item/melee` 对两档击打棍共用 `puncher_ammo` 的重复领取提示 `zb.luckychest.tellraw.13`。此前 `Puncher.grant()` 返回了枪械切换补弹的后缀 `9`。`PL #12` 的客户端先付费定向并领取击打棍，在正常近战入口击中目标，再到升级机付费进阶。重复开奖后实测只收到原近战提示和一声箱边拒绝音。保留现有装备及待领奖品，正常等待到期。 [修复前封包](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-before.json) · [修复后封包](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-after.json)
- `PL #12` 四个客户端以 20 TPS、0% 外来承伤在 R1 验证 4 月、7 月、10 月、12 月的 Monhan 定向页，每次只出现当季的枪。四种枪均实际付费 1,000 金币定向、付费 1,000 开箱、等待滚动后领取，收到六条武器参数。基础枪各实际命中一发，付费 1,500 升级后以装满的进阶型号各命中一发。验证放置了靶、玩家与指定月份，并预置前四次普通抽取的资格；本场测试实际支付了本次定向、开箱和升级。 [四季交易与射击记录](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-after.log) · [复跑入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)

- 复跑时让 `PL_PASSABILITY_FIXTURE` 指向约 17 KiB 的 `lucky-rare-fixture.jar`，在 `passability-probes.py` 使用 `lucky-rare-after`。`LuckyRareQa` 和 `lucky-rare.cjs` 分别布置场景及验证实际客户端输入。 [最小复测包](/D:/ZB_PL_QA_20261203/lucky-rare-qa/lucky-rare-fixture.jar) · [测试脚本](/D:/ZB_PL_QA_20261203/r70-floats-visual/lucky-rare.cjs)

- 首版幸运箱修正 `7C271380376A5B9F623BD875143A938EFC3862D594C946B68BD6DF8802C8FB9C` 通过 139 项 Java 测试、正式房流程和四人加速 R1–R70 回归。SQLite 核对两场结算各四人。 [发布摘要](/D:/ZB_PL_QA_20261203/lucky-rare-qa/release.json)

## 幸运箱技能领取与回音说明

- 按原 `pickup_item/skill` 和 `skill_slot`，空技能槽可直接领取。已有技能时要选中技能才能换取奖品，否则发 `zb.luckychest.tellraw.14` 并保留待领状态。再次抽到同项也可领取，重置该技能的冷却。重复领取回音从未复制状态重新开始。
- `RangedSkill.copyGun()` 保留原枪模型、枪名及全部枪械说明，在说明顶部加原回音的两条文本及空行。复制品仍登记为技能，备弹继续与原枪共用。
- `PL #11` 通过两半箱体的原版右键验证手持枪拒绝、切回技能后领取、回音重复领取清空复制、换回治疗重置冷却。通过真实手枪右键生成复制品并逐行核对 16 行说明。该专项固定金币及定向奖品，允许三名参战者和一名旁观者同时观察。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/echo-wire.log`、同名 JSON 及 `echo-wire-client.log`。

## 回音首发、续射与零拍装填

- `PL #12` 四名 1.21.8 客户端在 R40 以 20 TPS、0% 外来承伤执行实际右键、左键和丢弃键。专项布置武器、站位及主动技蓄力。73 种 Java 枪械形态首发当拍复制，核对模型、名称、说明、独立弹匣和共享总弹量。实际射击复制马格南时，原枪保留弹匣内的 5 发，双方共享总弹量 78。
- 马格南的射击间隔剩 29 拍时，手枪的复制请求被当场丢弃。空闲后再次实射手枪才更新。回音手枪距装填结束 4 拍时无视终极挽歌的首发，余下六次续射结束后仍保持手枪。重新开火才换为终极挽歌。终极挽歌的回音也实射一轮，枪械冷却归零且还余一次续射时，手枪请求仍被丢弃。
- 夏季枪实射蓄热后由丢弃键释放，释放当拍复制且只消耗蓄热。函数枪在第 28 拍激光实际发出时复制。共鸣在第 20 拍第一次放出主动波时复制，后续 13 波期间清空的回音保持未复制。激光和共鸣使用已布置的蓄力，前摇实际等待。
- 现役 `echo/tick` 先递减装填分数，`echo/guns/parallax/tick` 到第 0 拍才认定装填完成，而视差的装填时长为 0。初次获得空弹匣复制品时，零拍装填进到第 -1 拍会再次尝试。修订前的 Java 联机也复现了空弹匣在 12 拍内重复播放 12 声装填音。`GunMagazine.startReload()` 对零拍装填当拍填到可装数量，调用方发一次原音。此前后的总弹量均为 1，修订后弹匣由空变为 1，复制品实际发射光束。 [修订前封包](/D:/ZB_PL_QA_20261203/echo-timing-qa/echo-timing-before.json) · [修订后封包及逐拍记录](/D:/ZB_PL_QA_20261203/echo-timing-qa/echo-timing.json) · [场景脚本](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)

- 2026 年 12 月 6 日部署正式包 `596FD954FC8F6C0D78F9FC3A0DDED430AE6EA96A8DBD0471106D440BC7D1FB69`。140 项 Java 测试通过，原地图区块与两份共享资源包通过哈希校验。`PL #14` 四人加速从 R1 到 R70 胜利，使用站位、清怪和血线辅助。`PL #17` 通过开局、商店、直接旁观、重连、救援、失利和重开。SQLite 核实两场各四名参战者。 [发布校验](/D:/ZB_PL_QA_20261203/echo-timing-qa/release.json) · [四人整局](/D:/ZB_PL_QA_20261203/echo-timing-qa/PL-14-full.log) · [正式房流程](/D:/ZB_PL_QA_20261203/echo-timing-qa/PL-17-client.log)
- 使用 `passability-probes.py echo-timing` 复跑当前包，`PL_PASSABILITY_FIXTURE` 指向约 17 KiB 的回音测试包。`EchoTimingQa.java` 布置场景，`echo-timing.cjs` 发送原版按键信号并保存结果。 [复测包](/D:/ZB_PL_QA_20261203/echo-timing-qa/echo-timing-fixture.jar) · [客户端脚本](/D:/ZB_PL_QA_20261203/r70-floats-visual/echo-timing.cjs)

## 共享武器展示柜与彩虹狙击领取

- 对照现役 `showcase/display/particle`、`showcase/maintain` 和存放、交换、清空分支。展示柜固定在 `(293.5, 92.1, 170.5)`。放置时按原顺序发 26 个末地烛方向。R40 全量接收，较少档逐点以 50% 概率接收，关闭档无此粒子。其他回合在原版粒子范围内的三个档都接收整圈。
- `PortalLabRuntime` 将一次右键的普通交互交给 `Monhan`。展示柜使用 `GunModule.StoredGun` 保存完整枪械，展品消失后由 `WeaponShowcase.tick()` 恢复。存放、取出和交换沿用原聊天、参与者位置的成功音和拒绝音。清空使用柜体位置播放玻璃破碎声。
- `PL #12` 用四个 1.21.8 客户端在 20 TPS 对照修正前后。修正前同一右键打开两次聊天页，R41 的较少档和关闭档少收粒子，满量档的方向顺序也发生反转。修正后对照原函数核对了六组完整粒子环的 156 个方向和封包，R40 较少档本场收到 12 个原方向，关闭档为 0。R41 四个客户端各收到 26 个。中英文各 20 个相关文本键与原语言源一致。[封包与文本对照](/D:/ZB_PL_QA_20261203/monhan-showcase-rare/showcase-comparison.json)
- 客户端在 R40 付费开启并让四个奖品自然过期，随后花 1,000 金币定向视差，R41 免费改选彩虹狙击。实际领出 30 发总弹、8 发弹匣及六项原数值，再通过原升级机花 1,500 金币升到 50 发总弹、12 发弹匣。实际射出三发并命中，存入 47 发总弹、9 发弹匣。测试移除掉落物展品，验证恢复模型和完整物品组件。队友用手枪交换后再次连中三发，剩 44 发总弹。最后通过聊天按钮确认清空手枪。场景用 0% 承伤测试层，并预置回合、金币、位置及固定靶。开箱、倒计时、菜单选择、升级、武器射击和柜内转交走正常入口。[服务端记录](/D:/ZB_PL_QA_20261203/monhan-showcase-rare/monhan-showcase-after.log) · [复测入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py)

- 2026 年 12 月 6 日构建并发布 `6C6B0725F07DE8058D2FE2A3F129D3AB4DAC7BDA533CD507BE839DB85CBB6487`。139 项 Java 测试通过，地图区块和两份资源包通过哈希校验。`PL #14` 使用同包完成四人加速 R1–R70，辅助清怪、站位、解题及血线，SQLite 保存四人胜利。`PL #17` 使用正式包复核大厅进场、购物、直接旁观、重连、救援、失利结算和重新开局。[发布校验](/D:/ZB_PL_QA_20261203/monhan-showcase-rare/release.json) · [加速整局](/D:/ZB_PL_QA_20261203/monhan-showcase-rare/PL-14-full.log) · [正式房实测](/D:/ZB_PL_QA_20261203/monhan-showcase-rare/PL-17-client.log)

## 波次出生点与掉落分配

- 以随机有效参战者为原点，优先在 32 格内抽取指定种类的标记，范围用完时保留其他区域的占用。每波巨人最多一次使用同一坐标，局部用完后补用其他未占点。原出生点含六个传送门标记和重复坐标，激光点保持无随机偏移。无覆盖点时使用同类标记补投，避免站位让整组来敌永久跳过。
- 掉落采用原随机标记到最近适用怪物的距离。普通与下界队列共同参与。没有未分配掉落的活怪时保留该加成，下一波继续找目标。
- `PL #10` 在同一原版服务器执行旧出生标记函数，逐点比较 75 个坐标和计数。复核跨敌人类型的最近距离和下一波保留。四项 Java 测试覆盖范围、只重用本区、门户重合编号与巨人每波占位。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/powerup-qa/wave-anchors.log`。

## 窗户修理与通行

- 窗户从原方块中心生成，跨越拆板范围的参战者回到窗口内侧一格，旁观者可通过。维修选择原室内一格宽的范围，潜行接手后等待 20 拍完成第一块。续修间隔为 20 拍。两只怪物在同一个 30 拍周期可拆两块。
- `PL #10` 调用旧窗检测函数核对回推坐标 `(290.5, 92, 161.5)`，验证旁观排除、两只怪物拆板、双人竞争、40 拍维修两块及合计 20 金币。四个客户端各收到 5 条门声，修理者另收到原开始、两次得金和完成提示。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/exact-windows-qa/exact-windows.log` 与同名 JSON。

- 门户和桥边回推依旧服命令的方块中心，出口 Z 分别为 132.5、163.5、159.5、141.5、137.5。`PL #10` 八组旧函数和 Java 对照核验五个出口、两个横向边界、旁观排除、镜头和原版速度处理。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/exact-windows-qa/portal-bounds.log`。

## 怪物掉落与加成拾取

- 怪物掉落从死亡列向下查找支撑。碰到第一块非空气方块后，按旧服固定高度生成。传送门七格内的掉落先移到最近的原门点前六格，窗户检查掉落实体的碰撞框，再移到原标记内侧一格。技能指定坐标的加成走固定生成入口。
- 拾取依照原顺序发聊天、标题时长、空白标题和副标题。色屏有效时只下发时长。短时掉落按原计时闪烁和到期。金币加成可叠乘，持续效果在同一计时栏显示。原界外纯空气列会一直递归探测，Java 在世界底部结束。选取拾取者时只从实际接触道具的有效参战者中选人。
- `PL #10` 验证普通空中掉落、传送门出口及窗内坐标，并对照四位玩家共 16 条标题封包、色屏保护、叠乘金币、短时倒计时和到期。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/powerup-qa/powerup-wire.log`、同名 JSON 及 `powerup-compare-result.log`。

## 金钱丢失与少见武器获取入口

- 旧服 `map:perk/gold_thrower/shot` 把扣款绑定到开火时的射手和枪械。每发记录普通命中奖励的绝对值，最低基数为 1。同一发雪球和碎片全部完成后结算，任一部分命中即免该笔扣款。瞬时齐射沿用持续余数，末尾统一通知。倍率后命中奖励按在线参战人数扣减，每人 10%，最高 90%。一次或多次同拍左键固定扣 1。
- 金质掉落来自原表中的马格南、火焰喷射器、淘金者、彩虹步枪与夏季系列。击杀抽取前检查敌人是否已有波次掉落，成功后发放原地面时限 200 tick 的三倍或四倍金币。
- 常速隔离房 `PL #176` 的四名测试玩家用原售货机花 500 金币购入。双倍金币期间十颗全空散弹合计扣 64，客户端收到一次扣款消息。十颗命中时逐颗从 16 结算为 9。两个同拍左键合计扣 1。真实雪块和三枚碎片都结束后，同一发按原射手扣 7，覆盖期间切枪及移除增益。另用固定输入核对零和负奖励基数与碎片命中免扣。此专项布置靶与站位，并直接启用金币倍率。73 项 Java 单元测试通过。
- 对照旧 `mainlobby:setting/gear/menu/4` 与 `grant/gun_*`，悖论和奇点由设置区第 4 页发放，另见调试发放。沿旧 `map:luckychest/load`、墙商、波次掉落和开局装备继续核查，PL 普通对局范围以这些入口的投放为准。极光从 R31–R39 的幸运箱档开始出现。
- 本版在 `PL #177` 连续跑完四人加速 R1–R70。SQLite 独立核对同一局记录 R70 胜利及四名参战者。回归包含清怪、血线、站位辅助，粒子档设为关闭。由正式模板创建的 `PL #179` 通过原版协议的等待、枪械、交易、救援、直接旁观、重连、首波、失利和重开。两个共享资源包 SHA-256 仍一致。

## R40 核心熔岩柱倒地与升力

- 旧 `hazards/lava_tick` 先结算柱伤，`player_stat:revive/down` 将玩家置为倒地，随后 `lava_lift` 只选仍符合条件的冒险参战者。`lava_unfloat` 清除缓降，保留放大值至少为 6 的漂浮，并在后续 tick 继续尝试清理柱漂浮。Java 的 `FirelordEscape` 将现有 `MatchModule.canUseShop()` 参战查询接给 `EscapeTerrain`，按相同顺序更新柱状态，遍历已获得升力的在线倒地者时同样清理。
- 四人隔离房使用原地图 `(340.5,98,217.5)`、实际参战状态和 `CoreContactDamage` 复现。修正前 `PL #276` 在首次致倒、已有升力的致倒、外部倒地和风扇保护结束后四个检查留有多余效果。修正后 `PL #277` 的五项检查通过，包含存活者正常上升及离柱清理。测试布置站位和生命，主动调用场地机关的 tick。复测日志在 `D:/ZB_PL_QA_20261203/lava-column-recovery-qa/`。
- `gradle deployPl --offline` 通过 84 项测试，修正已进入 PL 房间模板。地图区块和资源包的 SHA-256 与构建前一致。

## R40 核心逃亡的原版客户端走位

四人隔离房从等待区进入 R40。测试夹具推进首领阶段、补充生命并将协作者布置到终端附近。三名协作者使用原版实体和对话交互完成终端与拉杆，各门在解锁后第 100 tick 开启。主跑者从核心起点使用 1.21.8 原版客户端按键，恶魂在第 550 tick 接手追击。以下通过记录均查到实走六门、相应颜色的返回门、回到 `(300.5,100,132.5)` 和进入 R41。

| 路线 | 顺序与返回门 | 通关测试与日志 |
| --- | --- | --- |
| 东→东 `aa` | `1a–6a`，红门 | `PL #279`，`D:/ZB_PL_QA_20261203/native-escape-aa-ee_9rne2/` |
| 东→南 `ab` | `1a–3a → 4b–6b`，紫门 | `PL #280`，`D:/ZB_PL_QA_20261203/native-escape-ab-yfdgbeui/` |
| 南→东 `ba` | `1b–3b → 4a–6a`，红门 | `PL #281`，`D:/ZB_PL_QA_20261203/native-escape-ba-ncbvroqx/` |
| 南→南 `bb` | `1b–6b`，紫门 | `PL #285`，`D:/ZB_PL_QA_20261203/native-escape-bb-6y_v__ms/`。先前构建的 `PL #207` 也通过，`D:/ZB_PL_QA_20261203/native-escape-bb-e60zsr0e/`。 |

四条路线使用同一熔岩柱倒地修正版。联机验证工具在 `D:/ZB_PL_QA_20261203/native-3a-probe-tools/`。跨入口的共享路段沿相同地图走位，`ba` 的后半段在测试客户端引导中沿用了 `aa` 的高处路线。`PL #279` 完成后，辅助账号断开时出现一次网络投递警告。正式模板的 `PL #283` 启停正常，1.21.8 协议回归通过等待、训练枪、补弹机、直接旁观、重连、R1、倒地、救援和重开。该房启动时记录一次 Windows SQLite 临时 DLL 清理报错，对局及存档继续运行。日志在 `D:/ZB_PL_QA_20261203/qa-production-release-stdout.log`。

`PL #13` 使用含幸运箱和电击枪修订的模板再次完成东→东路线。1.21.8 客户端加载当前中文资源包，以原版移动走过六扇门并从红门进入 R41。六扇门均在解锁后第 100 拍开启，恶魂在破门时钟第 550 拍载上火焰领主。队友的终端和拉杆输入由协议客户端发送，主跑者按原录像轨迹引导，测试辅助阶段和站位。只读录像 `ClearArua_PL_R40_full.mcpr` 的 4:21.730–7:02.622 记录六组倒计时和开门提示，间隔 5.023–5.056 秒。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r40-native-aa/` 和 `r40-replay-compare.log`。真人操作及其压力下的路径节奏仍待验收。

全场景追加冲量的试验版通过东→东，但东→南的 `(344.64, 260.83)` 岩浆沟反复弹至约 Y=91.24，低于 Y=92 的西侧踏板。当前版在战斗中保留追加冲量，核心逃亡恢复确认后每拍 1.25 格的竖直弹出。`PL #13` 使用当前包复测东→南，先越过该踏板，再经 `1a–3a → 4b–6b` 六门从紫门返回 R41。所有门的 100 拍开启等待与恶魂的第 550 拍骑乘均已核对。测试使用固定阶段和生命，队友以对话输入解谜，跑位由录像轨迹和原版按键引导。失败记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r40-native-ab-additive-attempt/`，通过记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r40-native-ab-confirmed/`。东→东试验版记录在同目录的 `r40-native-aa-lava/`。

同一版本的东→东、南→东、南→南也完成六扇门及返回，四条路线均验证门的 100 拍等待、破门第 550 拍骑乘和正确颜色的返回门。队友解谜、固定阶段及轨迹引导用于隔离路线检查。东→南先前曾在 `(322.20, 195.70)` 和 `(349.70, 281.76)` 撞到踏板及高台，分别通过原版跳跃与转回临近岩浆再次起跳完成。各路线记录在 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/r40-native-*-confirmed/`，汇总见同一目录下的 `release-r30-lake-r40-core-sql-routes.log`。

现役服与 Java 在 `(344.63649,91.64,260.72383)` 固定同一段自然下落，测试踏板位于 X=343、Y=91，顶面 Y=92。两个客户端在相同的九个采样拍收到弹出。现役服最高 Y=91.62726，Java 为 Y=91.62228，定点下落均未越过踏板。完整路线的起跑动量可以改变下一次落点和起跳位置。此轮保持现役地形及现有弹出速度。[5b 前岩浆沟对照](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/south-trench-compare.json)

塌陷板修正版在 `PL #12` 以每秒 20 拍重跑四种组合。每次从全门关闭开始，队友使用终端和拉杆，主跑者使用加载资源包的 1.21.8 客户端和原版键位。四条各穿过六扇选定门，所有开门都等满 100 拍。恶魂在破门时钟第 550 拍骑乘，随后主跑者从对应红／紫门回到 R41。测试固定了首领阶段、初始生命和队友位置，以录像轨迹引导脚步。东→南中途在 5b 的踏板和 6b 前高台卡住，经对照采用踏板边缘起跳的按键，以及回到旁边岩浆再弹向高台的按键，两处都可用原版移动通过。[四路线结果](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/current-route-results.json) · [东→东](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/route-aa/result.log) · [东→南](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/route-ab/result.log) · [南→东](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/route-ba/result.log) · [南→南](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/route-bb/result.log)

### 分段实走与早期停滞位置

- `2a` 使用 `(338,190)` 熔岩柱升至约 Y=105，从侧面落到黏液台。`PL #267` 在 `(341.01,83.0,194.53)` 记录到约 1.445 格每拍的向上反弹并通过 `2a`。旧大厅的 `fzb.lobby_jump` 标签只适用于大厅。侧向碰撞和反弹分别见 `D:/ZB_PL_QA_20261203/native-escape-aa-npql8mkr/`、`D:/ZB_PL_QA_20261203/native-escape-aa-3etwwly5/` 和 `D:/ZB_PL_QA_20261203/native-escape-aa-vqt7ffk1/`。
- `3a` 在 `PL #273`、`PL #275` 的检查点 1137 复测中，从深板岩结构南侧绕行，乘 `(340,217)` 熔岩柱至约 Y=102.6，向南离柱后落到门前通道。`PL #275` 随后实际穿过 `4a`。旧的 `PL #268` 在升力区的停滞来自客户端引导阈值。`PL #269–#270` 在 `(348.300,82.776,214.352)` 附近撞上低位深板岩结构。成功分段记录见 `D:/ZB_PL_QA_20261203/native-escape-aa-checkpoint1137-5n33pwrp/`、`D:/ZB_PL_QA_20261203/native-escape-aa-checkpoint1137-uo_qw3ea/`。早期对应记录见 `D:/ZB_PL_QA_20261203/native-escape-aa-ddd0dr8s/`、`D:/ZB_PL_QA_20261203/native-escape-aa-wxb_zuqs/`、`D:/ZB_PL_QA_20261203/native-escape-aa-q0np0qi7/`。
- `5a` 在 `PL #278` 从 `4a` 后的检查点复测。从 `(357,235)` 熔岩柱升至约 Y=121.8，向东南落到 `(361.12,113,240.12)` 的通道后穿门。原先的南→东 `ba` 测试走过北侧窄隙，随后受 `x=362,z=235..236` 的树叶及楼梯碰撞影响。`(364,102,241)` 风口实测升至约 Y=110.3，`z=243` 的门前横墙在 Y≥113 有缺口。本次成功路径直接从高熔岩柱落上通道。分段成功记录见 `D:/ZB_PL_QA_20261203/native-escape-aa-checkpoint1822-61jp6bll/`。早期南→东探路记录见 `D:/ZB_PL_QA_20261203/native-escape-ba-checkpoint1742-rnk090qg/`、`D:/ZB_PL_QA_20261203/native-escape-ba-checkpoint1742-y910db8m/`、`D:/ZB_PL_QA_20261203/native-escape-ba-checkpoint1742-5crmhvis/`，以及 `D:/ZB_PL_QA_20261203/` 中的 `native-escape-ba-checkpoint2005-*`。
- `PL #282` 的 `3b` 前岩浆沟弹出后在 `z=244.3` 横向碰撞，脚底最高约 Y=95.41。先前成功的 `PL #207` 从同一沟中升至约 Y=97.74 并越过北侧台阶。`PL #284` 通过 `3b` 和 `4b`，在约 `(344.647,93.739,260.907)` 的弹出峰值低于那次测试器的 94.1 格转向阈值。`PL #285` 于 Y≈92.63 上升时开始向西移动并落到 Y=92 的踏板，随后通过 `5b`、`6b` 和紫门。早期轨迹在 `D:/ZB_PL_QA_20261203/native-escape-bb-key5p8v8/` 和 `D:/ZB_PL_QA_20261203/native-escape-bb-45587i43/`。

## 极光获取、升级与命中范围

- 极光从 R31–R39 的幸运箱档出现，两种型号用 0.5 格步进。普通敌人横向外扩 3 像素。小型敌人沿旧选择器沿 X 轴负向外扩 0.5 格、正向外扩 5 像素，Z 轴两侧各扩 5 像素。巨人和泰坦的范围从实际碰撞框向上延伸 4 格。
- 四人常速隔离房 `PL #183` 在 R31 通过真实交互付费开箱、等动画并领取极光，随后付费 1,500 金币升级。两次右键发射都命中普通目标外沿、小型目标较宽侧及巨人上沿，跳过小型目标较窄侧之外和普通目标脚底下方。基础版在固定站位分别造成 40 和浮空 80 点原始伤害，升级版为 70 和浮空 140。测试指定幸运箱保底奖品，并布置六个站位固定的目标。后续武器继续按各自路径核对。
- `PL #189` 叠加运动测试。发射时位置每拍移动 0.216 格，已发弹保留 2.216 格每拍的速度，同一发在移动时命中为 140 点，停下后命中为 70 点。专项按固定步幅移动射手，场地为隔离测试通道。
- `PL #184` 完成同构建的四人加速 R1–R70。SQLite 核实 R70 胜利和四名参战者。构建通过 76 项测试，正式插件入口及两份共享资源包校验一致。

## R10 紊乱魔像导弹

- 吟唱沿用村民怒气、两次音爆及两次蓄力声。原第 30、35、40、50、55、60 拍从对应手位射出导弹。望远镜使用原变换和红色轮廓，起射的六种粒子、一次火伤声和两次烟花发射声按原顺序播放。
- 前 12 拍在附近没有参战者时使用分段仰角，先按旧方向移动半格再更新角度。遇到 5 格内的参战者提前转向固定落点。第 13 至 25 拍通过前方 1 格的指引点转向，第 26 拍起沿同一朝向每拍 0.75 格。轨迹、两格内的 8 点伤害和缓慢 III、墙面和引爆声使用拍初采样。尾部附加火花是原装饰效果。
- `PL #188` 四人隔离房经实际 `ChaosGolem` 状态机验证六次出手、红色轮廓和 30 个位置与朝向样本，另隔离验证拍初命中和墙面引爆。测试布置场地与玩家位置，并单独触发射击阶段。
- `PL #190` 复测三档粒子。全量档收六次起射气泡和一次前摇怒气，较少档只保留每拍一个烟花尾迹点和引爆粒子，关闭档跳过。两种可见档采样到 350 和 116 个烟花尾迹点。
- 该构建通过 `PL #191` 的四人加速 R1–R70。同一局按胜利入库，并保存四名参战者。

## R10 紊乱魔像砸地震荡波

- 前摇 30 拍，每拍 102 个原红尘点，从左右各 2 格、向前 25 格的双线画出。敲击带原三次声音和三种粒子。砸地时保存当前位置与朝向，波从第 2 拍开始沿直线每两拍推进 1 格，第 80 拍完成第 40 次采样。每次以原拍初落点判定 3 格范围的 6 点伤害与缓慢 III。
- `PL #192` 四人常速房通过魔像行为入口触发砸地。首领退出后震荡波继续到第 80 拍，三格边界上的测试玩家最后一拍扣 6 生命。关闭档客户端核对了 3,060 个预警点、200 组扫击粒子及其落点顺序。测试固定站位并单独起招。

## R10 紊乱魔像左手挥击

- 在 `PL #195` 的隔离房调用旧函数，核对乘坐显示模型的数据定位点在模型转身后更新角度，以及一只魔像起招会检测同场两只魔像。另确认砸地波先移动显示位置，伤害与扫线仍沿拍初样点。
- `ChaosGolem` 按旧左手定位点计算近挥位置，保留第 17 拍三叉戟声和第 20、25 拍各次判定。每次读取在场魔像各自的模型朝向和位置，对三格内的冒险参战者施加 14 点伤害、缓慢 III、失明、受击声和原粒子。
- `PL #196` 的四人隔离房摆放两只不同朝向的魔像，只有一只起招。两次挥击均覆盖两个原左手中心，边界上的玩家收到原伤害和状态，两个范围之外的玩家未受影响。专项固定站位，在两次挥击间复位受击窗口以分别检查两次生效。

## R10 紊乱魔像出场跳跃与落地波

- 第 11 拍设定速度 `(0,0.5,1.5)`，按原发射声、爆炸、云和电火花播放。出场使用原缓慢效果压住自主走动，保留 Minecraft 的原生起跳和推动。第 31 拍将模型载体放大至三倍，并从脚下 3 格发出落地波。16 个方向按原顺序每两拍前进一格，共十圈。落点两格内造成 12 点伤害，关闭粒子档仍显示扫击。
- `PL #200` 四人隔离房通过魔像动作入口，用原版物理推进起跳至第 31 拍，核对发射向量与移动后的落点。最后一圈才命中边缘测试玩家。关闭档接收的 160 组扫击粒子逐点通过。测试在无障碍测试区触发动画，固定目标位置。
- 定版 `PL #201` 完成四人加速 R1–R70。SQLite 核实 R70 胜利和四名参战者。正式模板新房 `PL #204` 通过等待、交易、射击与装填、直接旁观单条提示、救援、结算和重开。78 项单元测试通过，两份共享资源包的 SHA-256 仍一致。

## 普通敌人的生成、染色和掉落

- `PL #12` 对 154 个普通配方执行现役生成函数及 `CombatMobs.spawn()`，逐项核对实体类型、生命、初始护甲和装备模型，包含六套普通／闪电苦力怕双实体、陨星双实体和 23 套随机配方。随机配方各采 12 次，校验速度与护甲的取值，合计 407 组配对样本。修正进阶灰烬巫师的下界合金铲、进阶熔毁僵尸的金剑、进阶蒙汉信徒的附魔钻石剑和融噬生成时的原版隐身。普通与闪电苦力怕的可见外壳与陨星炽足兽保留原生声音。先前的声音差异及复测结果见下文。 [修复前生成记录](/D:/ZB_PL_QA_20261203/mob-recipes-qa/baseline/mob-birth.json) · [修复后生成记录](/D:/ZB_PL_QA_20261203/mob-recipes-qa/matched/mob-birth.json)
- `RainbowArmor.inventory()` 保留出生色及下一拍清染色。四种彩虹枪手按 306 拍周期更新皮革，RGB 僵尸和 RGB 巨人保持 12 拍周期。各从出生到循环重启，1,266 个颜色采样全部与现役 `inventory:armor/rainbow/tick` 一致。 [颜色及死亡场景](/D:/ZB_PL_QA_20261203/mob-recipes-qa/matched/mob-behavior.json)
- 原 `zombie:death` 先释放预分配加成，再触发死亡技能。`CombatMobs` 现在让常规命中和其他导致普通敌人生命归零的路径共用一次性结算。用实际苦力怕引信炸死一只仿生僵尸及一只阿尔法蠕虫，两场分别只掉一次补弹加成，阿尔法仍只孵化一只贝塔。另经原生死亡入口验证爆裂僵尸同时掉补弹与抛出两枚炸弹。三组补弹坐标均为 `(300.5, 93.5, 145.5)`。测试布置了站位、生命和掉落资格。 [差异复现](/D:/ZB_PL_QA_20261203/mob-recipes-qa/baseline/mob-behavior.json) · [复核摘要](/D:/ZB_PL_QA_20261203/mob-recipes-qa/comparison.json)
- 在隔离房运行 `passability-probes.py mob-recipes`，通过 `PL_PASSABILITY_FIXTURE` 指向独立的 `mob-recipe-fixture.jar`。输出保留在指定记录目录。`compare.py` 对照前后两场结果。 [现役函数复跑入口](/D:/ZB_PL_QA_20261203/r70-floats-visual/passability-probes.py) · [场景源码](/D:/ZB_PL_QA_20261203/r70-floats-visual/src/MobRecipeQa.java) · [比较脚本](/D:/ZB_PL_QA_20261203/mob-recipes-qa/compare.py)

- 本轮发布包 `0CDAF61730EF785A54BB93A72B2FDBD41E87EBEED02B234D5704307BF77412FE`。141 项 Java 测试通过。`PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房开局、直接旁观、重连、交易、救援、失利与重开。SQLite 两场各有四条参战记录。原地图区块与两份资源包经校验。 [发布和结算](/D:/ZB_PL_QA_20261203/mob-recipes-qa/release.json) · [加速全关](/D:/ZB_PL_QA_20261203/mob-recipes-qa/PL-14-full.log) · [正式房](/D:/ZB_PL_QA_20261203/mob-recipes-qa/PL-17-client.log)

### 2026-12-08 R1-R20 含 bodyScale 旧版本历史配方基线复核（不是当前实属性验收）

当前 `waves.json` 中 R1–R20 有投放器的 45 个活跃敌方 ID（含入口函数再转调初始化函数的路径）已沿旧函数链核对：44 个 `MobSpec` 的十分之一生命值与旧服最终 `zombie.health` 完全相同；R10 独立 `ChaosGolem.LIFE=3200` 与旧 `chaos_golem/0` 也一致。当前 Java 21 隔离服务加载 SHA-256 为 `BA74560B5C0469642DA0AAE17CC42A4610FAB93A27C80C163CE4DE72B864E14A` 的 PL JAR，以 parity fixture 实际调用旧函数和 `CombatMobs.spawn()`；44 个 `MobSpec` 活跃 ID 的 297 组实体生命样本逐一相同、0 差异。R10 自定义魔像未纳入该 `MobSpec` fixture，故其生命以当前 `ChaosGolem.LIFE=3200` 和旧函数常量对照，不伪称动态样本。这组动态生成样本在原版 AttributeFix 配置生效前采集：当时 Java 使用 `bodyScale` 将高于 1,024 的实体生命映射到逻辑血池，故仅能证明 MobSpec→旧函数配方输入的对应关系，不是当前 Java 实际 MAX_HEALTH 验收。逐项静态链路及运行摘要：[45 个 ID、旧函数／Java 数值与最新运行统计](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/health-baseline-20261208.json>)；[实际 154 配方运行明细](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/health-baseline-20261208/health-baseline-qa.json>)。最终单服 ZIP 因当前其他代码变更尚待最后重打。

## 前期自动机器人、充能僵尸与普通巨人

- 自动机器人使用原整数 50% 血线。低血受击出现岩浆点，第 60 拍停住并开始六次引信声，第 80 拍自爆。第 60 拍之后提前击杀同样在原三格范围造成 8 点伤害。三种充能僵尸分别完成原 3、4、5 次加成，成长沿整数移速及攻击数值变化。紊乱静电保留暂时失去近处参战者时的蓄力衰减，并在 2.5 格内提交 4 点伤害。普通巨人取五格内当前导航目标，第 11 拍近挥 18 点。
- `PL #10` 七组对照覆盖自动机器人自爆及两侧引信边界、三种充能上限及静电、普通巨人近挥。33 帧基础属性、471 条粒子和 124 条声音一致。固定站位并对齐初始变种与近阈值的技能计时。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/early-enemies-qa/early-verified.log` 及同名 JSON。

## 驱逐和影逝飞行器

- `AircraftCombat` 分别使用两种原飞行高度区间、每 10 拍导航更新、按生命间隔的原轮廓和坠毁。紫晶按原两段朝向推进，影逝导弹使用按观看者视角生成的 27 拍粒子带。坠毁保持主体模型和装备，收回枪械目标后用原缓降到地面。飞行器子弹击中和触墙同拍只结算第一次爆炸。
- `PL #10` 七组涵盖双变体导航、紫晶游走和追踪、影逝原粒子周期，以及血线坠毁和武器致命坠毁。核对 1,337 条粒子、116 条声音、导航转向和导弹路径。四种伤害分别为 4、8、6、12 点，实扣健康值经原版受击窗口验证。测试固定地形、导航目标、坠毁站位和部分弹道随机输入。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/aircraft-qa/aircraft-verified.log` 及同名 JSON。

## 普通投弹和爆裂僵尸

- 普通投弹用原 25 拍投掷解，爆裂僵尸死亡时射出两颗炸弹。炸弹离手后以原物品物理推进，按方块探点安装可拆外壳。短引信和长引信分别为 20、100 拍，三格和八格内提交 4、8 点原版猛击。原白红轮廓、旋转警示、粒子档、拆弹声音和一次性提示均接入。
- `PL #10` 四组对照覆盖固定目标、枪击拆弹、双炸弹仅拆一颗、长引信和在空中到期。核对 118 拍模型及旋转、3,722 条粒子、92 条声音和 4 条聊天，验证正常枪击或近战拆弹的零金币与实扣伤害。受控固定落地前的速度与参与者站位。投掷解原初速差约为 0.0000005 格每拍。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/ordinary-tnt-qa/ordinary-bombs-final.log` 及同名 JSON。

## 遗迹投弹怪

- 遗迹投弹以导航目标脚部及原探点判定发射，四种原头部炸弹按物品抛射落地。30 拍引信有原颜色闪烁和定点警示。四格内爆炸造成 2 点猛击，并施加怪物来源印记。拆弹无金币和伤害，同时以玩家作为印记来源。
- `PL #10` 四种元素分别覆盖自然爆炸与枪、刀拆弹，确认观战和四格外排除。80 帧模型、1,586 条粒子和 144 条原定位声一致，标准枪本身的命中提示另计。依据旧服两项元素来源检查反应入口并核对颜色名称。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/remains-bomb-qa/remains-bombs-compare.log` 与同名 JSON。

## 绯红与迷离火焰

- 火焰僵尸与灵魂火焰僵尸保留原脚边粒子。两种火焰的主体旋流、受击、死亡爆发和原粒子档由 `NetherFlames` 管理，魂火四片显示的位置使用原一拍跟随。三格内绯红造成 3 点猛击并点燃，迷离造成 4 点猛击。元素印记均为怪物来源，旁观者不承伤。
- `PL #10` 六组对照含常规与 R40 档。104 帧模型、634 条确定性粒子、98 条声音一致。R40 较少档另以旧服全样本核对。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/nether-flames-qa/flames-compare.log` 和同名 JSON。

## 火焰射手、迷离射手与守卫者僵尸

- 两种射手按导航目标的脚点瞄准，发射点为自己脚点上方 1.5 格。火焰射手原蓄力过 60 发单弹并归零，迷离射手在 96 与 106 拍各发一次。每拍三个半格探点，实际接触下移 1.5 格，声音和三段尘尾留在拍首。弹道存活 20 拍，R40 中和护罩截停并分别扣 4、3 点。两种守卫先蓄力再停步，获得导航目标时从脚点上方 1.8 格开始。绯红与迷离光束在连续五拍中分别推进每拍 7、8 格，沿原螺旋绘制并用低一格的本地探点结算 4、6 点猛击。发射后由房间独立推进，不依赖施放者存活。
- 原 `NetherProjectiles` 的通用位移、持续命中与粒子结构无法表达两类攻击的原时序。该入口保留共用模型和烈焰人火球，四种攻击由 `NetherRangedAttacks` 自管状态，统一复用原受击窗口、元素系统与护罩。响声、已有译名、粒子档和光束／箭弹的原不判方块规则均按旧定义。迷离守卫首个普通档示警粒子原本发给所有观众，第二处按设定分档。两处绯红攻击保留原点燃火花与环境音。
- 旧守卫光束检查了其他类型，却在真正添加元素时漏掉同类筛选。Java 按探点排除同类。旧射手的第二条 `playsound` 没有听者且由怪物执行，实际无声音封包。移植保留客户端收到的声层。
- `PL #10` 十组对照覆盖两种箭弹、两种光束、常规与 R40 档以及中和护罩。155 个逐拍位置零差异，5,054 条确定性粒子、686 条声音一致。R40 两边共 1,613 条较少档随机样本核对为各自全档效果的有效子集。另核对导航目标、近远距离、无有效目标蓄力等待、同拍受击窗口、怪物元素来源、点燃和观战排除。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/nether-ranged-qa/ranged-wire-final.log`、同名 JSON 和 `ranged-compare-result.log`。

## 爆炸恶魂和超级大炸弹

- 聊天预警取 2026-10-06 Replay 内附的同期资源包，而不是被扩写的现存原服文件。末句「超级大炸弹将会对你造成百分比伤害！」；下述伤害行为不变。详见[录像时间和客户端复验](ACCEPTANCE.md#2026-12-09-旧录像警告与独立服进服资源包)。
- 源航点和出生点使用方块中心。左、右与普通档巡航 1,000 拍后折向中央，直飞档在第 5 拍折向中央。原函数在换航点的同一拍以拍首位置转向，中央落点判定也使用拍首位置。抵达后第 10 拍脱钩，主体第 20 拍离场，炸弹独立下落 15 拍。脱钩前击落会清除炸弹，脱钩后击落仍会爆炸。出生、击落与自然离场播放各自的声画。R21 第 8 波、R24 用单只预警，R27、R30 第 4 波、R33、R36、R39 用群体预警。
- 大炸弹保留 100 格、十级阶梯缓慢、盲目、个人白闪、场地粒子和七层定位声。伤害为最大生命的 60%，先耗金血并绕过护甲、抗性、普通受击间隔与击退。一次爆炸可以消耗复活保护。致命伤进入正常倒地流程，显示原超级大炸弹译名。爆炸的两道雷只作表现，进场雷和击落雷各按原版雷实体生成。
- `PL #10` 五组旧服函数与 Java 联机对照，覆盖左右巡航、直飞、脱钩前和脱钩后击落。2,749 拍的位置与朝向零差异，炸弹初始平移、旋转和缩放一致。核对 134 条粒子、124 条声音、68 条雷光实体和 28 条聊天。实际承伤验证红血、金血、复活保护、抗性、护甲、倒地归因和旁观免伤。致命命中的倒地走 Java 对局实际入口。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/dropship-qa/dropship-final.log`、同名 JSON 与 `dropship-compare-result.log`。

## 岩浆怪与巨型岩浆怪

- 普通岩浆怪在生长开始时恢复 45 点生命，按四次缩放和最终原生体型更换推进，出生和更换时保留既有战斗属性。九次有效生长后的下一次判定只约束返回范围。死亡声及岩浆、尘粒分档按原体型选择。长期离开原活动范围的怪物在生长探点回到原坐标边界。
- 巨型岩浆怪在原方块中心生成。它每四拍改变一次体型，累计承伤超过 500 点时退一阶。体型计数 45 后停止武器命中，计数 50 触发原色屏。下一次检查结算爆炸。视线以玩家眼睛到巨型岩浆怪眼睛计算，位置与身体重叠时同样算命中，朝外看仍承受 12 点伤害。直视和重叠造成 1,000 点原版通用伤害。四个原回合有预先提示，首领入场、临界及提前击杀各有原声画和文本。
- `PL #10` 四组对照含常规成长、早死、首领提前击杀及自然爆炸。490 拍对照位置、缩放、体型、生命、攻击与移动属性，并比较首领朝向。核对 20 条粒子、573 条声音、28 条雷光实体、28 条聊天和 64 条标题封包。专项固定部分站位和初始计时，排除夹具中的墙体窒息，普通岩浆怪朝向由原版移动决定。见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/magma-qa/magma-final.log`、同名 JSON 和 `magma-compare-result.log`。

## 迷离传送使

- 非致命武器命中播放原双声和黑曜石泪。充能第 41 拍起，受击可检查当前导航目标。三格内直接到玩家脚点，远距以目标所在地为准选择最近的原岩浆标记。保留原站位、朝向和横向速度，清除向下速度并停止旧寻路。远距有定向离场环及随机取向的到达环。主体循环和死亡采用各自 R40 粒子档。
- 原服在无导航目标时仍会在原地播放离场和到达效果。Java 消耗已满的充能并播放正常受击反馈。
- `PL #10` 六组对照含 40／41 拍临界、三格近距、常规与 R40 远距、无目标和固定取向的到达环。锚点、速度、冷却一致。282 条确定性粒子与 196 条声音一致，R40 较少档另核对 55 条样本。使用真实武器入口触发受击和死亡，夹具固定站位与冷却边界。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/warped-teleporter-qa/teleporter-final.log`、同名 JSON 及 `teleporter-compare-result.log`。

## 仿生僵尸、蠕虫及波次追踪规则

- 原 `zombie:summon` 给波次主体设置 128 格追踪和 `mob` 队伍。`CombatMobs` 与 `NetherCombat` 复用 `WaveMobNavigation`。1.21.8 原 `pushOtherTeams` 规则允许同队怪物彼此推动，排除与本队以外实体的推挤。出生和清场同步维护队伍成员。
- `PL #10` 对照四档仿生僵尸及四档蠕虫的生命、攻击、移速、缩放、燃烧、隐身与发光、装备及颜色，匹配八套原数值。沿实际武器入口验证手枪伤害及阿尔法到德尔塔四次击杀，后代数与落点符合原规则。无阻挡夹具中的仿生僵尸实测在 50 格取得玩家目标。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/bionics-worms-qa/machine-final.log` 和同名 JSON。

## 造物-坍缩与造物-损毁

- `CollapseLaser` 在第 70 拍蓄力时按目标眼部锁定死亡之眼，原红色预警线每格判墙。20 拍后按原距离和光束高度提交 10 点 `generic` 伤害。施放者离场会清除等待中的射线。`PL #10` 对照了 66 拍发射状态、12 对伤害记录、1,621 条粒子与 20 条声音，覆盖开阔、近墙和蓄力中击杀。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/collapse-laser-verified.log` 及同名 JSON。
- 损毁以原 5 格与整数 40% 血量启动 30 拍引信，保持原加速、红色轮廓与八个引信音拍。爆炸对四格内参战者提交 12 点 `generic` 伤害与原减益。枪击提前击杀只发造物的受击与死亡声画。`PL #10` 对照三种触发及击杀路径，核对 102 拍引信状态、12 对伤害记录、184 条粒子、112 条声音与两条聊天。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/destruction-verified.log` 及同名 JSON。

## 样本、灾祸、挣脱和遮蔽的投掷武器

- `CreationSwords` 在整数生命百分比不高于 50 时累计 41 拍，按原武器发射点、玩家眼部与角度锁定一次直线投掷。盔甲架同步显示物与枪械命中体，每拍推进 1 格。玩家接触、墙面和到期各自调用原末尾表现，射击和近战可击落。`PL #10` 的四组核对 21 拍实体与变换、16 对伤害记录、74 条粒子和 40 条声音。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/creation-swords-verified.log` 及同名 JSON。
- `CreationShovels` 等待实际导航目标，使用原版物品的 40 拍投掷解及碰撞。飞铲可被偏转，横向两轴各独立设为 0.25–0.50 格／拍的任一正负方向，垂直速度保留，拆弹式命中奖励为零。按原命中半径对同拍接触者提交 6 点 `generic` 伤害。`PL #10` 四组验证落地、多人命中、枪击偏转和到期，核对 60 拍模型、156 条粒子、40 条定位声与 16 对伤害记录，粒子坐标最大偏差约 0.000018 格。旧遮蔽命中写错挣脱的计时器，导致一把铲命中后继续飞并可能重复命中。测试同时留存原行为与仅修订该计时器的对照。Java 在首次命中后回收飞铲。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/creation-shovels-verified.log`、同名 JSON 及 `creation-shovels-compare.log`。

## 捍卫与恩赐回旋镐

- 原整数生命百分比不超过 70 时累计 150 拍。临时高于血线会暂停累计。蓄满后等待 15 格内的导航目标，飞镐从局部 `^-0.2 ^1.5 ^0.3` 抛出。初次瞄准飞镐出生点附近的最近参战者，其后从拍首朝向前 1 格重新选目标。
- 去程偏向目标眼部，附加 7.5° 俯仰。返程偏向原持有者眼部，附加 10° 俯仰。第 50 拍两个转向依次执行，并以拍首朝向推进 0.6 格。枪击可提前将寿命刻度推到 50，无金币奖励。接触以镐体下方 1.5 格为中心，半径 1 格，向参战者提交 4 点 `generic` 伤害。原持有者在该判定中心 1.5 格内才收回装备。200 拍到期播原破碎与双提示声，持有者仍失去钝器。铁镐无设置筛选的近距离暴击粒子与钻石镐的全量粒子分别保留。
- `PL #10` 的三组 1.21.8 联机对照核对了蓄力暂停、目标距离边界、自然掉头、枪击提前返程、同拍多人命中、只还给原持有者及到期。285 拍的命中体和展示模型位置与朝向一致，另核对 715 条粒子、43 条原定位声和两种回旋镐各 4 点的实扣血及原版同拍受击窗口。测试固定站位，专项资料见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/pickaxe-qa/pickaxe-native-verified.log` 及同名 JSON。正式模板通过 120 项 Java 测试和 `verifyPlRelease`。

## 造物-城池护盾

- `RampartShields` 保留起盾阈值、前段随机加速以及七格内已有护罩时回退 200 拍。五格护罩固定于起盾点。原版末地烛沿每拍 5° 自转，三组光点以各观看者的视角计算并共享其 79 拍循环。关闭粒子仍能看见原无档位筛选的背侧末地烛。自然第 96 拍收盾，先缓慢 II，20 拍后延续缓慢 I。带盾主体不会进入武器目标列表，并免受苦力怕爆炸的扣血与推力。
- 原服护罩命中写到无关计分项，反馈读护罩分数但只更新主体分数。保留 Java 已实施的修正，弹击按伤害缩短时限并共用四拍声画间隔。带盾主体的刀击和爆炸保护分别在近战与爆炸入口检查。
- `PL #10` 的三组旧函数与 Java 对照覆盖无伤时限、重叠检查、主体移位后原地挡弹、提前清除及多次命中。两组完整生命周期逐拍核对 178 条主体与收盾记录，四位联机端核对 4,315 条粒子及 76 条声音。多次命中组在旧函数外给护盾计时及声画补上相同修正，五次手枪接触令护盾于第 82 拍收起。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/rampart-qa/rampart-verified.log` 与同名 JSON。

## R52 病毒与融噬

- 病毒每 21 拍检查三格内的参战者。成功时播原感染声、绿色 38 点闭环及烟雾，并给本体速度 I。四格内参战者接到同拍的感染。每两层升一级减速，七层起为缓慢 IV。造物受击与死亡共用已登记的铁门声和碎石粒子。
- 融噬在三格内按百分位扣 0.05 金血。没有可扣金血时，读同一拍开始时的红血门槛，达到 2 点才直接扣 0.05 红血。保留融噬本体和受影响玩家的两处火苗、融噬橙色名字、普通武器减速免疫、受击嘶声和 1.9 格高度的死亡粒子。
- `PL #10` 用四个 1.21.8 联机端对照三组，覆盖病毒的未触发、三格触发、四格生效、六层与七层，以及融噬余量、两只同拍、红血门槛和旁观。对应实扣血量与缓慢级别相同，核对 666 条粒子及 56 条定位声音。测试固定站位和金血初值。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/aura-qa/aura-final.log` 和同名 JSON。

## R54 共鸣

- 至共享第 260 拍，存活共鸣机器人进入冻结引导并显示原蓝色发光。每只机器人贡献 20 拍到截止值 `300 + 20 × 数量`。攻击可单独打断。全部打断时，冒险参战者获得原 10 秒金血 III。到期仍有完成引导，则按放电时场上机器人数量，每只向参战者提交 3 点原 `generic` 伤害，附原减速、失明、反胃及 40 拍白屏。原三条聊天、个人定位音、38 点小环和 63 点大环同步发送。既有颜色标题会阻止共鸣白屏覆盖。
- `PL #10` 的两组对照涵盖第三只晚到、个别打断、全体打断、两条结算及旁观。参战者两组实际扣血和金血各为 9 点与 12 点，与旧函数一致。固定站位和起始计时，共核对 1,938 条粒子、196 条定位声、16 条聊天和 12 条标题封包。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/resonance-qa/resonance-verified.log` 与同名 JSON。

## R55 感电等离子束

- 感电按原随机蓄力推进，出招须有八格内导航目标。以本体局部偏移确定光束原点，以目标脚部确定方向。束龄第 1 拍音爆，第 10 拍雷声与闪光，随后至第 40 拍按八组采样命中。完整、较少和关闭档分别收到原分档粒子。碰撞向参战者提交 6 点 `generic` 伤害，施加失明和缓慢 II。主体在技能期间仍累计下一次充能。死亡回收光束。
- 旧脚本先将临时标记挪到后一格，碰墙杀掉标记后仍递归，可能在墙后定点重复取样。Java 在墙面结束取样。`PL #10` 对照开阔、遇墙、主体离场并核对 3,020 条粒子、36 条声音与六组伤害尝试。旧侧另存原始穿墙日志。修订对照仅让旧递归遇墙时退出，双方墙后受击为零。以正式伤害入口验证减益、6 点实际损失及同拍受击窗口。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/electrification-qa/electric-final.log`、同名 JSON 和 `electric-compare.log`。

## R57 摇篮与终局

- 摇篮在十格内的冒险导航目标存在时蓄力 51 拍，三格内对主体施加极强减速。起招声画使用本体局部朝向，死亡之眼从另一条以目标脚部定向的局部坐标发出。每组四个附魔粒子，接触半径为两格。伤害为 8 点。触墙保留两组余光，墙面起停止伤害检查。
- 终局每 31 拍检查三格内导航目标。使用原 19 点红黑横扫、−90° 到 90° 的随机俯仰和三个定位声音，原目标承受 15 点伤害。
- `PL #10` 的开阔双人、墙面、终局半径和摇篮墙后四组对照均结束。前三组核对 194 条粒子、20 条定位声及原碰撞目标。附加组复现旧摇篮余光命中墙后两人，Java 余光仍可见，墙后伤害为零。正式伤害入口分别扣除 8 和 15 点红血并受原版受击窗口保护。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/r57-qa/r57-verified.log` 与同名 JSON。

## 激光、钻石、突变和彩虹巨人

- 激光巨人与突变巨人的双束按原三拍判定，左右各取一处眼部偏移，以导航目标脚部定向。每拍各自检查十组双步探点，最多存续五拍。`PL #10` 对照了四组发射、接触、墙面与突变归因，核对 1,044 条粒子以及实际 4 点基础伤害和受击窗口。原脚本回收标记后还能继续进行本拍后续采样，导致命中重复和薄墙穿透。修订对照补上终止条件。日志见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/giant-laser-qa/giant-laser-verified.log`、同名 JSON 及原问题记录 `giant-laser-open-lane.log`。
- 原初钻石巨人和突变巨人从局部 `^-3 ^-2 ^5` 放出飞剑，首拍显示原缩放和转向，随后模型采用每拍更新的飞行坐标。第 20 拍或触墙发出爆炸和两道雷，五格内基础伤害 30 点。两个条件同拍只结算一次。专项核对 44 拍模型与朝向、56 条声音、6 条粒子和两道真雷的落点。资料见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/diamond-giant-qa/giant-sword-verified.log` 与同名 JSON。
- 彩虹巨人采用 1,531 拍周期，RGB 巨人与 RGB 僵尸采用 12 拍快速周期。两条颜色曲线均有 Java 端点测试。后期五种巨人的近身技能沿用十一拍和五格判定并提交到原版受击窗口。

## 彩虹敌人射击

- 步枪按 100、106、112 三个计数开火。霰弹以持枪者的实际朝向发七颗带随机原色的弹，每颗直接扣 1.6 红血后提交 8 点猛击。步枪和狙击的原射向取目标脚部，分别提交 8 点和 12 点猛击。狙击保留连续接触和末段轨迹。共用武器地图穿透表，用于修复旧枪弹碰墙后继续伤人的情况。
- 七色火箭保留各自的原色、分档尾迹、分段速度、伤害、减益和来源。近身爆炸的声画及伤害采样从飞行锚下方一格发出，碰墙和第 50 拍则使用飞行锚。同拍触墙又遇玩家时只发一次爆炸。旧脚本会在此场景播放两套爆炸声画。
- `PL #10` 完成 14 组对照，覆盖三连发、七颗霰弹、狙击连续目标、两组旧穿墙、七色火箭、到期和双条件爆炸。核对 154 拍火箭模型与轨迹。双方正常路径核对 738 条粒子与 116 条声音，并验证分开扣除红血、金血、原攻击者和同拍受击窗口。专项见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/rainbow-enemies-qa/rainbow-verified.log` 与同名 JSON。

## 普通、闪电和核子苦力怕

- 普通和闪电型使用隐形寻路体与无碰撞可见外壳，靠近或受击后进入 29 拍引信。爆炸按原距离档次处理玩家和敌人，保留粒子分档、闪电变体真雷及引信中击杀时的提前回收。玩家与敌人的发射分别使用原 7,000 和 8,000 固定点的逐轴取整。
- 核子按原居中出生点、每拍 `0.03` 位移和 21 拍动力切换推进。到达目标区后播放警报并撤掉武器命中。第 100 拍发出 36 束，第 120 拍移除本体。光束在移动前画原粒子并判墙，存续 35 拍。三格内判定 1,000 点伤害，远端最后一拍在原百格范围内判定 50 点。重复到达同一队员的同等伤害只保留一次，白屏与原版受击窗口共用。被提前击杀则执行死亡真雷及击退。
- `PL #10` 的五组旧服和 Java 对照覆盖普通靠近、闪电枪击、引信击杀，以及核子到站和早期击杀，核对 5,691 条粒子、386 条声音、28 条标题封包和 12 条聊天。双端的爆炸分档、玩家发射向量、敌人伤害与核子到站时序匹配。核子在测试副本固定初始站位并采集当拍伤害请求的最高值，对照记录未直接让参与者承受 1,000 点。日志为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/creepers-qa/creepers-final.log` 与同名 JSON。

## R45、R55、R65 核弹

- 地图保留 23 个原候选落点。预警落点和避难中心使用原区块中心，播报显示整数坐标。开始时播出全量档的 38 道末地烛，随后发送三束旋转射线。前段每 7 tick 播放 1.7 音高，第 119 tick 起每拍再播放 1.8 音高。两条警报在满足各自条件时同拍发出。全量档显示红尘与射线，全量和较少档各收到同样的爆炸波粒子。
- 第 60 tick 开放最远避难点。3 格内进入保护，达到 4 格退出，中间区域沿用原状态。爆炸波第 290 tick 排程，下一拍从落点扩散，按当前位置判定 5 格命中与方块阻挡。处于波前范围内的旁观者可以收到原闪屏。站立参战者同拍倒地并淘汰，已倒地者记一次死亡，伤亡人数按玩家记录。第 310 tick 播报并将边界警示距离归零，避难显示第 312 tick 移除。
- `PL #292` 在原地图同一落点对照了新旧事件的 369 拍。四个 1.21.8 联机端逐拍核对警报和闪屏时序，累计核对 66,113 条粒子封包，每端收到 236 次警报与 256 个闪电实体。核对信标和避难显示的位置及数据、标题占用窗口、3 格和 4 格边界、伤亡播报与旁观资格。专项预设落点、站位和一名已倒地玩家，旧侧以原事件函数调用，记录了对应的倒地与死亡分支。日志、封包和对照脚本在 `D:/ZB_PL_QA_20261203/nuclearbomb-parity-qa/`。
- `PL #292` 另布置了最后一波即将结束时的整队命中。服务器当拍结算 R45 失利并清理边界警示，SQLite 记录三名参战者。正常加入的旁观者保留观察资格。此次布置推进了核弹和波次计时，实际伤亡与结算走对局入口。
- `PL #291` 的 150 tick/s 整图回归通过 R1–R70。测试把四名队员放到三次核弹的避难点，三次爆炸均为零伤亡，SQLite 保存同一局 R70 胜利和四名参战者。整图回归布置站位并辅助清怪和首领血线，客户端的普通粒子档设为关闭。日志在 `D:/ZB_PL_QA_20261203/qa-full-nuclearbomb-stdout.log`。
- `PL #293` 使用正式模板插件通过 1.21.8 连接回归，覆盖直接旁观、参战者重连、训练枪、补弹机、倒地救援、失利结算与重开。结果写入 SQLite，服务端正常启停。后期核弹细节见上述两项验证。日志在 `D:/ZB_PL_QA_20261203/qa-production-release-PL-293-stdout.log`。
- `gradle deployPl --offline` 通过 87 项测试。持续回归覆盖避难边界和三个核弹的波次入口。

## R50 观察之眼与 R70 定时摧毁

- R50 第 4 波的原记录为 `count:0`，旧波次函数先执行一次再判断递归，Java 波次表保留单次投放。两眼位于 `(310.5,101,150.5)` 与 `(290.5,101,150.5)`。保留原本地译名、状态条嵌套文字与五档充能色。共享资源源文件中英两份各 14 个 `observereye` 文本值均核对到旧包。
- 充能按原敌对实体范围在数量 4 时恢复，低于 4 时暂停。拉姆达的两个实体、普通和闪电苦力怕外壳、创造物可攻击的武器外壳计入阈值。双眼按东、西的原执行顺序交接，先启动的眼达到 200 拍后唤醒另一只。到 280 拍选取冒险参战者并把瞄准点放到其脚下。每拍先沿瞄准点原朝向移动 0.2 格再转向目标。掉失目标时原地改选，暂停期间继续追踪。
- 从第 301 拍起每 5 拍按原坐标采样。全量与较少档看到相同整格光束，全量档另见半格补点、击墙熔岩、前摇和命中粒子。原实心方块将射线计数重置为 95，之后连续 6 个开放点才结束。同一拍多点命中去重，按玩家脚底 1.5 格提交原 5 点 generic 伤害。受击窗口放行的量由现有装备、金血和倒地接口在当拍处理。远处仍听到最近方向的监守者音效。
- `PL #297` 使用四个 1.21.8 联机端对照两种启动顺序，每种 575 拍。逐拍核对瞄准坐标、目标、双眼状态、58 次实际扣血、24,316 条粒子、564 条技能声音，以及名称、通知、实体位置和清理。多实体同时更新的名称数据按坐标对照。专项固定站位与可选目标，用原函数作参照。日志和封包在 `D:/ZB_PL_QA_20261203/observereye-parity-qa/`。
- 同一隔离房还从真实 R50 波次入口投放双眼，验证只有苦力怕和拉姆达时两个波次敌人仍提供四个实体。射线实测扣皮甲玩家的 2 点金血和 2.1 点红血，另一名玩家倒地并记录观察之眼为原因。保留直接进入的旁观者。R70 第 0 波从余时 201 到 200 拍时，清除双眼和瞄准点并在原坐标生成四道纯表现雷击。此回归预设回合入口、站位和受击前血量。

## 拉姆达的传送门入场与落地

- 拉姆达在 R60 的第 6 波首次出现。R63 有两波，R66 和 R69 各三波，R69 第 6 波同时投放两只。导航体从 `(300.5,100,126.5)` 朝存活队员走到门沿，命中体禁用推挤。旧门沿检测使用导航体的碰撞框。
- 跳跃第 11 拍给出 `(0,0.5,2)` 的速度。第 31 拍按原位置下移 3 格建立冲击波并播放落地的五个粒子、闪光和四个声音。随后每隔两拍以 16 个方向在移动前的位置取样，半径从 0 扩张到 9 格。全量、较少和关闭档都收到挥砍粒子。距采样点 2 格的参战者经原版 `mob_attack` 受击窗口承受 25 点基础伤害。
- `PL #302` 在原地图使用四个 1.21.8 联机端。固定测试用参战者和观察者站位，从导航体进入门沿开始对照 69 拍。起跳至第 61 拍的位置和速度一致。三名参战者分别在第 33、35、39 拍各承受 25 点。核对 692 条粒子、668 条声音，以及出场通知和雷击坐标。两次入场各自然走过门沿，旧侧在开头布置了导航目标。专项资料在 `D:/ZB_PL_QA_20261203/lamda-landing-qa/`。

## 拉姆达双手弹幕

- 左右手各发 12 发。右手后六发从第 70 拍起每六拍一发，最后一发在第 100 拍。前摇蒸汽、导弹出膛和撞击按原音效及粒子档发送。导弹从最靠近炮口的冒险参战者选取目标，使用原三轴随机偏移。前 20 拍按各拍瞄准点转向，之后沿上一拍的朝向飞行。每拍在移动前的坐标留下烟迹，检查玩家脚底 2 格及正前方 0.75 格的方块。爆炸尾部的火花按原判定发送，玩家最多从该枚导弹承受一次 16 点基础伤害。
- `PL #306` 在原地图固定起招朝向、玩家站位和目标散布，四个 1.21.8 联机端对照 165 拍。24 发导弹的 201 组位置和朝向样本一致，12 次原版受击窗口放行的扣血一致。另核对 894 条粒子和 400 条声音。资料在 `D:/ZB_PL_QA_20261203/lamda-missile-qa/`。

## 拉姆达冲刺

- 第 2 至 30 拍根据导航体原目标转向，预警线延续至第 40 拍。每条线从原点每半格取样，共 51 点，三档玩家均接收。第 41 拍起先检查前方 1 至 6 格方块及 3 格内冒险队员，再进行每拍 3 格位移。停下的那一拍仍保留原瞬时粒子和声音，随后播三层烟环。6 格内有冒险队员时接近战，否则恢复行走。
- `PL #307` 布置移动目标及临时墙面，用原技能函数与 Java 各跑两条路径，每条对照 54 拍。客户端对照 32,312 条粒子和 88 条声音。追到队员在第 44 拍停下并接近战，墙前在第 42 拍停下并开始行走。专项日志和封包在 `D:/ZB_PL_QA_20261203/lamda-sprint-qa/`。

## 拉姆达激光

- `LamdaLaser` 实现原 40 拍预警标题、聊天和定位声音。预警模型先用原版运行时的单位变换，随后只改变截面。第 40 拍生成五个等宽发射模型，长度从 1 格逐级扩展到 41 格。三个火花环各发 35 个有方向的粒子，保留旧服的逐级取整和粒子档位。
- 七道判定从第 40 拍起每十拍发射，每拍推进 2 格，遇实心方块结束。处于移动后落点 5 格内的冒险参战者受到 40 点基础伤害，并附加两秒黑暗、缓慢 III、反胃和凋零。实际扣血由原版受击窗口和现有装备、金血及倒地逻辑结算。
- `PL #310` 在原地图用四个 1.21.8 联机端逐拍对照完整 124 拍。计入 461 条粒子、80 条声音、14 次实际扣血、模型的位置和尺寸、状态效果与标题保护，所比较项目一致。测试固定站位、火花随机值和阻挡方块。双首领另用枪械命中入口击杀一只，确认仅清除被击杀首领的在途判定及激光模型。专项日志和封包在 `D:/ZB_PL_QA_20261203/lamda-laser-qa/`。`deployPl` 通过 95 项测试并更新 PL 测试服模板，含已对照的冲刺和激光。

## 拉姆达近挥

- 第 17 拍播放原三叉戟前摇声。第 20、25 拍分别读取原动画第 18、20 帧的左臂定位，期间未导出新定位的帧沿用上一个值。每只同场拉姆达的左拳均参与两次命中检测。判定中心在其局部朝向前 1 格，半径为 4 格。冒险参战者中招后获得缓慢 III 和失明，近处队员和旁观者听到同一位置的原音效，烟与爆炸按设置发放。
- 25 点基础伤害经已接入的受击窗口、护甲、金血和救援结算。击退坐标逐轴乘 30,000 并分别向下取整，Y 向上加 5,000 个整数单位。同拍的多次击退先相加，下一拍重建旧服的合计速度。乘骑者承受伤害与状态效果并保持坐席。
- `PL #317` 在原地图用四个 1.21.8 联机端对照单首领和双首领，各取 29 拍。核对 96 条定位声音、55 条分档粒子、七次合计击退和每拍的生命损失与效果级别。双首领中，单次出拳可由两个左臂命中同一玩家，按原窗口只扣一次血。受击窗口内的第二拳仍刷新效果并击退。测试固定起招、站位、乘骑者和粒子档。证据在 `D:/ZB_PL_QA_20261203/lamda-melee-qa/PL-317.log` 与同名 JSON。`deployPl` 通过 99 项测试并更新 PL 测试服模板。

## 拉姆达受击、血条、击杀与死亡

- 旧受击函数在命中外壳而不是导航主体结算。首笔受击播放红模、爆炸／熔岩粒子与铁傀儡受击声；其后同一 11 tick 红模窗口内的打击只播放玩家受伤声、烟尘、铁块粒子。首领血条使用原最大生命分母 80,000、30 个整数门槛严格大于当前血量的红段，以及 5 tick 停留／每 2 tick 退一段的灰段。连续受击会更新停留时钟，但不重启红模。
- 枪、刀使用实际承伤外壳。直射与极光采用共享头部采样。暴击计数及钱袋回调共用 `GunModule`。击杀只对最后命中者记一次击杀并发一次 `zb.zombie.killed`。死亡动作第 1 tick 在主体位置播放 8 类粒子与 3 段声音，运行至第 42 tick 后清除模型和剩余目标。在此期间禁用受击外壳，但让它继续作为不可攻击的战斗实体参加原敌人计数。该命中体带有原 boss／不可即死标签以保持增益过滤。
- `PL #326` 在原地图以专用测试入口让旧数据包和正式 Java 回合模块各处理 67 拍：第 2、5、5、16 拍受击，第 23 拍致命。四名 1.21.8 协议客户端覆盖全量、较少、不发粒子档及可听死亡声的旁观者。前 63 个显示帧逐拍比较了血量状态、外壳生命期、红／灰段、八部件物品模型和 504 份变换矩阵；四名客户端在全部 67 拍的受击／死亡声音、粒子与击杀消息逐项一致。第 23 拍双端均只产生一次击杀消息。证据为 `D:/ZB_PL_QA_20261203/lamda-defeat-qa/PL-326.log` 和同名 JSON。重建房间使用 R60 实际地图，没有调整源地图或正式资源包。
- 两处原数据包明显错误未复刻：循环步态的起始函数选择的是混乱魔像模型，因此旧拉姆达实际上留在上一动作的最后姿势；Java 保持这一实际可见姿势，不改播放顺序为理想的循环步态。另一处是旧死亡计时删掉主体后遗留的血条盔甲架（专项中停留在原位置）；Java 在死亡动作结束时一同清理。旧服致命期间把内部血量锁到 1，Java 保留真实内部值 0 并将展示条钳位为 1 格；外观和存活帧完全一致。探针另确认死亡中 8 个模型部件存在，片尾随首领一起清除。
- 拉姆达对象不再拥有自己发射的持续导弹／冲击波。`PL #323` 在统一 `CombatMobs` 投射物队列后重新运行了原枪弹专项：24 发、179 个实体位置采样、12 次受击，全量、较少、关闭粒子档与旁观声音均为零差异，记录见 `D:/ZB_PL_QA_20261203/lamda-missile-qa/PL-323.log`／`.json`。这验证队列解耦没有改变原有轨迹表现。
- `gradle test remapJar --offline` 最终房间对照构建通过 100 项测试；`PL #326` 对照受击、击杀和死亡，`PL #323` 在房间级投射物调度器调整后重新对照 24 发导弹。

- 已将这版 `zb-pl.jar` 部署到 PL 房间模板。生产模板新建房 `PL #327` 通过服名、等待／开局、四人首波、枪击与换弹、商店、直接旁观与 Tab、参战重连、倒地／潜行救援、失利和重开；服务端正常停止且 SQLite 对局结果写入成功。打包和一组 100 项 Java 测试由 `gradle deployPl --offline` 完成。归档服务日志 `D:/ZB_PL_QA_20261203/qa-production-release-PL-327-stdout.log`。
## 整图 R1–R70 连续回归

- 2026 年 12 月 5 日，含增益、技能说明和侧边栏金币修订的正式模板通过 128 项 Java 测试和发布校验。`PL #14` 四人加速走完 R1–R70，`PL #17` 通过开局、直接旁观、参战重连、交易、救援、失利及重开。SQLite 验证 `PL #14` 的 R70 胜利和 `PL #17` 的 R1 失利，两局各四名参战者。发布插件 SHA-256 为 `BAE974285B8E43F86FF84A69271F71E6E2C5372CC7350DAFAC0B6E6AABAF13F0`。PL 模板及大厅资源包 SHA-256 均为 `EEA237874105D115005F55BA528F89F2EE60E69F2AEF184AB031FD277E9BFBBF`。证据见 `%TEMP%/zb-pl-wire-qa/r70-r40-revision/perk-presentation/` 下的两个联机日志及 `release-sidebar-sql.log`。整局测试辅助站位、清怪和首领血线。

- 2026 年 12 月 5 日，结算标题、元素到期与熄火构建分别通过 127、128 项 Java 测试。含熄火修订的 `PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房开局、交易、直接旁观、参战重连、救援、失利、重开。SQLite 复核 R70 胜利、R1 失利与两局各四名参战者。熄火版本插件 SHA-256 为 `2E90D7F3AA27C1B1CA1C76B5DF826D6F641F42B947E9EAE1811A3E5C15576D89`。
- 含 92 件装备悬浮说明与护甲修正的模板通过 128 项测试及发布校验。`PL #14`、`PL #17` 再次分别保存 R70 胜利、R1 失利，均有四名参战者。该版插件 SHA-256 为 `794B26515FE2A6D54B81B79F1389AEF6446DF32C5736CB4608EBE0928262E824`。
- 含 R30、R40 战斗岩浆复位的模板通过 128 项 Java 测试和发布校验。`PL #14`、`PL #17` 分别保存 R70 胜利与 R1 失利，两局各四名参战者，服务进程正常关闭。该版插件 SHA-256 为 `9E623D364187202925BD2F0632DB80808C6FE9DD5E96C7D2E8F4477BBA968D43`。该回归使用站位、清怪和首领血线辅助。日志保存在 `%TEMP%/zb-pl-wire-qa/r70-r40-revision/evidence/`。

- R30 战斗追加原弹出冲量、R40 核心逃亡保留固定竖直速度的构建，通过 127 项 Java 测试和发布校验。`PL #14` 四名协议玩家加速跑完 R1–R70，`PL #17` 通过开局、首波、商店、旁观、重连、救援、失利与重开。SQLite 核对胜负及两局各四名参战者。全关采用固定站位、清场和血线辅助。该构建的插件 SHA-256 为 `516E5C34F95DE1772F6D1B74410486FEDC826DC68EAFB15F0113D9EB7849AFCD`，相应日志为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-r30-lake-r40-core.log` 与 `production-PL-17-r30-lake-r40-core.log`。

- 全场景追加岩浆弹出冲量的中间构建通过 127 项 Java 测试和正式包校验。`PL #14` 使用四名协议玩家加速完成 R1–R70，SQLite 核对 70 回合胜利和四名参战者。`PL #17` 通过开局、商店、旁观、重连、救援、失利和重开，同样保存四名参战者。加速回归采用测试站位、清场及首领血线辅助。该构建的插件 SHA-256 为 `D8BB936242AF3F251054F07EAC3ACD49DAD83A667C86780E6F4B217114508DA3`，大厅和 PL 共享包均为 `AC98F6E810696054BD941DFAED4ADB941366544CBFBAE0E3B344EF5FFD4BE485`。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-lava-motion.log` 和 `production-PL-17-lava-motion.log`。

- 含幸运箱、回音、四季武器及音枪中和恶魂反馈修订的模板，通过 126 项 Java 测试和正式包校验。`PL #14` 从 R1 连续推进到 R70，四名参战者并记录胜利。`PL #17` 完成开局、商店、旁观、重连、救援、失利和重开，保存四名参战者。测试辅助站位、清场和推进血线。发布插件 SHA-256 为 `BB627F9757BCB40092CA4F96E8F09A39B42A60895855E3AF6CEBE7386F787A35`。随后补齐倒地皮肤的四个资源模型引用，重打包后的大厅与 PL 共享资源包 SHA-256 为 `AC98F6E810696054BD941DFAED4ADB941366544CBFBAE0E3B344EF5FFD4BE485`。运行记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-music-ghast.log` 和 `production-PL-17-music-ghast.log`。
- 对当前模板地图重新读取 155 个导入地形区块，与旧服区块用原导入规则清理后的内容逐块相同。旧服的 28 个 `LastUpdate` 字段时间戳已有变化。模板世界仅含地形区块及 PL 层级信息。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/lucky-qa/template-map-audit.log`。

- 含回音说明与技能领取修订的正式模板通过 126 项 Java 测试及发布校验。`PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房的开局至重开流程。SQLite 保留两局胜负和各自四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-echo-claims.log` 和 `production-PL-17-echo-claims.log`。

- 含春季复苏精华修订的正式模板通过 126 项 Java 测试及发布校验。`PL #14` 四人加速完成 R1–R70，保留本次 R40 三种中和恶魂开火检查和 R70 起源 10,000 生命、两阶段召唤上限及界蚀球检查。`PL #17` 通过开局、重连、救援、失利结算及重开。SQLite 确认 R70 胜利、R1 失利和每局四名参战者。全关回归采用测试站位、清怪及首领血线辅助。该轮模板的插件 SHA-256 为 `CBE58FAFCB894B5A313E510080D3376B211E48B0891A762D53C6F56BCCC10FC4`，两个共享资源包均为 `B1AFE4156E317AA4C8180C6A6F557394EF5F296EF5BD981DBC0C757A1666DAD9`。运行记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-spring-essence.log` 和 `production-PL-17-spring-essence.log`。

- 含冬季枪溅射修订的正式模板通过 126 项 Java 测试及发布校验。`PL #14` 四人加速跑完 R1–R70，`PL #17` 通过正式房的开局至重开流程。SQLite 分别保存 R70 胜利和 R1 失利，两局各有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-winter-splash.log` 和 `production-PL-17-winter-splash.log`。

- 含幸运箱与电击枪修订的正式模板通过 126 项 Java 测试及发布校验。`PL #14` 四名联机玩家加速完成 R1–R70。`PL #17` 通过开局、旁观、重连、商店、倒地、潜行救援、失利及重开。SQLite 分别核对 R70 胜利、R1 失利和每局四名参战者。插件 SHA-256 为 `BBEE02B1E14E0DC743E4DFB3D93F147A16FD5B7CFD4CF220DEEC2F60B84E311C`。大厅与 PL 的资源包 SHA-256 均为 `B1AFE4156E317AA4C8180C6A6F557394EF5F296EF5BD981DBC0C757A1666DAD9`。运行记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-lucky-zapper.log` 和 `production-PL-17-lucky-zapper.log`。全关回归采用测试站位、清怪及首领血线辅助。

- 含 R30、R40、R70 音乐修订的模板通过 126 项 Java 测试和发布校验。`PL #14` 四人加速走完 R1–R70，`PL #17` 通过开局、旁观、重连、首波、商店、倒地救援、失利和重开流程。SQLite 保存两局的胜负，两局各有四条参战者记录。整局测试辅助站位、清怪和推进血线。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-arena-records.log` 和 `production-PL-17-arena-records.log`。

- 含吸收转化承伤入口修订的正式模板从干净目录构建，通过 126 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房流程。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-armor-defense.log` 和 `production-PL-17-armor-defense.log`。
- 含门户和桥边回推修订的正式模板通过 126 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房流程。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-portal-bounds.log` 和 `production-PL-17-portal-bounds.log`。
- 含窗户时序和回推修订的正式模板通过 126 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70，`PL #17` 通过正式房流程。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-exact-windows.log` 和 `production-PL-17-exact-windows.log`。
- 含波次出生点和最近掉落分配的正式模板通过 126 项 Java 测试和发布校验。`PL #14` 四人加速完成第 1 至 70 回合，`PL #17` 使用修订的原窗口坐标检查通过。SQLite 分别保存胜利和失利，两局各有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-wave-spawners.log` 和 `production-PL-17-wave-spawners.log`。
- 含掉落归位和加成拾取修订的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速走完 R1–R70，`PL #17` 通过正式房流程。两个结果各有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-powerup.log` 和 `production-PL-17-powerup.log`。
- 含主厅墙购、补弹与护甲机修订的正式模板通过 122 项 Java 测试和发布校验。正式房完成开局到重开，四人整局通过 R70 东西转场。回归夹具以七处旧服坐标中受转场影响的三个关键坐标验收。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-wall-shops.log` 和 `production-PL-17-wall-shops.log`。
- 含主动技能修订的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速完成第 1 至 70 回合，`PL #17` 完成正式房流程。SQLite 保存一场胜利和一场失利，两场各有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-active-skills.log` 和 `production-PL-17-active-skills.log`。
- 含原波次追踪和碰撞规则的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速走完 R1–R70，`PL #17` 正式房流程通过。SQLite 保存同局四名参战者及对应胜负。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-wave-navigation.log` 和 `production-PL-17-wave-navigation.log`。
- 含小刀、格挡和击打棍修订的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速完成第 1 至 70 回合，`PL #17` 通过正式房流程，两局分别保存胜利和失利，均有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-melee.log` 和 `production-PL-17-melee.log`。
- 含迷离传送使的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70，`PL #17` 完成正式房流程。SQLite 保存一场胜利和一场失利，每场四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-warped-teleporter.log` 和 `production-PL-17-warped-teleporter.log`。
- 含两类岩浆怪的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70 并保存胜利，`PL #17` 完成正式房流程并保存失利。两局各有四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-nether-magma.log` 和 `production-PL-17-nether-magma.log`。
- 含爆炸恶魂与超级大炸弹的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70 并保存胜利，`PL #17` 完成正式房流程并保存失利。两局各有四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-dropship.log` 和 `production-PL-17-dropship.log`。
- 含两种射手和两种守卫者僵尸的正式模板通过 122 项 Java 测试和发布校验。`PL #14` 四人加速通过 R1–R70，`PL #17` 完成正式房流程，两局分别保存胜利和失利，均保存四名参战者。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-nether-ranged.log` 和 `production-PL-17-nether-ranged.log`。
- 含绯红与迷离火焰的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 与正式房回归。记录见 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-nether-flames.log` 和 `production-PL-17-nether-flames.log`。首次加载的旧夹具用旧起源血量校验，在 R70 停住，随后使用 10,000 上限夹具重新通过。
- 含遗迹投弹怪四种元素炸弹的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 和正式房回归。原始记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-remains-bomber.log` 及 `production-PL-17-remains-bomber.log`。
- 含普通及爆裂僵尸投弹修订的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 和正式房回归。原始记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-ordinary-bombs.log` 及 `production-PL-17-ordinary-bombs.log`。
- 含驱逐与影逝飞行器修订的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 和正式房回归。原始记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-aircraft.log` 及 `production-PL-17-aircraft.log`。
- 含自动机器人、充能僵尸和普通巨人修订的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 和正式房回归。原始记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-early-enemies.log` 及 `production-PL-17-early-enemies.log`。
- 含普通、闪电和核子苦力怕修订的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 和正式房回归。原始记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-creepers.log` 及 `production-PL-17-creepers.log`。
- 含彩虹敌人四种武器的正式模板通过 122 项 Java 测试、发布校验、四人加速 R1–R70 胜利与正式房流程。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-rainbow-enemies.log` 和 `production-PL-17-rainbow-enemies.log`。
- 含后期巨人双束、飞剑及护甲更新的正式模板通过 122 项 Java 测试、发布校验、四人加速整局及正式房回归。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-giants.log` 和 `production-PL-17-giants.log`。
- 含 R55 感电及 R57 摇篮、终局的正式模板通过 120 项 Java 测试及两项联机回归，记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-late-creation.log` 和 `production-PL-17-late-creation.log`。
- 含 R54 共鸣修订的正式模板通过 120 项 Java 测试和发布校验。`PL #14` 四人加速通过 R1–R70 胜利。`PL #17` 通过正式房回归。两局均保存四人结算。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-creation-resonance.log` 和 `production-PL-17-creation-resonance.log`。
- 含 R52 病毒与融噬修订的正式模板通过 120 项 Java 测试，加速整局和正式房两项联机回归。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-virus-fusion.log` 和 `production-PL-17-virus-fusion.log`。
- 含城池护盾修订的正式模板通过 120 项 Java 测试和发布校验。`PL #14` 四人加速完成 R1–R70 并写入胜利。`PL #17` 正式房回归通过并写入失利。两局各有四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-rampart.log` 和 `production-PL-17-rampart.log`。
- 含回旋镐的正式模板由 `PL #14` 四人加速通过 R1–R70 并写入胜利结果。`PL #17` 通过开局、商店、旁观、重连、救援、失利和重开，SQLite 保存四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-creation-pickaxes.log` 和 `production-PL-17-creation-pickaxes.log`。
- 含样本、灾祸、挣脱和遮蔽投掷武器修订的构建通过四人 `PL #14` 加速 R1–R70 胜利与 `PL #17` 正式房回归。SQLite 分别保存一场胜利和一场失利，各有四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-creation-swords-shovels.log` 和 `production-PL-17-creation-swords-shovels.log`。
- 含坍缩射线及损毁引信修订的构建通过 `PL #17` 的开局、商店、旁观、重连、救援、失利和重开。`PL #14` 加速对局由 R1 到 R70 胜利，SQLite 保存四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-collapse-destruction.log` 和 `production-PL-17-collapse-destruction.log`。
- 含灰烬、灵魂、虚空吞噬者与信徒新声画的构建通过 `PL #14` 四人加速整局，在 R33、R36、R37、R38 通过实际枪械登记验证四种敌人的死亡入口。`PL #17` 通过正式房流程。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-nether-spirits.log` 和 `production-PL-17-nether-spirits.log`。

- 含陨星寻路和弹道的构建由 `PL #14` 走完 70 回合。夹具在 R34 观测到正常声画和飞行陨石，与 R31、R35、R38 的发射及 R20、R40、R70 回归同局。SQLite 保存胜利及四名参战者。`PL #17` 通过正式房流程。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-ash-meteor.log` 和 `production-PL-17-ash-meteor.log`。

- 含灰烬巫师、灰烬射手、心灵射手和堕落恶魂修订的构建由 `PL #14` 四人以 183 tick/s 连续到 R70 胜利。R31、R35、R38 从正常波次观测到对应的导弹、箭和恶魂火球，R20 激光与放电、撤离、核弹和终战继续覆盖。SQLite 保存胜利及四名参战者。测试辅助部分站位、清怪与血线。`PL #17` 正式房流程通过。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-spirit-ghast.log`、`production-PL-17-spirit-ghast.log`，上一步弓箭专项后的整局和正式房日志为 `full-PL-14-nether-arrows.log`、`production-PL-17-nether-arrows.log`。

- 含 R20 投弹、电击、瞬移、激光、强力放电及相关资源的构建通过 118 项 Java 测试。`PL #14` 的四人加速回归通过正常枪击分别触发 R20 的 75% 激光和 50% 强力放电。核对 11 段激光、放电圈、99／30 护甲切换、实际击杀、15 枚死亡炸弹和残敌清场。同一局继续至 R70 胜利并写入 SQLite，保存四名参战者。`PL #17` 通过该构建的开局、商店、旁观、恢复和重开。加速回归辅助站位、清怪和首领血线。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-r20-combat.log` 与 `production-PL-17-r20-combat.log`。

- 含 R20 电击和短距瞬移的模板通过 118 项 Java 测试。`PL #17` 回归正式房流程，`PL #14` 的四人加速回归含 R20 首领击杀、清场和死亡炸弹，连续推进至 R70 胜利。SQLite 新增该局和四名参战者。测试辅助固定站位、清怪和推进血线。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-electric-teleport.log` 和 `production-PL-17-electric-teleport.log`。

- 干净的正式构建通过 118 项 Java 测试。发布校验确认入口和测试类，模板与大厅使用同一资源包。含 R20 瞄准投弹的构建由 `PL #17` 通过房名、开局、训练靶、枪械、商店、旁观、重连、救援、失利及重开。`PL #14` 的四人加速回归连续到 R70 胜利。实际击杀 R20 首领并验证残敌清理和 15 枚飞行炸弹，R70 验证冲刺、寂灭、界蚀球和最终枪击。SQLite 保存 R70 胜利及四名参战者。测试辅助站位、清怪和血线。归档为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-14-aimed.log` 和 `production-PL-17.log`。

- `PL #15` 四人以 183 tick/s 获得 R70 胜利，在最终起源阶段观测到冲刺和寂灭。SQLite 保存新对局和四名参战者。夹具辅助站位、清怪和推进血线。`PL #13` 以包含起源大小雷和连发修正的模板通过正式房流程。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-15-r20-r70.log` 与 `production-PL-13.log`。

- `PL #9` 使用含起源与泰坦近战和死亡射线的发布构建，四人以 183 tick/s 同一局走完 R1–R70，经实际界蚀球和起源的枪击入口获得胜利，SQLite 保存回合 70 和四名参战者。流程夹具处理站位、清怪和血线。`PL #11` 新房通过房名、训练靶、枪械装填、商店、直接旁观、参战重连、救援、失利和重开，SQLite 确认一局与四名参战者。记录为 `D:/ZB_PL_QA_20261203/r70-r40-revision-20261205/full-PL-9.log` 和 `production-PL-11.log`。

- `PL #433` 的完整局观察到起源五铲同时在场、追踪镐、巨剑和五层激光。`PL #435` 的四人加速局包含冲刺修正并再次取得 R70 胜利。`PL #434` 通过正式房等待、枪械、交易、原单条旁观提示、重连、救援、结算和重开。记录为 `D:/ZB_PL_QA_20261203/qa-full-run-projectiles-PL-433-stdout.log`、`D:/ZB_PL_QA_20261203/qa-full-run-projectiles-PL-435-stdout.log` 和 `D:/ZB_PL_QA_20261203/qa-production-release-PL-434-stdout.log`。

- `PL #427` 使用已接入五层激光的发布构建，以 183 tick/s 连续推进 R1 至 R70。技能夹具观测到正常轮转出现五层起源激光。SQLite 中有 R70 胜利与四名参战者，停服保存正常。正式房 `PL #428` 核对交易、直接旁观、重连、救援、失利和重开。两房日志为 `D:/ZB_PL_QA_20261203/qa-full-run-projectiles-PL-427-stdout.log` 和 `D:/ZB_PL_QA_20261203/qa-production-release-PL-428-stdout.log`。

- `PL #425` 使用飞行弹、视差、共鸣和函数枪的发布构建，以 183 tick/s 由 R1 连续到 R70。四人站位、清怪与首领血线由测试辅助，SQLite 保存 R70 胜利及四名参战者。`PL #424` 由同版正式模板创建并通过开局、首波、商店、旁观、重连、救援、失利和重开。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-projectiles-PL-425-stdout.log` 和 `D:/ZB_PL_QA_20261203/qa-production-release-PL-424-stdout.log`。

- `PL #390` 使用空气枪风波和直射磁吸的最新构建，四名 1.21.8 协议玩家以 183 tick/s 连续完成 R1–R70，SQLite 同一局记录胜利和四名参战者。测试辅助站位、清怪和首领血线。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-airgun-magnetic-stdout.log`。

- `PL #379` 使用统一次拍枪械击退的构建，四名 1.21.8 协议玩家以 175 tick/s 从 R1 连续完成 R70，覆盖 R40 撤离、三次核弹避难和 R70 最终枪击。SQLite 核对胜利和四名参战者。该局由测试辅助站位、清怪和推进关键血线。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-gun-knockback-stdout.log`。

- `PL #372` 使用音枪反弹及城池声画修正的构建，四名 1.21.8 协议玩家以 175 tick/s 连续完成 R1–R70。同一局包含 R40 撤离、三次核弹避难和 R70 最终枪击。SQLite 核对 R70 胜利和四名参战者。该局辅助站位、清怪和推进关键血线。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-musicgun-stdout.log`。

- `PL #357` 使用首领和极光头部判定的构建，四名 1.21.8 协议玩家以 175 tick/s 同局从 R1 连续推进至 R70 胜利。检查 R40 五阶段、全地图三次核弹避难、起源与泰坦血线及最后的枪击。SQLite 核对胜利、回合 70 和四名参战者。测试辅助站位、清怪和推进关键血线。日志为 `D:/ZB_PL_QA_20261203/qa-full-run-boss-contact-stdout.log`。

- 纳入分阶段枪伤、中和免疫、灰烬扣血及霰弹朝向的 `PL #347`，四名 1.21.8 协议玩家以 190 tick/s 连续完成 R1–R70。R40 五阶段、三次核弹避难、R70 泰坦与起源的血线和技能均通过脚本检查。SQLite 验证同一局为 R70 胜利且保存四名参战记录。测试辅助清怪、站位和推进血线。记录为 `D:/ZB_PL_QA_20261203/qa-full-run-staged-combat-current-stdout.log`。

- `PL #303` 使用包含观察之眼和拉姆达入场修正的构建，在 150 tick/s 下同局推进 R1–R70。三次核弹避难成功，R70 按第 0 波余时 200 拍移除双眼。SQLite 验证 70 回合胜利及四名参战者。测试辅助站位、清怪和推进首领血线。日志为 `D:/ZB_PL_QA_20261203/qa-full-lamda-landing-stdout.log`。
- `PL #304` 和含拉姆达激光的 `PL #311` 用正式模板通过 1.21.8 开局、直接旁观、参战重连、枪械、商店、倒地救援、失利结算及重开。日志分别为 `D:/ZB_PL_QA_20261203/qa-production-release-PL-304-stdout.log`、`D:/ZB_PL_QA_20261203/qa-production-release-PL-311-stdout.log`。

- 正式代码在临时运行副本 `PL #217`，使用与正式房相同的 Java 插件，四名 1.21.8 协议玩家从 R1 连续走到 R70 并完成胜利。测试辅助按脚本推进站位、存活和关键血线；本轮是回合与结算回归，不是四名真人、无辅助、资源包画面验收。
- SQLite 的同一场记录为 `won=1`、`round=70` 和四名参战者。测试覆盖全部 70 回合入口、R30 双守卫者后段、R40 火焰领主、日蚀及逃亡、R45／R55／R65 避难点、R70 起源与泰坦；日志未见服务端异常。`gradle deployPl` 已通过 80 项单元测试。
- 完整逐招画面、所有枪与增益获取、真实多人无辅助对局、四条逃亡路线的原生键位仍逐项补验；不将本次自动化通过扩写为已完成这些验收。

## R10 紊乱魔像步态、受击与死亡

- `ChaosGolem` 分开起步、巡走、停步和下一个动作。原步声在起步第 10 拍以及循环第 20、40 拍发送；动作按旧顺序在同一拍可进入下一段。命中更新同一只魔像的浮动血条，灰段停留 5 拍、每 2 拍退一段；同一拍多次命中合并展示，后续受击更新血条但不重启 11 拍的红模。致命命中注销外壳，第 1 拍播放死亡动作及声音，第 42 拍清理。原始伤害及掉落不由展示部件结算。
- `PL #216` 四人常速专项通过实际命中入口检查红段阈值、5／2 拍灰段、八部件模型换色、11 拍复原、攻击衔接、死亡后拒绝再次命中和第 42 拍清理。协议客户端另检查 12 次走路／受击／死亡声音的顺序、音量及音高和三档粒子。使用固定站位与单独触发动作，不是 R10 无辅助实战。

## R40 返回门和日蚀的全屏转场

- 旧 `marker.png` 的像素不变，重新编码修复校验，字体不再引用未使用的 `minecraft:space`。`MatchNotices` 统一提供 `U+E004` 噪点及 `U+E000` 虹膜，保留红门 `#9A0000`、紫门 `#8900CE` 与日蚀 `#E20000`。门的时序及队伍受众不变，日蚀只作用于冒险模式参战者。文字渲染扩展只识别这两个控制像素；包内其余 45 张字体位图未检出相同标记。
- `PL #211` 的 960×540 原版渲染截取 13 张图，覆盖红门、紫门的噪点淡入／遮满／虹膜揭幕、日蚀红屏和普通文字。`PL #212` 用旧服 1.21.8 文字渲染和同一张校验修复贴图另拍 13 张，核对全屏颜色、64 像素格形、揭幕方向及标题可见性。两组截图在相邻插值采样点，不宣称全画面逐像素一致。房间用固定点触门和独立触发日蚀，不是整个 R40 的录像。
- 正式 PL 模板和大厅资源包已同步，SHA-256 均为 `2B8D17A08433450A57002146CFAD4A15C01FB9B5DBB41854F2D3C70EC50C8975`。JDK 21 构建通过 80 项测试，包括对两种控制像素的 PNG 解码检查；正式包内没有专项夹具。


## PL 最终专项

- 普通冲锋枪、终极冲锋枪及复制冲锋枪的回音共用原 `weapon:range/skill/skill/echo/machinegun_speed` 的 `0.5 add_multiplied_base`。20 TPS 联机检查两版主手、回音切枪和倒地清除。当前 PL 的 72 个静态型号及运行蓝图走 73 形态联机逐件发射，武器独立分支的证据见霰弹散布、音枪反弹、视差和共鸣、四季枪、弹丸磁吸、主动治疗和蓝图各段。17 项增益逐一对应 `PlayerPerks`、`PerkCombat`、`PlayerRecovery` 或 `GunModule`。近战格挡、冷却、增益售货与补买沿各自专项核对。现役 `inventory:inventory/lab_start` 清空旧物品栏，悖论和奇点仅查到原大厅测试领用及调试发放。 [移速记录](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/final-details.log) · [73 形态和回音](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/echo-timing.log)
- 154 个普通配方、407 组出生配对和 1,266 个动态染色样本。实体快照共 414 个 Java 主体及附属体，逐配方核对隐身、发光和静音。普通与闪电苦力怕保留外壳引信、死亡动画和脚本声音，陨星炽足兽恢复原环境音。两种普通死亡掉落加一组爆裂死亡另测六个特殊死亡分支，覆盖终极紊乱、核子苦力怕受击和被炸、核子苦力怕自爆、飞行器与陨星。分配的加成按原规则释放一次，核子苦力怕自行引爆不释放。 [配方和死亡](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/comparison.json) · [外壳声画](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/mob-shell-after.json) · [实体标志](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/mob-entity-flags.json)
- 现役 P2 `ashes_tick` 第一落点生成灰烬使徒，后续落点生成灰烬傀儡。P4 `legion/clock` 第三波第一落点生成司令塔，后续落点生成心灵傀儡。Java 沿用该顺序。专项分别布置早到和随后落地的心灵傀儡，确认护盾挡下枪伤，司令塔死后两只傀儡在普通武器命中下降血。 [联机专项](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/final-details.log)
- P5 锁火焰领主第二条血线。枪击火焰领主或中和恶魂都可把已开始的追逐降到每拍 0.010 格，空房加速优先。灼热领域在追逐中每拍、12 格内扣 0.5 点，优先消费金血。20 TPS、0% 外来承伤截获开始后 83 个连续调用及各路线最后一拍。两条路线在同一终点房中央 `(377.5, 116, 288.5)` 触发方块大门同款斩杀。旧末一格和红紫返回门相接，专项确认经过原门点可继续移动。两次失利按正常入口处理既有倒地与存活参战者。 [中心终点 601](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/escape-endpoint-601.log) · [中心终点 701](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/escape-endpoint-701.log)
- 核心倒地聊天和副标题共用 `#FF0000` 区域组件，受伤来源和救援秒数沿用原占位。三路联机检查聊天的四个参数、副标题的三个参数及灼热领域嵌套文字。中英文审计覆盖 280 个项目直接引用键、394 个文字调用和六份字体定义。动态键的实装样本见终端面板、技能、武器说明和转场各段。 [文本封包](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/final-details.json) · [中英文及字形审计](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/text-audit.json)
- `ActorVisibility` 维持有生命的模型载体和受击壳的隐身效果。专项确认 23 个射线发射器的 50 生命和隐身状态、倒地玩家对同队成员的可见性及两只追逐实体的正常显示。旁观者切到冒险模式后仍未入对局名单，攻击、受伤、原版生物选敌和近身灼热伤害均跳过。旁观者接收一次进房提示并继续接收对局演出。 [联机专项](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/final-details.log)


## Zombies 最终发布回归

2026 年 12 月 6 日，交付模板使用 `Zombies.jar`，SHA-256 为 `AD2162BAA0D02237BDAE9AC181FF38489906FF57179A378B4467A39334EA4760`。142 项 Java 测试通过。原地图区块及 PL 与大厅两份资源包经校验。迁移复用了原房间 UUID、房间编号及 SQLite。Fabric 单一正式入口为 `zb.pl.Zombies`。[发布校验](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/release.json)

| 房间 | 验证 | SQLite 对局 | 参战记录 |
| --- | --- | --- | --- |
| `PL #14` | 四名客户端以 183 TPS 连续推进 R1–R70，包含撤离、核弹和起源终局，R70 获胜 | `dd94e77a-f41c-4b8e-9106-ccb017a9219c` | 4 |
| `PL #17` | 训练、首次开局、交易、直接旁观、原参战者重连、救援、失利、重开 | `61027648-4543-4c60-9575-468c05b2b67a` | 4 |

四人加速回归辅助站位、清怪、解题及首领血线。20 TPS 的原键位、武器、画面和机制由各专项验证。[全关日志](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/PL-14-full.log) · [正式房日志](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/PL-17-client.log)


## R32 恢复陨星投放

2026 年 12 月 6 日，按追加要求将 R32 第 1–6 波的六条 `nether/ashes/meteor/0` 投放从 `spanwer` 更正为 `spawner`。沿原 `magma` 出生点依次投放 1、2、1、1、2、1 只陨星，合计 8 只。运行时复用 `RoundModule` → `WaveSpawners`，重新导出时由 `export-pl-waves.py` 应用同一修正。

Java 21 执行 `deployPl --offline` 构建并更新模板 `Zombies.jar`，143 项 Java 测试通过。包内波次表与源码一致，仅修正这六条字段。复编包 SHA-256 为 `6297B7B76C95A6168F67D07E840EB505B2830DA916BB4C3A37B84E988038D810`。本次验证覆盖波次计数、出生点类别、构建及发布包校验。整局联机证据见上一版发布记录。
## 2026-12-07 救援全员倒地联机回归

`PlayerRecovery.hasPendingRescue()` 与 `MatchModule.tick()` 已有的接口保证：所有参战者都处于倒地旁观状态时，仍有点击救援在进行就暂缓失败；点击救援者倒地后计时继续，获救成员可接着点击救援其他倒地者。此轮没有改动该生产逻辑，修正的是联机探针准备步骤：脚本原先为其余队员施加 Resistance V，进入“全员倒地”场景前必须清除；改由第三客户端提前清除，避免测试操作员在短时间内连续执行命令触发服务器聊天频率限制。

2026-12-07 在模板副本管理房 `PL #2`、25702 端口完成 `connection.cjs 25702 2 --rescue-details`，4 名参战客户端与一名旁观客户端，全部断言通过。检查左/右键救援、潜行覆盖重置、流血恢复、救援者倒地后点击计时继续、全员倒地期间不提前失败、完成后链式救援，以及核心区提示、流血死亡、失败结算与重开。Node 烟测退出码为 0；服务已执行正常 `stop` 并保存各维度区块。其后用实际 Java 客户端确认倒地假人的睡眠状态与同一默认皮肤，视角锁定对应封包。

测试输出：`%TEMP%\zb-pl-wire-qa\rescue-click-2026-12-07-retest\connection-rescue-details-pl2.log`；服务日志：`%TEMP%\zb-pl-wire-qa\rescue-click-2026-12-07-retest\managed\instances\cb7c06fa-1949-4923-a78c-76796766e6c9\logs\latest.log`。

## 2026-12-07 睡眠假人与倒地视角联机检查

隔离管理房 `PL #3` 在 25703 端口执行 `connection.cjs 25703 3 --rescue-details`，已收到新 UUID 的假人资料、玩家实体、睡眠姿势、摄像机锚点和不列入 Tab 的资料标记。请求旁观传送后锚点不变。协议客户端为离线账号，实际签名皮肤属性由 `SleepingPlayerTest` 验证复制。四人救援、核心区副标题、流血和失败后重开同时通过，服务进程正常保存并退出。真人客户端的多人皮肤及视角画面仍待对照。服务日志位于 `%TEMP%/zb-pl-wire-qa/rescue-click-2026-12-07-retest/managed/instances/0bab5fe9-c92d-4dab-b254-6e8074827047/logs/latest.log`。

## 2026-12-07 地图复位、商店与补弹回归

- 同一进程的两次开局覆盖真实 R10 传送门开启、受控改写地图、全员倒地结算、等待区复位、倒计时中再次改写和第二局 R1 再复位。11 个样点覆盖湖底（旧版首次失败位置）、地板、两处窗板、门户、核心主门、支路门、总开关、分支拉杆、塌陷板及支撑。现版同步清旧敌人、门交互及倒地实体，在等待时恢复双箱原位屏障，开场重新生成原版双箱。验证覆盖地图代码负责的区域。
- `--shops` 以四名参战客户端及一名旁观者验证同一窗口购买皮革、金两档护甲并刷新下一档。Perk 机只生成一个小型 `interaction`，可以购买增益。双箱以两个相邻方块运行，主手付费并从另一半领取。同局检验资金、开合事件、拒绝其他队员操作和防止旁观访问底层容器。旧箱模型及帧资源随切换移除。
- `--showcase` 复现有 64 发的散弹枪普通存取，再存入同把枪，拾取弹药满载后手枪 300 发、柜内散弹枪 65 发且弹匣 5 发。再次射击存入并让 Monhan 付费补弹，取出恢复到 65 发。放置柜子的唱片频道 `entity.player.levelup`、音量 2 和音高 2 与原 `map:area/lab/monhan/page/showcase/click_give` 一致。
- 原 `map:round/next_wave/0_0` 在每回合第 1 波对 R1–R40 用 `1..3` 等概率选中双倍金币，R41 开始用同概率选三倍金币。`PowerupSchedule.forWave` 的 `nextInt(3) == 0` 与此对应。
- 对照日志在 `%TEMP%/zb-pl-wire-qa/arena-reset-2026-12-07/` 下的 `baseline-wire-v2.log`、`reset-current-wire.log`、`shops-wire-v2.log`（商店段成功）、`showcase-wire.log`、`shops/logs/latest.log`。测试服均正常保存停机。函数枪新增的 `function3.png.mcmeta` 来自原 `world/resources.zip`，对应 16×32 贴图的两个 16×16 帧。


## 2026-12-07 首领提示、击杀表现和素材复核

- **历史版本血条验收（旧代码将首领健康压至 1,024，不代表当前实体属性）：**`--music-health` 曾在 1.21.8 隔离房检查 R23、R30、R40、R70。参战者及旁观者收到原曲名、`Li_Him` 和前奏；测试客户端 NEAT 曾确认低于 1,024 的 R23 目标及旧版本被压至 1,024 的 R30/R40 单位进入绘制。此历史结果不能证明当前真实高生命在未安装扩展的客户端能保持正确 NEAT 比例；当前分母截断与可选客户端依赖已另行复测，见下方 2026-12-08 实属性一节。客户端原生名字保持隐藏。R30 录屏提示位于原录像 `2026_10_06_11_48_36` 的 `00:26:43`。
- 原 `giant/0` 到 `giant/3` 生命分数为 3,000、4,500、7,500、10,000，Java `MobSpec` 依次换算为 300、450、750、1,000 点，出生时不另乘对局倍率。枪弹击退沿用已经核对的脚眼方向、枪械推力和原抗性。首领及技能出场仍使用各自编排的动画。
- 原 `system:death` 将未标记 `deathanimation` 的目标移开。下界烈焰系持械僵尸、射手、遗迹投弹怪、追随者和虚空吞噬者等按原出生标记保留原版死亡倒地，技能清理与掉落照常执行。火焰及飞行类沿用各自的消失或爆发路径。NEAT 会把 `never` 队伍标签视为隐藏血条。Java 在生成前将原名保留在服务端，供共鸣分组、视差的造物识别、雷击和倒地提示使用。原队伍、发光和碰撞继续走各自流程。
- 比对原 `guardian/reset0` 和 `ashes/transition` 后在 R30 收尾恢复湖底。R31 从相邻主厅取 Y=120、124、128、132 的四层地板，然后换到原主厅 Y=155 的灰烬层。世界时间在 R31 当拍、之后第 20、40、60、80 拍执行对应的层。
- 金币数值以金色显示，时间值不加额外空格。检查了直接引用的中英文本，调试快捷栏不足沿用原有效键，追随者的名称参数补齐 Monhan。函数枪仍使用 `custom:tools/function3`，资源包补入原动画帧表，调试菜单补上九种可点选的释放阈值。悖论的 `custom:tools/paradox3` 在原参考包中已有动画帧表，四个原模型、对应贴图和提示框已同步。悖论和奇点属于原调试及装备测试发放，当前 PL 常规获得路径未投放。

真人客户端 NEAT 记录为 `%TEMP%/zb-pl-wire-qa/current-client-neat/client-0djwnrcd/client.log`。`PL_QA_NEAT` 标记来自客户端绘制判定，测试辅助站位、回合切换和波次清理。


## 现役悖论

原入口为现役地图 `map:debug/menu/menu/1_1`、`map:debug/menu/trigger/get_weapon` 和 `weapon:range/gun/gun/paradox/`。按指定快捷栏位发放原 `custom:tools/paradox3` 和 `minecraft:paradox` 提示框，装弹、左键换弹、右键续发、金钱投掷费用及首领护罩复用枪械系统。正常伤害 10，每弹 3 个 0.8 格子步，累计 256 格，按玩家瞄准点 24 格收束。保留每目标每弹一次命中和增益磁吸。普通模式 1 秒射速、1.5 秒换弹、6 发连发，梦境模式 100 伤害、0.5 秒射速和换弹、11 发连发。

F 对本人命中后标记的敌人释放 50 点侵蚀，最多收纳 30 个存活且允许收纳的普通怪。收纳保留原实体和血量，退出梦境时存量仍留在房内。Q 的进入与退出流程分别在第 40 拍传送、第 70 拍播雷声、第 80 拍结束转场。梦境最多持续 300 拍，清空会走同一退出动画。进入和退出保留原地图锚点，原怪仍纳入敌人数，回合等待转场结束。断线、失去武器、倒地、重开或停机时解除收纳并清理临时状态。按 2026-12-07 用户明确的范围，当前新增武器仅发布悖论。


## 2026-12-08 实际地图复位扩面回归

旧 `--map-reset` 只改写和抽查 11 个坐标，无法证明四扇窗、整幅湖底、核心门模板、全部 R40 逃亡机关及重新装配的商店都恢复。扩展 `Mods/Zombies/pl/src/test/smoke/connection.cjs`：候场提示同时认普通房和单服两种文本键，固定命令间隔以避免协议客户端的命令洪泛限制；将测试强制加载区域延伸至最远 R40 机关区块（x297..414、z189..295），防止把未加载区误判为复位成功；在两局同一服务器进程中真实开 R10 传送门、冻结波次、清除剩敌并制造地图差异，再正常失败结算、进入下场倒计时。

第二次开局后，1.21.8 游戏内比较逐块结果：整个守卫者湖区 `35×10×48`，主厅全部未重叠楼层和传送带区域、完整门户条带；闭合核心门相对于同局 `/clone` 保存的完整结构逐块比较；资源坐标 JSON 中 12 个逃亡门逐个完整结构比较；21 处塌陷地板每处 8 个方块（168 个状态）；四组共 24 块窗板；8 条逃亡支路拉杆与核心开关；双箱重回屏障状态，旧敌人、核心门和倒地实体清理；R1 建成后墙枪／补弹点、护甲机、升级机、Perk 机、Monhan 与核心门各只有一个新交互体。第二次开局倒计时结束后，上述所有“开始前已改写”的方块区都完成恢复断言；R1 的扩面比对和商店检查在 `/start` 后进行。为了防止真实 wave spawner 在窗口抽查期间重新咬板，R1 验证后先用 `/round 10`，窗口专项期间冻结波次并清理本回合敌人，停用窗口自然破坏的干扰。最终日志：`%TEMP%/zb-pl-wire-qa/reset-expanded-7rh0ugxu/connection.log`、`server.log`。这是对代码会写入的已识别地图区域与实体装配的回归，不是所有原地图区块的全世界字节快照；未触碰区域不据此声称逐块相同。


### 原地图区块、方块实体与候场实体复位全量审计

- 隔离模板内运行 Java 21 / Minecraft 1.21.8 临时审计 Mod，扫描源文件 `r.0.0.mca` 的完整占区边界 X=272..463、Y=-64..319、Z=112..335，共 16,515,072 个坐标。源区块头确认边界有 155 个实际存储区块和 13 个空缺位置（测试 flat 世界在强制加载时生成）。首局前记录全部方块状态、3104 个持久方块实体 NBT 与 WAITING 中 16 个非玩家实体签名（类型、毫米位置、命令标签、自定义名、静音、无敌、隐身）。首局正常失败结算回到 WAITING 后：方块 `PL_WORLD_RESET_WAITING_BLOCKS_EQUAL 16515072`、方块实体 `...BLOCK_ENTITIES_EQUAL 3104`、实体 `...ENTITIES_EQUAL 16`，零差异；仅 End Gateway 随正常世界时间变化的 `Age` 不纳入 NBT 等价比较。
- 同一实服核弹对象启动、停止后 warningBlocks 实测 `5 -> 1000000000 -> 5`。发现的硬编码归零问题已修正，并有独立租约测试覆盖配置值为零／非零、重复恢复和第二轮重新捕获。
- 第二局在 R1 冻结波次并清空新生敌人后，再对全部坐标及全部已有方块实体 NBT 扫描：两个也仅两个变化是 (307,92,130)、(308,92,130) 的新局双箱替换候场屏障；两个胸箱左右 BlockState、块实体 NBT 及空 `Items` 均实测通过。
- 独立同进程联机烟测在倒计时污染地图样点、跨 R10 后失败并开第二局，检查全部已识别湖底／地板／窗板／逃亡机关及十处交易交互恢复，见 `connection.log`。另有活动实体清场烟测，但不伪称完整活动实体 NBT 差分。
- 最终全扫描日志：`%TEMP%/zb-pl-wire-qa/reset-expanded-vft8xlou/server.log`；联机日志同目录 `connection.log`。临时审计 Mod 没有进入发布 ZIP。结论限定扫描边界内的方块、持久方块实体 NBT（规范化 Age）及有限的候场实体签名，不扩大为所有实体 NBT或全世界所有区块数据完全一致。
## 2026-12-08 当前最终包的声音与侧栏复验

重新构建的单服务器 ZIP `523ec6a62d4724b1ca070d81b90ecf324c32dd4711df74ce32b6d258f3619a32` 从实际解压目录启动，1.21.8 协议客户端再次打候场练习僵尸：一次爆头为 1 开火声+1 命中声（1.5），一次身体命中为 1+1（命中声 pitch=2），一次空枪仅 1 开火声。随后同一包执行 `/start` 与 `/gold 12345`：最终侧栏的玩家名和分隔符 white、余额 gold。服务随后正常保存停机；结构化结果在 `%TEMP%/zb-pl-wire-qa/standalone-current-feedback-z3jv4r4r/feedback.json`，服务器启动／关闭记录在同目录 `server.log`。

## 2026-12-08 候场枪声机制与公共命中路由复核

旧服 `data/weapon/function/range/gun/gun/practicegun/summon.mcfunction` 第 8 行的 `entity.iron_golem.hurt` 位于扣弹后、枪弹生成前，是发射声；被命中实体进入 `data/weapon/function/range/gun/damage/damage.mcfunction` 后，第 21 行执行 `damage/player.mcfunction`，才向射手播放 `entity.arrow.hit_player`。后者在暴击时音高 1.5、普通命中时音高 2。它先于 `damage.mcfunction` 中排除 `nogold` 目标的金币调用，因此不应与金币奖励同条件；练习靶无金币也必须有有效命中提示。

Java 曾把 `CombatFeedback.gunHit()` 放在 `GunModule.recordCombatHit()` 中；该接口承担命中／爆头统计，训练靶回调不记准确率，因而统计接口并非正确音效入口。原服公共 `damage/damage.mcfunction` 先处理四类特殊提前返回，再调用 `damage/player.mcfunction`；只有公共伤害路由播放箭矢命中确认声。Java 初次移植把声音无条件放在 `deliver()` 回调前，虽未给训练靶加特例，但会让恶魂追击、司令塔护罩傀儡和未解锁使徒也听到本应由专用分支绕过的确认声。现改为 `GunModule.HitFeedbackRoute`：普通受管目标默认 `COMMON_DAMAGE`；中和恶魂登记 `SPECIAL_DAMAGE`，司令塔傀儡随护罩状态切换，灰烬使徒在解锁后切回公共路由；`RampartShields` 仍由独立屏障路由处理。确认声仍与 `recordCombatHit()` 统计及金币奖励分离，练习靶继承普通公共路由，无枪种或靶子特判。

旧发布包 `523ec6a62d4724b1ca070d81b90ecf324c32dd4711df74ce32b6d258f3619a32` 的封包记录仍证明训练靶收到一条独立 `entity.arrow.hit_player`、空枪不收到该事件；但它使用了尚未区分旧服提前返回分支的实现，不能作为当前路由构建的完整验收。路由修订后的最新包需要重跑训练靶命中／空枪以及可复现的特殊分支对照；此项目前未完成。旧记录：`%TEMP%/zb-pl-wire-qa/release-feedback-central-8wwflubp/mechanism-wire-20261208.log`。

## 2026-12-08 灰烬使徒锁定／解锁命中路由封包复验

Java 21 / 1.21.8 隔离服加载当前生产 `zombies-pl.jar`（SHA-256 `BA74560B5C0469642DA0AAE17CC42A4610FAB93A27C80C163CE4DE72B864E14A`）及一个仅供验证的 remapped sidecar。sidecar 通过 PL 运行时取得真实 `AshApostle` 实例，调用其真实 `land()` 生成带真实目标注册的未解锁使徒，然后对该目标依次调用同一个 `GunModule.hit(player, body, Gun.PISTOL)`：锁定阶段客户端收到 `QA_ROUTE_LOCKED_HIT_DONE` 前箭矢确认声为 0；调用真实 `unlock()` 状态转换后再次命中，客户端在 `QA_ROUTE_UNLOCKED_HIT_DONE` 前收到且只收到 1 个 `entity.arrow.hit_player`。因此此专项直接验证 `HitFeedbackRoute` 在 `AshApostle` 状态变更、公共命中分派及服务端音效包上的结果；测试命中入口是 Java `GunModule.hit()`，不是原生右键弹道，不能扩大为真实玩家枪械操作回归。测试 sidecar 不在正式 ZIP。记录：[协议结果](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/hit-feedback-route-20261208/special-route-result.json>) · [服务日志](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/hit-feedback-route-20261208/special-route.stdout.log>)。司令塔护罩傀儡的动态切换、中和恶魂路由和城池屏障独立路由尚未逐目标做封包测试。

## 2026-12-08 路由修订构建的候场练习靶封包复验

在旧验收服务目录的隔离副本中仅替换最新 PL 与 lib 构建，Java 21 启动 1.21.8 服务；正式模板和发行 ZIP 未改。1.21.8 客户端命中地图原候场靶：爆头 2 次各收 `entity.iron_golem.hurt` 1 次（既有开火声）与 `entity.arrow.hit_player` 1 次、pitch 1.5；身体命中 2 次各收到开火声 1 次与命中确认 1 次、pitch 2；向空处开火 2 次各只有开火声，确认声 0。实体检查确认连接后实际加载了原位置的僵尸训练靶。隔离服务通过 RCON 正常停机并保存世界。

机器记录：`%TEMP%/zb-pl-wire-qa/hit-feedback-route-20261208/feedback-current.json`；服务日志：`%TEMP%/zb-pl-wire-qa/hit-feedback-route-20261208/server.stdout.log`。此证据针对本次编译 JAR 的正常训练靶公共路由，不验证玩家声卡听感。真实锁定／解锁使徒的协议级公共路由结果见上节；司令塔护罩傀儡、中和恶魂和屏障仍未逐路由做封包验证。生产 ZIP 需在全目标完成后重打并复验。

### 2026-12-08 实际 >1,024 属性与客户端依赖边界复验

旧的「R1-R20 生命配方旧版本基线复核」描述了修复前包含 `bodyScale` 的实现，不能证明本次真实属性扩展。当前 PL 已删除 `bodyScale`、`ScaledMobHealth` 及伤害回调倍率：波次实体直接使用 `MAX_HEALTH=MobSpec.health/10`、`ATTACK_DAMAGE=MobSpec.attack`；普通扣血、当前生命和地图血量池同步都按实际绝对值处理。

Lobby 和 PL 共用依赖装在 `zombies-lib` 服务端边界：AttributeFix 21.8.2 与 Prickle 21.8.2 作为服务端 Mod 部署，`config/attributefix/minecraft/max_health.json` 与 `attack_damage.json` 把 `modify_range` 设为 true、最大值设为 1,000,000；大厅部署、PL 模板、已有房间同步和独立包均覆盖这些配置。Fabric 启动日志确认两个 Minecraft 属性上限被扩展。RCON 将真实僵尸的 max health 与 attack damage 各设为 5,000 并读回 5,000；Health NBT 初值 5,000，经 1,500 的 mob-attack 伤害请求后读回 3,524（实际扣除 1,476，超过原 1,024 上限）。结果来自服务器实体属性和 Health NBT，不是比例缩放或浮字。[结构化记录](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/attribute-fix-server-only-verification-20261208.json>)。

**客户端结论按用途区分：**游戏逻辑、服务端伤害、进入房间和接收／显示超过 1,024 的当前生命均不要求玩家安装 AttributeFix/Prickle。真实 1.21.8 客户端仅有 Fabric API、NEAT、QA 探针（无 AttributeFix/Prickle）已加入并收到 `max_health base=5000`，客户端当前 Health 也读到 `5000`，与玩家实际看到大于 1,024 的血量一致。未扩展客户端本地 vanilla `getMaxHealth()` 仍返回 effective `1024`；这可能影响依赖本地最大生命计算的特定 HUD 比例，但不把当前生命值限制到 1,024，也不是客户端依赖。

本次试验记录先于最终发布。后续使用原版 `MobEntity.tryAttack()` 测试 5,000 点攻击伤害，并用实际客户端复验 NEAT 绘制，见最终发布复验。随后针对当前 PL JAR SHA-256 `8eff7bc37712da27ef89e6dd95d0b40d86865ebc2b382c5d78ff00cfa1ec1a7b` 重跑健康基线：在 1.21.8 / Java 21 隔离服务中，将当前构建的 PL 与 lib JAR 覆盖到隔离解压目录，并加载 AttributeFix 范围配置；QA sidecar 实际调用当前 `CombatMobs.spawn()`，44 个活跃 MobSpec ID 的 297 组 `stats.health`（原函数分值）与归档旧函数逐条相同，0 差异。此 fixture 核对的是游戏逻辑生命分值，不将其误记为每只实体 MAX_HEALTH 属性读回。R10 自定义 ChaosGolem 已由单独动态 spawn fixture 验证；44 ID/297 样本清单仍仅覆盖 MobSpec。详细结果：[当前样本摘要](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/health-baseline-current-attribute-fix-summary-20261208.json>) · [逐样本原始记录](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/health-baseline-current-attribute-fix-rerun-20261208.json>) · [逐样本机器断言](</C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/health-baseline-current-attribute-fix-verification-20261208.json>)。



## 2026-12-08 客户端无需安装属性扩展及特殊血池同步

- 在服务器端实测高血量实体的最大属性、真实受击及实体血量同步：Java 21 / Minecraft 1.21.8 隔离服加载 AttributeFix，启动日志确认 `max_health` 上限 1,000,000。当前 `CombatMobs.spawn()` 生成 `chaos/ultimate_chaos_zombie/0spawn` 后，真实活实体 `MAX_HEALTH/Health=3000/3000`，逻辑分值 30,000 十分之一 HP；经已登记 `GunModule.hit()` 及 10,000-tenths Skill 命中后，实体当前生命与逻辑池同步为 2300 HP（23,000 十分之一 HP），最大值保持 3,000。另动态对照 R10 `chaos/chaos_golem/0portal`：旧函数 zombie/slime 记分均为 3,200；Java 当前 slime hull 真实最大／当前生命为 320/320 HP，符合旧十分之一单位。R10 使用测试 wrapper 省略无关 animated_java 模型召唤，故仅验血量、不验画面。核子苦力怕亦按该真实枪击入口由 `3000/3000` 降至 `2000/3000`，确认 `NuclearCreeperBody` 的自有 `BossHealth` 扣除同步给实体；详细读回在 `nuclear-creeper-health-current-verification-20261208.json`。 记录：`%TEMP%/zb-pl-wire-qa/health-max-damage-current-verification-20261208.json`、`health-max-damage-current-20261208.json`、`r10-chaos-golem-current-verification-20261208.json`。

- AttributeFix/Prickle 是 `zombies-lib` 申明并部署的服务端运行依赖，不要求远程玩家客户端安装。1.21.8 未安装 AttributeFix/Prickle 的原版客户端已成功进入该服务并收到实体 `max_health base=5000`；客户端记录到当前生命 `5000`，与玩家观察到无需客户端 Mod 也能看到超过 1,024 的当前血量一致。客户端本地 effective `getMaxHealth()` 仍可能是 1,024；这只代表最大值／比例分母的本地计算差异，不是进入、伤害结算或显示大于 1,024 当前生命的前置条件。专项原始记录：`%TEMP%/zb-pl-wire-qa/attribute-fix-server-only-verification-20261208.json`。
- 审计自有血池时发现 `NuclearCreeperBody` 初始 Creeper 属性已按 `MobSpec` 设定，但其后枪击和爆炸走独立 `BossHealth`，此前未把扣血同步回 Creeper 实体，NEAT 等读取实体属性的显示可能停留在满血。本次在初始化、枪击 `hit()` 和爆炸 `loseHealth()` 后通过共用 `MobHealthView.sync()` 同步真实最大及当前生命；未改金钱、受击音效、核爆倒计时或伤害规则。
- 2026-12-08 使用 Java 21 执行 `gradle --offline -p Mods/Zombies build`：lib、Lobby、PL、翻译校验和所有 Gradle 检查通过，179 项测试、0 失败。当前 PL 构建 SHA-256：`8EFF7BC37712DA27EF89E6DD95D0B40D86865EBC2B382C5D78FF00CFA1EC1A7B`。这条记录对应前一版属性修改。核子苦力怕及 NEAT 的最终包结果见下一节。

## 2026-12-08 最终发布复验

正式包中 PL JAR SHA-256 `1add5db0d5b9750d0833778cfa42f82ca770901a8f5a3e1be752390f6caa1e66`。与前一次属性专项相比，变动的生产类为 `MobHealthView`、`NuclearCreeperBody` 和 `OriginEncounter`。`MobHealthView.sync()` 将生命十分值换算成单位绝对值。核子苦力怕在枪击与爆炸扣血后都同步，起源先完成阶段锁血再同步。最终四客户端同局 R1→R70 验证了两次原生血量锁定 6,750 和 2,250，以及 SQLite 中一条胜利和四条参战记录。该回归使用 183 TPS，辅助操作覆盖站位、清怪、解谜和血线。[整局及 R31 五帧记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/current-r1-r70-hpil_m09/full-current.log>)

- 隔离测试通过正式 JAR 的 `CombatMobs.spawn()` 调用 44 个 R1–R20 活跃 `MobSpec`，每次出生读真实 `getMaxHealth()` 和 `getHealth()`，共 297 对均等于原函数最终血量分数除以十。R10 的独立魔像血量另有旧函数 3,200 对 Java 320 HP 的出生试验。生命不是根据候场抗性或攻击乘数放大。专项还调用原版近战入口 `tryAttack()`，测试设置僵尸攻击力为 5,000，目标 9,000 生命直接降至 4,000。[基线断言](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/r1-r20-attributes-7h1rifyn/verification.json>) · [近战与特殊命中](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/routes-_trz25wt/result.json>)
- 真实 1.21.8 客户端加载 NEAT 和记录探针，客户端未装 AttributeFix／Prickle。普通岩浆怪 120、烈焰人 200、两名 R30 守卫者各 10,000、巨型岩浆怪 1,200，以及核子苦力怕和终极紊乱僵尸受击前后的 3,000→2,000 都进入了 NEAT 绘制。其本地 `getMaxHealth()` 在高血量时仍返回 1,024，所以依赖该读数的 NEAT 百分比和最大值会受影响。服务端按原生完整生命和攻击运行。[绘制记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/visual-t7wehv1r/result.json>) · [岩浆怪实拍](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/visual-t7wehv1r/client/screenshots/magma_cube-73-1200.0.png>) · [守卫者实拍](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/visual-t7wehv1r/client/screenshots/guardian-69-10000.0.png>)
- 练习枪的正式包右键命中与金币分开确认。爆头确认音高 1.5，普通确认音高 2，空枪只播放原铁傀儡开火音。灰烬使徒解锁与司令塔解除傀儡护罩后才发送公共确认，中和恶魂保留专用反馈。这三组通过 Java 的正式目标命中入口触发，城池盾则实际用右键射中，收到玻璃破碎声且没有公共确认。实际侧栏余额 `12,345` 色值是 `gold`。[练习靶和侧栏封包](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/feedback-ya3uzoph/checks.log>) · [特殊命中结果](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/routes-_trz25wt/result.json>)
- 商店、套装和救援各自从独立包临时部署。连续买护甲、Perk 的小交互、双箱两侧、玻璃罐放置、柜内与随身枪满弹、随机蓝图还原全部通过。真实运行的救援链覆盖双键开始、潜行覆盖和全员倒地正救援的人，之后也能结算并重开。原波次保留双倍金币 1/3。`LuckyPrizes.Prize.itemModel()` 复用发到手里的枪械型号；原服 `season_winter0` 的 `iron_pickaxe` 和 `season_spring0` 的 `netherite_pickaxe` 与当前 `guns.json` 对应。最终资源包内 Function／悖论动画图及帧表与原服 `world/resources.zip` 逐字节相同。[商店与补弹](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) · [倒地及救援](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/rescue-_9z63wxu/checks.log>) · [资源明细](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-release-verification.json>)
- R30、R40、R70 的参战和旁观都收到曲名、金色作者 `Li_Him` 及各自前奏。倍率面板实际点到 99/100，非 100/100 房与管理员命令房均广播并拦截写库。最后一名玩家离开会完成败局，重进获取候场练习枪。[音乐曲目](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/music-og5zfoyp/checks.log>) · [排除成绩](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/eligibility-oczd4vjf/checks.log>) · [最后退出及返回](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/departures-o7j7y85c/checks.log>)
- 同一进程两局的方块、方块实体和候场实体扫描使用本版 ZIP，首局归候场时对齐初始导入范围。第二局 R1 的差异为新装的两格空幸运箱。原地图区块、地图实体核对范围和 SHA-256 见 [验收清单](ACCEPTANCE.md)。[地图复位](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/reset-expanded-bje8skh4/server.log>)

