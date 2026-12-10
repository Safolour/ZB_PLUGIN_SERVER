# PL 修改入口

房间先经 `Zombies` → `RoomName.read()` → `MapRuntimes.create()` 分派到 `PortalLabRuntime`。PL 的箱位、奖池与窗板由 `PortalLabMap` 提供。

| 功能 | 实现入口 |
| --- | --- |
| 房间创建、开停和查看 | `Server/PL/room.cmd` → `InstanceCommand`；复制 `Server/PL/template/` 后调用 `InstanceRegistry.allocate()` |
| 云面板以 `java -jar server.jar` 启动 | `packageStandalonePl` → `Zombies` → `InstanceRuntime.readRoomName()` → `InstanceRuntime.open()` → `StandaloneRoom.identity()`。安装与配置见[云面板启动](README.md#云面板启动)。 |
| 本机试玩的 `/hub`、床和结算退场 | `PortalLabRuntime` 接入 `LocalPreviewLink`。`MatchModule` 驱动退场和阶段状态。试玩部署记录见 [历史](PREVIEW.md)。 |
| 试玩授权、掉线排查、清怪过波次 | [试玩故障与恢复](PREVIEW.md#2026-年-12-月-2-日试玩故障与恢复) 记录实际 `ops.json`、日志和现有指令用法。 |
| `PL #n` 文本和本地 Tab | `InstanceId.serverName()` → `InstanceCommand.updateProperties()` 和 `TabNameMixin` |
| 关闭后回收最近释放的编号 | `InstanceCommand.release()` → `InstanceRegistry.release()` |
| 开局倒计时、进房、旁观、同进程重连 | `PortalLabRuntime` Fabric 连接事件 → `MatchModule.joined()`／`disconnected()` → `MatchLifecycle`。活动对局参与者离开时由 `PlayerRecovery.eliminate()` 记死亡。返场先旁观等待复活。最后一名存活参战者离开后，由 `MatchModule.tick()` 按救援状态决定是否结算失败。 |
| 独立服进服资源包 | `resourcePack` → `packageStandalonePl` → 根 `resources.zip` → Polymer AutoHost 通过游戏端口下发；仅独立发行安装。 |
| 独立服人数 `2114`、候场仅显示人数 | `packageStandalonePl` 写 `server.properties` 的 `max-players`。`InstanceRuntime.standalone()` → `PortalLabRuntime` → `MatchModule` 使用服务器容量，`MatchSidebar.waitState()` 与候场加入消息只显示人数。 |
| 准备区乘数设置、红字「不计入数据」 | `MatchModule.joined()` → `AttributePanel.show()`，`PortalLabRuntime` 处理候场左右键交互，`AttributePanel.click()` 更新百分比、渐变及红字。开局读 `values()` 并清除面板。 |
| 开局倍率、成绩资格与旁观提示 | `MatchModule.apply()` 先发原开局倍率；`MatchEligibility.announceOnce()` 按作弊、非标准倍率、高级指令顺序只取一个理由。正式局首次执行高级指令由 `PrivilegedCommands.EVENT` 触发；结算检查 `eligible()`。候场不发资格文本，新观众只发直接旁观提示。 |
| 等待区越界和退出床 | `PortalLabMap.insideWaitingArea()` 沿用原范围，`MatchModule.leaveWaiting()` 发提示、移出开局名单，再调用房间退场回调。 |
| 开局、倒计时标题与计分板 | `MatchModule.apply()` → `MatchNotices` 和 `MatchSidebar`。运行中由 `MatchSidebar.participants()` 每拍更新成员状态；玩家名与分隔符为白色、金币余额为金色并保留千位分隔。`clock()` 每秒更新时间。最终 `scoreboard_score.display_name` 封包的颜色由新包协议测试检查。 |
| 隐藏怪物头顶名字和同步原生生命 | 怪物生成模块用 `ActorVisibility.setCombatName()` 在服务器记录名称。`PortalLabRuntime` 及 `GunModule` 接手旧名字组件时调用 `hideMobName()`。普通怪由 `CombatMobs` 写真实属性；拥有独立血池的 R30/R40/R70 首领与技能目标通过 `MobHealthView.sync()` 同步最大及当前生命，包括 `NuclearCreeperBody` 的枪击和爆炸扣血。服务端 AttributeFix/Prickle 扩展范围，远程客户端无需安装。 |
| 原死亡动画 | `NetherSpec.playsDeathAnimation()` 按原 `deathanimation` 标记决定 `NetherCombat.die()` 的收尾，保留技能死亡钩子、掉落和回合计数。 |
| R30 湖底与 R31 灰烬地板 | `GuardianEncounter` 清退临时平台后恢复湖底，`LabFloor.round(31)` 启动五帧地板动画，按世界拍执行。 |
| 首领音乐和作者 | `LavaSeaMusic`、`FirelordMusic`、`OriginMusic` 在对应曲目开场调 `ArenaRecords.announce()`，使用共用语句、曲名和作者。 |
| 调试领取函数枪 | `/menu guns` 的函数项列出九种原阈值，点击执行 `/menu function <阈值>`，经 `GunModule.equipFunction()` 替换当前快捷栏位并装满。 |
| 现役悖论 | `/menu guns` → 悖论，或 `/menu gun paradox`。选定的快捷栏位发满弹枪。右键开火，F 侵蚀并收纳自己标记的敌人，Q 进出梦境。`ParadoxProjectiles` 驱动弯曲弹道，`ParadoxDreams` 驱动收纳与生命周期，`ParadoxVisuals` 提供斩痕、梦境天空与粒子。 |
| 动作栏消息优先级 | 救援、武器、窗口提交给 `MatchActionBar`，`PortalLabRuntime` 每 tick 末集中发送。 |
| 旧地图入口和训练用僵尸 | `PortalLabMap.enter()` 负责进场及返场，`PracticeTarget.show()` 使用偏移半格后的原坐标生成靶和浮字。地图导入由 `Server/tools/import-pl-world.py` 处理。 [实测记录](PARITY.md#pl-等待练习靶与返场坐标) |
| 说明书、退出床、练习装备、开局装备 | `LoadoutModule.waiting()`／`combat()`；说明书点击动作走本服命令 `/plbook` |
| 开火、左键装填、经验条和槽显示 | `UseItemCallback`、`UseBlockCallback`、`UseEntityCallback`、`HandSwingMixin` → `GunModule`，`Gun` 定义道具，`GunMagazine` 管弹药。`GunPresentation`、`GunTrails` 处理开火声与弹道；`GunModule.deliver()`／`touchContactTarget()` 依据已登记目标的 `HitFeedbackRoute` 决定是否走旧服公共命中确认声，普通枪击默认走公共路由，旧服提前返回的专用伤害流程明确登记为特殊路由。此路由与武器种类、金币奖励和准确率统计分离；`recordCombatHit()` 只管统计，金币仍由各奖励链结算。`GunItemText` 处理名称与物品说明，`EquipmentItems.enchantedAppearance()` 同步强化物品的光效和原稀有度底色。 |
| 空气枪与终极强化版风波 | `GunModule.traverse()` 在实体或城池盾接触的半格步建立 `AirGunWaves`。由 `GunModule.tick()` 播放原三帧弧线和查询末拍范围。目标漂浮时长在当前效果实例上更新，风波击退使用同一 `GunKnockback` 队列。 |
| 枪械击退及击退抗性 | `GunModule.deliver()` → `PerkCombat.knockback()` 和 `GunKnockback.strike()`。`MobHealthMixin` 在实际枪伤回调中抑制原版击退。`PortalLabRuntime` 在主世界下一拍实体更新前调用 `tickKnockback()`。特殊抗性由 `CombatMobs`、`NetherCombat` 或相应首领通过 `gunResistance()` 登记。 |
| 普通与终极马格南 | `GunTrails` 叠加 `crit` 与原烟尾。`GunModule` 处理命中火花和两名近邻。 |
| 音枪与终极强化音枪 | `GunModule.traverse()` → `MusicGunRay.trace()`。沿弹道每半格探侧面，按 X、Y、Z 次序反弹，再通过 `GunModule.hitAt()` 结算头部采样、伤害与金币。磁吸在 3 格内选目标。城池护盾使用 `GunModule.interceptBarrierAt()` 转发到 `RampartShields`。 |
| 当拍直射、阻挡和普通敌人爆头 | `GunModule.traverse()` 保留半格探点，并由 `WeaponBlocks.obstructs()` 逐格裁切墙后的命中探点，`GunRayAim` 提供方向，`GunHitbox` 判定命中和头部。普通直射和音枪共用 `GunModule.steerMagnetic()`。`CombatMobs` 负责普通敌人的扣血、金币和击杀统计。 |
| 回合和旧源数据 | `RoundModule` → `WaveCatalog` 和 `WaveClock`；`Server/tools/export-pl-waves.py` 从原 `zombie/function/mob_spawn_list/lab.mcfunction` 提取数据 |
| 主厅四窗和刷怪 | `RoundModule.spawnWave()` → `CombatMobs.spawn()`。`ArenaWindows` 管窗板和修窗，`PortalMotion` 处理留在传送门附近的敌人。激光点按原标记精确落位，巨人与普通候选点分开占用，`MobSpec.health` 按旧服十分之一生命值存储，`CombatMobs.spawn()` 直接设置真实 `MAX_HEALTH=health/10` 和 `ATTACK_DAMAGE=spec.attack`；Lobby 与 PL 共用 `zombies-lib` 依赖服务器安装的 AttributeFix/Prickle 及 `config/attributefix/minecraft/` 范围配置，以支持大于 1,024 的实际属性。客户端不装也可进入并由服务端计算；未装 AttributeFix 的客户端自身 `MAX_HEALTH` 读取仍受原版 1,024 上限约束。普通敌人死亡和伤害按真实原生生命处理。 |
| 金币 | `MatchEconomy`，由命中和修窗调用，计分板读取 |
| 局内管理员调试与套装 | `PortalLabRuntime` 注册 `/round`、`/gold`、`/menu`、`/kit`；`/menu clear` 通过 `MatchModule` → `RoundModule` → `CombatMobs` 调用注册目标的原死亡回调，不重启当前回合；先释放城池护盾。R40 由 `FirelordEncounter.debugClear()` 清除中和恶魂、锁血首领和阶段效果并走地图收尾。命名套装经 `KitModule` / `KitStore` 按 UUID 写入房间数据目录，保存蓝图随机属性、Lore 物品组件和枪械 Java 状态；R1 局内 `/kit` 实测覆盖随机蓝图开火、清空槽后载回，并核对备弹、声音/音调及粒子输出，证据见[验收清单](ACCEPTANCE.md#2026-12-07-后续改动验收)。 |
| 玩家可见文本和小刀资源 | [逐文件清单](FILES.md#共用资源包)；包由 `resourcePack` 任务生成 |
| 致命伤、倒地、救援和模型 | `ServerLivingEntityEvents` → `MatchModule.preventDeath()` → `PlayerRecovery`、`RecoveryTimer`、`SleepingPlayer`。假人使用独立 UUID 与被击倒者的皮肤资料。`DownedCamera` 固定旁观视角。左键及右键碰撞箱开始读秒，潜行救援仍可覆盖。`PortalLabMap` 提供落座位置和区域，`PlayerPerks` 同步生命上限。 |
| 胜负、结果与退场 | `MatchModule.defeat()`／`victory()` → `MatchResultDisplay`、`MatchNotices.resultTitle()`、`CompletedMatch`、`LocalResults`。胜利清场后由 `MatchSidebar.remainingEnemies()` 刷新敌人数。原长标题清理闪屏并先标题后副标题。若所有参战者都倒地，`MatchModule.tick()` 先检查 `PlayerRecovery.hasPendingRescue()`：点击救援仍在计时则暂缓失败结算，救援完成后可继续链式救援；没有待救援时才失败。失利 200 tick、胜利 300 tick 后由 `resetMatch()` 复位。 |
| 等待与开局的地图复位 | `MatchModule.stopArena()` 清除对局组件后调用 `restoreWaitingArena()`。`RoundModule.restoreArena()` 恢复湖底、主厅地板、窗板、传送门和核心逃亡机关，最后 `CoreDoor.reset()` 恢复门块。房间启动、结算退场和停服使用同一复位入口。开局还原同一地图基线后重建可交互设备。 |
| 核心门闭合模板 | `PortalLabMap.restoreCoreDoor()`，由 `MatchModule` 开局时调用 |
| 驱逐与影逝飞行器 | `CombatMobs` 注册主体并处理武器伤害，`AircraftCombat.tickFighter()` 推进飞行、开火、闪光和坠毁。`AircraftMissiles.tick()` 更新已射出的导弹。 |
| 普通、爆裂、遗迹投弹怪 | `MobSkills` 提交前两者，`NetherCombat.tickSkill()` 提交遗迹投弹。`BomberCharges` 统一推进物品、落地、拆弹及爆炸。 |
| R20 终极紊乱僵尸出场 | `RoundModule.spawnWave()` → `CombatMobs` → `UltimateChaos`，背景雷光由首领从原方块中心生成。 |
| 前期怪物状态和技能 | `MobSpec` → `CombatMobs` → `MobSkills`，含自动机烟雾与自毁、强化僵尸蓄力 |
| 武器墙购和补弹 | `WallShops.use()` → `GunModule` 与 `MatchEconomy` |
| 护甲展示、升级菜单和装备 | `ArmorShop` → `ArmorGrade`、`ArmorModule.set()`，以原装备模型、无声换装与隐藏的缚魂诅咒构建物品并记录对局护甲级别。 |
| 小刀、终极强化小刀及击打棍 | `HandSwingMixin` 和 `PortalLabRuntime` 交互回调 → `MeleeCombat` → `GunModule.hitMelee()`／`Puncher`。小刀右键由 `KnifeModule` 处理，`PlayerHealthMixin` 在原版护甲后应用格挡。 |
| 玩家背包锁 | `InventoryLockMixin` |
| 第 10 回合开传送门与紊乱魔像 | `RoundModule` → `PortalStage` 逐层复制门面，开门及后续巨人预警由同一原坐标通过 `ArenaSound` 定位播放。`CombatMobs` 为每只首领组装独立的 `ChaosGolem`，从原门户方块中心生成导航体、外壳和模型，由 `DisplayRig` 播放动画。后续波次可同时保有多只魔像。 |
| R10 魔像步态、受击与死亡 | `CombatMobs.tick()` → `ChaosGolem.tick()`，起步、循环及收步切换原模型帧。`GunModule` 命中注册的外壳后由 `ChaosGolem.hit()` 更新生命并排程受击；`FloatingHealth` 独立管理旧分段和灰段时钟。死亡开始即注销外壳打击，第 42 拍清理。 |
| R10 魔像导弹及后续复用 | `ChaosGolem.shoot()` 推进六次发射。各 `GolemMissile` 保存初始观察角及发射时选定的目标位置，每拍推进显示、按原档位发出声画并检查近身和前方方块。 |
| R10 魔像砸地与出场落地波 | `ChaosGolem.strikeGround()` 发出两条预警线并在第 30 拍交出直线震荡波。`ChaosGolem.jump()` 在第 31 拍交出 16 方向落地波。`CombatMobs.tick()` 独立推进 `GolemGroundWave`，整局清理时释放。 |
| R10 魔像近挥及多只魔像 | `ChaosGolem.swing()` 在第 20、25 拍读取 `CombatMobs` 跟踪的各只魔像左手采样点，对三格内的参战者调用原 14 点伤害和状态效果。 |
| 波次出生点 | `RoundModule.spawnWave()` → `WaveSpawners.choose()`／`chooseGiant()`。`ArenaWindows` 提供窗户出生点，`PortalStage` 提供其他点。R32 的 8 只陨星从 `waves.json` 读取并走现有熔岩出生点。 |
| 传送门与桥边回推 | `PortalStage.constrainPlayers()` 查五处原探测区域，`PlayerMotion.repelAtZ()` 通过与原命令一致的相对坐标选项移动参战者。 |
| 窗户拆板、维修及通过限制 | `CombatMobs` 与 `NetherCombat` 通过 `ArenaWindows.route()` 更新到窗敌人。原版寻路末端未触及拆板区域时用移动控制走近，碰撞框真正相交才停下和计入拆板。`ArenaWindows.tick()` 按原探测范围处理回推、拆板、维修和提示。 |
| 回合加成掉落 | `PowerupSchedule` → `WaveSpawners.dropOrigin()` → `CombatMobs.assignDrop()` → `PowerupModule`。怪物死亡后经 `PortalStage.monsterDropPosition()` 定传送门出口并探查下方方块。`ArenaWindows.bringDropInside()` 以道具碰撞框处理经过窗边的掉落。拾取标题由 `MatchNotices.powerupTitle()` 生成。 |
| 核心门名牌和价格 | `CoreDoor.start()`，`PortalLabRuntime` 在普通实体互动调用 `CoreDoor.use()`。地图方块由 `PortalLabMap.restoreCoreDoor()` 放置。 |
| 第 20 回合终极紊乱僵尸 | `CombatMobs.spawn()` → `UltimateChaos` 与 `FloatingHealth`。`UltimateChaosTnt` 管理单发预警与散投时钟，飞行和死亡抛弹交 `BomberCharges` 独立推进。致命一击在 R20 标记残敌清场，下一拍由 `CombatMobs` 处理。散投爆炸和死亡近战经 `MapHazardDamage` 的原版受击窗口和拍首汇总 结算。`UltimateChaosElectric` 推进远近电击及静电，`UltimateChaosTeleport` 选点、移位并检测经过的玩家，`UltimateChaosLaser` 维护激光蓄力、推进、命中和回收。`UltimateChaosStorm` 驱动强力放电、受击缩圈、护甲、原画面及命中玩家的后续落雷。 |
| 温度表说明 | `PortalLabRuntime` 处理温度表的普通实体互动，调用 `TemperatureModule.help()` 发送完整八行说明。 |
| 温度、地板和下界出怪 | `MatchModule` 在回合开始调用 `TemperatureModule.newRound()`。R21 第 1 波由 `RoundModule` 经 `PortalLabRuntime` 接入 `TemperatureModule.announceNether()`，刷新显示、播声并发送原文。地板与刷怪分属 `LabFloor`、`ArenaTerrain`、`NetherCombat`。下界敌人枪击回调保留完整命中结果，由 `GunModule.criticalHit()` 读取直射的头部采样。 |
| 守卫者和熔岩海 | `RoundModule` 在 R30 末波派发后的下一拍起等待清场。清场后调用 `GuardianEncounter.start()`，由 `GuardianTerrain.prepare()` 复位地面和湖底。`GuardianEncounter` 统一派发开幕标题、音效、音乐和平台轮廓。战斗状态驱动 `LavaSeaPlumes`，重用原 25 处坐标。 |
| R30 下界洞察之眼 | `GuardianEncounter` 管理入场和退场，`GuardianEye` 在 `(300.5,102,150.5)` 生成原眼模型，每 21 tick 查高处目标，按原版转角发射半格光束。从 `LabLava` 读连续灼伤并借 `PlayerPerks.carries()` 检查背包内灰烬子弹。命中与岩浆池复用 `MapHazardDamage` 的受击窗口。 |
| R30／R40 实际岩浆池 | `RoundModule.tick()` → `LabLava`，按原脚底 `+0.025` 取样岩浆方块。`PlayerMotion.lift()` 执行相对抬升，战斗阶段复位下落。收到移动确认后，战斗中调用 `applyLiftLaunch()` 设置原合计竖直速度，R40 逃亡期间调用 `setVerticalSpeed()` 维持越出深沟所需的上升速度；倒地、断线或别的传送会取消旧弹出。`MapHazardDamage.hit()` 提交 generic 伤害，`PlayerHealthMixin` 转接原版受击窗口接受的量，由 `MatchModule.tick()` 结算。核心模型熔岩柱走 `EscapeTerrain`。 |
| R30 绯红守卫者冲击波 | `GuardianFighter` 起招时调用 `CrimsonShockwave.start()`，到第 40／65／90 tick 释放模型，`GuardianEncounter` 驱动各波的独立扩张、命中和清理。客户资源见 [冲击波资产](FILES.md#下界阶段与守卫者)。 |
| R30 绯红守卫者飞弹 | `GuardianFighter` 维持瞄准和三轮释放，`CrimsonMissiles` 创建玻璃弹体并独立推进飞行、触碰和清理。飞弹用 `GunModule.penetrable()` 的原穿透方块。 |
| R30 悬浮守卫者 | `GuardianFighter` 在召唤拍请求 `SuspenseGuardians`。可见守卫者由枪和刀命中，无奖励金币，击破回复 4 点生命。`SuspenseFragments` 推进碎片，`GuardianTerrain.createSuspensePlatform()` 生成海面的落脚点。 |
| R30 守卫者移动与升降 | `GuardianFighter` 管理上浮和退场。`GuardianTravel` 按剩余平台数量选游动或下潜换位，使用原候选点并通过 `GuardianTerrain.queuePlatformBreak()` 标记沿路平台。 |
| R30 双守卫者合招与护甲 | `GuardianEncounter.tickPairedPlan(active)` → `PairedGuardianPlan`，上浮后等待 20 拍起手，并统一两名守卫者的技能组合和后续等待拍。首段登场第 60 拍由 `GuardianEncounter` 播放相克说明和提示音。`GuardianInterplay` 按实际距离更新护甲和头顶文字，`GuardianEncounter.hit()` 按当前护甲计算枪刀伤害。 |
| R30 暮光守卫者 | `GuardianFighter` 的召唤拍或 `GuardianEncounter.tickTransition()` → `WarpedTwilight`。沿原边角横移并发射扫射光束。 |
| R30 开场落脚点和中和护盾 | `GuardianTerrain.outlineOpeningPlatforms()` 从揭开地面起每隔 10 tick 标出原四座安全平台。`GuardianFighter.hurt()` 达到锁血线时 → `GuardianShields`，按观察角度显示光环。`GuardianEncounter.hit()` 对后续攻击结算反伤。 |
| R30 首领激光 | `GuardianFighter` 触发 `GuardianLasers` 的瞄准蓄力与发射。`GuardianEncounter` 推进每束独立光路，检查绯红反射、迷离扩散、玩家命中和破台。 |
| 场地技能的方块穿越 | `ObserverEyes`、`NuclearBombEncounter`、`NetherProjectiles`、`LamdaBoss`、`LamdaOrdnance` 各按原探点查询 `WeaponBlocks.penetrable()` 的共用标签。核弹和退潮守卫者的 23 个候选中心由 `PortalStage.magmaPoints()` 提供。 |
| 普通波次与 R30 烈焰人 | `CombatMobs` → `NetherCombat` → `BlazeFlight`。按原门户落点飞到固定空中位置，随后由 `NetherProjectiles` 处理火焰弹。 |
| R30 两次退潮 | `GuardianEncounter.tickTransition(active)` → `LavaRecession` 管理平台筛选、两轮降液及下个守卫者登场。`GuardianEncounter` 持有跨阶段的原倒地下降间隔，通过 `MatchModule.lowerDownedDuringTide()` 更新座位。`RecedingGuardians` 负责融毁旧台和高处悬浮光束。 |
| R30 平台补弹 | `GuardianEncounter.tickTransition()` → `dropPlatformAmmo()` → `GuardianTerrain.randomPlatformBlock()`／`PowerupModule.drop()`。第二次退潮在守卫者入场后生成，第一次涨潮在守卫者入场前生成。 |
| R30 两次涨潮 | `GuardianEncounter.tickTransition(active)` → `LavaTransition` 驱动四次平台更替。`GuardianTerrain` 按队员站位选点及逐层铺台，通过 `PlayerMotion.stepUp()` 抬升符合原脚下范围的玩家。`MatchModule.expireDownedParticipants()` 在每次涨潮完成时结算倒地者，`CombatMobs` 按时刷新及清场烈焰人。 |
| R30 月蚀球 | `GuardianFighter` 起招后由 `WarpedEclipse` 驱动旋转外壳与可击破核心。`EclipseFlames` 发射灵魂火焰，命中走 `MapHazardDamage`。`SuspenseFragments` 和 `GuardianTerrain` 处理碎块与熔岩面台块。 |
| R30 迷团核 | `GuardianFighter` 起招后由 `WarpedLabyrinth` 管理三枚迷团核。`WarpedSkillCore` 共用枪刀命中与血条。击中一枚会抬升该枚并压低其余核心，触地的冲击经 `GuardianTerrain` 清除台块。 |
| R30 诡异守卫者吸引 | `GuardianFighter` 触发 `WarpedAttract` 的蓄力与三次释放。`GuardianEncounter` 推进每个收缩环的独立时钟，`GuardianRingBand` 查命中，`PlayerMotion.addImpulse()` 将合并后的拉力在下一拍交给客户端。 |
| R30、R40、R70 音乐与重连 | `LavaSeaMusic`、`FirelordMusic`、`OriginMusic` 调用 `ArenaRecords`。`RoundModule.playerArrived()` 路由当前曲段。 |
| 灰烬与灵魂敌人 | `NetherCombat` → `NetherAppearance`、`LateNetherSkills`、`NetherProjectiles` |
| 自灭僵尸 | `NetherCombat` 在致命伤或自然引信到期时交给 `AshSuicide`。`FirelordNeutralization` 在 R40 第二批援军超时后强制点燃余下引信。 |
| R40 蓄力光柱 | `FirelordAssault` 发射蓄力火焰后调用 `FirelordBeams.schedule()`。`FirelordEncounter` 驱动瞄准、光柱动画、罩面爆发和命中。 |
| R40 火焰领主护盾 | `FirelordEncounter` 提交血线、返台和解除护盾。`FirelordShield.tick()` 负责逐位观众的粒子，`blocked()` 接受枪械、小刀和元素受击反馈。 |
| R40 进场、换位和护盾返台 | 首波由 `RoundModule` 调用 `FirelordEncounter.summon()`。普通换位、日蚀和护盾返台复用 `FirelordTravel`。`FirelordArena` 负责候选落点，进场使用向核心发日蚀球的传送门侧站位，并在实际到场时复核净空。 |
| R40 扇形火焰与落火 | `FirelordAssault` 管理到场延迟、落火和蓄力。`FirelordProjectiles` 从每个坐标各自选目标，推进原火焰粒子、接触判定、分裂和防护罩吸收。 |
| R40 红蓝圈 | `FirelordEncounter.tickAssault()` → `FirelordCircles.tick()` 推进持有人、配对、净化掉落与超时。此轮开场信号在第三阶段排程追踪陨石，此轮结束后开始下一次日蚀的等待。 |
| R40 日蚀与太阳耀斑 | `FirelordEncounter.tickAssault()` → `FirelordEclipse.tickFighter()` 执行等候与蓄力，`FirelordTravel` 到场后调用 `land()`。三段站位按成功发球顺序循环。独立的 `tickEffects()` 推进光球、延时凋零和已落标陨石，`tickMeteorClocks()` 处理下一批的预警和投放。首次发球排程 `FirelordSunflare`，预热跨普通飞行推进。`PowerupModule.effects()` 注册 `FirelordEncounter.purified()` 接收净化。 |
| R40 扫场与追踪陨石 | `FirelordNeutralization` 和 `FirelordLegion` 在第二、第四阶段调用 `NeutralizationMeteors.schedule()`。第三阶段由 `FirelordEclipse.tickEffects()` 按参战者当时位置调用 `target()`。共用坠落轨迹、护罩吸收、落点判定及立即伤害。 |
| R40 战斗预警及重叠色屏 | `FirelordEclipse.land()`／`meteorWarning()`、`FirelordNeutralization.warn()` 和 `NeutralizationBomb.start()` → `FirelordVisuals.warning()`／`warningChime()` → `MatchNotices.directTitle()`。日蚀红屏单发标题，延后 12 拍施加凋零。扫场预警由 P2、P4 共用，逃亡标题仍从 `FirelordEscape.warn()` 发出。 |
| R40 中和恶魂与两次投弹 | `FirelordNeutralization` 组装 `NeutralizationGhast`、`NeutralizationBolts` 和共用的 `NeutralizationBomb`。P2、P3 与巡逻共用闪光子弹蓄力；进入 R40 P5 撤离阶段时停止蓄力并清除在途弹，恶魂仍保留追逐实体职责。`FirelordLegion` 通过同一炸弹入口发起第二次投放，`FirelordEncounter` 接收两次阶段结束信号。 |
| R40 灰烬使徒与庇护罩 | `FirelordNeutralization` → `AshApostle.land()`／`tick()`。使徒的蓄力、符文和射线由 `AshApostleLaser` 处理，死亡通过 `FirelordShelter.start()` 放置护罩。`FirelordShelter.tick()` 更新动画及敌人接触，普通伤害由 `MatchModule` 交给护罩。 |
| R40 灵魂指令者 | `FirelordLegion` 调用 `SpiritCommander.spawnCommander()`／`spawnMinion()`。`FirelordEliteCues` 共用光链和解锁声画。指令者死亡时解锁现有傀儡并掉落道具。 |
| R40 第四阶段援军 | 第二次护盾返台后 `FirelordEncounter` → `FirelordLegion.start()`。`FirelordReinforcements` 播放轨迹与落地声画，`LegionSouls` 推进信徒死亡后的飞行，同批灵魂加入清场条件。第三批清场或到期后交给 `NeutralizationBomb`。 |
| R40 火焰领主与阶段转场 | `RoundModule` → `FirelordEncounter` → `FirelordAssault`、`FirelordNeutralization`、`FirelordEclipse`、`FirelordSunflare`、`FirelordLegion`、`FirelordEscape`。`FirelordEncounter.beginShieldIfReady()` 在启动新招前处理已到达的血线。 [交接实测](PARITY.md#r40-锁血在途陨石与第二枚炸弹) |
| R40 下界军团召唤 | `FirelordLegion.beginWave()` 复用 `FirelordReinforcements` 的轨迹、落点和生成回调。三波按每拍 1.5 帧发粒子并在末帧落地。 |
| R40 P5 可破坏发射器 | `FirelordEscape` → `EscapeShooters`。登记 50 生命的命中体和四块模型，枪击或小刀可击破。 |
| R40 核心拉杆、终端和门 | `PortalLabRuntime` 的方块和实体交互 → `RoundModule.useBlock()`／`use()` → `FirelordEncounter.use()`／`FirelordEscape`。实体交互只在普通右键执行，带命中位置的封包由 `FirelordEscape.ownsInteraction()` 识别。`TerminalDialog` 使用原版 `zb_pl:terminal` 点击事件，不走聊天命令；`CustomClickMixin` → `PortalLabRuntime.customClick()` → `MatchModule.terminalClick()` → `RoundModule`，由 `EscapeTerminals` 校验玩家、尝试编号和格号，每 tick 处理一个有效输入。离线经 `MatchModule.disconnected()` → `RoundModule.playerLeft()` 即时释放；门由 `EscapeDoors.queue()`／`tick()` 在第 100 拍按排队顺序开放。 |
| R40 破门、追逐和场地机关 | `FirelordEscape.tick()` 推进破门。`EscapeChase` 按门选路、驱动恶魂，接触未完成倒数的方块大门或抵达终点房间中央时触发同一失利；`EscapeTerrain`、`EscapeShooters` 处理机关。实际未倒地冒险参战者不超过 1 人时，已开放的 1a/1b、4a/4b 中转出口及其下一房计作同一区域，并沿用 0.3 blocks/s 的慢速基准；多人时保留原分房加速规则。火焰及熔岩柱共用 `CoreContactDamage`。`EscapeTerrain` 结算熔岩柱承伤后重新查询参战状态，当拍清理倒地玩家的柱效果。 |
| R40 撤离失利 | 拉杆到第 400 拍仍未启动，或恶魂碰到未完成的门、抵达终点时，`FirelordEscape.failed()` 经 `RoundModule.firelordEscapeFailed()` 交 `MatchModule` 按原统计处理参战者死亡和失利。 |
| R40 原版客户端四路线回归 | 复用 `PL #12` 和 `escape-parity/run.py`，根据 `PL_QA_ZERO_DAMAGE=1` 加载常速测试保护。终端、方块门、原版走位和返回取证见[四路线复测](PARITY.md#r40-四条逃亡路线复测)。 |
| R40 风扇、黏液和塌陷板 | `EscapeTerrain.tick()` 依照原脚底高度和体积触发升力；派发 24 帧风扇和 36 帧黏液动画，并使用原标记的方块中心计算塌陷板感应区以及碎屑、闪光和声音坐标。原未指定粒子档的机关提示对附近客户端照常发出。 |
| R40 机关射线与箭 | `EscapeShooters` 在最远在线活人所在距离档确定提前量、仍瞄最近活人；发射器用原双高通道和穿透方块标签；命中或停止时在原弹体点发声、发粒子。未设档位过滤的地图提示走 `PlParticles.mapCue()`。 |
| R40 红紫返回门 | `FirelordEscape.tick()` → `EscapeReturnPortals` 从主开关压下起播放两圈 20 帧粒子，仍存活参战者才触发。第 72 tick 经 `MatchModule.returnFromCore()` 回正厅并发出原前冲；`RoundModule.preserveRoundTitle()` 抑制 R41 普通标题。 |
| R40 返回门与日蚀画面 | `EscapeReturnPortals`／`FirelordEclipse` → `MatchNotices.screenTransition()` → 共享包 `minecraft:screen/transition` 字体及 `rendertype_text`，控制像素分别触发虹膜和噪点。普通标题与文字不进入特效分支。 |
| 地板或火元素震动视角 | `MatchModule.floorContact()`／`ElementalReactions` 的灵魂反应 → `PlayerMotion.look()`；仅转向，不取消跳跃、击退或 R40 返回的速度。 |
| R40 灵魂火焰发射器 | `FirelordEncounter` → `WallShops.startCore()` → `GunModule`，R40 收尾时卸除两个核心商品位 |
| R41 地板和刷怪 | `RoundModule.spawnWave()` → `LabFloor.laser(0)`、`CombatMobs` 的仿生僵尸与蠕虫 |
| 城池护盾 | `CreationCombat.tickFighter()` 和 `CombatMobs.tick()` 分别调用 `RampartShields.tick(body)` 与 `draw()`。`GunModule` 登记定点护罩，屏蔽带盾主体的武器命中。 |
| 坍缩死亡之眼与损毁引信 | `CreationCombat.tickFighter()` 驱动起招。`CollapseLaser` 处理射线和墙体，损毁在引信到时通过统一 `MapHazardDamage` 结算范围伤害。 |
| 样本、灾祸、挣脱和遮蔽投掷武器 | `CreationCombat.tickFighter()` 在实战计时到点时投掷。`CreationSwords` 处理击落，`CreationShovels` 处理原版物品飞行、偏转和落地。 |
| 捍卫与恩赐的回旋镐 | `CreationCombat.tickFighter()` 按整数血线累计蓄力。`CreationPickaxes` 接入导航目标、枪械命中、模型、回收和 `MapHazardDamage`。 |
| 病毒和融噬 | `CombatMobs.tick()` → `CreationSupport.tick()`、`afterWaveTick()`。病毒同拍合计感染层数，融噬调用 `PlayerAbsorption.spendGoldHundredths()`。 |
| 共鸣机器人引导 | `CombatMobs.tick()` 调 `CreationSupport.beforeFighters()` → `CreationResonance.tick()`。共鸣主体申请下一拍，正常武器打断由 `onHit()` 触发。 |
| 感电等离子束 | `CreationSupport.tick()` 推进充能，`CreationElectrification.tick()` 消费锁定的束位及朝向。 |
| 摇篮死亡之眼与终局横扫 | `CreationSupport.tick()` 分别调用 `CreationCradle.tick()` 和 `CreationQuell.tick()`，其余模块只接收地图伤害。 |
| 激光、钻石、彩虹、RGB 与突变巨人 | `CreationCombat.tickFighter()` 调用 `GiantLasers`、`GiantSwords` 与 `RainbowArmor`。近身技能与投掷技能使用统一的地图伤害入口。 |
| 彩虹枪手和 RGB 僵尸 | `CombatMobs.tick()` → `RainbowCombat.tickFighter()`。火箭由 `RainbowRockets` 每拍推进。彩虹枪手、RGB 僵尸和 RGB 巨人共用 `RainbowArmor.inventory()`，枪手每色段用 51 拍，RGB 每色段用 2 拍。 |
| 普通、闪电与核子苦力怕 | `CombatMobs` 的受击和行动入口转交 `CreeperCombat`，核子辐射由 `NuclearRadiation` 独立推进。 |
| 普通怪物生命归零、掉落与衍生单位 | `CombatMobs.damage()`、R20 清场和 `CombatMobs.tick()` 的死亡分支汇入 `finishMobDeath()`。每个敌人消费一次掉落并结算原死亡技能。遍历敌人时延后生成下一档蠕虫，循环结束后在死亡位置生成。 |
| R42–R69 波次、装甲变体与飞行敌人 | `RoundModule` → `WaveCatalog`、`CombatMobs`、`CreationCombat`、`CreationSupport`、`CreeperCombat`、`RainbowCombat` |
| R45、R55、R65 核弹 | `RoundModule.spawnWave()` → `NuclearBombEncounter.start()`，随后由回合时钟继续推进。`MatchNotices` 播放原预警及闪屏，`MatchModule.downThenEliminate()` 结算爆炸伤亡；中止、清场与停服均通过 `NuclearBombEncounter.stop()` 还原世界边界原警告距离。 |
| R50 观察之眼与 R70 摧毁 | `RoundModule.spawnWave()` 在 R50 第 4 波启动双眼。每拍先经 `CombatMobs.observerEnemyCount()` 更新充能、追踪和光束，`MapHazardDamage` 的原版受击窗口和拍首汇总 处理命中，再推进波次。R70 第 0 波余时 200 tick 调用 `ObserverEyes.destroyForOrigin()`。 |
| R60、R63、R66、R69 拉姆达 | `CombatMobs.spawn()` → `LamdaBoss` 和 `/zb_pl/lamda.json`。导航体进入原门沿区域后起跳，`LamdaOrdnance` 推进落地冲击波和追踪导弹。`LamdaMelee` 读取 `LamdaArm` 的原左臂动画定位，提交伤害并排队下一拍击退。落地波、导弹、激光和近战均通过 `MapHazardDamage` 的原版受击窗口和拍首汇总 结算。冲刺由 `LamdaBoss` 检查前方方块和队员，`LamdaOrdnance` 负责两条红线、推进与停下的声画。激光由 `LamdaLaser` 控制原 40 拍预警、可见模型、墙面拦截和命中，击杀时清除该拉姆达自己的激光。30 段血条、受击声画和 42 拍死亡由 `LamdaBoss` 协调，`LamdaEffects` 区分外壳与主体的声画位置。 |
| R70 起源、泰坦和界蚀球 | `RoundModule.spawnWave()`／`tick()` → `OriginEncounter`，调用 `OriginCombat`、`TitanCombat`、`TitanEclipse`、`OriginTransition` 和 `OriginMusic`。原坐标和特效帧由 `Server/tools/export-pl-origin-geometry.py` 提取。 |
| R70 浮动血条 | `OriginFighter` 和 `TitanEclipse` 以 `FloatingHealth.authoredTrail()` 生成原高度的分段标签。枪伤和新生治疗更新当前生命，`OriginEncounter.tickReturn()` 在起源复现时切换 P3 的分段规则。 |
| R70 双向转场表现 | `OriginEncounter` → `OriginTransition.startToTitan()`／`startToOrigin()`／`tick()`。共用暗屏和线网；去程按原帧生成灰尘、混凝土微粒和大碎片，返程通过 `OriginGeometry.destination()` 在西场分别选取两处隐身落点，无合法位则使用各自的原固定点，只生成小碎片。两类碎片都由 `OriginEffects` 管理。 |
| R70 普通战斗瞬移 | `OriginCombat` 与 `TitanCombat` 共用 `OriginGeometry.destination()` 排除离存活参战者 5 格以内的点。无目标时起源留在原位逐 tick 重试，泰坦保留已抽取连招并取消此次瞬移。显露后的短时慢速、发光和粒子由各自时钟及 `OriginEffects` 管理。 |
| R70 起源生命和支援机器人 | `OriginFighter` 提供生命上限。`OriginEncounter` 从 P1 出场次拍和 P3 显露当拍分别驱动战斗，`hit()` 处理百分比阶段和大雷时的生命下限。`OriginCombat.tick()` 驱动 `OriginRobots` 的召唤、治疗、回甲和提示。数量由 `MatchModule.livingParticipantsNear()` 提供，射击走 `GunModule` 登记的命中入口。 |
| R70 界蚀球 | `OriginEncounter.tickTitan()` 推进预警、锁定、发球和解锁。`TitanEclipse` 依据泰坦脚点召唤并独立推进外壳、脉冲音、缓慢和碰撞。 |
| R70 三趟冲刺和泰坦散射 | `OriginPursuit` 负责冲刺预警、移动及位移累加，`OriginCombat` 选择末段的起源激光或普通雷。双眼散射由 `TitanCombat` 启动 `TitanScatter`。 |
| R70 起源激光 | `OriginCombat` → `OriginTools` → `OriginLaser`。瞄准、蓄力、发射与恢复走技能时钟，五层模型由飞行武器时钟更新。共用 `FunctionLaserEffects` 和 `QueuedSkillDamage`。 |
| R70 起源投掷武器 | `OriginCombat` → `OriginTools`。连发依时点调用 `OriginShovels` 与 `OriginPickaxes`，巨剑由 `OriginSwords` 管理三次起落。伤害统一送到 `QueuedSkillDamage`，巨剑复用 `PlayerMotion.Launches` 写入速度。 |
| R70 泰坦投剑与落雷 | `TitanCombat` 调用 `TitanSword` 与 `TitanStorm`。投剑的飞行自行更新，落雷由 `OriginEncounter` 驱动，提前结束泰坦阶段时仍可结算已有的落雷。界蚀球施法期间由 `TitanCombat.tickCooldowns()` 推进落雷和两种近战的冷却。 |
| R70 普通近战和范围攻击 | `OriginCombat`／`TitanCombat` 使用 `OriginTargeting.meleeHits()` 检查普通近战的方块与目标探点。各自的范围攻击沿用原独立时钟和 `QueuedSkillDamage`。 |
| R70 起源大小雷 | `OriginCombat.tick()` 按原优先级推进连发、雷击与激光。大雷启动时调用 `OriginTools.endVolley()` 恢复主手，普通雷与已启动连发可同时推进。`OriginLightning` 维护预警受众、预警圈、蓄力粒子及两次落雷。 |
| R70 技能结算、落地与转场 | `OriginLightning` → `MatchModule.applyImmediateSkillDamage()`。`TitanStorm` 的两段落雷 → `MatchModule.applySkillDamage()`。其他延迟技能 → `QueuedSkillDamage`。落地触发由 `OriginLanding` 采样。界蚀球撞墙经 `MatchModule.eliminate()`，转场经 `MatchModule.moveArena()` 和 `PlayerRecovery.relocate()`。 |
| R70 死亡射线与胜利时序 | 起源或界蚀球的死亡入口调用 `OriginDeathRays.origin()`／`eclipse()` 建立独立轨迹。游戏内由 `OriginEncounter` 推进，进入退场等待后由 `MatchModule.tick()` → `RoundModule.tickAfterMatch()` 继续推进。 |
| 地板与武器的火元素反应 | `LabFloor`、`PortalLabRuntime` 受击回调、`NetherCombat`、`NetherProjectiles`、`FirelordEncounter` → `ElementalReactions`。`FireReaction` 定义各组合，`FireCharge` 管理两类目标的印记到期。元素模块按当前回合和接收者粒子设置派发反馈。`PlayerRecovery` 经 `PortalLabRuntime` 的倒地／死亡回调调用 `ElementalReactions.extinguish()`。 |
| R40 地面伤害与核心门 | `LabFloor.tickFirelord()` 按方块四角与护甲机旁的木板检测，结合核心门曾开启与逃亡阶段计算接触量；`MatchModule.floorContact()` 发火圈、音效及元素效果并提交承伤。实际岩浆液另走 `LabLava`。 |
| 墙购与补弹提示 | `WallShops.use()` 按原价格处理购买、换枪及补弹。`WallShops.tickHints()` 向动作栏提交三格内的购买或补弹提示。 |
| 升级机、进阶装备和回购 | `PortalLabRuntime` 的普通实体互动 → `UpgradeMachine.use()`，一次原版右键只触发一次；`GunModule.upgradeHeld()`／`unlocked()`、`KnifeModule.upgrade()`、`Puncher.upgrade()`。击打棍说明保留原件数、冷却数值和单位。 |
| R70 商店随场地横移 | `OriginEncounter` → `MatchModule.moveShops()` → `WallShops`、`ArmorShop`、`UpgradeMachine`。 |
| Monhan 和距离判定 | `PortalLabRuntime` → `Monhan.use(player, entity, plainInteraction)`，普通右键处理一次，动画由 `MonhanActor` 播放。聊天按钮使用 `MonhanDialogue` 验证玩家、页号和当前选项。 |
| Monhan 交易与资料 | `Monhan` → `GunModule.refillAll()`、`MatchModule.reviveParticipants()`、`TemperatureModule.raise()`／`purify()`。38 条建议与 12 张敌人资料由 `export-pl-monhan-tips.py` 提取。 |
| 幸运箱坐标与重复领取 | `PortalLabMap` 指定双箱两块方块的位置和朝向。`UseBlockCallback` 调用 `LuckyChest`，买家可从任一半开启或领取。`LuckyAwards.claim()` 保留重复领取击打棍后缀 `13`。 |
| 共享武器展示柜 | Monhan 聊天确认调用 `WeaponShowcase.spawn(player, round)` 生成交互区域和原粒子。右键存入、领取和交换经 `GunModule.takeHeld()`／`restoreStored()`。`Monhan.tick()` 推进柜内展品的恢复。 |
| 弹药满载与柜内枪 | 拾取经 `PowerupModule` 补所有参战者持枪，并调用 `Monhan.refillStoredWeapon()`。Monhan 的付费队伍补弹使用同一柜内入口，`GunModule.restoreStored()` 按领枪者的容量应用补满。 |
| 新枪型和枪械以外的命中 | `GunModule` 通过 `CombatStrike` 调用命中处理。`RangedSkills` 与 `Puncher` 共用目标。 |
| 幸运箱与定向抽取 | `LuckyChest` 管理双箱的两个方块、开合及参与者交易。`LuckyPrizes` 取武器模块的实际枪型模型，`LuckyGuarantee` 保存定向状态，`LuckyAwards` 接入枪械或技能。`MonhanLuck` 使用同一份保底和奖池。 |
| 首领及附属目标的头部判定 | `GunModule` 把即时直射及极光的接触点、前探头部的结果交给目标回调。魔像、守卫者、火焰领主、拉姆达、起源及其附属目标从 `criticalHit()` 读取。泰坦以 `TargetShape.EXTENDED` 登记，常规巨人用 `GIANT`。 |
| 枪伤、护甲、爆头和中和子弹 | `GunModule` 提交命中并让 `PerkCombat.modify()` 分别提供基础追加、百分比和绕甲追加。敌人先检查各自护盾及无敌，再调用 `CombatStrike.healthDamage()` 按阶段取整。普通及精英走 `GunModule.track()` 登记生命，免疫中和的首领走 `trackBoss()`。彩虹狙击的距离来自 `GunModule.traverse()` 的半格步数。 |
| 火焰子弹的燃烧 | `GunModule` → `PerkCombat.afterHit()` 刷新受击目标的 60 拍状态并记录射手 UUID。`MatchModule.tick()` → `PerkCombat.tick(round)` 每 20 拍查询当前连接，通过 `GunModule.bonusHit()` 更新目标生命并发送原粒子。`CombatStrike` 提供无普通受击动画的额外伤害标志。 |
| 灰烬火焰发射器与灰烬子弹 | `GunModule` 在实际发射后调用 `PerkCombat.shooting()`，先结算发射器自身 `−1/+2`。`finishShooting()` 在拍尾按独立档位尝试灰烬子弹的 `−2`，由灰烬火焰发射器触发且扣血成功时再补 `+2` 金血。 |
| 回音复制时点 | 普通枪械首发、视差实际伤害拍、夏季蓄热爆发、函数枪毁灭激光和共鸣主动首波调用 `GunModule.requestEchoCopy()`。在回音射击间隔、待续射或装填期间发出的请求当场丢弃。视差复制后的零拍装填由 `GunMagazine.startReload()` 当拍完成。 [实测](PARITY.md#回音首发续射与零拍装填) |
| 普通、双管及彩虹霰弹枪 | `GunModule.fire()` 使用原有各颗弹丸的发射次序和本地坐标偏移。`GunRayAim.spread()` 重建首次命中检查及后续半格推进的方向。彩虹发射的每组五颗共用一种颜色。 |
| 电击枪与中和恶魂接触 | `GunModule.traverse()` 和 `MusicGunRay.trace()` 通过 `touchNeutralizationGhast()` 单独转交恶魂反馈。`chainZapper()` 从主目标选择最近的有效连锁目标，使用常规身体命中入口结算。 |
| 春季枪复苏精华 | `GunModule.strike()` → `SeasonalCombat.adjust()` 命中抽取。精华使用掉落物及乘客文字，按物品年龄、距离和参战状态拾取。`GunModule.onLoad()` 清理遗留实体。 |
| 冬季枪范围伤害 | `SeasonalCombat.winter()` 依据主弹接触的暴击判定选择溅射伤害。`GunModule.hitSplash()` 仍走常规伤害、统计与增益入口。 |
| 特殊枪械与蓝图 | `GunModule` → `MovingGunShots`、`BeamGunSkills`、`SeasonalCombat`、`SummerBurst`、`BlueprintRoll`、`FunctionLaser`。彩虹火箭筒由 `RainbowBurst` 播放爆炸帧。挽歌的空弹匣治疗调用 `GunPresentation.lamentHeal()`。共鸣技能的粒子由 `ResonanceEffects` 读取导出帧。铜枪的射击表现使用 `CopperShotEffects`。升级机经 `GunModule.upgradeHeld()` 重铸。`BlueprintRoll` 提供品质显示、厘度散射与半格弹道粒子，`GunModule.tickGun()` 在续射拍核对主手。 |
| 绯红与迷离火焰 | `NetherCombat.tickSkill()`、`damage()`、`die()` → `NetherFlames`。魂火显示通过 `NetherProjectiles.display()` 登记，死亡与清场时随主体清理。 |
| 火焰射手、迷离射手及绯红、迷离守卫者僵尸 | `NetherCombat.tickSkill()` → `NetherRangedAttacks.tickCaster()`。独立推进两种箭弹和两种守卫光束，沿用 `RoundModule.shelterHit()`、`ElementalReactions` 和 `MapHazardDamage`。 |
| 爆炸恶魂与超级大炸弹 | `RoundModule.spawnWave()` → `PortalStage.warnDropship()` 发波次预警，`PortalStage.tick()` 随后发送聊天键 `zb.zombie.dropship.tellraw.0`，中英文以[旧录像](ACCEPTANCE.md#2026-12-09-旧录像警告与独立服进服资源包)为准。`NetherCombat` 调 `DropshipFlight` 推进巡航、悬停和离场，`DropshipPayloads` 跟随或引爆炸弹，最终由 `MatchModule.hitDropshipBomb()` 结算。 |
| 岩浆怪与巨型岩浆怪 | `NetherCombat` → `MagmaGrowth`／`Omegagma`。`RoundModule.startRound()` 经 `PortalStage.warnMagma()` 发送回合提示，巨型岩浆怪调用 `MatchNotices` 和 `MapHazardDamage` 播放临界预警并结算。 |
| 迷离传送使 | `NetherCombat.tickSkill()` 更新技能计时，受击和死亡由 `WarpedTeleporter` 处理。远距落点沿用 `PortalStage.magmaPoints()`。 |
| 仿生僵尸、蠕虫与波次寻路范围 | `CombatMobs.spawn()` 初始化外观属性，并和 `NetherCombat.spawn()` 共用 `WaveMobNavigation.register()`。蠕虫下一阶段由 `MobSpec.wormChild()` 提供，经正常死亡入口原位生成。 |
| 灰烬射手与心灵射手 | `NetherCombat` → `LateNetherSkills` → `NetherArrows`。两类射手使用原导航目标。房间每拍推进半格采样，R40 通过 `RoundModule.shelterHit(at, tenths)` 拦截。 |
| 堕落恶魂的出场与火球 | `NetherCombat.ghostColumn()` 查出生列。`LateNetherSkills` 调 `SpiritGhast.tickBody()` 与 `tickFireballs()` 更新悬浮、蓄力、移动、范围爆破及死亡声音。 |
| 陨星寻路和陨石 | `NetherCombat` 登记炽足兽的生命与命中，由 `LateNetherSkills` 转交 `AshMeteor` 管理寻路僵尸、射击、范围伤害和下一拍击退。 |
| 灰烬、灵魂和虚空吞噬者 | `NetherCombat` 的受击和死亡入口 → `LateNetherSkills`／`NetherSpirits`，处理主体粒子、范围伤害、飞行头颅及房间清理。 |
| 灰烬巫师的导弹与奥术爆炸 | `NetherCombat` → `LateNetherSkills` → `AshWizard`。发射后由房间推进弹体和粒子，使用 `NetherProjectiles` 的模型管理及 `MapHazardDamage` 的原近战承伤窗口。 |
| 极光开箱、升级和半格命中 | R31 起的 `LuckyChest`／`LuckyAwards` 发放极光，`UpgradeMachine` 经 `GunModule.upgradeHeld()` 进阶。`MovingGunShots` 通过 `GunModule.touchesProjectileSample()` 使用 `GunHitbox`，巨人及泰坦在登记时提供旧扩大高度。 |
| 飞行弹的磁吸、反弹和分裂 | `GunModule.fire()` → `MovingGunShots.fire()`。服务器每拍调用 `MovingGunShots.tick()`。飞行弹按半格调用 `GunModule.steerMagnetic()`，雪球按物品当前速度和最近可命中目标选探点。`WeaponBlocks.obstructs()` 检查弹道是否被方块截断，`GunHitbox` 检查命中。城池和中和恶魂交由 `GunModule` 的命中入口，彩虹火箭爆炸交由 `RainbowBurst`。 |
| 视差光束与怪物护甲 | `GunModule.rightClick()` → `BeamGunSkills`。光束以半格采样决定长度，复用 `GunHitbox` 和已登记的城池。红束经 `GunModule.cutArmor()` 修改 `CombatArmor`，起源回甲机器人复用同一护甲。`GunKnockback.strikeParallax()` 写入视差的次拍击退。 |
| 共鸣主动技 | `GunModule.dropAction()` → `BeamGunSkills.requestResonance()`。施放阶段逐拍由 `BeamGunSkills` 推进。光线沿途检查碰撞后选择下一名敌人，同名传播向 `GunModule.hitAt()` 提交原枪伤和奖励。 |
| 函数枪毁灭激光 | `GunModule.dropAction()` → `FunctionLaser.request()`。`FunctionLaser.tick()` 驱动蓄力、视角和伤害。声画使用 `FunctionLaserEffects` 和原显示层时间表。阈值随当前枪械的 `ItemStack` 保存。 |
| 增益售货、替换和补买 | `PortalLabRuntime` → `PerkVending` → `PlayerPerks`，共用 `PerkCatalog` 和 `MatchEconomy`。售货机的 `offer()`、`replacementOffer()`、`purchaseMessage()` 提供原悬浮说明、替换图标及购买回执。`PlayerPerks.toggle()` 更新灰烬子弹的原档位、第四行说明和聊天。Monhan 的入口为 `MonhanPerks`；R41 起共用 `PlayerPerks.equip()`、`PerkCatalog.purchaseMessage()` 和原购买声画次序。 |
| 连续购买护甲 | `ArmorShop.ArmorScreen` 在同一交易窗口刷新槽位 13。右键用原护甲机小型互动实体。 |
| 治疗、电击棒、引力法杖及引力和雷击增益 | `RangedSkills.use()` 合并左键和右键。治疗直接选有效参战者。电击棒通过 `GunModule.lightningRodTarget()` 获取落雷目标。法杖寻找第一个阻挡方块。技能和增益复用 `GravityVortices` 或 `LightningStrike`，装饰雷击由 `CosmeticLightningMixin` 管理。`RangedSkill.item()` 和 `displayCooldown()` 使用旧说明的数值与样式。 |
| 命中奖励与临时金血 | `GunModule` → `PerkCombat` 和各地图目标注册的命中处理。`CombatFeedback` 提供金币消息。`PlayerAbsorption` 提供加成、扣除、封顶和衰减。 |
| 金钱丢失 | 售货机按 `PerkCatalog` 发放。`GunModule` 在真实弹道和视差伤害拍创建 `GoldThrower.Shot`，向 `PerkCombat` 提交命中。`MovingGunShots` 等待雪球的全部碎片，瞬时齐射使用 `GoldThrower.Volley`。`PortalLabRuntime.leftClick()` → `MatchModule.leftClick()` → `PerkCombat.leftClick()` 记录每拍左键。击杀前查询 `CombatMobs.hasScheduledDrop()`，额外倍金加成通过 `PowerupModule.dropFromMonster()` 归位。 |
| 对局设置与粒子 | `PlSettings` 处理 `/setting`、聊天选项及夜视，`LocalPlSettings` 保存设置。`PlParticles` 按接收玩家分发枪械和其他粒子。 |


| 功能 | 查找位置 |
| --- | --- |
| 冲锋枪与回音移速 | `GunModule.tick()` 调用 `selectedGun()`，按参战身份同步临时移速修饰。 |
| 核心倒地文本与隐身 | `PlayerRecovery.downWithCause()` 复用带 `#FF0000` 的核心区域组件。`MatchModule` 关闭对局队伍的友军半透明显示。 |
| P5 火焰领主锁血、减速和灼热领域 | `FirelordEncounter.hit()` 在扣血及护甲计算之前转入 `FirelordEscape.hitPursuer()`。`NeutralizationGhast` 将恶魂命中转入同一入口。`EscapeChase` 每拍调用 `CoreContactDamage.aura()`。 |
| P4 司令塔护盾 | `FirelordLegion.land()` 第一落点生成司令塔。`SpiritCommander.setShielded()` 统一设置傀儡的原生无敌及枪械抗推，死亡后逐只解除。 |
| 旁观者退出战斗判定 | `MatchModule.participating()` 使用对局名单。`PortalLabRuntime` 处理攻击和受伤入口，`MobHealthMixin` 约束原版选敌。 |

`/menu freeze`、`/menu restart`、`/menu items`、`/menu reset` 在 `PortalLabRuntime` 注册，由 `MatchModule` 调度波次冻结、重新设定波次时钟或标准物品；页面分行和各组按钮由 `DebugMenu` 排列。

## 本轮验收入口

[2026-12-09 本轮验收](ACCEPTANCE.md#2026-12-09-本轮追加问题验收与交付)　明示包版本、实测和限度。

| 功能 | 修改入口 |
| --- | --- |
| 菜单、模板和金币反馈 | `PortalLabRuntime` 注册 → `MatchModule.debugMenu()` → `DebugMenu.show()`；`debugGold()` → `MatchEconomy` → `CombatFeedback.showReward()` 与 `MatchSidebar`。用 `/round` 跳关，不把选回合再加回菜单。 |
| 跳关、旧怪与整局复位 | `MatchModule.debugRound()` → `RoundModule.jumpToRound()`；`CombatMobs.transitionRound()` 及各首领 `leaveRound()`；`PortalStage.enterRound()` 对齐目标门状态，`LabFloor` 和 `ArenaTerrain.authoredFloor*()` 铺原图。整局复位只走 `restoreArena()` 及对局快照恢复。 |
| 地板效果、实际承伤与延迟技能 | `LabFloor.tick()`／`tickFirelord()` → `MatchModule.floorContact()`，复用 `PlParticles`、`ArenaSound`、元素与承伤入口。`PlayerHealthMixin` → `MapHazardDamage.accept()` → `settle()`；延迟技能则经 `QueuedSkillDamage` 和 `SkillDamage`。 |
| 权限及创造模式丢枪 | `Zombies.roomPermissionLevel()` 统一 `CheatPermissionsMixin` 和 `CheatPermissionStatusMixin`。`InventoryLockMixin` 调 `MapRuntime.preventDrop()` 接住丢枪，不拦普通创造物品；Q／F 保留原装备技能入口。 |
| 金币颜色、Perk 与掉落归位 | `MatchSidebar.participantLine()`、`ArmorShop` 的 Lore 样式；`PerkVending.start()` 创建小交互框。`PowerupModule.dropFromMonster()` 先按门户调整，再由窗口归位回调检查掉落。 |
