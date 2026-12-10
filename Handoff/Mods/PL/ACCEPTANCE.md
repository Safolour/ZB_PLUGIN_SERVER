# PL 交付验收清单

本文保留原地图 31 项和历次追加要求；先看最近一次的交付验收，历史通过项不自动计入当前包。当局结果、正式房结算以及追加的客户端专项分别记在表内。每项证据注明对应构建、玩法入口和测试所用的辅助操作。

## 2026-12-10 R40 P5 停火与中转房单人追逐修正

**当前交付：** [GitHub Release](https://github.com/Safolour/ZB_PLUGIN_SERVER/releases/tag/pl-standalone-2026.12.10) · `Server/PL/PL-standalone.zip`，29,883,637 字节，SHA-256 `A430EDB22126BB591930780DC305296DB44CB477750706367070BD064B603F95`。Minecraft Java 1.21.8 单服模板不变，包含更新后的玩法 JAR 与按现有资源源生成的 `resources.zip`。

| 专项 | 验证结果与范围 |
| --- | --- |
| R40 P5 中和恶魂 | 进入 `ESCAPE` 阶段即清除蓄力和所有在途闪光弹，并阻止后续发射；恶魂仍可作为追逐实体受击、减速和造成灼热领域伤害。P2、P3 与巡逻发射路径保留。通过源码编译与构建校验；本轮未做无辅助多人客户端的 R40 P5 完整实战复验。 |
| 中转房与下一房 | 以当前存活冒险参战者计数，倒地者不计；人数 ≤1 时，仅在 1a／1b 或 4a／4b 门实际开放后合并对应房间，沿用 0.3 blocks/s（20 TPS 下 0.015 格／tick）的单人基础速度。关门、非对应房及多人场景保留原判定。`EscapeRoomsTest` 覆盖出口映射、门状态、人数边界与旧加速策略。 |
| 构建与资源 | `gradle --offline -p Mods/Zombies check packageStandalonePl` 通过；188 项 Java 测试（lib 18、大厅 7、PL 163），0 失败、0 跳过。资源包源无变化，因此未另行发布资源包；独立服 ZIP 按现有资源源打包。未声称逐条客户端渲染或实战验收。 |

## 2026-12-09 旧录像警告与独立服进服资源包

**当前交付：** [GitHub Release](https://github.com/Safolour/ZB_PLUGIN_SERVER/releases/tag/pl-standalone-2026.12.09) · 本地 `Server/PL/PL-standalone.zip`，29,882,322 字节，SHA-256 `f296d3ec23c865e6bc6e053e61745a0f85b4d200a53351a8ea9df23418cb5444`。Java 21 启动 `server.jar`；Minecraft Java 1.21.8 直连时确认下载，不另开端口、不手装资源包。保留默认作弊、不计成绩、无限候场、上限 2114 人和普通权限 `/start`。原地图、游戏 JAR、属性配置与正版认证设置和上一包逐字节一致。本轮未停服，也未替换本机的运行服资源包。

| 专项 | 证据与范围 |
| --- | --- |
| 旧录像原文 | [2026_10_06_11_48_36.mcpr](<D:/FZB PL Revive/参考资源/Replay Mod资源/Replay_dx/replay_recordings_1/2026_10_06_11_48_36.mcpr>) 的 `00:16:50.603` 和 `00:18:53.905` 都录有聊天键 `zb.zombie.dropship.tellraw.0`；录制开场的 `replay://0` 对应同一录像内的资源包 SHA-1 `587ac118eed37fc3f4973d92ce51b3f203bcacea`。按该包逐字恢复中英文、两处换行与颜色。中文末句「超级大炸弹将会对你造成百分比伤害！」，末句的「百分比伤害」黄色粗体；现存原服的 `60%%` 长句不是录像原文。只改资源包这一键的中英文，不改伤害。[录像数据及翻译对照](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-dropship-replay-20261209/replay-evidence.json>) |
| 进服下载 | 从最终 ZIP 解压启动，测试客户端预装资源包目录为空，未装 Polymer。1.21.8 客户端从同一游戏端口下载，下载文件与服务端 `polymer/resource_pack.zip` 完全一致。391 项原始资源中 385 项同字节，6 个 JSON 仅重新排版、解析内容相同。R24 真实警告复验了三行、原文及黄色粗体。[客户端截图](<D:/ZB_PL_QA_20261209/autohost-485cft81/client/screenshots/mega-tnt.png>) · [最终 ZIP 与下载校验](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-dropship-replay-20261209/release-verification.json>) |
| 构建与边界 | `check packageStandalonePl` 通过，184 项 Java 测试结果无失败或跳过。`verifyStandalonePackHosting` 校验第三方 JAR SHA-512 和两份下发配置。Polymer 只随独立服发放，不改大厅和受管理 PL 的部署路径。直连验证为本机 IPv4；使用仅转发游戏协议的代理时需另外保证客户端可访问资源包 HTTP 地址。这次没有重跑 R1–R70。[构建记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-dropship-replay-20261209/standalone-autohost-build.log>) |

## 2026-12-09 本轮追加问题验收与交付

**上轮交付（历史）：** `PL-standalone.zip`，Java 21，Minecraft Java 1.21.8，原 PL 地图。SHA-256 `be513a0c53724f7c0e68355b555902e504afa7ec958da1e26320c34a5ccfe9d4`，与隔离环境受测 ZIP 字节一致。`deployPl` 已更新建房模板，模板的自研 JAR、地图、资源包和属性配置均与包内逐个比对。独立包默认作弊、无限候场、不计成绩、人数上限 2114，普通权限 `/start` 开局；默认仍启用正版认证。[候场联机](<D:/ZB_PL_QA_20261209/manual-lhbmhpjd/checks.log>)实等 2,500 刻再开局，旁观直接加入。[构建记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-issue-audit-20261209/build-final.log>)：184 项通过（lib 18、大厅 7、PL 159），没有跳过或失败。构建验证 316 对本地化占位符键和所有已登记静态键／动态前缀，不等于逐条人工打开游戏截图比色。

| 本轮问题 | 验证结果与范围 |
| --- | --- |
| 大厅只留 PL 并居中 | 实际打开三行 27 格目录，唯一可选图是索引 13（第二行第五格），点击进入房间列表。个人统计等原入口仍在。[实点大厅 NPC 进入目录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-issue-audit-20261209/network-zk9twc15/catalog.json>) |
| `/menu`、武器页及 `/gold` | 用原翻译键和独立聊天行恢复七页及可点击选项；删除「从回合开始」，只用 `/round` 跳关。普通枪、强化阶、四季、铜枪、函数阈值及现役悖论走相应发放入口；没有接入奇点。`/gold` 调用 `CombatFeedback.showReward()` 显示原 `+金币`，不另发聊天回执。菜单链接、发放和蓝图实射／套装往返实测；没有把每一把新补武器都列为逐发实射。[菜单、门户及普通怪联机](<D:/ZB_PL_QA_20261209/issues-vxnv2ih2/checks.log>) · [购甲、Perk、蓝图与补给联机](<D:/ZB_PL_QA_20261209/commerce-md6rfrm5/checks.log>) · [悖论与普通创造物品](<D:/ZB_PL_QA_20261209/paradox-5ja__naq/checks.log>) |
| `/round` 与整局复位分离 | R9 关门；直跳 R50 门已全开，怪从 Z=127.5 穿到 Z>131；R10 开完再跳 R50 不插回门板，修改过的窗板不被复位。按目标回合初始化地板和温度，清旧波次、技能、掉落，不重置钱包、装备、窗口或有效增益。R31 五帧按 0/20/40/60/80 刻比块状态；R40 检查开场、中和、逃亡层，跳 R41 回主厅关核心门；R70 东侧跳回 R9，玩家和商店移回 48 格。[菜单、门户及普通怪联机](<D:/ZB_PL_QA_20261209/issues-vxnv2ih2/checks.log>) · [四人 R1–R70](<D:/ZB_PL_QA_20261209/current-r1-r70-g4s0hbxc/full-current.log>) · [特殊战场跳关](<D:/ZB_PL_QA_20261209/transition-pwt8k0wu/checks.log>) |
| 旧怪死亡演出 | 普通怪在跳关后先收到死亡状态并约 1 秒后移除。爆炸恶魂仍发双雷、末地烛和爆炸；混沌魔像和拉姆达自然击杀保留计数直到第 42 刻，手动跳关则先解除旧回合计数、演出播完再移除，不算新回合敌人。[菜单、门户及普通怪联机](<D:/ZB_PL_QA_20261209/issues-vxnv2ih2/checks.log>) · [特殊战场跳关](<D:/ZB_PL_QA_20261209/transition-pwt8k0wu/checks.log>) |
| 地板粒子、音效和效果 | 对照绯红、诡异、灰烬、灵魂及 R40 的触发窗口、地面／四角取样、承伤、怪物力量／速度、粒子档位；全量档捕获 32 个方向，简化档保留 R40 小火圈和白灰烬。玩家异常效果和场地原声继续由公共地板／伤害入口提供。[地板、掉落与 Function](<D:/ZB_PL_QA_20261209/feel-n4lktxl1/result.json>) |
| 原版 F3+F4 | 无 AttributeFix／Prickle 的实际 1.21.8 客户端进入作弊候场，收到 level 2 而非 level 3/4；测试仅模拟按键，正常打开原版切换页，松开 F3 后切到创造。[客户端记录](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/result.json>) · [F3+F4 截图](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/client/screenshots/f3-f4.png>) · [Perk 机瞄准](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/client/screenshots/perk-aim.png>) |
| 护甲价格、侧栏金币和字体 | 联机核对护甲价格 500、1,000、2,500 为金色、非斜体；实际连续购买保留页面，扣款后侧栏余额 7,000 是金色，玩家名和分隔符仍白色。使用原翻译键与千位分隔。[购甲、Perk、蓝图与补给联机](<D:/ZB_PL_QA_20261209/commerce-md6rfrm5/checks.log>)；侧栏相关组件另有 `MatchSidebarTest`。 |
| 创造模式防丢枪 | 验证 Q、Ctrl+Q、创造物品栏丢枪不生成物品且枪仍在；Q 的技能入口保留，普通钻石可正常丢弃。悖论射击标记、F 收纳、Q 进出原梦境都联机通过。[菜单、门户及普通怪联机](<D:/ZB_PL_QA_20261209/issues-vxnv2ih2/checks.log>) · [悖论与普通创造物品](<D:/ZB_PL_QA_20261209/paradox-5ja__naq/checks.log>) |
| Function 动作栏 | 实际 Q 测试：199 不能放，阈值 200／201 可开始但不显示满充能的 Q 文案，1000 才显示；切枪取消保留充能，201 完成释放后剩 1。[地板、掉落与 Function](<D:/ZB_PL_QA_20261209/feel-n4lktxl1/result.json>) |
| Perk 机交互位置 | 沿护甲机的小交互框偏移，点位 `(311.3625,93,144.5)`；真客户端准星命中、右键开菜单，联机购买生效。第二局只重建一份交互。[客户端记录](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/result.json>) · [F3+F4 截图](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/client/screenshots/f3-f4.png>) · [Perk 机瞄准](<D:/ZB_PL_QA_20261209/client-ui-izsydse3/client/screenshots/perk-aim.png>) · [购甲、Perk、蓝图与补给联机](<D:/ZB_PL_QA_20261209/commerce-md6rfrm5/checks.log>) · [同进程两局复位](<D:/ZB_PL_QA_20261209/reset-expanded-n7751qxf/connection.log>) |
| 增益掉落归位 | 保持原门、窗口和垂直搜索规则；门标记 7 格内前移 6 格，向下找地面，窗口中的掉落挪到窗口内侧。联机检查门／窗口／正上方高处／不在门标记范围的四类位置；不增加全地图吸附。[地板、掉落与 Function](<D:/ZB_PL_QA_20261209/feel-n4lktxl1/result.json>) |
| 开局不计分文本与优先级 | 候场不播不计分提示，直接旁观只有旁观提示。开局先发原抗性／伤害，再取一个理由：作弊 > 非 100/100 > 正式局首次高级指令。作弊「由于本局启用了管理员权限，成绩不计入统计。」；非标倍率用原键「本局游戏将不计入胜场与通关时间！」；高级指令「由于本局使用了高级指令，成绩不计入统计。」。两种普通房不计分原因实际败局均无 SQL 新行，组合优先级有单测。[资格联机](<D:/ZB_PL_QA_20261209/eligibility-b65knr3i/checks.log>) · [菜单、门户及普通怪联机](<D:/ZB_PL_QA_20261209/issues-vxnv2ih2/checks.log>) · [候场联机](<D:/ZB_PL_QA_20261209/manual-lhbmhpjd/checks.log>) |
| 截图中的超级大炸弹警告 | 上轮错用了现存旧服资源包，不能证明录像中的原文。改以[本页旧录像证据](#2026-12-09-旧录像警告与独立服进服资源包)为准。 |
| 承伤与频次 | 使用原版受击窗口给出的伤害差额，再按原整数步骤结算装备、格挡、Perk、倍率、金血和红血。延迟技能在提交时取 HurtTime，同值／低值仅刷新计时，不抢最高值来源。原服隔离副本与 Java 同输入输出：普通伤害红血 20→11→10→8，护甲＋格挡＋倍率场景 19.1，6 点打 3.5 金血后红血 17.5，立即／延迟技能分别于预期时点到 14。是对共用机制和采样分支验收，不把该样本当作所有敌人每招逐帧录像。[原服／Java 同输入对照](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-issue-audit-20261209/damage-ab-q27lwnz7/result.json>) |
| 客户端属性依赖 | AttributeFix／Prickle 只装服务端，由 `zombies-lib` 统一声明，生命、攻击属性配置上限 1,000,000。没装这两个 Mod 的 1.21.8 客户端能加入，收到 5,000 最大生命属性基值及真实当前生命；未扩展客户端的本地最大值仍可能为 1,024，NEAT 条长／比例可能偏差，并不影响服务器结算。最多是客户端显示选择，不是玩家安装要求。[无客户端属性前置的验证](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/attribute-fix-server-only-verification-20261208.json>) |
| 最终候选整体回归 | 四客户端从 R1 逐回合推进至 R70，写入一局胜利和四条参战记录。整局用加速和测试辅助，并非无辅助常速通关。两局复位扫描导入区 16,515,072 个方块、3,104 个持久方块实体及候场 16 个实体签名；第二局预期差异只含新建的两个空幸运箱，小范围正常 `Age` 变化例外。[四人 R1–R70](<D:/ZB_PL_QA_20261209/current-r1-r70-g4s0hbxc/full-current.log>) · [同进程两局复位](<D:/ZB_PL_QA_20261209/reset-expanded-n7751qxf/connection.log>) |

证据分层：整局、两局复位、首领退场、悖论及无限候场直接在最终 ZIP 上复验。客户端画面、地板、交易、跳关常规路径和资格专测使用 `48ba2f25…`；归档比较确认最终包只变 `CombatMobs.class`、`ChaosGolem.class`、`LamdaBoss.class`，变动另由最终包专项复验。大厅居中和承伤原服对照使用更早候选，是各自对应入口的专项记录。联机测试场景仅在本机隔离运行；测试探针不进发布包。未重启已有服务进程，已在运行的实例不视为即时升级。

## 用户追加范围逐项状态（2026-12-08 历史）

与下方原地图 31 项并行维护。此表只汇总追加要求的当前证据和明确限制；“通过”不把辅助过关扩大成无辅助实战，“部分”不算整体目标已完成。

| # | 追加要求 | 当前状态 | 证据／范围限制 |
| --- | --- | --- | --- |
| 01 | Zombies 多 Mod、共享／专属边界、Lobby 根 SQL | 通过 | 根工程编译 lib、Lobby、PL，两个业务 Mod 依赖 lib。实际普通房结算写入 Lobby 根目录的 `data/zombies/players.sqlite3`。[架构](../Zombies/README.md) · [双服复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 02 | 正式局高级指令广播且不记成绩 | 通过 | 普通玩家以 `/start` 开 100/100 房，管理员执行 `/time query day` 后两人收到高级指令提示。最终败局无 SQL 新记录。[计分资格复验](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/eligibility-oczd4vjf/checks.log>) |
| 03 | 倍率面板位置、开局提示及非 100/100 不计分 | 通过 | 面板在训练靶后，现版实点抗性减号到 99/100；两名玩家收到倍率和不计分提示，结算无 SQL 新记录。[面板位置、颜色及音效对照](PARITY.md#独立服候场倍率面板与成绩提示) · [计分资格复验](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/eligibility-oczd4vjf/checks.log>) |
| 04 | 作弊房可选、全员获管理员权限、禁止成绩、人数不限 | 通过 | 实际创建作弊房，容量字段为 2,147,483,647。两位客户端均有 level 2 游戏权限并收到「启用管理员权限，无法计入成绩。」候选独立包固定上限 2114，作弊败局零成绩行。[双服权限](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) · [交易及补给](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) |
| 05 | 大厅复制、房号栈、PL 进程启动与转服 | 通过 | 通过大厅选图界面创建普通及作弊 PL 房，原地图复制后发出原版转服包并实登。编号栈、并发及复用由 `InstanceRegistryTest` 验证。[双服复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 06 | 大厅聊天栏建房阶段进度 | 通过 | 聊天栏先收到复制，随后收到附 `PL #1` 的启动提示，最后收到转服。[进度封包](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/network-8wq9nur1/creation.json>) |
| 07 | 大厅指定容器文案非斜体 | 通过（实现与单测） | `GameMenuModule` 对物品名称和 Lore 调用 `LobbyTextStyle.upright()`，`LobbyTextStyleTest` 断言 `italic=false` 并保留翻译内容。[代码入口](../Lobby/FILES.md) |
| 08 | `/round`、`/gold`、`/menu`、`/kit`、普通权限 `/start` | 通过 | 普通房可手动启动，两类权限在命令树中核对。局内执行了跳回合、加金币、菜单发放、套装保存／列表／改名／载入／删除，含真实随机蓝图。[交易及补给](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) · [命令树](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 09 | 跨服 Tab、聊天、彩色前缀、回复空格和 `(#nnn)name` | 通过（单机部署） | Lobby 和 PL 双向验证在线条目及消息，`(#1)`、`(#2)`、`#12ABCD` 和回复前导空格封包与现有格式对应。[双服复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 10 | 停止原版背景音乐、禁用成就 | 通过 | 现版大厅发 65 个静音群系并停止 MUSIC；切换「正常」「环绕」并重新登录保持静音。大厅和 PL 的原版成就授予均被拦截，地图曲目照常播。[双服复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 11 | 离场判死亡、重连按规则返场 | 通过 | 普通房离场后重进先旁观，下一回合返场。最后一名参战者离开时结算失败，结束后重进获得候场练习枪。大厅正式败局两位参战者各写一次死亡。[空场败局和重进](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/departures-o7j7y85c/checks.log>) · [大厅数据库](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 12 | 隐藏怪物名，服务端保留原名称和状态 | 通过 | 普通怪及受管目标通过 `ActorVisibility` 保留名称供服务端选择。现版联机断言无原生头顶名字，带隐身的受击体沿用地图各自规则。[独立房验证](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/manual-2tfe145q/checks.log>) |
| 13 | R1–R20 敌人生命回到原服倍率基线 | 通过 | 发布 JAR 创建的 44 个活跃 `MobSpec` ID、297 组实体最大／当前血量逐一与原函数十分值匹配，最高 3,000 HP。R10 魔像另有原函数 3,200 分值和 Java 320 HP 的出生记录。[297 组对照](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/r1-r20-attributes-7h1rifyn/verification.json>) · [R10 专项](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r10-chaos-golem-current-verification-20261208.json>) |
| 14 | 双语占位符与直接文案引用 | 通过（构建校验） | 校验双语键 1,903＋396、占位键对 317、Java 直接引用 317 和动态前缀 38。电击棒的参数跨行位置沿用旧服；`zb.shop.tellraw.17` 调用已修正为一个参数。[构建记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-gradle-build.log>) |
| 15 | 计分板金币为金色 | 通过（发布包封包） | 解压包执行 `/gold 12345`，实际侧栏 `12,345` 组件颜色为 `gold`，玩家名字和分隔符为白色。[实射和侧栏封包](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/feedback-ya3uzoph/checks.log>) |
| 16 | 幸运箱为方块、Perk 小交互体、装备可连续购买 | 通过 | 真实两格箱体可从两边付费／领取，拦住旁观和底层容器访问。Perk 小交互可买；同一次打开护甲机窗口连续买皮革、金两档。[交易及补给](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) |
| 17 | 玻璃罐放置声、双倍金币概率、时间前置 | 通过 | 玻璃罐实际发送唱片频道 `entity.player.levelup`，音量 2、音高 2。原函数与 Java 对应为 R1–R40 首波 1/3 双倍，R41 起同概率三倍。局内时间前没有额外空格。[原函数对照](PARITY.md#2026-12-07-地图复位商店与补弹回归) · [交易及补给](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) |
| 18 | 冬季及春季幸运箱枪模型与实发一致 | 通过（资源及调用对照） | `LuckyPrizes.Prize.itemModel()` 对枪械读取实际枪械型号。当前冬季为 `iron_pickaxe`，春季为 `netherite_pickaxe`，与旧服两份 `_get_item/replace/season_*0` 一致。[现役资源对照](PARITY.md#2026-12-08-最终发布复验) |
| 19 | 岩浆怪、烈焰人、R30 首领及高血量目标显示 | 通过（NEAT 绘制，客户端最大值有限制） | 实际 1.21.8 客户端未装 AttributeFix／Prickle，NEAT 绘制普通岩浆怪 120、烈焰人 200、R30 两名守卫者 10,000、巨型岩浆怪 1,200，以及核子苦力怕、终极紊乱僵尸的 3,000→2,000 当前血量。该客户端 `getMaxHealth()` 的计算值仍以 1,024 为上限，NEAT 的最大值或百分比可能偏差。[客户端绘制记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/visual-t7wehv1r/result.json>) |
| 20 | 满弹补给覆盖随身与柜内枪 | 通过 | 拾取弹药满载后随身手枪 300 发，柜中散弹枪取回为 65 发、弹匣 5 发。再次未满存柜，付费团队补弹后取回也为满弹。[交易及补给](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/commerce-4fr49tme/checks.log>) |
| 21 | Function 枪与现役悖论材质 | 通过 | 发布包两枪 `3.png` 和动画 `.mcmeta` 均与旧包逐字节相同。Function 发放和阈值菜单现版通过。悖论有真实右键、F、Q 专项，当前目录只新增现役悖论。[资产清单](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-release-verification.json>) · [悖论记录](PARITY.md#现役悖论) |
| 22 | 击退与击杀表现按原服 | 通过（机制对照） | 持续使用原脚眼方向、推力与抗性。标有 `deathanimation` 的敌人保留自然倒地，按剧本消失的敌人走原清理路径。击退使用移动／推力记录核对。[原服对照](PARITY.md#2026-12-07-首领提示击杀表现和素材复核) |
| 23 | R30、R40、R70 的作者和曲名 | 通过 | 当前包的参战者和旁观者都收到三处曲名、金色 `Li_Him` 和对应前奏。R30、R40 同场还验了原生血量 10,000、5,000。[音乐和属性封包](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/music-og5zfoyp/checks.log>) |
| 24 | R30→R31 地板 | 通过 | 发布包整局复验确认湖底先还原，R31 第 0、20、40、60、80 拍地板与对应原模板一致。[五帧与回合记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/current-r1-r70-hpil_m09/full-current.log>) |
| 25 | 同皮肤睡眠假人、固定视角及新增救援规则 | 通过 | 当前包验证独立假人和睡眠姿势、固定镜头、左右键、潜行覆盖重计时、站起结束潜行救援、救援者倒地持续、全倒不结算与链式救援。纹理签名复制由单测覆盖，实际客户端另拍过同一默认皮肤。[救援协议复验](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/rescue-_9z63wxu/checks.log>) · [皮肤验证](#2026-12-07-后续改动验收) |
| 26 | 大厅选图只留 PL | 通过 | `GameCatalogTest` 检查只提供 `lab`，实际大厅 NPC 打开目录后进入 PL 建房界面。[双服复验](../Lobby/CHILD-SERVERS.md#2026-12-08-最终发布双服复验) |
| 27 | 结算和下一次开局恢复地图 | 通过（同进程两局） | 比较导入地图范围内 16,515,072 个方块、3,104 个持久方块实体及候场 16 个实体签名。首局返回候场均一致，第二局 R1 预期差异为重建的两个空幸运箱。忽略末地折跃门正常增长的 `Age`。[复位记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/reset-expanded-bje8skh4/server.log>) |
| 28 | 候场练习枪命中确认独立于开火及金币 | 通过 | 开火仍播放原铁傀儡声。爆头和身体各有一次公共确认声（1.5、2），空枪没有确认声。原服确认声在 `nogold` 前，Java 在共用命中路由触发。额外检查灰烬使徒、司令塔傀儡、中和恶魂和真实射中的城池盾。[实射和侧栏封包](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/feedback-ya3uzoph/checks.log>) · [特殊命中](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/routes-_trz25wt/result.json>) |
| 29 | Java 21 单服发行包，默认作弊、无限候场 | 通过 | 正式 ZIP 与受验包逐字节相同。空目录联网到 `Done` 并正常关服，包内 `cheats=true`、`manual-start=true`。实等 2,500 拍后仍在候场，普通权限 `/start` 开局。179 项测试全部通过。[交付记录](#2026-12-08-最终发布复验) |
| 30 | 生命与攻击能实际超过 1,024 | 通过（服务端实值） | 服务端两个属性的配置上限均为 1,000,000。原版近战入口攻击属性 5,000，实际扣血 5,000（9,000→4,000）；R70 起源两次锁血同步为 6,750 和 2,250。客户端可直接进服，NEAT 本地最大生命边界见第 19 项。[原生攻击](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/routes-_trz25wt/result.json>) · [R70 锁血记录](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/current-r1-r70-hpil_m09/full-current.log>) |

独立包使用 level 2 游戏管理权限。全程测试的快进与辅助、NEAT 本地最大生命值和地图复位扫描边界见各项证据。

## 完成标准

以 `D:/FZB PL Revive/测试服务器/world` 的 1.21.8 现役地图和随服资源包为基准，从 `function_zombies` 的 `system:tick`、`map:game/start_lab`、PL 波次表、物品获取和玩家交互入口追溯。`animated_java`、`custom_entity` 提供模型与动画，`player_motion` 提供位移参照，`fzb_test` 的加载函数标明测试辅助用途。PL 使用原地图，指定改动按表内相应条目验收。

每项有结果和证据，已复现的问题修正并通过复测后勾完该项。颜色、音量、受众和时序按原表现核对，随机效果对照选取条件和取值范围。发现同一条目内的差异时把复现方式和证据补到这一行。源波次、枪械和共用行为可用完整数据对照加各独立分支实测；常速只从要验证的片段开始，使用 20 TPS 和 0% 外来承伤。追逐终点、核弹等直接淘汰继续按正式规则验证。

交付前核对当前候选的 R1–R70 流程、正式房结算及各个实际玩法分支。用整局回归检查阶段交接。需检验操作手感、运动、声音或画面时，直接进入对应阶段，以 20 TPS 和 0% 外来承伤复核。

## 清单

| # | 验收项 | 状态 | 通过证据或剩余动作 |
| --- | --- | --- | --- |
| 01 | 分服 `PL #n`、编号按栈复用 | 通过 | 栈、并发归还、旧 UUID 与端口冲突有自动化覆盖。[房间接口](INTERFACES.md) · [现有实现](PARITY.md) |
| 02 | 训练、倒计时、直接旁观、重连 | 通过 | 实际射靶开局，旁观只有一条入场提示，参战者退出记死亡，重连等待复活，末位参战者离开后进入败局结算。旁观者换为冒险模式后仍排除在原版选敌、攻击、受伤与追逐判定之外。[等待与返场](PARITY.md#pl-等待练习靶与返场坐标) · [正式房记录](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/PL-17-client.log) |
| 03 | 原版地图与开场、退场复位 | 同进程两局通过 | 用真实 R10 门户和受控方块改动复现跨局残留。检查结算退场、第二局等待及倒计时结束后的湖底、地板、窗口样点、门户、核心主门、支路门、拉杆、塌陷板与双箱状态。详见[地图复位回归](PARITY.md#2026-12-07-地图复位商店与补弹回归)。 |
| 04 | 70 回合的波次、数目和出生点规则 | 通过 | 525 个波次条目、1,360 条投放记录已核对。R32 第 1–6 波按追加要求恢复合计 8 只陨星。普通零数量的特殊分支保留单次投放。[R32 复编校验](PARITY.md#r32-恢复陨星投放) · [现役基线数据核对](/D:/ZB_PL_QA_20261203/r40-warnings-qa/wave-source.json) · [出生点与道具分配](PARITY.md#波次出生点与掉落分配) |
| 05 | 主厅四窗、通行、修窗、金币 | 通过 | 以四窗导航、逐板拆修和维修结算核对碰撞与经济，窗口与传送门掉落使用对应原入口。[四窗](PARITY.md#主厅四窗导航与常速开局) · [修板](PARITY.md#窗户修理与通行) |
| 06 | 倒地、救援、复活、胜败与统计 | 通过 | 模型、倒计时、潜行救援、快速救援、下一回合回场、胜败标题和本地参战记录有专项及整局证据。[救援记录](PARITY.md#验证方式) · [胜败](PARITY.md#胜败标题与回合完成) |
| 07 | 墙购、补弹、护甲、升级与装备呈现 | 通过 | 核对成功与拒绝、槽位和补弹，蓝图与强化读取实际武器数据，交易用真实交互。[主厅交易](PARITY.md#主厅墙购补弹与护甲机) · [升级机](PARITY.md#升级机单次右键反馈) · [装备展示](PARITY.md#装备悬浮说明强化名称与护甲) |
| 08 | 增益购物、设置、掉落与加成拾取 | 通过 | 17 个增益条目共用三个槽位，四项波次掉落按原表。售货机与补买、满槽替换、夜视和粒子设置、加成拾取与钱袋有实测。第 14 项核对战斗特效分支。[增益](PARITY.md#增益物品售货机及技能冷却) · [补买](PARITY.md#r41-三种补买子弹增益与实战) · [掉落](PARITY.md#怪物掉落与加成拾取) |
| 09 | Monhan 的队伍服务、资料与展示柜 | 通过 | 实际右键及聊天按钮覆盖补弹、复活、升温、净化、资料、武器移交、柜内恢复和清空。[交互记录](PARITY.md#验证方式) · [展示柜](PARITY.md#共享武器展示柜与彩虹狙击领取) |
| 10 | 幸运箱、定向、蓝图与四季枪 | 通过 | 五档开放、普通与购物狂潮抽取、奖品过期和领取、定向改选／退款、四季当季抽取与付费强化均有证据。[领取](PARITY.md#幸运箱的领取补弹和动画) · [四季枪](PARITY.md#幸运箱坐标击打棍与四季枪) |
| 11 | 枪械目录、槽位、发射与装填 | 通过 | 72 个静态型号、67 种枪声、56 种弹道按原定义比较。73 个可运行形态含现场蓝图，已有逐件实际右键和物品数据检查。[枪械目录](PARITY.md#枪械旧源目录一致性静态) · [实射与样本](PARITY.md#手枪普通僵尸与直射判定) |
| 12 | Java 命中、爆头、击退、遮挡与命中金币 | 通过 | 直射、半格边界、盾甲、大小目标、首领外壳、穿透及多次命中有专项。[基础直射](PARITY.md#手枪普通僵尸与直射判定) · [特殊目标](PARITY.md#首领和附属目标的枪击与爆头) · [击退](PARITY.md#枪弹和光束的击退) |
| 13 | 回音、两版马格南、灰烬发射器规则 | 通过 | 回音核对首发请求、续射抑制、发射／装填期间忽略及弹量。两版马格南核对原烟雾、命中火花和新增 PIS 粒子，灰烬核对同拍优先扣红血、金血与阈值独立。[回音](PARITY.md#回音首发续射与零拍装填) · [马格南](PARITY.md#2026-年-12-月-5-日-pl-发布回归) · [灰烬](PARITY.md#带护甲目标的枪伤灰烬扣血和中和免疫) |
| 14 | 特殊枪、近战与主动／子弹增益的实战反馈 | 通过 | 复核现役入口的 73 个枪械形态、17 项增益、特殊弹型与近战。两版冲锋枪及其回音的 +50% 基础移速、换枪和倒地清除已实测。[最终专项](PARITY.md#pl-最终专项) |
| 15 | 现役普通敌人与非波次衍生单位 | 通过 | 154 个普通配方及 407 组生成样本对照，六组特殊死亡、蠕虫衍生及外壳原生音效复测通过。[最终专项](PARITY.md#pl-最终专项) · [逐只来源表](/D:/ZB_PL_QA_20261203/r40-warnings-qa/mob-source-map.json) |
| 16 | R10 传送门和魔像 | 通过 | 现役入场坐标、动画、预警、八部件、走路、受击、导弹、两种地波、挥击和死亡均有专项。[开门](PARITY.md#r10-开门与巨人预警定位) · [出场跳跃](PARITY.md#r10-紊乱魔像出场跳跃与落地波) · [步态和结算](PARITY.md#r10-紊乱魔像步态受击与死亡) |
| 17 | R20 终极紊乱僵尸 | 通过 | 开场、投弹、瞬移、三种电击反馈、激光、强力放电和残敌清场有专项；实际射击推过两次血线并进 R21。[开场](PARITY.md#r20-首领开场闪电) · [常速 R20 到 R21](PARITY.md#20-tps-常速分段) |
| 18 | R21–R39 温度、熔岩、运输机、下界敌技 | 通过 | 温度表、净化、恢复限制、原十种元素反应、岩浆移动和烈焰人等独立招式有专项。变体配方在第 15 项一并核对。[温度](PARITY.md#r21-温度提示时序) · [元素](PARITY.md#火元素反应与持续燃烧的声画) · [熔岩和机关](PARITY.md#r30-熔岩海与洞察之眼r40-岩浆与机关) |
| 19 | R30 两名守卫者的独立技能与场地 | 通过 | 对照进场、冲击波、吸引、飞弹、碎片、暮光、月蚀、迷团、双束、护盾、平台和涨退潮。[开场](PARITY.md#r30-熔岩海开幕与双守卫者起手) · [合招](PARITY.md#r30-双守卫者合招) · [退潮](PARITY.md#r30-退潮与融毁守卫者) |
| 20 | R30 守卫者连续战斗的场地与移动 | 通过 | 四人常速从开幕经五场战斗、两次退潮和两次涨潮进入 R31，核对四次升台、两次平台补弹、两名倒地队员的淘汰与复活、岩浆弹出和音乐换段。重叠平台的 172 个方块逐个与原函数对照。落点和画面复用已有原版客户端对照。[常速交接](PARITY.md#r30-常速五场战斗与两次平台补弹) · [原版客户端落点](PARITY.md#r30-r40-与武器时序回归) · [画面对照](PARITY.md#r30-r50-客户端与场地碰撞回归) |
| 21 | R40 P1/P3 进场、换位、火焰、日蚀、圈与耀斑 | 通过 | 出场限定传送门侧，发球为传送门→核心、核心→传送门、中间→中间；已有血线、红蓝圈、日蚀及日蚀预警专项。[站位](PARITY.md#r40-进场换位和护盾返台) · [日蚀和耀斑](PARITY.md#r40-日蚀与太阳耀斑) · [预警复测](PARITY.md#r40-预警与色屏覆盖顺序) |
| 22 | R40 P2/P4 护盾、扫场、援军、两枚炸弹与恶魂开火 | 通过 | 扫场和罩血、闪光弹蓄力与命中、+50% 兵团动画、已落标陨石、两枚炸弹及 P5 交接结算分别有证据。两波援军各自的第一落点生成使徒或司令塔。心灵傀儡带盾入场，司令塔死亡后解除。[护盾阶段](PARITY.md#r40-锁血在途陨石与第二枚炸弹) · [援军](PARITY.md#r40-第四阶段援军与信徒灵魂) · [预警复测](PARITY.md#r40-预警与色屏覆盖顺序) |
| 23 | R40 P1–P4 正常阶段相接的声画与扫场 | 通过 | 四客户端同一局从开幕打到 P5 破门及恶魂续射。对照四轮随机扫场各 51 个落点、日蚀追踪、两枚炸弹及分区提示音。站位和伤害由测试辅助，战斗时钟自然推进。 [连续阶段记录](PARITY.md#r40-常速战斗至核心追逐) |
| 24 | R40 P5 四条路线、终端、障碍与淘汰 | 通过 | 50 台终端、8 处支路拉杆、12 扇实门、两色返回门和四条原版按键路线。23 个发射器各 50 生命且受击体隐身。火焰领主锁血，两只追逐实体均可受击减速，灼热领域持续至房间中央终点。两条追逐分支中央终点共用关闭方块大门斩杀。[四路线](PARITY.md#r40-四条逃亡路线复测) · [最终专项](PARITY.md#pl-最终专项) |
| 25 | R42–R69 特殊单位与地图机关 | 通过 | 三次核弹、观察之眼、拉姆达进场及整套攻击，和后期创造物的独立技能已有对应专项。基础配方见第 15 项。[核弹](PARITY.md#r45r55r65-核弹) · [观察之眼](PARITY.md#r50-观察之眼与-r70-定时摧毁) · [拉姆达](PARITY.md#拉姆达受击血条击杀与死亡) · [创造物](PARITY.md#造物-坍缩与造物-损毁) |
| 26 | R70 起源和泰坦的阶段、基础招式与双向转场 | 通过 | 起源 9,000 生命，五铲、追踪镐、巨剑、激光、冲刺、寂灭及大小雷，泰坦散射、投剑、落雷、近攻和死亡射线有对照。[往返转场](PARITY.md#核心终端与起源转场专项) · [起源五铲、镐、剑](PARITY.md#r70-起源五铲追踪镐和巨剑) · [泰坦和近战](PARITY.md#r70-起源与泰坦近战) |
| 27 | R70 新生、篡改与大雷锁血 | 通过 | P1、P3 每阶段最多各一波，单体 500 生命，召唤接续、治疗、回甲以及击杀掉落有专项。[支援机器人](PARITY.md#r70-支援机器人与大雷血线) |
| 28 | R70 界蚀球录像复刻 | 通过 | 核对慢速 II、暗红发光、脚点上 7 格且前 3 格、两个发球声源、每 10 拍跟球、击破解除缓慢、撞墙、离场和泰坦恢复受击。[实战验证](PARITY.md#r70-界蚀球实战与泰坦冷却) · [画面对照](PARITY.md#r70-血条和场地画面对照) |
| 29 | R70 连续阶段的入场、停顿与胜利画面 | 通过 | 四客户端同局经过两次转场、界蚀球、最终击杀和胜利。中文客户端实拍七帧，三路封包确认黑屏、曲目、胜利声道、标题及结算敌人数。SQLite 写入四名参战者。 [连续转场与胜利](PARITY.md#r70-连续转场与胜利画面) |
| 30 | 现役资源、音乐和原生转场入口 | 通过 | 共用包按需提供原文本键、地图贴图、特殊转场字形。主要场地音乐、重连及旁观接曲，和核弹、红紫返回门的原生表现已有专项；补核中英文直接引用键和六份字体定义。核心倒地聊天及副标题的红色和嵌套占位经联机核对。[音乐](PARITY.md#r30r40-与-r70-音乐) · [全屏转场](PARITY.md#r40-返回门和日蚀的全屏转场) |
| 31 | 发布包从 R1 到 R70 及正式房结算 | 通过 | 发布包的两份生产 Mod 与资源包以四名 1.21.8 协议客户端完成连续 R1–R70，SQLite 写入一次 R70 胜利和四条参战记录。183 TPS，辅助站位、清怪、解谜及首领血线。大厅普通房败局、作弊和倍率不计入见上表。[本版整局日志](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/current-r1-r70-hpil_m09/full-current.log>) |

现役 R32 的六条陨星投放因 `spanwer` 笔误未生效，新包已恢复原定投放。旧堕落恶魂的火球删除后在同拍重复跑剩余子步，Java 保留首次有效爆发。R40 中和恶魂弹缺失按用户要求修复，发射与飞行证据见第 22 项。


## 2026-12-07 后续改动验收

| 项目 | 状态 | 证据与未覆盖部分 |
| --- | --- | --- |
| `/kit` 命令及 Blueprint 滚动状态 | Java 单测、R1 命令集成与真实随机 Blueprint 保存／载回验证通过 | 2026-12-07 在部署模板复制出的隔离 1.21.8 `PL #1`（4 名参战玩家、管理员）通过 `connection.cjs --kit`：覆盖 `/kit` 保存、列表、改名、载入、删除和空列表；生成真实随机蓝图并验证统计 Lore/物品组件，开火消耗 1 发后清空蓝图槽，再载入套装，检查同一随机属性展示与备弹恢复，并再次开火核对随机声音及音调一致、粒子轨迹仍正常发送。`BlueprintRollTest` 同时覆盖序列化粒子与音效数据。starter pistol 往返、管理员命令不计成绩通知也通过；客户端 smoke 输出和服务日志见 `%TEMP%\zb-pl-wire-qa\menu-clear-2026-12-07\blueprint-kit-final.out.txt`、`blueprint-kit-room-latest.log`。服务已正常保存停机并释放房间编号。独立包已从该入口之后的版本重建。 |
| `/kit` 玩家反馈资源 | 已部署并校验 | `Resourse Pack/assets/minecraft/lang/zh_cn.json` 与 `en_us.json` 的保存、列表、载入、改名、删除和错误提示共 10 个键均存在于 `Server/PL/template/resources.zip`；`deployPl` 已在 2026-12-07 完成。 |
| 倒地点击救援与全员倒地保护 | 协议联机与默认皮肤客户端检查通过 | 2026-12-07 在复制正式模板的隔离作弊房 `PL #2`（4 名参战者，另有旁观者）运行 `connection.cjs 25702 2 --rescue-details` 并以退出码 0 完成：覆盖左键与右键救援、潜行覆盖重置倒计时、停止潜行后恢复流血、救援者被击倒后点击救援继续、全员倒地期间 350 ms 内未出现失败结算、救援完成后继续链式拉起队员，以及核心区副标题／流血死亡／失败结算与重开。实机随后用 1.21.8 客户端确认不同实体 UUID 的站立原角色和睡眠假人皮肤一致。签名皮肤数据与视角锁定分别有单测和协议证据。证据：`%TEMP%\zb-pl-wire-qa\rescue-click-2026-12-07-retest\connection-rescue-details-pl2.log` 和 `managed\instances\cb7c06fa-1949-4923-a78c-76796766e6c9\logs\latest.log`；服务正常停机并保存地图。
| `/menu clear` 清怪语义 | 源码、单测、R1 与 R40 局内集成均通过 | 原服 `mob_kill.mcfunction` 同时把 `mob`/`hitable` 生命设为 -1、移除城池护盾并独立删除无敌中和恶魂，因此调试清理不能只对 R40 首领做受护罩限制的普通伤害。PL 仍按 `zb.pl.debug_clear_mob` 标记遍历注册表快照；一般敌人走目标死亡回调，先释放城池护盾。R40 通过 `FirelordEncounter.debugClear()` 清理中和恶魂、阶段能力、首领主体并完成遭遇收尾；`FirelordVitalsTest` 验证锁血阶段可结束。2026-12-07 的 `--debug-clear` R1 实测清除四个目标、保持 R1 标题、不调用跳回合路径；`--firelord --debug-clear-firelord` 实测直接进入 R40、开场地板／音乐／主体正常、菜单清理移除主体，R40 只出现一次并跨过保留 R41 标题进入 R42。服务日志分别见 `%TEMP%\zb-pl-wire-qa\menu-clear-2026-12-07\instances\dec421f4-d6bf-409d-bb76-0a0e89799e71\logs\latest.log` 和 `%TEMP%\zb-pl-wire-qa\menu-clear-2026-12-07\instances\73c69c85-4138-4ef7-8fcd-c0a7fe1ec95a\logs\latest.log`。两房均正常保存、停机并归还编号。未覆盖 R40 正常通关与追逐阶段中所有杂兵组合的逐类清理。 |
| 主厅、湖底及核心区整局复位 | 同一进程两局，扩面区块和实体复位逐项联机通过；整幅地图未作字节快照 | 旧版在第二局等待阶段未恢复熔岩海样点。更新后 `--map-reset` 通过 11 处改动、旧对局实体清理、双箱底座恢复和第二次倒计时结束重新安装交易点。 |
| 幸运箱、Perk 机及护甲机 | 联机交互通过 | `--shops` 验证双箱两半、原版箱盖、主手一次收费、他人占用拒绝、旁观无法打开容器、无矿车与大碰撞箱、增益实际入栏和同窗口连续购甲。 |
| 展示柜声音及柜内枪补弹 | 联机交互通过 | 放柜原声、未补弹取回仍少一发、拾取弹药满载后手枪与柜内散弹枪满弹，以及 Monhan 付费补满柜内枪均实测。 |
| 春季、冬季和函数枪资产 | 构建与资源数据通过 | 春季预览从旧绿宝石锄替换为实发的下界合金镐，冬季预览切到实发的铁镐。单测覆盖四季，资源包补入函数枪所缺的双帧原动画元数据。悖论沿现役调试入口发放并使用四套原模型，实际武器为 `custom:tools/paradox3`。 |
| 正式资格、倍率面板与开局广播 | 已通过 | 普通玩家开正常房 100/100 的败局写入大厅库。正式测试房使用管理员 `/time query day` 或经准备区靶后面板下调承伤为 99/100，两条正常败局路径分别广播不计分原因，SQLite 检查均无新增记录。 |
| 独立服倍率面板与成绩提示 | 通过 | 从新 ZIP 解压，以两个 1.21.8 客户端验证候场 `1 → 2 → 1`、服务器列表上限 2114、左右键和潜行调节。核对 161 个颜色、红字居中且只在非标准值出现，并用随包资源和 1.21.8 实机确认画面。 [实机截图](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/visual/screenshots/panel-changed.png)实际触发两条新提示，正常失败均无新增成绩。 [面板数据](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/panel-evidence.json) · [管理员权限](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/cheats-wire.log) · [高级指令](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/panel-20261207-0e0d5cd6/normal-wire.log) |
| 跨服目录、聊天、回复与 Tab | 已通过 | 大厅实际复制原地图启动并转入，双向在线列表、#编号格式、十六进制颜色和空格前置回复通过。普通及作弊两种房型与命令权限测试另见大厅交接。 |
| R30／R40／R70 曲目信息和下界生命 | 封包验证通过 | 原曲名、作者、前奏及旁观接收验证。岩浆怪挨枪后的实际血量下降、烈焰人及两位首领最大生命属性已验证。1.21.8 NEAT 客户端验证岩浆怪、烈焰人和 R30／R40 首领均进入血条绘制。 |
| 击退、短暂死亡动画和原生名字 | 已按原入口核对 | 早期巨人四档原始血量与代码一致。枪弹击退专项保留原规则。有死亡动画标志的下界普通怪以原生死亡收尾，其它剧本和掉落保持原分支。头顶标签隐藏，专用血条和技能浮字沿用原有显示。 |
| 独立包与原调试操作 | 已通过 | 对上一版解压包在 `motd=PL` 下运行 `server.jar`，内部名称为 `PL #1`。验证超 120 游戏秒仍候场、手动开始、作弊权限、不计成绩、隐藏头顶怪名、冻结／恢复／重开、装备重置和 200 阈值函数枪。 |
| 现役悖论 | 解压包联机通过 | 用真实右键、F、Q 封包验证发放时使用 `custom:tools/paradox3` 和原提示框，普通命中 10 点与 F 侵蚀 50 点，切换梦境说明和提示，返回原地图锚点，第二次 F 保留前一只且跳过未标记目标。这里用独立测试 Mod 放置固定目标。ZIP 不含测试 Mod。 [专项记录](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/legendary-debug/server-b1og0wgs/client.log) |
| 常速 R30 岩浆连续弹起 | 1.21.8 实际客户端通过 | 20 TPS，环境承伤降为 0%，测试辅助只设置场景和初始站位。在 Y=90.098 落入岩浆后接到两次 1.25 速度上抛，第 2 次升到 Y=101.044，按原版前进键回到平台，测试期间生命保持 150。 [客户端记录](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/final-native/lake-y24bc0af/client.log) |
| 常速 R40 终端与追击 | 1.21.8 实际客户端通过 | 20 TPS 与 0% 外来承伤。测试辅助引到核心阶段并把队友放在交互点，队友通过正常封包解终端和扳拉杆，主跑者以 1.21.8 原生移动穿过 1a–6a。六扇门均在第 100 拍打开，恶魂第 550 拍接手追击，主跑者从红门进入 R41。 [最终客户端记录](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/final-native/escape-h65rbtba/client.log) · [服务端记录](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/final-native/escape-h65rbtba/server.log) |
| 中英文占位符 | 当前资源与调用复核通过 | Minecraft 主命名空间中英文各 1,903 键、custom 命名空间各 396 键，两组键集合均一致；根工程 `verifyTranslations` 在每次 `check` 中校验两命名空间及其双语占位符，并静态核查 317 条 Java 直引文案键、38 个动态翻译前缀均能解析到资源。Minecraft 有 297 个占位符键对／462 个参数（两种 locale 各 296 个逐键占位符键；电击棒有一个跨行互换键）；custom 有 20 个键对／28 个参数。电击棒 `lightningrod.lore.0/.1` 的 80.0 按旧源在中文第二行、英文第一行，旧资源逐字一致，`RangedSkill.item()` 两行传同一个绿色数值。`zb.shop.tellraw.17` 的 `%1$s`／`%s` 是同一单参数格式差异，调用现已只传一个参数。 |

独立包与正式房的验证路径见 [此次发布验证](../Zombies/README.md#2026-12-07-发布验证)。

## 2026-12-08 等候区枪械声音机制复核（历史专项）

| 项目 | 状态 | 证据与说明 |
| --- | --- | --- |
| 开火声、命中确认声与金币独立触发 | 新构建 1.21.8 封包验证通过 | 原服 `practicegun/summon.mcfunction` 的 `entity.iron_golem.hurt` 每次发射即播放；实际目标进入 `weapon:range/gun/damage/damage` 后才调用 `damage/player.mcfunction` 播 `entity.arrow.hit_player`（暴击音高 1.5、普通音高 2），并且该声音在 `nogold` 检查及金币奖励之前，所以训练靶即使不发金币也应有命中确认声。Java 原先把确认声绑在各目标回调选择调用的 `recordCombatHit()` 里，训练靶没有调用该统计接口才漏声；现已将确认声移至 `GunModule.deliver()` 和 contact-only 共用分派，统计继续留在各命中回调，开火声仍由 `GunPresentation.report()` 负责。没有给 `PracticeTarget` 添加特例。新单服 ZIP 解压启动后，瞄准练习靶的 2 次爆头为“开火声 ×2 + 命中声 ×2（1.5）”，2 次身体命中为“开火声 ×2 + 命中声 ×2（2）”；转身打空 2 次只收到开火声 ×2，不收到命中声。封包确认每次有效命中恰好一条确认声，无重复。记录：`%TEMP%/zb-pl-wire-qa/release-feedback-central-8wwflubp/mechanism-wire-20261208.log`。这是协议层声效事件验收，未声称对真人声卡输出作听感测试。 |

## 2026-12-08 金币侧栏最终文本组件复核（历史专项）

| 项目 | 状态 | 证据与限制 |
| --- | --- | --- |
| 局内金币余额以金色而非白色发送 | 当前单服包 1.21.8 协议验证通过 | 以 Java 21 从当前 `PL-standalone.zip` 解压启动、执行 `/start` 与 `/gold 12345`，捕获 `game.scoreboard` 的 `pl.row.15` 最终 `scoreboard_score.display_name`：姓名 `GoldColorQA` 是白色，分隔键 `zb.game.scoreboard.player.separator` 是白色，余额 `12,345` 的样式是 `gold`。这验证了服务端实际发送的最终组件，不是仅看 `Formatting.GOLD` 的源代码或单测；此处为协议客户端封包检查，未声称拍摄真人客户端渲染截图。记录：`%TEMP%/zb-pl-wire-qa/final-805c54d3-qa-r5n8y03l/final-current-package-wire.log`。 |

## 2026-12-08 最终发布复验

正式产物 [PL-standalone.zip](../../../Server/PL/PL-standalone.zip) 大小为 27,834,820 字节，SHA-256 为 `3bfd548d0f96567f00f5ef7f9a92a656c83604effed3b9e2b9cc19f03998ff85`，与上表使用的候选 ZIP 逐字节一致。ZIP 里的共用 JAR、PL JAR、资源包及地图与部署产物／模板逐字节一致。包内只有运行文件，隔离测试探针、测试账号、运行世界和 SQLite 均留在测试目录。[构建、哈希、文件清单](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-release-verification.json>)

使用 Java 21.0.10 执行根 `build deployLobby deployPl packageStandalonePl`。另外重新执行三个项目的测试任务，共 72 套件、179 项测试，0 失败、0 跳过。候选 ZIP 在空目录、无 `libraries`／`versions`／`.fabric` 的情况下首次联网启动到 `Done`，服务端载入两个扩展范围后正常保存停服。联机回归为本机隔离验证。[测试任务](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/final-gradle-tests.log>) · [首次开服日志](<C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/release-candidate-20261208-202910/cold-start-5t9tdvs3/bootstrap.log>)

独立包里保留唯一的 PL 地图，启动入口 `server.jar`，Minecraft Java 1.21.8 客户端启用 `resources.zip` 即可玩。等待无限、显示当前人数、`/start` 手动开始、默认作弊且不计成绩，游戏上限 2114。大厅联通的作弊房使用无限玩法容量。AttributeFix／Prickle 由服务器安装。NEAT 的本地最大生命值边界见第 19 项。全程 R1–R70 验证使用加速与测试辅助，常速只用于有特定动作时序的专项。
