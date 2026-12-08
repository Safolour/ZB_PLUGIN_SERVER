# ZB Plugin Server

Minecraft Java 1.21.8 的 Zombies 服务端重构工程。大厅与「传送门实验室」（PL）在同一个 Java 21 工程维护，分别发布 `zombies-lib.jar`、`zombies-lobby.jar` 和 `zombies-pl.jar`。Lobby 和 PL 各自依赖 `zombies-lib`，不互相依赖。

## 下载独立服

到 [GitHub Releases](https://github.com/Safolour/ZB_PLUGIN_SERVER/releases/latest) 下载 `PL-standalone.zip`，完整解压到一个新目录。用 **Java 21** 启动：

```text
java -Xms128M -Xmx4096M -jar server.jar nogui
```

初次启动需要联网下载 Minecraft 和 Fabric；云面板按实际分配设置 `server-port`。1.21.8 客户端直连并接受进服的资源包即可，不用手装资源包或客户端 Mod，也无需额外开放下载端口。经代理部署时见 [PL 启动说明](Handoff/Mods/PL/README.md#云面板启动)。独立服默认作弊、不计入统计、无限候场、上限 2114，输入 `/start` 开局。作弊房的游戏管理权限对所有加入者开放，请只向可信玩家开放。

## 构建

安装 Java 21 与 Gradle 9.5.1，从项目根执行：

```text
gradle -p Mods/Zombies build packageStandalonePl
```

初次构建联网解析依赖；缓存齐全后可加 `--offline`。模组输出在各模块的 `build/libs/`，独立包输出为 `Server/PL/PL-standalone.zip`。

- `Mods/Zombies/`：共享库、Lobby、PL 及发布任务。
- `Resourse Pack/`：唯一的客户端资源包源文件（保留原目录拼写）。
- `Server/Lobby/template-world/`、`Server/PL/template/`：干净的地图与部署输入，不包含现役服玩家存档或成绩库。
- `Handoff/`：[架构、入口、调用关系及验收记录](Handoff/README.md)。

新建本地大厅测试服时，将 `Server/Lobby/template-world/` 复制为同级 `world/`，把 `server.properties.example` 复制为 `server.properties`，接受 Minecraft EULA 后在服务器目录配置 `eula.txt`。只在全新目录执行，不要覆盖运行中的世界。运行 `gradle -p Mods/Zombies deployLobby deployPl` 安装大厅和建房模组，随后使用大厅启动脚本。大厅与子服直接部署时各自加载对应模块与共用库；独立服的资源包下发组件不进入大厅模板。联机建房与端口配置见 [分服接入](Handoff/Mods/Lobby/CHILD-SERVERS.md)。

Git 只记录源码、资源以及构建所需的模板和依赖，不记录运行数据。独立服的第三方下发组件见 [THIRD-PARTY.txt](Mods/Zombies/pl/standalone/THIRD-PARTY.txt)。维护前请读 [Agents.md](Agents.md)。
