# PL 接口

接口与其实现均位于原 PL 工程的 `zb.pl` 包，`PortalLabRuntime` 组装对局。

| 调用 | 语义与当前调用方 |
| --- | --- |
| `InstanceRegistry.allocate(UUID, int)`、`release(InstanceId)` | SQLite 写事务中取号或归还，`InstanceCommand` 调用。重复端口会回滚取号，归还时要求编号和房间 UUID 一起匹配。 |
| `InstanceRegistry.rooms()`／`find(int)` | 读取本地活动登记；当前由房间命令和启动时身份校验使用。 |
| `RoomName.read(path)`／`InstanceRuntime.open(path, name)`／`close()` | `RoomName` 从 `motd` 读取房间名。`InstanceCommand.run()` 传入 `snow.zombies.roomRoot` 和 `snow.zombies.roomId`，服务启动时校验房间登记。独立包通过目录标志进入独立房间分支。两种启动均持运行锁，由 `Zombies` 关闭时释放。 |
| `InstanceRuntime.readRoomName(gameDirectory)` | 有独立服标志时优先读取 `zombies-standalone.txt` 的 `room-name`；没有该键时兼容旧包并从 `server.properties` 的 `motd` 读取。普通托管房间仍直接按 `motd=PL #n` 解析。 |
| `InstanceRuntime.standalone()` | 读取实际启动分支。`PortalLabRuntime` 交给 `MatchModule` 选择候场容量与人数格式，`cheats()` 负责房间权限和成绩资格，`manualStart()` 决定是否自动倒计时。 |
| `config/polymer/resource-pack.json`／`config/polymer/auto-host.json` | 独立服部署契约：`resources.zip` 是生成输入，同端口 AutoHost 在登录时发送生成的 `polymer/resource_pack.zip`；不接入 `MatchModule` 或联机网关。 |
| `StandaloneRoom.identity(directory, name)` | 独立房间启动持锁后从 `data/zb_pl/standalone-room.sqlite` 读取 UUID，首次启动分配 UUID。传入的 `RoomName` 用于本次房间名称。 |
| `LocalPreviewLink.start(server)`／`publish(server, phase, waitingCapacity)`／`stop()` | `PortalLabRuntime` 在试玩启用时发布状态。大厅接收的格式见 [状态和路由](PREVIEW.md#状态和路由)。 |
| `LocalPreviewLink.returnToLobby(player)`／`MatchModule.phase()` | `/hub`、等待区床与结算结束调用退场。阶段从 `MatchLifecycle` 读取。试玩进程发原版转服包，独立测试进程使用原有退场断开行为。 |
| `MatchLifecycle.Rules`／`WaveClock.Step` | 地图提供人数、倒计时、结算时限和每波持续时间与待生成数。`PortalLabMap.MATCH_RULES` 和 `WaveCatalog.Wave` 提供 PL 参数。 |
| `ArenaWindows.Site`／`LuckyChest.Site` | `PortalLabMap` 提供窗和箱体坐标、窗板、方向及范围。`LuckyChest.Site` 接收双箱左右方块、朝向及原声源与奖品坐标。共享系统维护运行状态。 |
| `LuckyChest.chooseReservation(player, prize, change)`／`LuckyGuarantee.cancel(player)` | Monhan 显示选项，保底模块结算预约扣费及取消退款，拒绝时返回原因。 |
| `MatchLifecycle.join(UUID)`／`waitingArrival()`／`leave(UUID)`／`tick()` | 游戏线程调用，返回准入结果或倒计时／开局事件。参与者 UUID 按入房先后冻结，旁观者无需批准。 |
| `MatchLifecycle.join(UUID)`／`leave(UUID)`／`isPresent(UUID)` | 同一对局内保留参战 UUID。`MatchModule.disconnected()` 先记死亡，重连以旁观身份等待复活。非参战 UUID 直接成为旁观者。`MatchModule` 和 `MatchSidebar` 读取同一在场记录。 |
| `PortalLabMap.insideWaitingArea(player)`／`MatchModule.leaveWaiting(player)` | 倒计时推进前按原等待区的实体碰撞框相交规则核对。越界和退出床共用退场，退出者和仍在等待的成员收到原提示。退场前从候场名单移除该玩家。 |
| `MatchLifecycle.Rules.withCapacity(int)` | 复用地图时限并设置候场上限。独立服用 `PlayerManager.getMaxPlayerCount()`，管理服用地图容量或管理作弊房容量。 |
| `MatchSidebar(Scoreboard, int, boolean)`／`waitState(players, countdown)` | `MatchModule` 在独立房启用仅人数样式。入场、离场、倒计时均提交候场人数。管理房保留人数分式。 |
| `AttributePanel.show()`／`owns(entity)`／`click(player, entity)`／`values()` | `MatchModule` 显示和清理面板，`PortalLabRuntime` 只转发候场玩家主手的左键或右键。两项倍率由 `MatchMultipliers` 限制在 20%–180%，开局传给 `MatchEligibility.started(values)`。 |
| `PrivilegedCommands.EVENT` → `MatchModule.privilegedCommand()` | 进行中、原本合格的房间首次执行高于普通权限的指令时标为 `PRIVILEGED_COMMAND`，各客户端只收到一次原因。开始时取作弊与非标准属性的优先级更高；结算从同一个 `MatchEligibility` 读取。 |
| `MatchSidebar.remainingEnemies(int)` | `round()` 每拍显示敌人数，`MatchModule.victory()` 胜利清场后再取一次总数。 |
| `MatchSidebar.participants(lifecycle, economy, recovery)`／`clock(elapsedTicks)` | 对局每拍检查成员状态和金币，余额按原千位分隔；成员行由白色姓名、白色分隔符和金色余额三个独立文本片段组成。每秒刷新时间，入场、重连及结算可通过 `gameState()` 同时刷新两部分。 |
| `PortalLabMap.enter(ServerPlayerEntity)` | 按旧坐标命令取 `(300,92,168)` 方块的底面中心，朝向 `180°`。`MatchModule.prepareArrival()` 用于等待、直接旁观及等待下回合的重连，下一回合复活共用此入口。 |
| `MapRuntime.swapAction(player)`／`GunModule.swapAction(player)` | `InventoryLockMixin` 拦截原版 F 后派发给当前地图。PL 只为可操作且主手持有悖论的参战者发动黑暗侵蚀。Q 沿已有 `dropAction()` 发起梦境进出。 |
| `GunModule.waveOrigin(player)`／`dreamBlocksRound()` | `RoundModule` 按原地图锚点挑选刷怪点，并在进出梦境的转场期间等待。收纳怪保留在敌人注册表和剩余数内，回场时恢复原怪，不替换 UUID。 |
| `GunModule.releaseDream(playerId)`／`resetParadox()` | `MatchModule` 在断线、倒地或淘汰时退出并归还该玩家收纳的敌人。在重开、换局、胜败、停机时清理悖论转场、临时区块票和飞行弹。 |
| `LoadoutModule.waiting(player)`／`combat(player)` | 在准入或开局时替换装备。由 `MatchModule` 同步调用装备与枪械初始化。 |
| `MatchEconomy.open(UUID)`／`balance(UUID)`／`award(UUID, int)`／`spend(UUID, int)` | 游戏线程内的对局金币，断线期间保留内存余额。写入要求已报名玩家，余额不足的扣款返回 `false`。`spend` 有单元测试，现有运行模块调用加金币和读取金币。 |
| `KitModule.save/load/list/rename/delete()`／`KitStore` | `/kit` 在游戏线程处理操作。数据按玩家 UUID 分区写入 PL 房间数据目录；`load()` 恢复物品、效果、经验、Perk 与枪械状态。蓝图按原随机结果恢复，不重新掷骰。`BlueprintRoll.encode/decode` 连同 `ItemStack.CODEC` 保存随机参数、粒子、音效/音调和 Lore；隔离 R1 局内检查通过真实蓝图保存、移除、载回及再次开火验证显示、弹量、声音与粒子。仅在玩家执行 `/kit` 时读取／写入。 |
| `MatchModule.debugMenu(player, "clear", …)`／`RoundModule.debugClearMobs()`／`CombatMobs.debugClearMobs()` | `/menu clear` 只在运行中的管理员调试菜单可用。清理带 `zb.pl.debug_clear_mob` 的已注册敌方目标时调用其正常命中/死亡处理；迭代目标注册表的快照，兼容死亡回调内注销目标。`CombatMobs` 先解除城池屏障；R40 由 `FirelordEncounter.debugClear()` 独立清除无敌中和恶魂并结束有护罩阶段的首领，再由通用注册表清理其余目标。遍历快照兼容死亡回调内注销；不会重启或跳回当前回合。 |
| `rightClick(player)`／`leftClick(player)`／`tick(players)` | 初始化当前枪并在服务线程合并一 tick 内重复输入，左键在右键后处理。弹量状态按 UUID 保留。 |
| `GunModule.track(LivingEntity, Target[, initialHealth, CombatArmor, floating, health, TargetShape])`／`untrack(LivingEntity)` | 训练目标和实际敌人登记后收到射手、`CombatStrike` 和命中点。目标可提供出生与实时生命、护甲和固有浮空属性。视差先削甲再结算伤害，极光读取浮空类型，`TargetShape` 提供命中和头部规则。默认使用旧服公共伤害路由。 |
| `GunModule.hitFeedbackRoute(entity, HitFeedbackRoute)` | 对照旧服 `gun/damage/damage` 的公共调用或提前返回专用流程，设置目标当前使用的 `COMMON_DAMAGE`／`SPECIAL_DAMAGE` 路由；普通目标默认公共路由。共享确认声只在公共路由的枪击命中上播放，不读取金币或命中统计。状态变化应与目标原有护盾／解锁生命周期同步。 |
| `GunModule.equipFunction(player, slot, threshold)` | 走普通函数枪装备入口，在物品组件记录 200–1,000 的毁灭激光阈值。普通取得和升级途径延续现有阈值规则。 |
| `ActorVisibility.setCombatName(actor, name)`／`hideMobName(actor)`／`customCombatName(actor)`／`combatName(actor)` | 移除客户端原生头顶名字，服务端保留原名。共鸣、视差的造物识别、雷击、倒地来源读取保留名称，NEAT 从原生实体属性读取数值。 |
| `MobHealthView.sync(body, currentTenths, maximumTenths)` | 对实体自有的地图血量池同步真实最大生命 `maximumTenths/10` 和当前绝对生命 `currentTenths/10`，使用 Lobby／PL 共用的 AttributeFix 服务端范围。死亡和阶段锁血由所属地图模块决定；R70 先落定阶段锁血再同步。 |
| `ArenaRecords.announce(world, titleKey, composer)` | 以 `zb.bgm.tellraw.0` 送曲名与作者给场内玩家及旁观者。播曲、停曲和回场接曲由调用的音乐模块管理。 |
| `GunModule.trackBoss(entity, target, initialHealth, armor, floating, health, TargetShape)`／`acceptsNeutralization(entity)` | R20 首领、R30 主体守卫者、R40 火焰领主及 R70 起源、泰坦与界蚀球登记中和免疫。`PerkCombat` 读取登记，中和追加取普通及精英目标首次实际结算时的实时血量。 |
| `RoundModule.start(announcer)`／`tick(active, announcer, completedRound)`／`status()`／`stop()` | `MatchModule` 调用，初始化回合，派发波次，报告剩余数量，停服丢弃本对局敌人。进入回合需具有涉及的敌人、出生方式及钩子的运行支持。 |
| `RoundModule.restoreArena()`／`ArenaWindows.reset()`／`CoreDoor.reset()` | 复位固定地图区域。整局换局精确写回窗板，`restoreAll()` 保留木工加成只修可维修位置的语义。核心主门在湖底、地板、门户、支路机关之后恢复。 |
| `PortalStage.constrainPlayers(players)`／`PlayerMotion.repelAtZ(player, z)` | 保留 1.21.8 原命令的桥边及门户范围、相对横纵坐标、朝向与速度处理，旁观者可通过。 |
| `ArenaWindows.route(window, mob)`／`tick(players)`／`bringDropInside(item)` | `CombatMobs` 与 `NetherCombat` 提交尚未入厅的怪物。`route()` 将原拆板范围的碰撞框相交同时用于计数和停等；近处寻路节点提前结束时以原版移动控制续走。`RoundModule` 每 tick 调用窗户处理多人共拆、单人维修及原坐标回推。受让维修玩家从下一拍起更新进度。`PowerupModule` 通过 `effects()` 传入的路径检查掉落是否需要移到窗内。 |
| `PlayerRecovery.begin(player)`／`active(player)`／`down(player, source, audience)`／`recover(player)`／`rejoinForNextRound(player)`／`hasPendingRescue()` | `MatchModule` 在参战、致命伤、回合推进或重连时调用。`PlayerRecovery.tick()` 驱动救援、睡眠假人的同步及倒计时。`hasPendingRescue()` 在倒地目标仍有救援计时器时返回 true，供 `MatchModule.tick()` 在全员倒地时暂缓失败结算；点击救援不会因救援者倒地而取消，可完成后继续救援链，潜行救援覆盖按原逻辑重置计时。同一被救者获救后 100 tick 的救援冷却只改变下一次救援的起始速度。 |
| `SleepingPlayer.sync(online)`／`discard()` 与 `DownedCamera` | 倒地时客户端获得与本体同名、同皮肤的独立玩家资料和睡眠实体。假人不列进 Tab。原倒地点的服务端实体作为旁观锚点，倒地期间取消切换视角及旁观传送。 |
| `PortalLabMap.areaAt(playerBounds)`／`recoverySeat(world, pos)` | `PlayerRecovery` 在倒地时按原选区判断实验室、核心或未知区域，并向下查找落座点。与弹道共用 `GUN_PENETRABLE` 标签。 |
| `MatchActionBar.show(player, priority, text)`／`withdraw(player, priority)`／`flush(online)` | 玩家动作栏在服务器 tick 末刷新，按救援、武器状态、武器读数和窗户提示优先级处理。上个提示退出后回到当前有内容的提示，无提示时清空。 |
| `RegenerationClock.tick(naturalHealing, fastRegeneration)` | `PlayerRecovery` 接收温度模块给出的自然回血许可，在常温按 26 或 13 tick 回血。高温时仅快速恢复增益保留 26 tick 间隔。 |
| `PlayerPerks.syncHealthLimit(player)`／`MatchNotices.refreshTitle(player, title, in, stay, out)` | 倒地清空装备时撤下生命上限增益，恢复装备后先恢复增益再回半血。进行中的救援每 tick 按 0/2/0 刷新标题，核闪屏保护期间暂停发送。 |
| `LocalResults.save(CompletedMatch)`／`find(UUID)` | `PortalLabRuntime` 按游戏 UUID 将完局不可变快照写入本房间 SQLite。重复内容不再次入库，冲突保留原结果。大厅互通仍走现有桥接契约。 |
子服目前彼此独立。大厅的 `GameDirectory` 和 `LobbyServices` 位于不同进程，本地命令直接执行上述房间操作。

| 调用 | 语义与当前调用方 |
| --- | --- |
| `WallShops.use(player, entity)`／`ArmorShop.open(player, eligible)` | 实际可点击交易入口由 `PortalLabRuntime` 事件分发判断参与者状态，交易后装备模块同步。 |
| `ArmorModule.set(player, grade)`／`grade(uuid)` | 按原槽位装备材质、原护甲名称、无声换装及隐藏的缚魂诅咒。关闭原版伤害耗损，由对局承伤接口读取实际护甲级别。 |
| `EquipmentItems.enchantedAppearance(stack)` | `Gun.createItem()`、`KnifeModule` 和 `Puncher` 的强化物品调用，保留原附魔光效及附魔物品的默认青色名称底色。技能、弹药和伤害继续由 Java 状态控制。 |
| `GunModule.starter(player, gun)`／`equip(player, slot, gun)`／`refillHeld(player)`／`refillAll(player)` | 出生时初始化整套持有枪械。商店按槽替换或补单枪，加成更新所有枪械。 |
| `GunModule.equipOffer(player, slot, offer)` | 幸运箱在指定槽发放已解锁的型号，返回奖池基础型号的六行原参数。蓝图返回当次实际随机参数。 |
| `GunPresentation.report(player, gun, burst)`／`GunTrails.renderSamples(world, gun, from, direction, first, last, shotColor)` | `GunModule` 按主击或后续连发选择原声效，按半格采样绘制延续或反弹弹道，沿用当前玩家的枪械粒子设置。 |
| `WeaponBlocks.penetrable(state)` | 读取 `zb_pl:gun_penetrable` 判断当前方块。枪械、观察之眼、场地核弹、烈焰人火球、拉姆达冲刺和导弹各自提供判定探点。 |
| `WeaponBlocks.obstructs(world, from, to)` | 直射、线性飞行弹和雪球前探共用逐格遮挡检查。沿用 `gun_penetrable` 标签，不访问未加载区块。 |
| `GunRayAim.straight(eye, yaw, pitch)`／`GunHitbox.touches()`／`headshot()` | 直射的第一点和后续推进采用原两次方向换算。即时枪弹和极光共用每个采样点的选择范围。`GunTrails.renderSamples()` 使用起止半格序号。 |
| `AirGunWaves.add(shooter, rayPosition, probeDirection, gun)`／`tick(targets)` | 依据当前半格步的起点和入射方向放置固定风波，冻结射手开火时的水平朝向。末拍先在 5 格内检查旧三维扇区，再更新漂浮时长并将探点作为击退起点。`tick()` 使用包括暂时无法枪击的已登记目标。 |
| `GunKnockback.strike(target, origin, source, force)`／`StatusEffectDuration.zb$setDuration(duration)` | 空气枪复用次拍击退队列，提交末拍实际探点和风波源点。漂浮时长通过原版效果实例写入，保留已有较高的等级。 |
| `CombatStrike.knockbackPower()`／`GunModule.hitAt(..., force, reverseForGravity)` | 常规枪击和蓝图从武器读取数据。视差两种束和雪球碎片提交各自的推力。红束已经吸引，由 `reverseForGravity=false` 跳过引力子弹的二次反转。 |
| `MeleeCombat.swing(player)`／`attack(player, target)`／`tick()` | 同一玩家同一拍合并输入，优先使用直接命中，其次使用原十二个四分之一格双框探点。共用已注册的战斗目标与原近战恢复。 |
| `GunModule.hitMelee(player, target, puncher, force)`／`GunKnockback.strikePuncher(target, source, force)` | 提交 6 点近战、10 金币与可选击打棍击退，命中增益走 `PerkCombat`。击打棍从使用者脚点算原三轴动量，明确免推的敌人不入队。 |
| `KnifeModule.guard(player)`／`guarding(player)` | 持刀右键开启十拍格挡及移速、攻击力修饰。受击窗口接受的伤害及地图技能由 `MatchModule.applySkillDamage()` 调用 `SkillDamage.afterDefenses()` 统一在护甲之后应用格挡，再算 Perk、房间倍率、金血／红血。 |
| `GunModule.gunResistance(target, percent)`／`tickKnockback(world)` | 可登记原版属性无法表达的抗性或特定对象的固定枪械抗性。逐次命中的速度合成在 `GunKnockback` 完成，同拍覆盖旧值。目标注销或停局回收队列。默认读取活体的原版抗性，原枪械免推标记按全抗性处理。 |
| `MobEntityHooks.zb$withoutNativeKnockback(hit)` | `GunModule` 仅在枪击的目标承伤回调期间抑制原版附带推力；不转换生命值或伤害。 |
| `GunModule.steerMagnetic(candidates, at, rotation)` | 普通直射与音枪共用每半格的磁吸。用目标脚部距离选择 3 格内最近的有效目标，按旧千分位计算瞄点。当前探点应用入射方向，转向只改变本步实际移动和后续探点。 |
| `MusicGunRay.trace(guns, player, gun, aim)` | 单发保存各目标侧面采样及待结算的命中。`GunHitbox.musicSide()` 返回原选择器各自的两半结果，供三个轴分别处理。向 `GunModule.hitAt()` 传入入射方向，用原头部检查判定暴击。碰到城池护盾时，`interceptBarrierAt(player, strike, probe, cueAt)` 用前方半格检查盾，上一采样点播放反馈。 |
| `GunRayAim.spread(eye, yaw, pitch, sideways, vertical)` | 普通、双管和彩虹霰弹枪按原发射顺序提交相对视线的水平及垂直偏移，返回首次接触和后续半格位置分别采用的朝向。 |
| `GunModule.TargetShape` | `STANDARD` 使用常规身体与头部采样。`EXTENDED` 为泰坦扩大身体上方的碰撞范围，仍用普通头部采样。`GIANT` 为常规巨人同时启用扩大范围和向上探查的爆头判定。 |
| `GunModule.criticalHit(contact[, fallbackHeight])` | 先读取直射或极光已计算的头部结果。其余命中默认按命中体的眼高及体型换算，魔像可传旧有备用阈值。各目标的扣血及统计由原回调结算。 |
| `GunItemText.forGun(id)` | `Gun` 构造物品时读取原自定义名称与说明，供持枪、墙购、升级和展示柜使用。 |
| `CoreDoor.start()`／`firstBomb()`／`secondBomb()`／`use(player)`／`seal()`／`restoreLocked()` | 对局开始建立初始门，`FirelordEncounter` 提交两次炸弹，`FirelordEscape` 在拉杆供电时封门，返回门传送后恢复初始门价。`PortalLabRuntime` 在普通实体互动调用 `use(player)`，门支付使用 `MatchEconomy.spend()`。 |
| `WaveSpawners.choose(kind, playerPositions)`／`chooseGiant(playerPositions)` | 按活跃参战者所在位置抽取 32 格内的原标记，选择范围内所有普通点用过后只回收该范围。巨人坐标只用一次，到下一波才清空。 |
| `PowerupSchedule.forWave(round, wave)`／`CombatMobs.assignDrop(effect, origin)`／`PowerupModule.dropFromMonster(effect, at[, shorter])` | 波次从随机原标记找最近的可用敌人。无可用敌人则在下一波尝试。怪物死亡发放 1,200 tick 的普通加成。短时掉落在地上保留 200 tick，也使用窗和传送门归位。`dropFromMonster()` 先定位地面上方 1.5 格，再交给现有 `drop()`。明确给定坐标的技能直接调用 `drop()`。`PowerupModule` 管理拾取、效果和计时。 |
| `CombatMobs.spawn(UltimateChaos.ID, ...)` | R20 最后一波从原刷怪候选位置生成首领。`UltimateChaos` 在原背景点 `(300.5, 110, 120.5)` 触发闪电并发送出场公告。 |
| `CombatMobs.spawn(ChaosGolem.SPAWN_ID, ...)` | R10、R13、R16 和 R19 的门户魔像由 `ChaosGolem` 从原脚点 `(300.5, 100, 126.5)` 生成外壳及八件模型，背景雷光位于 `(300.5, 110, 120.5)`。 |
| `PortalStage.open()`／`warnGiant()`／`tick()` | `RoundModule` 在 R10 发起开门序列，并在巨人波次调用预警。两条时钟独立推进，使用 `ArenaSound.at()` 在 `(300.5, 99, 131.5)` 播放原声。开门序列的四次门面复制使用原方块坐标。 |
| `ArenaTerrain.floor(sourceHeight)`／`floorFromAdjacentArena(sourceHeight)`／`copy(source, size, destination)` | 在服务端读取地图模板区域、放置同一幅图中的地板和底层。`LabFloor` 与 `GuardianTerrain` 调用。 |
| `TemperatureModule.help(player)` | `PortalLabRuntime` 以温度表的普通实体互动为入口，向点击者发送八行当前温度档位说明。 |
| `TemperatureModule.newRound(round)`／`model()`／`purify()` | `MatchModule` 更新回合、恢复和环境伤害。R21–R40 进入每回合时重建显示，场地温度按原模型延续。`NetherCombat` 读取枪伤倍率，加成模块调用净化。 |
| `TemperatureModule.announceNether()` | `PortalLabRuntime` 向 `RoundModule` 接入温度提示回调。R21 第 1 波调用一次，刷新温度表并播放原环境音和聊天提示。 |
| `LabLava.tick(round, escaping, active)`／`recentlyScorched(player)`／`resetPlayer(player)`／`clear()` | R30／R40 的真实岩浆液使用独立 3 tick 脱液冷却、10 tick 接触命中窗口及 100 tick 连续灼伤重置；其他回合不推进计时。调用方是 `RoundModule`；`GuardianEncounter` 读近期灼伤来筛选洞察之眼目标。`PlayerRecovery` 回调清掉倒地／死亡者的窗口和待弹出。该模块不处理核心显示柱或岩浆块地板。 |
| `PlayerMotion.lift(player, height, resetFall)`／`Lift.confirmed(player)`／`applyLiftLaunch(player, vector)`／`setVerticalSpeed(player, speed)` | 首拍相对移出岩浆，战斗路径复位服务器竖直速度。下一拍且收到客户端确认后，战斗中以 `AuthoredLaunch` 的 `(0,12500,0)` 合计值重设竖直速度。R40 核心逃亡使用每拍 1.25 格。两处均保留客户端水平动量和朝向。新的传送覆盖确认号时取消待弹出。 |
| `MapHazardDamage.hit(hazard, player, tenths)`／`MatchModule.acceptNativeDamage(player, source, amount)` | 地图危险使用可归因的原版伤害来源；普通承伤和地图危险由 `PlayerHealthMixin` 收集原版受击窗口接受的差额。`MapHazardDamage.settle(online, sink)` 在对局拍首合并结算，先查 R40 护罩，再算装备、格挡、Perk、倍率和金血红血。超级大炸弹以及特定原版绕过伤害类型保持各自路径。 |
| `GuardianEye.start()`／`tick(active)`／`clear()` | 守卫者流程从原标记方块中心驱动原大小的模型和粒子、声音、入场与摧毁。命中声画使用光束采样点。每 21 tick 按脚底高度 93、岩浆灼伤时钟筛选目标，从最近待瞄玩家开始逐个发射。射线按 0.5 格前进，2 格内截获当前目标。普通为 40 点，背包有灰烬子弹为 120 点，命中附加原失明、速度和提示。 |
| `LavaSeaPlumes.tick(phase)`／`GuardianTerrain.randomSite()` | `GuardianEncounter` 在五段战斗累积每 21 tick 触发一次，从原标记的方块中心喷发。过渡期暂停生成，已喷出的粒子跑完 45 帧。全量档播放烟、刷怪笼粒子、火焰和结尾岩浆，较少和关闭档不播放 R30 喷焰。 |
| `CrimsonShockwave.start(guardian)`／`cast(guardian, tick)`／`tick(active)` | 起招应用原暗红发光和聊天、标题、声音。三波第 40／65／90 tick 生成，用原环模型、每 tick 变形和每十 tick 按半径和高度检定，命中走守卫者的 6 点近战来源。独立环寿命 200 tick，守卫者换段会统一清理。 |
| `CrimsonMissiles.start(guardian)`／`cast(guardian, phase, tick, yaw)`／`tick(active)` | 起招发出暗红光及灵魂火焰。第 20／40／60 tick 放出 3／4／5 枚，弹体每 tick 前进 0.35 格，使用移动前的坐标判玩家和墙。0.5 格内受击为 14 点原始近战伤害，弹体最多存活 100 tick。 |
| `SuspenseGuardians.canSummon(phase)`／`summon(caster, phase)`／`tick(active)` | 检查每段召唤阈值，生成三只可见守卫者，由原版骷髅的移动、重力和状态效果驱动。召唤超过阈值时使用飞弹。光束按原半格取样，命中交 `MapHazardDamage`，击破不发金币。 |
| `GuardianTerrain.createSuspensePlatform(feet)`／`createEclipsePlatform(feet)`／`eclipseTrail(rear, front)`／`retireTemporaryPlatforms()` | `SuspenseFragments` 在液面上生成悬浮守卫者的海晶石与下界岩，或月蚀球与迷团核的去皮苍白橡木与紫水晶。月蚀球行进时前侧破坏落脚点，后侧放置黑曜石，临时落脚点共用清理。 |
| `PortalStage.magmaPoints()` | 返回原始世界坐标的 23 个已居中的熔岩候选点。退潮守卫者重设候选点高度，核弹直接消费中心，`WaveSpawners` 据此注册波次刷怪点。R32 第 1–6 波的陨星调用 `WaveSpawners.choose("magma", playerPositions)`。 |
| `LavaRecession.tick(elapsed, active)`／`RecedingGuardians.tick(active, outgoing)` | 两次退潮分别构建原高度的两批台块，通过融毁光束转为空气，最后一块目标消失后等待 100 tick。悬浮光束通过 `MapHazardDamage` 造成原 10 点伤害。 |
| `MatchModule.lowerDownedDuringTide()`／`PlayerRecovery.lowerDownedDuringTide(online)` | 退潮的各层末尾立即检查倒地者。`GuardianEncounter` 每隔 10 tick 再检查，即使已进入下一段战斗。若预计拍和液面动作同拍，依原顺序各检查一次。脚下处于原枪械穿透方块时，下移一格并同步原座位、标签和皮肤模型。 |
| `GuardianEncounter.dropPlatformAmmo()` | 阶段交接内调用。通过 `GuardianTerrain.randomPlatformBlock()` 从存留台块中随机取一个，以台块底面中心向上两格作为 `Powerup.MAXAMMO` 的出生点。 |
| `LavaTransition.tick(elapsed, active)`／`GuardianTerrain.selectRisingPlatforms()`／`buildRisingLayer()`／`liftRisingRiders()`／`finishRise()` | 守卫者阶段驱动两次共 1056 tick 的涨潮。每次包含两轮，分别按原 25 点阵挑选、逐层搭建、抬升玩家、升两层岩浆及回收旧台和新台低两层。抬升复用 `PlayerMotion.stepUp()` 的原版相对传送。 |
| `MatchModule.expireDownedParticipants()`／`CombatMobs.spawnGuardianBlazes(count, firstRecession)`／`clearGuardianBlazes()` | `PortalLabRuntime` 将涨潮阶段回调接到对局与下界战斗模块。倒地结算复用 `PlayerRecovery.die()`，烈焰人使用 `GUARDIAN_BLAZE` 的原生命值和攻击档，清场按此类型识别。 |
| `WarpedTwilight.battle(phase)`／`transition(phase, tick)`／`tick(active)` | 边角八种航线从第 36 tick 开始横移。第 40 tick 起每十拍尝试发射，跳过第三拍的倍数。保留原半格的命中与粒子、13 点伤害和 40 tick 缓慢 II，墙体与寿命通过原穿透方块和相对时钟判定。 |
| `WarpedEclipse.start(guardian, phase)`／`cast(guardian, phase, age, target)`／`tick(active, inBattle)` | 守卫者在蓄力第 50 tick 发射。核心使用 300 点生命、四段变化的命中体积及枪刀接口。核心与飞焰分别造成 12 和 3 点原始伤害。核心被击破后散出 10 枚碎块，撞墙同拍触发两次原爆发。 |
| `WarpedLabyrinth.start(phase, active)`／`cast(guardian, phase, age)`／`tick(inBattle)` | 从原岩浆区坐标选择三个目的地，跟踪发光外壳与可击破核心。核心受到攻击时自己上升 0.3 格，其余下降 0.2 格。触底按原判定播出一组或两组各 36 道冲击，`GuardianTerrain.queuePlatformBreak()` 收集受影响台块并在下一拍清除。 |
| `WarpedSkillCore`／`GuardianAim` | 月蚀球和迷团核复用隐形核心、枪刀接入、血条和受击计算。`GuardianAim` 提供原版相对坐标，用于月蚀球、飞焰、迷团核与冲击。 |
| `WarpedAttract.start(guardian)`／`cast(guardian, tick)`／`tick(active)` | 原暗青发光及蓄力，第 40／65／90 tick 各释放一环。前 8 tick 环不显示，第 9 tick 起收缩至第 80 tick 爆发。每 5 tick 按环带检定，取首个候选后核查脚底高度差。命中按守卫者实时位置算拉力，横向按旧坐标采样取整，向上加 `0.02`，同一拍合并后下一拍发出。 |
| `GuardianPulseVisuals`／`GuardianRingBand` | 两种环复用原蓄力火花、颜色、显示实体变换以及首个候选和高度的判定。各招式负责自己的计时、覆盖范围与命中效果。 |
| `BlazeFlight.tick(active)`／`NetherProjectiles.blazeFireball(origin, target, damage)` | 普通与过渡烈焰人复用原飞行及火焰弹。首轮退潮每拍移动 0.4 格，其余每拍 0.1 格。到位后原抖动计时投射火焰弹，每拍 0.5 格，玩家接触半径为 2 格。 |
| `GuardianShields.protect(bearer, warped)`／`deflect(bearer, shooter)`／`tick()` | 守卫者阶段在整数百分比血线启用护盾。每名玩家收到面向自身视角的 14 拍光环。攻击者每拍最多承受一次 3 点伤害。护盾阶段不再扣首领生命或发放金币。 |
| `GuardianLasers.start(caster, warped, finalPhase)`／`tick(players)`／`clear()` | 首领触发原蓄力提示与脉冲。每 tick 推进 15 个样本，绯红使用两次反射额度与 20 点原始近战伤害，迷离按原曲率推进并造成 10 点原始 generic 伤害。末段从首领当拍收到的角度发射，延用第 70 至 160 拍的循环。绯红此段只在每拍后 14 个采样点检查反射。 |
| `GuardianTravel.start()`／`tick(age)` | 两名守卫者使用原青蓝与绯红的 25 点阵，排除距自身不到 10 格的候选。台块足够时沿水平路径游动，数量不足时按 75 或 76 tick 的动画下潜换位。`FloatingHealth.visible()` 同步血条和上方状态显示。 |
| `PairedGuardianPlan.tick(traveling, bothSpent, canSummon)`／`readyToSink()` | 双守卫者的两段组合共 31 拍。两只浮出后和后续位移结束后各有 20 tick 的原等待，召满时用飞弹替代悬浮召唤。两名守卫者锁血且当前组合到期后转入下沉。 |
| `GuardianInterplay.tick(crimson, warped)`／`clear()` | 上浮后给双方设置顽强与虚弱标签。12 格内绯红守卫者获得 50 护甲，超过 15 格迷离守卫者获得 50 护甲。中间区间双方为 0。锁血护甲独立。 |
| `GuardianEncounter.start()`／`tick(active)`／`onLoad(entity)`／`stop()` | R30 末波结束且怪物清空后接管，结束后由 `RoundModule` 继续后续回合。管理地图开幕和双守卫者入场声画。侦听实体载入以清理存档中的旧显示，重连时播放当前音乐段。 |
| `GuardianTerrain.prepare()`／`reveal()`／`outlineOpeningPlatforms()`／`flood()` | `GuardianEncounter` 按开幕时钟依次复位湖底和上层、揭开熔岩海、每 10 拍标出四座平台并升起岩浆。复位时让门户旁观察者执行原版放置过程。 |
| `ArenaRecords.play(player, track[, repeats])`／`stop(player, track)` | 发送两处原声源，按原 `record` 的距离处理。三个首领音乐模块按世界时间计算曲段到期，从当前曲段处理重连。 |
| `FirelordEncounter.start()`／`summon()`／`tick(active)`／`stop()` | `RoundModule` 在第 0、1 波依次切换音乐和地板并排程出场，之后由同一首领经历两次锁血和逃亡。在发起新招前按当前照常活动的技能判断是否转段。`finished()` 或 `failed()` 分别推进下一波或请求 `MatchModule` 失利。 |
| `FirelordShield.tick(body)`／`blocked(body)` | 护盾到达平台后按每位观众的视角推进 14 帧。格挡的末地烛、闪光和铁砧声每个世界 tick 最多派发一次。血量、护甲和是否进入阶段由 `FirelordEncounter` 管理。 |
| `FirelordTravel.start(from, to, kind, heading)`／`tick(body)`／`finish(valid)` | `FirelordEncounter` 传入进场、普通换位或护盾返台。模块在首拍建立三团显示，按初始朝向与每拍飞行方向应用位置，抵达后交回精确落点并继续追随首领眼睛。首次落点受阻时清除当次飞行的火焰。 |
| `FirelordBeams.schedule(source, targets)`／`tick(active)` | 蓄力发射时记录来源，十拍后查 60 格内的目标，在地面播放 40 拍的两层光柱动画。命中前记录受保护玩家，再按 8 格罩距扣罩血。 |
| `FirelordProjectiles.volley(from, active, thirdPhase)`／`drop(body, active, thirdPhase)` | 平射期按阶段放出 3 或 5 枚。落火的每个固定偏移独立搜索 40 格内的最近参战者。普通火焰在同拍最多检查三次，蓄力大火焰吸收、撞墙或命中后走各自结果。 |
| `FirelordCircles.tick(body, canStart, active)` | 推进红蓝圈，返回本拍是否开始一轮。即使当拍完成配对也返回开场信号。第三阶段由 `FirelordEncounter` 排程陨石和后续日蚀。 |
| `FirelordEclipse.tickFighter(body, active, depart)`／`land(body)`／`tickEffects(active)` | `FirelordArena.eclipseLanding(station, active)` 给出当前区域的净空落点。成功发球后按传送门侧、核心侧、中段切换站位。首次发球排程太阳耀斑，光球、凋零和已落标陨石继续推进。 |
| `FirelordEclipse.tickMeteorClocks(active)`／`stopQueuingMeteors()` | 第三阶段警告并按当前站位投放追踪陨石。第二次护盾入场时取消待生成的批次，已生成的陨石由 `tickEffects()` 继续结算。 |
| `FirelordEncounter.purified()` → `FirelordEclipse.purify(active)` | `PowerupModule` 触发的每次净化分别计入当前所有日蚀球。第三次提前爆开，仍存活且处于冒险模式的参战者收到红屏，12 tick 后按实时参战资格施加凋零。 |
| `NeutralizationMeteors.schedule(waveTick)`／`target(at)`／`tick(active)` | 每轮扫场从 91 个旧点选 51 个，分八批预告。追踪按玩家 XZ 放置影子。陨石生成时刻和移动首拍按种类区分，碰罩时清除成对显示与影子。落点用 2 格水平半径和玩家碰撞框判定，先扣范围内的护罩生命，再处理未被覆盖的冒险参战者。 |
| `FirelordSunflare.queue()`／`tick(body, active, traveling, interruptAssault)`／`busy()` | 首次日蚀发球后推进 100 tick 预热。仍在普通飞行则等落地，起招调用取消普通攻击回调。从第一帧开始计 200 tick，每 5 tick 按水平坐标百分位结算 7 格内的立即技能伤害和圈外 1 点金血。`busy()` 在预热和追击期间让遭遇模块延后第二次护盾。 |
| `MatchModule.applySkillDamage(player, tenths, cause)` | 技能按装备、格挡、增益及金血扣减后应用到玩家，致命时调用 `PlayerRecovery`。 |
| `NeutralizationGhast.tick(active, canShoot, movementBeats)` | `FirelordNeutralization` 独立分配移动和发射资格。P5 撤离阶段调用 `stopAttacks()`，清除蓄力与所有在途弹并永久停火至本回合清理；恶魂仍由 `EscapeChase` 接管移动。投弹阶段只暂停新发射，已有弹道仍按独立时钟更新。`NeutralizationBolts` 处理护罩、玩家与敌人的命中，再向既有伤害通道提交数值。 |
| `AshApostle.land(at)`／`tick(active, waveBeat, pending)` | 第一只落地为使徒，其后为傀儡。仍有在途目标或存活傀儡时保留使徒锁定。`waveBeat` 大于零时读原援军时钟，投弹后由使徒的独立时钟继续蓄力。 |
| `AshApostleLaser.tick(body, active, waveBeat)`／`clear()` | 蓄力设原击退抗性，符文出生后逐拍换模且固定在原点。射线重新瞄准，并按原半格坐标收集玩家与护罩命中。护罩先扣 120，仍受罩保护的玩家跳过伤害。其余命中走 `applyImmediateSkillDamage()` 并附加三秒凋零和缓慢。 |
| `FirelordShelter.start(at)`／`protects(position)`／`intercept(position, tenths)`／`tick()` | 护罩法球以原脚底坐标为中心。吸收半径 5 格，普通敌人从 5.4 格起计接触且在 5.15 格内推离。每满 20 拍按有效攻击扣罩血。每拍拍出原阶段粒子和条形血量显示。 |
| `RoundModule.sheltersNativeDamage(player)`／`shelterHit(player, tenths)`／`shelterHit(at, tenths)` | 只在 R40 查询 `FirelordEncounter`。普通伤害遇领主 4 格近身走原承伤，延迟技能结算读取当前护罩覆盖。立即技能的额外原版受击反馈沿用自己的来源。 |
| `FloatingHealth.authoredThresholds()`／`damage(health)`／`tick(health)` | 魔像、使徒、指令者和护罩使用原整数阈值。`damage` 立即更新红段和重置停留时钟，之后 `tick` 按各自的停留、退色时长更新灰段。魔像当拍已调用 `damage` 时不提前扣退色时钟。 |
| `SpiritCommander.spawnCommander(at)`／`spawnMinion(at)` | 指令者死亡时复用精英解锁及死亡声画。组装入口传入 `AshApostle.clearCastDisplays()`，用于清除仍存活使徒的当前符文和图标。 |
| `NeutralizationBomb.start(release)`／`tick(active)` | 第一和第二次投弹共享挂载、到场后 46 tick 倒计时、300 tick 后备释放时限、下落和爆发。`tick()` 返回落地爆发信号，伤害交给 `QueuedSkillDamage`。 |
| `FirelordLegion.start()`／`tick(active)`、`LegionSouls.queue(death)`／`pending()` | 第 80 拍开始第一批援军。`FirelordReinforcements` 每拍走 1.5 帧，到末帧提交一次落地。前两批等首只落地满 20 拍，并等当前批全部落地和清除。第二批同时等待悬空和已落地的灵魂。第三批等指令者与傀儡清完后投弹。各批首只落地 600 拍后可超时推进。 |
| `CombatMobs.spawnEncounterMob(id, at, onDeath)`／`neutralizationImpact(at, tenths, protectedAt)` | R40 在原落点刷援军，第二批灵魂援军的死亡回调延迟生成灵魂。中和恶魂子弹扣附近未受庇护的敌人的自定义血量。 |
| `CombatMobs.armAshSuicide(mob)`／`MatchModule.downThenEliminate(player, cause)` | 第二批援军超时通过下界模块点燃存活目标的引信。自灭僵尸的三格爆发依次记倒地及死亡，两条提示和统计复用救援模块。核弹复用这个结算入口，已经倒地的参战者只记本次死亡。 |
| `ArenaTerrain.authoredFloor(sourceY)`／`authoredFloorFromAdjacentArena(sourceY)`／`copyAuthored(source,size,destination)` | R40 地板、逃亡门和 R41 激光区按原模板方块状态放置，保留楼梯、墙和门的形状。 |
| `RoundModule.use(player, target, plainInteraction)`／`FirelordEncounter.use(player, target, plainInteraction)`／`FirelordEscape.ownsInteraction(target)` | `PortalLabRuntime` 根据交互是否带命中位置决定是否调用实际操作。只在 R40 消费撤离模块管理的交互实体。普通右键处理供电、终端和支路拉杆，方块拉杆通过原方块交互入口。 |
| `TerminalInput`／`PortalLabRuntime.customClick(player, id, payload)` | 内部原版点击数据 `zb_pl:terminal`（尝试编号与格号）。`CustomClickMixin` 仅在 PLAY 阶段、主线程处理此事件；`MatchModule.terminalClick()` 只转发正参战且能交互的玩家。不是公开命令。 |
| `EscapeTerminals.click(player, token, cell)`／`tick(active)`／`leave(player)` | 只接受该玩家当前尝试的有效输入，每 tick 最先到的一个有效输入入队。`-1` 释放终端，原版客户端自行退出画面；解完或倒地由服务端关闭。断线立即释放，不影响其他人的终端。各支路独立记录进度。完成时先广播空主标题和成功音，再广播进度聊天和副标题。 |
| `EscapeDoors.queue(branch)`／`tick()` | 达到本支路阈值后，记世界时间并在满 100 tick 时放置原开门结构。同一拍到期的门按排队顺序开放。开门爆炸根据观众距离使用正常音量 2 或沿门方向补发最小音量 1。 |
| `EscapeShooters.tick(active)`／`slash(player, target)` | 原射线发射点追踪玩家 XZ 千分位速度，每轴封顶 0.6 格/tick。最近目标按 32 格内所有活人中最高距离档取提前量；原箭路、射线的穿透标签统一，先判玩家再判障碍；伤害仍经 `QueuedSkillDamage`。 |
| `PlParticles.otherLevelsWithin(world, effect, [selector,] at, radius, all, fewer, dx, dy, dz, speed)` | 依两个可见档分别指定粒子数量，按原执行位置筛选半径。剑的坠落粒子可将出粒位置与接收人筛选中心分开。 |
| `escape-parity/run.py` 的 `PL_QA_ZERO_DAMAGE=1`／`PL_NATIVE_REPORT` | 本机 QA 入口。前者对本次四名测试玩家启用 0% 外来承伤和独立临时玩家状态，后者选择报告目录。原版客户端进入目标阶段后按原版移动输入跑图，脚本退出时恢复原玩家存档并移除测试插件。 [使用方式](PARITY.md#r40-四条逃亡路线复测) |
| `FirelordVisuals.warning(subtitle, message, stay)`／`warningChime()` | P2–P4 对房内客户端依次发时长、标题、副标题、聊天，再给战区内玩家播定位提示音。日蚀到场在聊天与提示音之间先播首领位置的预警音。 |
| `MatchNotices.directTitle(player, title, subtitle, in, stay, out)` | 原脚本无色屏条件的提示依次发时长、标题及可选副标题。保留已有色屏保护计时。日蚀红屏只发时长与标题，P5 撤离继续从带色屏条件的标题和副标题入口发送。 |
| `MatchNotices.replaceSubtitle(player, subtitle)` | R40 撤离和终端进度更新副标题，保持当前标题和持续时间。色屏期间不覆盖副标题。 |
| `MatchNotices.titleCue(player, title, subtitle[, in, stay, out])` | 更新原生标题与副标题，按调用参数决定是否同时设置时长。起源巨剑的第一次预警发送时长，后续沿用现有值。 |
| `PlParticles.otherNormalLevels(world, effect, at, all, fewer, speed)` | 以原普通距离按档发粒子，由 R40 持续燃烧调用。 |
| `PlParticles.mapCue(world, effect, at, count, dx, dy, dz, speed)` | 对旧脚本未指定 PL 粒子筛选的固定地图提示，按原版强制粒子距离发送，不依游戏内粒子档随机减量。`EscapeTerrain`、`EscapeShooters` 调用。 |
| `EscapeTerrain.tick(active)`／`clear()` | `FirelordEscape` 在撤离、供电到回程之间驱动，并传入 `CoreContactDamage.lava()` 与实时参战查询。先处理熔岩柱伤害，再按当前冒险参战状态施加升力。离柱或倒地会清除缓降。遇到高等级漂浮时保留并在后续 tick 重试清理。风扇按玩家碰撞框和脚底千分位高度施加漂浮 VIII，塌陷板按原标记的 X/Z 方块中心感应冒险参战者的碰撞框。第 16 拍拆板，第 76 拍复原，均从同一中心偏移发声画，可同拍重新感应，离场时复原还未恢复的板。风扇、黏液和地板提示沿用无游戏内粒子档筛选的原派发。 |
| `EscapeReturnPortals.tick(active)`／`returning()`／`clear()` | `FirelordEscape` 在供电后调用。每 tick 两种门各一帧，在全量和较少档同样播放、关闭档不发。用实时参战资格选门，先红后紫；触发第 70 tick 换为淡出，第 72 tick 向逃亡模块交回完成信号。 |
| `MatchNotices.screenTransition(effect, tint)` | `IRIS` 返回 `U+E000`，`NOISE` 返回 `U+E004`，使用 `minecraft:screen/transition` 和指定颜色。返回门调用 `title()`，日蚀调用 `directTitle()`。该方法返回指定字形的文字组件，发送方决定受众、顺序和淡入停留参数。客户端须加载共享包。 |
| `EscapeChase.tick(active)`／`hit()` | 门状态决定分支。按局部朝向移动，按实际存活冒险参战者的房间与受击计时选速度；人数不超过 1 时，只有开放 1a/1b 或 4a/4b 对应中转出口才将中转房和下一房合并，沿用 0.3 blocks/s 基准。多人时维持原房间和最早参战者加速判定。中段转向节点及 `601`、`701` 末节点可以对齐落点。到达末节点或接触未开放的方块大门时先提交斩杀，返回门仍按独立时钟处理。 |
| `RoundModule.firelordEscapeFailed()` | `MatchModule` 查询到 R40 撤离失败时，结算当前倒地及存活的参战者。旁观者可以看到共享结果。 |
| `PlayerMotion.look(player, yaw, pitch)` | 只更新服务器和客户端视角，不发送坐标瞬移，也不改变当前速度；供灵魂反应和地板的视角变化共用。 |
| `WallShops.startCore()`／`stopCore()` | 第 2 枚炸弹后在两个原坐标生成同一灵魂火焰发射器商品，离开 R40 后单独清理。 |
| `NuclearBombEncounter.start()`／`tick()`／`stop()` | `RoundModule` 按波次启动事件，每拍先更新仍在持续的核弹。`tick()` 返回当拍是否新增伤亡。模块负责避难区和波前距离判定，命中后调用 `MatchModule.downThenEliminate()`。核弹暂改世界边界警告距离，通过 `WorldBorderWarningLease` 保存原 `warningBlocks`，`stop()` 恢复原服务器值。整队被淘汰时，`MatchModule` 结算当前回合。 |
| `MatchNotices.laserWarning(player, subtitle, stay)`／`nuclearWarning(player, subtitle)`／`nuclearFlash(player)`／`resultTitle(...)` | 激光预警共用原字形，核弹保留 100 拍，拉姆达使用 40 拍。核弹和核子苦力怕的闪屏占用标题层 74 拍，期间保留该闪屏。`resultTitle()` 清掉旧标题和闪屏保护时钟，先发 0／2000／0 的持续时间，再发胜负标题和回合副标题。进场重新初始化。 |
| `ObserverEyes.start(spawner)`／`present()`／`tick(active, enemies)`／`destroyForOrigin()` | R50 第 4 波把原选中的刷怪位置交给双眼初始化共用瞄准点，随后在回合计时前调用 `tick()`。时钟在四个敌对实体起运行。只有仍在场的冒险模式参战者参与随机选人。伤害从 `MapHazardDamage.hit(OBSERVER_EYE, …)` 进入原版受击窗口和拍首汇总。R70 第 0 波余时 200 tick 清除并播放四道纯表现雷击。 |
| `CombatMobs.finishMobDeath(entity, mob, hatch)` | 局内内部入口。用该敌人一次性的死亡状态处理已分配的加成、死亡招式和蠕虫后代。伤害回调可当拍生成后代，逐只遍历时先收集后代再统一插入。 |
| `RainbowArmor.inventory(mob, frame, rapid)` | 调用方保存返回的帧号。第一次注册后留出原出生颜色和一次清染色，之后每秒按原 20 拍推进。`RainbowCombat` 调用枪手慢档及 RGB 快档，`CreationCombat` 为 RGB 巨人调用快档。 |
| `CombatMobs.observerEnemyCount()` | 为观察之眼提供原 `mob` 选择范围。计入常规存活敌人、普通与闪电苦力怕外壳、创造物可被攻击的武器外壳、拉姆达导航体与命中体。回合剩余数仍由 `CombatMobs.alive()` 提供。 |
| `UltimateChaos.tick(active)`／`finishDeath(active)` | `CombatMobs` 推进首领状态和血条。`UltimateChaosTnt.tick(age, active, aimed)` 维护手持、短时发光及两种投弹技能的预警。死亡爆炸共用 `Charges.scatter(boss)`，清场后飞行的炸弹仍可落地。 |
| `BomberCharges.scatter(boss)`／`throwAimed(boss, target)`／`tick(active)`／`slashUltimate(player, target)` | 实现 `UltimateChaos.Charges`，管理房间级投弹，并向 `GunModule` 登记落地后的独立命中体和两种奖励规则。命中体接到枪击或近战时立即拆除。落地、爆炸和丢失的炸弹分别清理模型和碰撞体。 |
| `UltimateChaosElectric.start(caster, focused)`／`tickCast(caster, age, focused)`／`staticPulse(at, active)` | 首领调度器触发三种电击。移动中的电击由 `CombatMobs` 于首领之后更新。使用原版 `generic` 与 `mob_attack` 窗口交公共地图伤害结算。 |
| `UltimateChaosTeleport.start(active)`／`tick(age, active)` | 从六轮格点中选出落点，维护第 2 拍的路径和命中、第 3 拍移位及第 6 拍收尾。空候选返回失败，主调度器开始冷却。 |
| `UltimateChaosLaser.start()`／`tickCast(age)`／`tickEffects(active)` | 维护首领的蓄力、后退、恢复及每段激光。正常每拍由首领触发，首领死亡后的最后一拍由 `finishRemoval(active)` 结清。 |
| `UltimateChaosStorm.Cast.start()`／`tick(age, active)`／`hit(damage)` | 由 `UltimateChaos` 调用，和登记的 `CombatArmor` 共用实时护甲。按实际枪伤更新雷圈。第 151 拍截取参战者，房间继续处理镜头时序和末次落雷。 |
| `PlayerMotion.moveAndTurn(player, height, yaw, pitch)`／`MatchNotices.titleThenSubtitle(player, title, subtitle, stay, out)` | 放电使用原相对移动和旋转数据包，按原顺序发送计时、标题再发副标题。沿用颜色覆盖优先级。 |
| `MapHazardDamage.Router.hit(hazard, player, tenths)`／`source(hazard)` | `PortalLabRuntime` 提供提交入口。固定伤害可以绑定 `Hazard`，需原攻击者击退的入口调用 `hitFrom()`；扣血统一由受击窗口与拍首汇总决定，不保证提交调用当下已扣血。 |
| `NetherFlames.firelord(active)`／`tickZombie(feet, age, soul)`／`tickFlame(mob, age, soul, effects)`／`hurt(at, soul)`／`death(at, soul, active)` | 由下界敌人循环先设置当前粒子档，再推进主体、受击与死亡。魂火四片模型登记到主体的 `effects`。绯红死亡调用 `ElementalReactions.ignite()`，两种死亡各用自己的伤害名。 |
| `NetherRangedAttacks.tickCaster(mob, kind, timer, active)`／`tick(active, firelordRound)`／`clear()` | 单怪入口返回下一计时，房间先推进已发射的技能，再为各怪物触发施放。箭弹在 R40 按探点经 `RoundModule.shelterHit()` 扣罩血，守卫光束经地图伤害结算，元素标记由 `ElementalReactions` 维护。 |
| `DropshipFlight.tick()`／`death()`／`clear()` 与 `DropshipPayloads.tick(active)` | 主体独立维护巡航、落点和预警，飞抵后交接独立的炸弹。脱钩后的炸弹继续完成下落判定。宽度、旋转和亮度沿用原方块模型。清场会清理全部模型。 |
| `MatchModule.hitDropshipBomb(player)`／`PlayerRecovery.consumeDamageGrace(player)`／`MapHazardDamage.hitDropshipBomb(player, hundredths)` | 复活保护先消费一次，随后比较红血与金血总量。致命命中进入原有倒地流程并提供资源包译名，其余命中用无抗性减伤和无击退的专用伤害类型扣金血及红血。 |
| `MagmaGrowth.tick()`／`death()` | 生长开始后向 `NetherCombat` 返回应补的生命，法向缩放和原生体型由该模块维护，击杀时按当前体型播放岩浆、灰尘和三段声音。 |
| `Omegagma.takeDamage(tenths)`／`tick(active)`／`death(killer)` | 累积当拍伤害并在生长前退阶。临界阈值触发解除武器登记，视线命中通过 `MapHazardDamage.Hazard.OMEGAGMA`，全屏闪光走 `MatchNotices.magmaFlash()`。 |
| `WarpedTeleporter.tick(feet, age)`／`hurt(body, age, active)`／`death(feet)` | 主体更新冷却。受击查导航目标并只在成功移动时返回 `true`。冷却完成的受击消费充能。近身直达目标，远距触发传送首尾效果。 |
| `WaveMobNavigation.register(body)`／`remove(body)` | 普通与下界波次主体登记原 128 格追踪范围及 `pushOtherTeams` 碰撞规则。死亡、清场和遗留实体加载时移除成员。原首领专用队伍继续由各首领管理。 |
| `NetherArrows.tickCaster(body, time, spirit, active)`／`tick(active, firelordRound)` | 原导航目标用于出箭。弹道接触护罩时经 `RoundModule.shelterHit(at, tenths)` 提交该点及攻击值，普通命中提交相应地图伤害。 |
| `SpiritGhast.tickBody(ghast, state, active)`／`tickFireballs(active, firelordRound)`／`death(at)` | 入场、悬停、蓄力按每只怪独立计时。发射后的火球由房间维护。碰撞提交近战承伤或护罩，死亡按接收者距离播放原音量。 |
| `AshMeteor.create(hull)`／`tickCaster(caster, players)`／`tickComets(active, firelordRound)` | 寻路体使用既有过窗入口，炽足兽由 Java 同步及登记武器伤害。投出的陨石独立更新，命中以地图伤害接口和 `PlayerMotion.Launches` 结算。 |
| `NetherSpirits.tickBody(feet, age, soul)`／`hurt(at, soul)`／`death(at, soul, players)`／`annihilate(at, players)` | `LateNetherSkills` 转交主体、受击与死亡。虚空吞噬者的头颅经同一房间的 `tick()` 继续更新，模型生命周期和剩余寿命由本模块拥有。 |
| `AshWizard.tickCaster(body, age, players)`／`tick(players, firelordRound)`／`death(feet, players)` | 首领调度器以外的下界敌人循环调用。施法和死亡分开触发，导弹注册到 `NetherProjectiles` 并独立更新。击中叠加灰烬印记，数值通过 `MapHazardDamage.Hazard.ASH_WIZARD` 结算。 |
| `CollapseLaser.start(caster, active)`／`tick(active)` | 造物坍缩预警时锁定目标方向。第 20 拍以初始位置和方向结算。死亡或清场可终止待发光束。 |
| `CreationSwords.throwSword(feet, from, active, diamond)`／`CreationShovels.launch(feet, from, target, active, diamond)` | 造物调度器计算一次共同的发射坐标。飞剑和飞铲各由房间维护原模型及命中体，接入枪械与近战，向观察之眼返回在场实体数。 |
| `RampartShields.tick(body)`／`draw()`／`shielded(body)` | 单体推进蓄力与冷却，房间在本拍所有主体更新后按开盾顺序绘制。`CombatMobs` 查询带盾状态以排除刀击和苦力怕爆炸，主体离场调用 `remove(body)` 注销护罩。 |
| `CreationPickaxes.charge(current, health, fullHealth)`／`launch(owner, from, active, diamond, rearm)`／`tick(active)` | 造物调度器提供原十分之一生命单位和共同的发射锚。回旋镐登记为零金币的枪击目标，通过 `alive()` 计入观察之眼。接回后调用 `rearm`，碰撞向 `MapHazardDamage.Hazard.DEFEND_PICKAXE` 或 `BENEDICTION_PICKAXE` 提交 `generic` 伤害。 |
| `CreationSupport.tick(body, active)`／`afterWaveTick(active)` | 敌人队列逐只推进病毒和融噬。拍尾消耗感染累计并清除融噬的红血门槛采样。两类敌人的武器受击和死亡由既有造物入口触发。 |
| `CreationResonance.tick(active)`／`tickFighter(body)`／`interrupt(body)` | 从已有主体集合推进共享引导并处理局内参与者。成功与中断均复用原文字键。伤害和白屏分别经 `MapHazardDamage` 与 `MatchNotices.resonanceFlash()`。 |
| `CreationElectrification.tickFighter(body, active)`／`tick(active)` | 敌人阶段更新原充能状态，拍尾更新已开始的等离子束。感电伤害经 `MapHazardDamage.Hazard.CREATION_ELECTRIFICATION`。 |
| `CreationCradle.tick(body, charge, active)`／`CreationQuell.tick(body, charge, active)` | 传入原计数和当前在场参战者，返回下一蓄力值。碰撞经 `MapHazardDamage.Hazard.CREATION_CRADLE`／`CREATION_QUELL` 结算。 |
| `CreeperCombat.hit(entity, player, amount, gun)`／`tickFighter(entity, active)` | 按原类型管理外壳、引信、血条与击中反馈。核子进入警报后注销枪械目标。普通与闪电爆炸将玩家发射向量交 `PlayerMotion.Launches`，怪物连锁经 `CombatMobs.creeperBlast()`。 |
| `NuclearRadiation.release(at)`／`tick(active)` | 核子苦力怕第 100 拍放出三十六束辐射，房间级更新按三格接触、减速和末拍范围通过地图伤害接口结算。 |
| `GiantLasers.cast(giant, active, mutant)`／`tick(active)` | `CreationCombat` 按原三拍尝试发射，以巨人的眼部局部锚和目标脚部定两条独立路径。两种发射者在伤害入口分别归因。 |
| `GiantSwords.cast(giant, active, mutant)`／`tick(active)` | 发射成功移除原手持剑，房间保存独立飞行与展示模型。命中方块或到期时生成双雷并提交伤害。 |
| `RainbowArmor.slow(body, frame)`／`rapid(body, frame)` | 读取当拍护甲配色并返回新帧。装备本身仍由 `CreationGear` 装配。 |
| `RainbowCombat.tickFighter(body, active)`／`RainbowRockets.launch(feet, targetFeet)` | 一般枪手保持原各自计时。霰弹直接扣红血后走原版 `mob_attack`。火箭使用冻结的发射方向并根据颜色及爆炸原因提交声画和伤害。 |
| `MapHazardDamage.Router.hitFrom(hazard, attacker, player, tenths)` | 使用带实体来源的原版伤害，保留原攻击者和击退。申请处理期间保存对应 `Hazard`，接受时记录归因；归因来源随后解除临时登记，已接受差额进入同一拍首汇总。 |
| `AircraftCombat.add(body, disperse)`／`tickFighter(body, active)`／`crash(body)` | 导航与坠毁共用原外观，撤出枪械目标后继续坠落。`AircraftMissiles` 独立结算已离膛的紫晶或影逝投射物。 |
| `BomberCharges.throwAt(owner, target)`／`burst(owner)`／`throwRemains(owner, target)` | 使用原物品飞行、安装模型和可受击外壳，命中经枪械与刀击入口拆除。遗迹变体在 `RemainsBombEffects` 读取本次元素，为正常爆炸与拆弹分别提交不同来源的印记。`clearRemains()` 只清理下界变体。 |
| `ItemBallistics.velocity(from, target, ticks)` | 为普通投弹、遗迹投弹、R20 瞄准投弹与两类飞铲计算原物品抛射初速度。炸弹与飞铲分别传入 25 和 40 拍以及各自的坐标锚。 |
| `LamdaBoss.tick(active)`／`slash(player, entity)` | 由 `CombatMobs` 调用。枪击在无推挤命中体登记时读取实际血量；死亡击杀计数和聊天提示在同一目标状态迁移中只结算一次。门沿触发跳跃，第 31 拍向 `CombatMobs` 持有的房间级 `LamdaOrdnance.ripple(at)` 发出落地波，两个手炮的原节拍将导弹加入共享队列。显示采用旧首领的整数 30 段门槛、5 拍停留和 2 拍退色。首领动作、红模、阶段性受击粒子及 42 拍死亡由 `LamdaBoss` 驱动。落地波、导弹、激光和双拳都经 `MapHazardDamage` 的原版受击窗口与拍首汇总 接受原 `mob_attack` 伤害。`LamdaPose` 提供战斗内的原局部朝向，冲刺时分别用来发预警线、取样碰撞和实际位移。 |
| `LamdaMelee.tick(beat, source, active)`／`LamdaArm.play(clip)`、`advance()`、`fist()` | 近战于第 20、25 拍读取同场各模型上次发布的左臂位置。定位缺帧沿用上一值。相对定位点的原旋转向前 1 格得到 4 格命中球心。`LamdaBoss` 在自己的招式更新后发布下一帧定位。 |
| `PlayerMotion.Launches.enqueue(player, vector)`／`tick()`／`clear()` | 接收每拍 1/10,000 格的三轴整数向量，合并同拍命中。`CombatMobs` 持有队列，在下一次敌人更新前追加客户端速度，沿用旧发射的量化并跳过乘骑者。清场丢弃队列。 |
| `LamdaOrdnance.tick(active)`／`clear()` | 单个 `CombatMobs` 实例创建一个导弹和落地波队列。`LamdaBoss` 发出的效果在首领动作结束后继续推进；回合清理、房间清场统一清除显示与剩余波次。 |
| `LamdaEffects.hurt(world, hitbox, firstHit)`／`defeat(world, body)` | 受击使用命中外壳上抬 1.2 格的声音、首击音效与粒子，以及后续每击粒子。致命伤的三段定位声音与八种粒子改用导航主体坐标。受击窗口内的伤害仍走 `MapHazardDamage` 和 `MatchModule`。 |
| `LamdaLaser.warnPlayers()`／`cast(tick, pose)`／`tick(active)`／`clear()` | 每个 `LamdaBoss` 各持有一个激光实例。按当前招式拍数创建预警模型、方向火花及七道推进判定，逐拍更新模型及墙面、冒险参战者命中。命中沿用 `MapHazardDamage` 的原版受击窗口与拍首汇总，结束或清除时由本实例处理自己的效果。 |
| `ArenaSound.at(world, source, sound, category, volume, pitch[, minimum])`／`personal(viewer[, source], sound, category, volume, pitch)` | 按原位置、声音分类、响度和音高发送。指定最小响度时，原半径以外的听者收到朝声源方向偏移 2 格的效果。幸运箱按原声源给单个玩家发拒绝或领取音。 |
| `FloatingHealth.authoredTrail(..., fill)`／`updateHealth(health)`／`reset(health, fill)` | R70 使用独立的红段取整规则和旧灰段时钟。泰坦和界蚀球按向上取整，起源 P1 按严格整数阈值，P3 按当前生命比例向下取整。血量变化后灰段停 20 拍，每 2 拍移动 1 段。返场重置当前血量到红段。 |
| `OriginEncounter.start()`／`summon()`／`tick(active)` | 第 0 波安装地板并启曲目，第 1 波添加起源。P1 从出场次拍开始战斗计时，P3 从第 73 拍的返场显露帧开始。经 `finished()`、`failed()`、`alive()` 上报回合调度。 |
| `OriginTransition.startToTitan(outgoing, parking, entry)`／`startToOrigin()`／`tick()` | 起源负责切换战斗阶段；转场模块负责各帧表现。两次横移发生在第 60 tick。去程泰坦在第 72 tick 露出；回程用 `returnSource()`、`returnTarget()` 在第 54／66 tick 移动隐身起源，第 73 tick 恢复原实体。 |
| `OriginShovels.launch(fighter, active)`／`OriginPickaxes.launch(fighter, active)`／`OriginSwords.start(fighter, active)` | 起源战斗由 `OriginTools` 调用。投掷物共用 `tick(active)` 和 `clear()` 维护本次战斗的独立状态，命中经队列结算。巨剑通过原玩家运动入口叠加速度。 |
| `OriginTargeting.meleeHits(world, start, player)` | 普通近战由起源／泰坦各自选人及处理冷却。该方法从发出点按 0.25 格检查地形和三层目标采样，返回是否向 `QueuedSkillDamage` 提交。 |
| `OriginTools.volleying()`／`tickVolley(boss, active)`／`endVolley(boss)` | 调度器在雷击与激光分支之前推进已开始的连发。结束连发恢复主手。已射出的武器由 `tickProjectiles(active)` 保持独立。 |
| `OriginLightning.start(fighter, large)`／`tick(fighter, active)`／`clear()` | 按种类设置预警位置、大小和释放时间。`tick()` 在收尾拍上报结束，`OriginCombat` 复位技能时钟，`OriginEncounter` 在 P1 大雷结束时更换地板。立即伤害沿用 `MatchModule.applyImmediateSkillDamage()`。 |
| `OriginDeathRays.origin(at)`／`eclipse(at)`／`tick()`／`clear()` | 两类死亡效果分别启动，创建当拍仅发送初始表现，下一拍开始推进射线。退场等待继续调用 `tick()`，复位时清空。 |
| `OriginLaser.start(fighter)`／`tickCast(fighter, active)`／`tickModels()`／`clear(fighter)` | 起源的正常战斗技能触发。前三拍瞄准，第 29 拍以脚部探点提交 R70 排队伤害。第 39 拍恢复发光与 AI，五层模型按各自帧数继续推进。 |
| `OriginGeometry.destination(world, active, titan)` | 从已加载、有脚下支撑且身体两格为空气的格点抽样，按三维距离排除离存活参战者不超过 5 格的点。只有起源可尝试旧备用点；空返回值由起源重试、泰坦取消，返程转场才固定补上各自落点。 |
| `OriginEffects.arrivalSlow(fighter, active)`／`arrivalDust(at, titan)` | 同一个临时移动速度修正，起源显露后 8 tick，泰坦 7 tick；按体型发原色粒子，只对全量档。起源消失／泰坦取消阶段时移除该修正，不改基础移速。 |
| `OriginEffects.debrisBatch(at, large)`／`concreteMotes(at, colors)` | 转场与首领短距传送共用碎片显示。大型批次四件，实体位置随机散开；小型批次三件，只随机模型偏移。混凝土微粒按旧设置只发给全量粒子档。 |
| `OriginEncounter.slash(player, entity)`／`kills(UUID)`／`join(player)` | 回合模块路由近战、结算计数和重新加入时的音乐与场地位置。枪击由 `GunModule` 当前实体命中回调路由。 |
| `OriginEncounter.matchEnded()`／`tickAfterMatch()`／`stop()` | 结束时停曲目、清战斗实体，保留死亡特效给退场等待阶段更新。复位时清除剩余状态和计数。 |
| `GunModule.penetrable(BlockState)` | 读取现有枪械透射标签。枪械射线和 R70 死亡射线共用该判断。泰坦散射使用原独立标签。 |
| `GunModule.magneticTarget(candidates, at)`／`magneticAim(at, target)`／`steerMagnetic(candidates, at, rotation)` | 按当前位置选择 3 格球内最近的有效敌人，以脚和眼的千分位中点返回朝向。直射、音枪和飞行弹共用半格转向。雪球使用相同选点写入每拍 0.6 格的速度。 |
| `GunModule.barriersAt(probe)`／`barrierAt(probe)`／`strikeBarrier(player, strike, barrier, at)` | 查询覆盖采样点的活动城池护罩。`MovingGunShots` 按弹型记录接触间隔，向护罩提交打击并登记费用命中。护罩的反馈和持续时间归 `RampartShields`。带盾主体不出现在 `GunModule.hittable()` 或范围目标查询中。 |
| `GunModule.touchNeutralizationGhast(player, enemy, strike, at)` | 对中和恶魂发受击反馈并登记该发对钱币增益的接触。直射、飞行弹和视差按各自采样推进。音枪保留按探点产生的反弹，恶魂反馈不占普通敌人的命中消耗。电击枪连锁占一个名额。 |
| `BeamGunSkills.requestResonance(player)`／`tick(players, selected)` | `GunModule.dropAction()` 触发持有者的蓄力与定时脉冲。脉冲选取 30 格内尚未触碰的敌人继续转向，并按完整名称传播。正常命中、金币及声音通过公共枪械回调。 |
| `FunctionLaser.request(player)`／`tick(online, selected)` | 接收枪械丢弃键，管理蓄力、锁定视角、物品和槽位。进入蓄力与实际扣量均按当前枪的 200–1000 释放阈值；`chargeText()` 只在 1000 满充能显示 Q。实际命中可降低物品阈值；切枪取消不扣量并恢复跳跃。 |
| `FunctionLaserEffects.windup(world, center, yaw, pitch, tick)`／`flash(world, eyes)`／`ray(world, at)` | 函数枪和起源激光共用原坐标及颜色，按其他粒子档分发蓄力、闪光与沿线粒子。起源可按原范围发送。帧由奖池武器导出工具生成。 |
| `GunKnockback.strikeParallax(target, source, force, boss)` | `GunModule` 处理视差伤害时调用。普通目标使用零抗性，登记为首领或明确免推的地图目标保留已有抗性。运动在下一拍主世界实体更新前写入。 |
| `MovingGunShots.fire(player, gun, impact)`／`tick(online)` | 极光、共鸣、灰烬火焰和彩虹火箭按定点步进检测。每个投射物保存射手、开火时的磁吸、费用和独立命中记录。雪球使用原版掉落物的碰撞与速度，反弹后检查半格与一格探点，有磁吸目标时额外检查当前位置。母弹分裂时传递磁吸和费用，命中及奖励由枪械模块结算。 |
| `ChaosGolem.tick(active)`／`alive()`／`discard()` | `CombatMobs` 为每只魔像驱动导航、原动画和独立受击声画。致命伤从枪械命中索引移除外壳；直到死亡第 42 拍清理实体才从怪物计数移除。外部清场直接释放自身部件，另行管理的地面波不因此中断。 |
| `ChaosGolem.meleeCenter()` | 返回该魔像当前模型姿态的原左手碰撞中心，随模型朝向更新。两次近挥由 `CombatMobs` 提供同场所有魔像中心，保持旧脚本的多魔像判定。 |
| `GolemGroundWave.warn(world, origin, yaw)`／`strike(world, owner, at, yaw)`／`landing(world, owner, at)`／`tick(active)` | 前摇按即刻位置画两条半格预警线。震荡波启动时固定朝向，出场落地波从魔像下方 3 格向 16 个原方向发出。`CombatMobs` 每两拍驱动一格。两种波分别走满 80 和 20 拍。 |
| `GolemMissile.tick(owner, active)`／`discard()` | 魔像每拍推进所持导弹，传入活跃参战者。显示移动后仍以这一拍开始时的位置和朝向播放轨迹、判定两格命中与前方 0.75 格墙面。移动由 `Pose.advance()` 管理。 |
| `GunModule.touchesProjectileSample(target, point)`／`GunHitbox.touches(point, box, small, extendsAboveBody)` | 极光两种型号每半格检查普通水平扩 3 像素、小型目标非对称 X 和指定目标向上 4 格的接触范围。接触后用飞行方向计算头部采样。 |
| `GunModule.slow(target, kind)` | 视差与两档雪球的减速采用独立计时和移速属性，可乘法叠加。回合结束和目标消失时清理。 |
| `MatchModule.applyImmediateSkillDamage(player, tenths, cause)` | 起源雷击与 R40 火焰弹、光柱、红蓝圈超时、太阳耀斑和陨石调用。自定义伤害立刻处理，额外 1 点原版伤害由 Minecraft 按自身受击窗口结算。 |
| `MatchModule.applyQueuedSkillDamage(player, tenths, cause)`／`eliminate(player, cause)` | `QueuedSkillDamage` 提交时读取 HurtTime；弱击或同值刷新独立倒数，但保留最高值的伤害与来源。`applyQueuedSkillDamage()` 返回 `false` 时表示复活保护消耗，本次已就绪伤害留至下一刻；护罩吸收、成功结算或已无有效玩家时消费。界蚀球撞墙仍走直接淘汰入口。 |
| `MatchModule.livingParticipantsNear(at)`／`moveArena(player, deltaX)` | 起源按主世界内 80 格范围的在线存活与倒地人数确定机器人数量。横向转场委托 `PlayerRecovery.relocate()` 同步移动倒地载具、标签及模型位置。 |
| `OriginRobots.start(returning)`／`tick(boss)`／`pause()`／`reset()` | 每阶段消耗一次召唤资格。P1 等 1,500 拍，P3 等 `max(1, 1500 − floor(P1 间隔 × 0.55))` 拍。每只机器人独立每 20 拍治疗或回甲，使用 `OriginFighter.heal()` 或 `CombatArmor.repair()`。清场回收现有机器人，重置回收两阶段资格和计数。 |
| `OriginEncounter.hit(fighter, player, strike, contact)` | 起源的已登记枪击入口。大雷等待和施放期间，起源由各阶段阈值保护，阈值以上的生命照常按当时护甲扣除。命中扣血和新生治疗分别更新同一血条。 |
| `TitanCombat.tickCooldowns()` | 普通泰坦战斗和 `OriginEncounter.tickTitan()` 的界蚀球保护段均调用，每拍推进落雷及两种近战的冷却。实际出招仍由 `TitanCombat.tick(active)` 调度。 |
| `TitanEclipse.beginSlow(titan)`／`summon(titan)`／`tick()`／`clear()` | `OriginEncounter` 对应预警和发球拍调用。球的实际出生点相对泰坦脚点，飞行按 10 拍间隔续缓慢和发送定位声。清理只撤除本次界蚀球负责的缓慢层。 |
| `TitanSword.start(titan)`／`tickCast(titan)`／`tickFlights(active)` | `TitanCombat` 调用。施放时钟接到主手、减速与发光，弹道在第一次飞行拍取目标，通过回合共享队列提交其落地伤害。 |
| `TitanStorm.start()`／`tick(active)` | `TitanCombat` 启动两批落雷，`OriginEncounter` 推进各处预警。接触与最终落地各自向 `MatchModule.applySkillDamage()` 提交即时伤害。 |
| `TitanScatter.start(titan, target)`／`tick(titan, active)`／`clear(titan)` | `TitanCombat` 驱动泰坦双眼分别沿同一帧角度扫射，双方共享每次施放的承伤目标记录。技能结束向外层上报以恢复连招发光。 |
| `ElementalReactions(world, damage, active, firelordRound)` | `PortalLabRuntime` 接线参战筛选、延迟伤害和当前回合。反应与持续燃烧分别走原 R40 粒子数量。 |
| `ElementalReactions.attach(mob, innate, fireAspect, hurt)`／`remove(mob)` | 下界怪物和火焰领主用主战斗状态提供生命值回调。提交元素、处理组合和更新状态由元素模块负责。 |
| `ElementalReactions.ignite(player, firelordRound)`／`markMobsMatching(center, radius, element, matches)` | 直接点燃同步原火花和环境音。范围怪物印记使用怪物来源，守卫光束借筛选器排除同类。 |
| `ElementalReactions.extinguish(player)` | `PortalLabRuntime` 接入对局恢复模块的倒地／死亡回调，清除该玩家的燃烧剩余时间与伤害间隔。救援后旧燃烧不会继续。 |
| `ElementalReactions.applyToPlayer(player, element, fromPlayer)`／`applyToMob(mob, element, fromPlayer)`／`shot(player, mob)` | 地板和投射物提交原来源。枪击将玩家的首个元素印记注入可反应目标，保留玩家本身的印记。 |
| `UpgradeMachine.use(player)`／`GunModule.upgradeHeld(player)`／`unlocked(player, family)` | `PortalLabRuntime` 接到升级机的普通实体互动后调用。升级机先验证余额、手持和上限，武器模块负责替换、装满及同局回购。刀由 `KnifeModule` 提供原伤害和格挡，击打棍由 `Puncher` 提供升级后的攻击数量和冷却。 |
| `WallShops.tickHints(active)`／`GunModule.carriedAmmo(player, family)` | 对局逐拍提交参加交易的玩家，三格内读取实际枪械归属和弹量。商店提示优先级在救援、装填、充能和窗口之后。 |
| `MatchModule.moveShops(offsetX)` | R70 切换房间时用绝对 X 偏移 `0` 或 `48` 更新主厅商品、护甲机和升级机，核心区两处商店独立管理。 |
| `Monhan.start()`／`use(player, entity, plainInteraction)`／`tick()`／`stop()` | 匹配商贩与展示柜交互，普通右键执行一次。每拍驱动动画、聊天与展品维护。首领转场通过 `moveArena(offsetX)` 移动商贩。 |
| `Monhan.Services` | 主模块提供参与者验证、回合数、复活、温度与核心状态。Monhan 负责价格、可选项、消息和支付。 |
| `WeaponShowcase.spawn(player, round)`／`tick()`／`clearContents()` | 在核心门旁固定位置生成展示柜，R40 按粒子档发放，其他回合向原版粒子范围内的所有客户端发送。`tick()` 从柜内 `StoredGun` 恢复缺失的展品，确认清空命令时销毁物品并播放原定位声。 |
| `Monhan.refillStoredWeapon()`／`GunModule.StoredGun.refill()` | 弹药满载拾取和付费队伍补弹两条路径调用。恢复到持枪人槽位时按其当前 perk 与枪械规格填满弹匣和备弹。保留已存的武器组件、强化及蓝图随机参数。 |
| `GunModule.takeHeld()`／`restoreStored(player, slot, StoredGun)` | 展示柜在玩家槽与共有位置间转交枪械，保留物品、总弹和弹匣。 |
| `GunModule.Target.hit(shooter, CombatStrike, EntityHitResult)` | `Gun` 保留枪伤、命中奖励、暴击与准确率的桥接。`CombatStrike.Skill` 为技能与范围近战提供独立伤害。`CombatStrike.Bonus(extraDamage[, showsHurtFeedback])` 提交不吃护甲、温度和秒杀加成的额外伤害。火焰子弹使用 `showsHurtFeedback=false`。`BatchSkill` 让范围技能统一结算一次金币，不在各目标的承伤端重复发放。延迟额外伤害可以在射手离线时传入空射手。开火声音由 `GunPresentation.report()` 独立负责；对 `isGun()` 的已接受命中，`GunModule.deliver()` 与接触专用分派统一发送 `CombatFeedback.gunHit()`，而 `recordCombatHit()` 只记准确率／爆头。命中提示与金币奖励无共同触发条件。 |
| `CombatStrike.showsHurtFeedback()`／`CombatFeedback.hurt(world, target, player, strike)` | 普通枪击和召唤技能继续发送普通受击封包；燃烧跳伤按该标志不发送。使用原版生命的普通敌人同样按此标志选择直接更新生命，保留既有生命和死亡流程。 |
| `CombatStrike.healthDamage(armor, heatPercent, critical, targetCriticalPercent)` | 目标在护盾及无敌检查后调用。按基础值加灰烬、整数或小数扣甲、合并百分比并乘温度、目标及全局暴击倍率的顺序取整，随后加绕甲值。无护甲目标可调用省略 `armor` 的重载。每个目标继续提供自己的头部判定和暴击倍率。 |
| `RangedSkills.grant(player, skill)`／`use(player)` 与 `Puncher.grant()`／`attack()` | 技能栏及近战状态，输入由 `PortalLabRuntime` 转发。幸运箱发放技能时检查当前技能槽并重置该技能冷却。单拍技能输入按 UUID 合并。 |
| `RangedSkill.copyGun(stack)`／`GunModule.prepareEcho(player, slot)` | 回音复制枪械模型、名字、蓝图参数及说明，并添加原来的两行技能说明。弹匣独立，备弹与原枪共享。重新领取时清空复制。 |
| `GunMagazine.startReload()` | 弹匣可补时返回成功并启动装填。零拍的型号立即填弹匣，随后再次调用返回未启动。`GunModule` 仅在返回成功时播装填声。 |
| `GunModule.requestEchoCopy(player, fired)` | 函数枪和共鸣从实际释放入口提交枪型，枪械模块确认当前装备，再按普通首发、视差和夏季共用的规则即时接受。回音的 `magazine.busy()` 或 `burst > 0` 时丢弃请求。 |
| `GravityVortices.forWand(world, at)`／`forBullet(world, at)`／`anchor(entity, anchored)` | 法杖与命中增益共用漩涡，采用各自时长、吸引距离和粒子。首领和特定技能阶段主动固定自身，不依赖普通击退抗性。`RangedSkills` 驱动更新、清理及实体载入检查。 |
| `GunModule.lightningRodTarget(player, samples)`／`LightningStrike.fromRod(player, target)`／`fromPerk(player, at)` | 电击棒按原步数选定落雷目标，闪电子弹使用前一拍的位置。两者共用五格伤害和装饰雷击。电击棒先报告目标，再结算一次金币。共享命中支持元素与冻结，枪械准确率仍属于枪击。 |
| `SeasonalCombat.adjust(player, gun, entity, base, critical)`／`tick()`／`onLoad(entity)` | 枪械直射命中时转入季节武器效果，房间按拍推进。春季精华按物品年龄管理拾取和到期，标签和物品从同一活动记录清理。 |
| `GunModule.hitSplash(player, enemy, strike, critical)` | 冬季枪将主弹暴击判定用于这次溅射。武器定义提供单独的原始伤害和金币，溅射不产生枪械击退。 |
| `SummerBurst.damage(heat, baseTenths)` | `GunModule` 处理夏季枪丢弃键和射击冷却，计算最多 60 发的伤害；`SeasonalCombat` 管春季精华及冬季两种型号各自的冻结状态。 |
| `LuckyChest.Awards.claim(player, prize)` | 箱体验证持有人后调用。`LuckyAwards` 完成发放或补弹并发送领取通知，成功返回 `0`，拒绝返回原语言键的数字后缀。`Puncher.grant()` 对任一已有档位返回近战重复领取后缀 `13`。 |
| `DisplayRig.play(clip, firstFrame)`／`frame()` | 幸运箱再次开启时读取当前关门帧并从对应开门帧继续。 |
| `LuckyChest.guarantee()`／`pool()` | Monhan 通过 `MonhanLuck` 处理定向付款、改选及退款。常规实际开箱才消耗定向。购物狂潮使用 100 金币和较短滚动，保留预约。 |
| `LuckyChest.owns(world, pos)`／`use(player)`／`LuckyPrizes.Prize.itemModel()` | 识别双箱的两块真实方块，拦截原版容器交互。`PortalLabRuntime` 只将在场参战者的主手右键转为抽取或领取。枪型预览与实发共用 `Gun.itemModel()`。 |
| `GunModule.HeldAmmo.capacity()`／`GunModule.upgradeHeld()` | 固定枪型和可重铸蓝图共用弹量接口。达到在线参战者人数×100 次重铸时，蓝图进阶为函数。`PortalLabRuntime` 将 `MatchModule.onlineParticipants()` 接入 `GunModule`，已死亡的在线参战者仍计入。展示柜转移时保留蓝图参数。 |
| `BlueprintRoll.roll(random, upgrades, limit)`／`aim(eye, yaw, pitch, random)`／`traceSample(player, at, sample)` | `GunModule` 在装备和重铸时保存独立蓝图对象。发射按旧百分之一度单位生成逐弹散射与整轮准星偏移，复用直射命中，逐半格发送该蓝图的既有粒子。 |
| `RoundModule.preserveRoundTitle()`／`MatchModule.returnFromCore(player, destination)` | 核心返回具备原文字符、颜色、淡入及淡出。R41 推进时抑制普通标题，照常开始波次及播放声音。回程通过 `PlayerRecovery.relocate()` 同步玩家和倒地模型，再由回合复活将倒地和死亡者放回主厅入口。 |
| `CombatArmor.cut()`／`repair(hundredths)`／`reduce(damageTenths)` | 视差红束按出生护甲累计削减。起源机器人以独立的回甲小数累计，承伤直接读取当时生效的护甲。 |
| `PlayerPerks.has(player, id)`／`equip(player, slot, perk, level)`／`carries(player, id)` | 前两个入口读写三个固定增益槽，售货机与 Monhan 提交购买，武器、移动、救援等模块读取装备状态。`carries()` 查整个主背包，供洞察之眼匹配灰烬子弹。 |
| `PerkCatalog.Perk.item(level)`／`offer(level, gold)`／`replacementOffer(equipped, gold)`／`purchaseMessage(level)` | `PlayerPerks` 构建已获得的物品，`PerkVending` 构建相应价格和悬浮说明。替换页复制旧装备本体，再更新说明。购买回执按额外生命值的当前级别或普通增益名生成。 |
| `PlayerPerks.toggle(player)`／`RangedSkill.displayCooldown(stack, ticks)` | 玩家输入更新原模式或技能冷却。灰烬子弹保留第四行提示及百分比，主动技能例行刷新灰色模型、秒数与原文字样式。 |
| `PerkCombat.modify(player, strike, target, shot)`／`afterHit(player, target, strike, shot, reservedDrop)` | `GunModule` 在命中注册回调前给实际弹道标记命中并记录敌人的已有掉落。`modify()` 提供基础追加及合并百分比，中和追加在目标实际结算时读取血量。`afterHit()` 应用特殊子弹和击杀掉落。火焰命中刷新原视觉火焰并保存当前射手。 |
| `PerkCombat.tick(round)` | 对局每拍调用。推进金钱丢失、燃烧和闪电子弹。燃烧状态按射手 UUID 归属，第 20／40／60 拍查找当前连接后经 `GunModule.bonusHit()` 更新目标生命，并按目标所在世界和当前回合播放粒子。 |
| `GunModule.bonusHit(shooter, target, bonus)` | 复用已登记目标的生命、护盾和死亡处理。射手离线时可传空，目标仍结算伤害与死亡。个人击杀和作战反馈只交给当前在线的射手。 |
| `PerkCombat.shooting(player, gun)`／`finishShooting()` | 发射器先在 `shooting()` 按 1 点最低红血线独立交换 `−1` 红血与 `+2` 金血。`GunModule.tick()` 最后按灰烬子弹档位结算 `−2` 红血，同一玩家一拍最多一次。发射器优先作为该拍来源，扣血成功时向 `addAshAbsorption()` 再提交 `2` 点金血。 |
| `GoldThrower.begin(player, weapon)`／`finish(player, shot, volley)`／`finishVolley(player, volley)` | 按开火时的普通命中奖励绑定实际射手。每个弹体收尾贡献一次结果，`Shot.reserve(count)` 将碎片计入原发，`Shot.hit()` 标记有效接触。全部结束且整发未中时按当前在线参战人数和加成扣款。同步散弹以共享余数逐颗扣款，最后发一条原金币消息。 |
| `CombatStrike.rewardAfterMultipliers(reward)`／`CombatFeedback.reward()` | 目标按原倍率算出金币后交奖励入口应用扣减。正式弹道正向命中奖励减 `ceil(倍率后金额 × 人数折减)`，零值和负值直接返回。 |
| `MatchModule.leftClick(player)`／`PerkCombat.leftClick(player)` | 对局接收左键，再由 `PerkCombat.tick(round)` 按玩家合并同拍请求，持有金钱丢失的玩家扣 1 金币。 |
| `PlayerAbsorption.spendGoldHundredths(player, cost)` | 融噬读取有效金血的百分位整数。扣除不足时耗尽金血，并返回本次已有金血可扣的状态。 |
| `PlayerAbsorption.add()`／`absorb()`／`limit()`／`decay()` | 火元素、灰烬储量、增益和共鸣共用 Minecraft 玩家的金血属性。每 20 tick 由对局生命周期统一衰减。 |
| `PlParticles.otherNormalLevels(world, effect, at, all, fewer, dx, dy, dz, speed)` | `ParticleAudience` 按其他粒子档选择精确数量，保留普通粒子可见距离及 XYZ 扩散。用于 R40 的燃烧火苗。 |
| `PlSettings.preferences(UUID)`／`PlParticles.weapon()`／`other()`／`otherDirections()` | 设置按接收者分别查询两类粒子档位。落地环在半径 40 格内向两档可见玩家发送全套带方向的粒子。 |
| `BeamGunSkills.requestResonance(player)`／`resonanceDurability(player, otherwise)` | 实枪的丢弃键进入共鸣技能。开始时暂存跳跃及慢速效果，前摇结束恢复，持续阶段执行光线与半径 5 格的治疗，普通结束后消耗充能。枪械物品同步调用耐久条读数。 |
| `CopperShotEffects.directions()`／`sound()`／`trail()` | `GunModule` 按阶段走共用射线和命中，使用原分束角度、声音与贴合每束的粒子。氧化继承剩余弹量、射击和装填计时。 |
| `CombatMobs.spawn(id, pos, window, exact)` | 波次调度传入原出生点。`exact` 控制激光区是否保留精确坐标，虫系死亡分裂使用死亡点。固定坐标的首领由自己的模块处理。 |
| `PortalMotion.register(mob, id)`／`tick()` | 普通敌人与下界敌人登记原推出参数，离开门户或死亡后自动移除，重开由 `CombatMobs.clear()` 复位。 |
| `CoreContactDamage.aura(player, tenths, cause)`／`lava(player, tenths, cause)` | 火焰领域与熔岩柱先扣百分位截取后的金血，再扣生命。火焰领域在生命显示为 1 时保留实际剩余量。达到各自边界时回调 `MatchModule.applyForcedDown()`。 |


### 对局细节和发布入口

| 接口 | 调用关系 |
| --- | --- |
| `MapRuntime.allowsMobTarget(player)` | 原版生物选择玩家目标时交给当前地图。PL 使用 `MatchModule.canUseShop()` 核对参战身份及存活状态。原生攻击和伤害亦接入名单判定。 |
| `GunModule.tick(online)` | `selectedGun()` 统一解析普通、终极冲锋枪及其回音。每拍同步临时 `zb_pl:machinegun_speed` 修饰符，存活参战时增加 50% 基础移速。 |
| `FirelordEscape.hitPursuer()` | P5 火焰领主锁血命中和中和恶魂接触共用追逐命中入口。处在可减速区间时设为 40 拍，基础步长为每拍 0.010 格。房间加速依旧优先。 |
| `EscapeChase.tick(active)` | 按已登记且存活的冒险参战者计算房间速度；不超过 1 人时，已开放的中转出口可使相邻下一房并入同一区域并沿用 0.3 blocks/s 基准，多人不合并。追逐中推进 12 格灼热领域。关闭的方块大门和中央末点共用失利。 |
| `InstanceCommand.run(room)` | 持启动锁和停机锁迁移上一版玩法 JAR，再更新端口和房间名，启动同一 UUID 的空间。 |
| `ActorVisibility.hide(actor)`／`reveal(actor)` | 模型载体和可命中外壳保留持续隐身，切换起源和泰坦时由出场入口解除。 |

`RoundModule.toggleWaveClock()` 切换波次计时，已生成的怪物、地图伤害和技能继续更新。`restartRound(announceRound)` 只重建当前回合波次时钟和回合提示，保留现有敌人、玩家装备和冻结状态。清怪与跳关分别使用各自入口。物品调试重置通过 `MatchModule.debugMenu()` 重新安装标准入场装备。

## 跳关及客户端接入契约

| 接口 | 行为 |
| --- | --- |
| `RoundModule.jumpToRound(target, announceRound)` | 先验证目标，再清旧波次、临时技能和场景，重设冻结及波次。旧首领 `retire()` 与场景 `leaveRound()` 分工；`MatchModule` 在成功后清地面增益而不清已生效增益。保留钱包、装备、窗板；绝不调用整局复位。 |
| `PortalStage.enterRound(round, jumped)`／`LabFloor.prepareJump(round)` | R10 自然开门保留动画，跳至已开放阶段确保门板正确，R9 以下关闭；其他场景由对应回合和波次入口加载。`ArenaTerrain.authoredFloor*()` 原样复制作者模板状态。 |
| `ChaosGolem.countsForRound()`／`LamdaBoss.countsForRound()` | 真实击杀后 42 刻播完才解除计数；跳关的 `retire()` 立即解除，但保留同一个死亡演出，不能产生新回合的伤害技能。 |
| `Zombies.roomPermissionLevel(vanillaLevel)`／`MapRuntime.preventDrop(player, stack)` | 作弊房同时对原版服务端命令检查和客户端权限状态统一到至少 2，不给无显式授权的运维权限。枪械丢弃保护与背包锁各自判断，仍转发武器 Q／F，创造模式其他物品不受枪械保护。 |
| `MatchEligibility.started(values)`／`announceOnce()`／`eligible()` | 倍率快照存开局值，赛事资格与文本使用同一原因。原因优先作弊 > 非 100/100 > 高级指令；未开局不广播。 |
| `DebugMenu.show(player, page)`／`CombatFeedback.showReward(player, amount, source)` | 由 `MatchModule` 发原排版的菜单或复用金币动作栏。`/gold` 的来源为空，不额外写聊天文字。 |
