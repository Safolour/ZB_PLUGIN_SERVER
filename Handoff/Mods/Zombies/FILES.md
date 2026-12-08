# Zombies 共用运行属性依赖与本次变更文件

路径从项目根 `D:/ZB_PLUGIN_SERVER` 开始。`lib/` 声明共享服务端运行依赖，PL 与 Lobby 只引用 `zombies-lib`；第三方运行 JAR 与范围配置集中在一个源码目录，不复制代码进自研 Mod。逐 Mod 入口与发行任务见 [统一架构说明](README.md)。

| 项目相对路径 | 职责与调用关系 |
| --- | --- |
| `Mods/Zombies/build.gradle` | 固定 AttributeFix/Prickle 版本与 SHA-512；`verifySharedAttributeMods` 校验依赖身份、版本和生命/攻击配置；`check` 调用门禁；`deployLobby`、`deployPl` 分别安装两个服务器依赖及配置；`verifyStandalonePackHosting` 核对独立包的下发 JAR 和配置；`packageStandalonePl` 从统一源把依赖、配置和本服源码 JAR 写进单服 ZIP。 |
| `Mods/Zombies/runtime/attributefix-fabric-1.21.8-21.8.2.jar` | 第三方 AttributeFix Fabric 1.21.8 服务器运行 JAR，负责替换原版属性范围。来源仓库与许可元数据内置；SHA-512 `0645782cd5dfef03819af51a690180129dc7f3b051529d7bbdc5454b28511a91b1a4f3f29d4c3943ba24d23600f01300beb300e754f4a4381999ca5cc0f90e46`。 |
| `Mods/Zombies/runtime/prickle-fabric-1.21.8-21.8.2.jar` | AttributeFix 必需的 Prickle Fabric 1.21.8 服务器运行 JAR；SHA-512 `df7480f6b47732ec15aaa47245140473f0cca004d86b42ae1780b526eb532c149bca25602b7d98a7cdfd8a89aca42d1168de2a7d519e37edb6e00875d36384cb`。 |
| `Mods/Zombies/runtime/config/attributefix/minecraft/max_health.json` | 服务端 `minecraft:max_health`：启用范围修改，min=1、max=1,000,000。由 Lobby、PL 模板、新建/启动的 PL 房及单服包分别复制到各自服务器根 `config/attributefix/minecraft/`。 |
| `Mods/Zombies/runtime/config/attributefix/minecraft/attack_damage.json` | 服务端 `minecraft:attack_damage`：启用范围修改，min=0、max=1,000,000；通过同一部署路径生效。 |
| `Mods/Zombies/lib/src/main/resources/fabric.mod.json` | `zombies_lib` 服务器 Mod 声明 AttributeFix >=21.8.2 与 Prickle >=21.8.2，因此 Lobby 和 PL 都有依赖；玩家客户端不需加载 `zombies_lib` 才能加入或参与服务器运算。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/instance/InstanceCommand.java` | `requiredRuntimeFiles()` 同时要求共用库、两个范围扩展 Mod、两份 `config/` 配置与地图子服 Mod；启动前逐文件更新副本模板。旧房间原先未有 `config` 目录时先创建父目录，再原子替换当前版本文件。 |
| `Mods/Zombies/lib/src/test/java/zb/lib/instance/InstanceRegistryTest.java` | 临时模板复制回归覆盖两份扩展 Mod 和两份 AttributeFix 配置；确认新建房继承全部服务器运行依赖。 |
| `Mods/Zombies/lib/src/main/resources/zombies-lib.mixins.json` | 注册两服共用的成就和原版音乐 Mixin，以及聊天／Tab 接入。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/ZombiesLib.java` | 统一 Fabric 登录、断开、Tick、聊天与通用指令注册。登录时发送停止原版 MUSIC 的数据包。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/VanillaMusicRegistryMixin.java` | 使用显式空的群系音乐列表同步给玩家客户端。 |
| `Mods/Zombies/lib/src/main/java/zb/lib/mixin/DisableAdvancements.java` | 阻止授予原版成就进度。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/CombatMobs.java` | 以 MobSpec 原数值直接写真实 `MAX_HEALTH`/`ATTACK_DAMAGE`；读取、伤害、爆破、击杀血线都不应用 bodyScale。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobHealthView.java` | 对地图自有血量池写完整 max-health 属性和对应绝对当前生命，供服务端、同步及带扩展的客户端读取。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mob/MobEntityHooks.java` | `LivingEntity` 窄接口，只承载枪击期间抑制原版推力的临时回调。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/mixin/MobHealthMixin.java` | 将前述窄回调与地图对局目标选择接到原版活体；不再改 `damage()` 值。 |
| `Mods/Zombies/pl/src/main/java/zb/pl/weapon/GunModule.java` | 通过 `MobEntityHooks` 保留原枪击击退时序；实际伤害由登记目标回调原值处理。 |
| `Mods/Zombies/pl/src/test/java/zb/pl/mob/MobHealthViewTest.java` | 确认 10,250/100,000 十分值换算成真实 1,025/10,000 最大血量，当前血量以绝对值写入，按阶段当前生命和最大值钳位。 |
