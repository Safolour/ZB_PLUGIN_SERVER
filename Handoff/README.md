# ZB_PLUGIN_SERVER 交接入口

这里只记录 `ZB_PLUGIN_SERVER` 自身已确认的文件职责、功能入口和调用关系。不记录其他项目的内容，也不把未实现的方案当成现有能力。

## 项目目录

| 目录 | 职责 | 查哪里 |
| --- | --- | --- |
| `Mods/Zombies/` | 统一的 Zombies 多项目源码，构建 lib、lobby、pl 多份 Mod | [架构、依赖边界及发布任务](Mods/Zombies/README.md) · [Mod 交接索引](Mods/README.md) |
| `Server/` | 测试服务器及其运行文件 | [Server 逐文件清单](SERVER.md) |
| `Resourse Pack/` | 客户端资源包唯一源文件，随已实现的功能更新 | [统一工程架构](Mods/Zombies/README.md) · [大厅资源包](Mods/Lobby/README.md#资源包) · [PL 共用资源](Mods/PL/FILES.md#共用资源包) |
| `Handoff/` | 交接文档和修改导航 | 本页 |

[统一工程、模块边界与构建任务](Mods/Zombies/README.md) · [共用服务端运行依赖逐文件清单](Mods/Zombies/FILES.md) · [大厅实现、地图及验证](Mods/Lobby/README.md) · [PL 实现及原服对照](Mods/PL/README.md) · [PL 交付验收清单](Mods/PL/ACCEPTANCE.md)。[PL 本机试玩历史](Mods/PL/PREVIEW.md) 记录独立房间的地图和结算库。旧项目和资源原件的路径见根目录的 [Agents.md](../Agents.md)，旧服是只读参考。

GitHub 跟踪源码、资源、构建依赖和干净地图模板，不收本机运行世界、玩家记录、数据库和启动锁。首次大厅部署可使用 `Server/Lobby/template-world/`；独立服 ZIP 由 GitHub Release 分发。见[仓库首页](../README.md)。

## 改之前怎么找

1. 按功能名、命令、配置键或报错关键词查[修改入口](ENTRYPOINTS.md)。如果已经知道文件路径，直接查对应的逐文件清单，确认职责和实际改动位置。
2. 到[已有接口](INTERFACES.md)查能复用的入口，核对定义、注册情况和实际调用示例；如果没有调用方，就核对接口约定和验证方式。
3. 索引没命中时，在源码、配置和注册位置搜索。现有实现能覆盖需求就复用或扩展；确实没有合适入口才新增，并在该功能记录下说明查过哪里、为什么不能复用。
4. 分清源码、配置源和运行副本。构建产物或自动生成文件通常应修改上游再生成；不知道来源时，先核对，不把运行副本当成唯一维护点。

## 改完怎么交接

- `Mods/` 和 `Server/` 下的每个实际文件（含隐藏文件、依赖和运行生成文件）都要能用完整项目相对路径查到职责。清单变大时可按模块或服务拆分，并从总表链接；同类文件可共用职责说明或批量生成记录，但不能只记目录或通配符。
- 每个独立 Mod 的说明、入口和清单归档在 `Handoff/Mods/<Mod 名称>/`。每次任务交付前在对应 Mod 的交接页记录变更后的实际架构、具体功能、调用关系、验证结果及限制。同次变更同步文件清单、功能入口和接口记录；移动或删除文件时也检查旧路径和引用。核对覆盖范围时，可在项目根运行 `Get-ChildItem -LiteralPath 'Mods','Server','Resourse Pack' -File -Force -Recurse`。
- 文档只记路径、职责和关系，不复制密码、令牌或玩家数据。暂时不能确认的职责、来源或调用关系标为「待核对」。
