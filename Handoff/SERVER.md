# Server 逐文件清单

下表记录大厅的交付文件；PL 模板与发布包见 [PL 启动文件与模板](Mods/PL/FILES.md#服务器和导入工具)。历史独立试玩见 [PL 试玩逐文件清单](SERVER-PL-PREVIEW.md)。首次启动后由启动器和 Minecraft 生成的依赖、配置、日志及世界数据见 [大厅运行文件清单](SERVER-LOBBY-RUNTIME.md)。

每个实际文件一条记录。路径从 `Server/` 开始。区分手工维护的启动与配置文件、部署产物、外部依赖和运行生成的数据。写清谁加载或写入它、它从哪里来、应在哪一处维护。若部署文件来自 `Mods/`，记录对应源码或构建入口，以及服务器实际加载的位置。

| 项目相对路径 | 类型 | 文件职责 | 读取方 / 写入方 | 来源 / 生效方式 | 应改哪里 |
| --- | --- | --- | --- | --- | --- |
| `Server/Lobby/start.cmd` | 启动脚本 | 用 Java 21 在当前 CMD 运行大厅 | Windows 用户 | 在脚本目录启动 `fabric-server-launch.jar nogui` | 此文件 |
| `Server/Lobby/server.properties` | 运行配置 | 本机绑定、端口、简单难度、冒险模式、关闭 PvP、正版验证、允许从试玩房转入和资源包地址 | Minecraft 服务器启动时读取 | 手工维护；重启生效 | 此文件 |
| `Server/Lobby/data/zb-lobby-preview.properties` | 本机试玩配置 | `port` 和从大厅工作目录解析的 `status` 路径 | `LocalPreviewRoute.install()` 读取 | 手工维护；重启大厅生效 | 此文件及 [试玩部署说明](Mods/PL/PREVIEW.md) |
| `Server/Lobby/zombies-rooms.properties` | 本机建房配置 | 客户端转服主机、子服端口段和 `lab` 对应的 PL 模板相对路径 | `LocalRoomGateway.install()` 读取；大厅启动时创建本地房间网关 | 手工维护；相对模板路径以配置文件目录解析 | 此文件；跨服/多主机协调能力改 `Mods/Zombies/lib/` |
| `Server/Lobby/fabric-server-launch.jar` | 外部依赖 | Minecraft 1.21.8、Loader 0.19.5 的 Fabric 启动器 | `start.cmd` → Java | 原测试服的 Fabric 启动器，版本由包内 `install.properties` 确认 | 升级时换对应官方启动器并检查构建配置 |
| `Server/Lobby/mods/fabric-api-0.136.1+1.21.8.jar` | 外部依赖 | 给大厅插件提供事件、网络连接及命令注册 API | Fabric Loader | 对应版本 Fabric API，来自原测试服相同依赖 | 与插件 `build.gradle` 和 `fabric.mod.json` 同步升级 |
| `Server/Lobby/mods/zombies-lib.jar` | 部署产物 | Lobby 与 PL 共用的支持库，含 SQL、聊天／Tab、统计／设置及本机房间通信 | Fabric Loader、`zombies-lobby.jar` | `gradle --offline -p Mods/Zombies deployLobby` 复制 `:zombies-lib:remapJar` | 改 `Mods/Zombies/lib/` 后统一构建部署 |
| `Server/Lobby/mods/zombies-lobby.jar` | 部署产物 | 四季大厅、菜单、出生点与大厅专属功能 Mod | Fabric Loader；依赖 `zombies_lib` | `deployLobby` 复制 `:zombies-lobby:remapJar` | 改 `Mods/Zombies/lobby/` 后统一构建部署 |
| `Server/Lobby/mods/attributefix-fabric-1.21.8-21.8.2.jar` | 外部共用服务端依赖 | 扩展原版生命及攻击伤害属性范围 | Fabric Loader；`zombies_lib` 统一声明 | `deployLobby` 从 `Mods/Zombies/runtime/` 复制、校验 SHA-512 | 更换版本仅改共用依赖清单并同步两端 |
| `Server/Lobby/mods/prickle-fabric-1.21.8-21.8.2.jar` | 外部共用服务端依赖 | AttributeFix 的必要运行依赖 | Fabric Loader；AttributeFix 声明依赖 | `deployLobby` 从 `Mods/Zombies/runtime/` 复制 | 与 AttributeFix 版本一起升级 |
| `Server/Lobby/config/attributefix/minecraft/max_health.json` | 服务端运行配置 | `modify_range=true`，最大生命属性上限 1,000,000 | AttributeFix Lobby 服务器读取 | `Mods/Zombies/runtime/config/attributefix/minecraft/max_health.json` 由 `deployLobby` 部署 | 改共用运行配置源 |
| `Server/Lobby/config/attributefix/minecraft/attack_damage.json` | 服务端运行配置 | `modify_range=true`，攻击伤害属性上限 1,000,000 | AttributeFix Lobby 服务器读取 | `Mods/Zombies/runtime/config/attributefix/minecraft/attack_damage.json` 由 `deployLobby` 部署 | 改共用运行配置源 |
| `Server/Lobby/resources.zip` | 部署产物 | 大厅和 PL 共用的客户端资源包，包含大厅文本、PL 候场人数、倍率面板与成绩提示、超级大炸弹倒地译名、巨型岩浆怪预警、商店动作栏提示、目录标题模型、玻璃贴图、PL 原竹板、门框和红石墙上火把资源及已实现的 PL 文本、武器与首领模型、终极紊乱僵尸的放电圈、灰烬使徒的 16 帧符文、R40 返回门与日蚀的转场效果及曲目，以及 PL 倒地皮肤的四个细臂模型引用和额外生命值购买进度提示 | Minecraft 客户端安装或通过部署地址加载 | `deployLobby` 从 `resourcePack` 产物复制，也与 PL 的同源发布包同步 | 改 `Resourse Pack/` 后重打包 |
| `Server/Lobby/world/level.dat` | 导入存档元数据 | 主世界生成设置、初始出生和大厅规则 | Minecraft、`SpawnModule`、导入脚本 | 原 FZB 生成配置加大厅默认状态；插件启动后更新世界出生点 | 初始导入改 `import-lobby-world.py`；季节出生点改 `Season.java` |
| `Server/Lobby/world/region/r.0.0.mca` | 导入地图 | 区块 X `0..31`、Z `31`，春/夏大厅北缘 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/world/region/r.0.1.mca` | 导入地图 | 区块 X `0..31`、Z `32..51`，春及夏西部 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/world/region/r.1.0.mca` | 导入地图 | 区块 X `32..63`、Z `31`，夏/秋大厅北缘 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/world/region/r.1.1.mca` | 导入地图 | 区块 X `32..63`、Z `32..51`，夏东部及秋大厅 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/world/region/r.2.0.mca` | 导入地图 | 区块 X `64..80`、Z `31`，冬大厅北缘 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/world/region/r.2.1.mca` | 导入地图 | 区块 X `64..80`、Z `32..51`，冬大厅 | 服务器区块读取器 | 原同名区域文件的裁剪区块 | 原大厅地图与导入脚本 |
| `Server/Lobby/server.properties.example` | 本机配置样例 | 只含四季大厅和回环测试所需的安全默认值 | 全新部署时复制为 `server.properties` | 仓库首次部署说明 | 不从运行服复制密码、地址等实际设置 |
| `Server/Lobby/template-world/level.dat` | GitHub 干净模板 | 世界生成设置及原大厅初始状态 | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.0.0.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `0..31`、Z `31` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.0.1.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `0..31`、Z `32..51` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.1.0.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `32..63`、Z `31` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.1.1.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `32..63`、Z `32..51` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.2.0.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `64..80`、Z `31` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/Lobby/template-world/region/r.2.1.mca` | GitHub 干净模板 | 四季大厅裁剪区块 X `64..80`、Z `32..51` | 仅在全新大厅复制到 `world/` | `import-lobby-world.py` 只读导出，不含玩家、旧实体及数据库 | 不用运行存档覆盖模板 |
| `Server/tools/import-lobby-world.py` | 地图迁移工具 | 导出四季主世界区块与清洁存档，拒绝覆盖已有世界 | `main()` → `export_region()`、`export_level()` | Python 3.9+ 与 `nbtlib==2.0.4`；参考源见 `Agents.md` | 此文件；正式地图更新前先输出到新目录核对 |
