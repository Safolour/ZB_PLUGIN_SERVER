# Mod 交接索引

| 工程 | 发布模块 | 当前功能 | 文档 |
| --- | --- | --- | --- |
| `Mods/Zombies/` | `zombies-lib`、`zombies-lobby`、`zombies-pl` | 一个统一源码工程、多份 Fabric 发布物；大厅与 PL 共享库契约，子服逻辑各自隔离 | [当前架构、构建和数据路径](Zombies/README.md) · [大厅实现](Lobby/README.md) · [PL 实现](PL/README.md) |

大厅专用入口见 [大厅修改入口](Lobby/ENTRYPOINTS.md)、[大厅接口](Lobby/INTERFACES.md)、[逐文件清单](Lobby/FILES.md) 与 [分服接入记录](Lobby/CHILD-SERVERS.md)。PL 专用入口见 [PL 修改入口](PL/ENTRYPOINTS.md)、[PL 接口](PL/INTERFACES.md)、[逐文件清单](PL/FILES.md)、[玩法对照](PL/PARITY.md) 和 [验收清单](PL/ACCEPTANCE.md)。旧独立工程与 JAR 路径均为历史资料，不作为当前源码入口。
