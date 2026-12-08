# PL 废弃测试数据清理名单

2026 年 12 月 5 日清理了最早一批 435 个旧测试房。它们均绑定 `127.0.0.1`，清理前已停机。下文保留三轮清理的路径与结果。

首轮逐项复查后，清单中的 196 个路径均已不存在，删除失败 0 项。

| 类别 | 清单项数 | 首轮前已不存在 | 首轮删除 |
| --- | ---: | ---: | ---: |
| D 盘旧房间目录及登记库 | 2 | 2 | 0 |
| D 盘历史构建输出 | 73 | 13 | 60 |
| D 盘客户端副本 | 88 | 0 | 88 |
| C 盘历史构建输出 | 33 | 0 | 33 |
| 合计 | 196 | 15 | 181 |

分别测量两次清理操作前后的可用空间，合计增加约 9.17 GiB，其中 D 盘 7.96 GiB，C 盘 1.21 GiB。C 盘的 `equipment-qa-build` 在首次清理后被装备回归重新生成，测试服关闭后再次清理，按一个路径计入上表。两份旧房间摘要的 SHA-256 校验值前后一致。88 个客户端专项的上级目录、`Server/PL/template/` 和 C 盘当前回归路径均已复查存在。

## 第二轮清理结果

2026 年 12 月 5 日完成新版清单中剩余的 30 项：14 个退役隔离房目录、15 个旧原版客户端副本和 1 个可重建的 Gradle 缓存。复查 30 个路径均已不存在。本轮续测前再核对历史清理表及保留目录，待手动清理项为 0。实测可用空间合计增加约 3.72 GiB，其中 C 盘约 3.62 GiB，D 盘约 94.8 MiB。

在临时运行根 `C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/runtime` 执行 `room.cmd list`，核对房号、端口与 UUID；逐个通过该根的 `room.cmd release <编号>` 归还 14 个房号，再删除对应的 UUID 目录。清理后复查登记库 `instances.sqlite` 的 SQLite `quick_check` 为 `ok`，14 个房号均已进入空闲号栈，`PL #12`、`PL #14`、`PL #17` 的登记及目录原样保留。未改动正式项目的 `Server/PL` 模板和旧服原件。

清理前已将 21 场结算摘要与原房间数据库逐项核对。[房间索引](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-retired-room-index.json)和[摘要 CSV](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/single-retired-room-results.csv)的 SHA-256 校验值在清理前后相同。

| 编号或用途 | 已清理的完整路径 | 原大小（MiB） |
| --- | --- | ---: |
| PL #1 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\6de32034-37f7-457c-a805-e73fe15a14fa` | 188.9 |
| PL #2 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\001b59b7-a4a4-49ba-8c28-f6fa98735c64` | 202.0 |
| PL #3 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\c90a2f66-9156-42bd-babb-64714e14291d` | 188.2 |
| PL #4 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\d55290b2-56dc-42b3-adf9-d47d351b6650` | 189.8 |
| PL #5 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\36879bc9-7c4e-4d80-9850-a09ca8e138c2` | 188.6 |
| PL #6 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\ad95225f-34d6-4756-9cbb-6a09f6c9d0e2` | 188.9 |
| PL #7 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\b2ec1668-52de-40ec-91de-7fe3c5fb740a` | 188.7 |
| PL #8 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\ec7dc93c-f17f-4626-8e59-a5052a3f907f` | 188.5 |
| PL #9 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\70f647e3-ba8e-445b-98d1-9650bbe83416` | 188.9 |
| PL #10 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\ff98b53b-a4e4-4463-ae8c-9c351f45d6fd` | 195.2 |
| PL #11 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\c22810f4-e812-4388-a129-05f7ade975dc` | 192.6 |
| PL #13 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\75e37a7a-b2b5-4aaa-a481-8b6670bad5aa` | 194.1 |
| PL #15 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\75b01659-f99e-4536-ad84-55d363b1061f` | 188.9 |
| PL #16 | `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\runtime\instances\c3759d4b-d72c-4cf9-b34f-110d93921c11` | 189.0 |
| 已停用的 Gradle 缓存 | `D:\ZB_PLUGIN_SERVER\Mods\PL\pl\.gradle` | 94.6 |

本轮已删除 26 个按 SHA-256 确认为重复的旧测试 JAR，释放约 392.3 MiB 文件数据。另已删除 `specialty-build`、`release-v2-clean-build`、旧 `project-cache`、旧临时 `build`、双包构建子目录 `lib-release-build/library`、双包 JAR 余件和工作区旧 `Mods/Zombies/pl/build`，合计约 291.1 MiB 文件数据。重复 JAR 保留对应原件，详见 [重复文件清单](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/removed-duplicate-jars.csv)。已复查 `.codex` 的工作树和临时目录，未识别到本项目的独立测试房副本。

### 岩浆对照测试的客户端副本

已清理 `D:\ZB_PLUGIN_SERVER\java_pid54772.hprof`，这是早前 Gradle 内存错误生成的 760.3 MiB 转储。岩浆对照复用一个客户端目录和 `PL #12`。

已删除 15 个历史原版测试客户端副本，合计约 1,040.2 MiB 文件数据。只删除了各专项下可重建的 `client` 目录；上一级的服务器日志、客户端日志和 `client-trace.csv` 共 45 个文件，清理前后 SHA-256 校验值一致。[15 个客户端完整路径](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/evidence/lava-parity/old-client-copies.csv)

## 早期已清理的 D 盘测试房

| 路径 | 内容 |
| --- | --- |
| `D:\ZB_PL_QA_20261203\instances` | 435 个已退役的隔离测试房，约 81 GiB 文件数据 |
| `D:\ZB_PL_QA_20261203\instances.sqlite` | 该批旧房间的活动登记。在删除上面的房间副本之后清理 |

编号和 175 场比赛结算摘要已集中在 `D:\ZB_PL_QA_20261203\retired-qa-room-index-20261205.json`、`D:\ZB_PL_QA_20261203\retired-qa-room-results-20261205.csv`。保留两份摘要和专项封包、视频、截图、日志。旧回归所用的目录模板位于现有 `Server/PL/template/`，继续进行的本机回归使用 C 盘临时运行目录。

## D 盘历史构建输出

下列路径中的编译、缓存及 JAR 属于已完成的各个旧专项。复测时可从项目和专项脚本重新生成。

共 73 项，约 2.67 GiB 文件数据。

| 路径 | 大小（MiB） |
| --- | ---: |
| `D:\ZB_PL_QA_20261203\airgun-wave-qa\build` | 36.8 |
| `D:\ZB_PL_QA_20261203\armored-shot-qa\build` | 40.0 |
| `D:\ZB_PL_QA_20261203\arsenal-sampled-qa\build` | 38.3 |
| `D:\ZB_PL_QA_20261203\aurora-head-qa\build` | 38.3 |
| `D:\ZB_PL_QA_20261203\boss-attached-hitbox-qa\build` | 38.3 |
| `D:\ZB_PL_QA_20261203\boss-hitbox-qa\build` | 39.9 |
| `D:\ZB_PL_QA_20261203\build-ash-suicide-parity` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-aurora` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-core-contact-qa` | 35.2 |
| `D:\ZB_PL_QA_20261203\build-escape-failure-qa` | 34.9 |
| `D:\ZB_PL_QA_20261203\build-escape-live-pursuit` | 38.0 |
| `D:\ZB_PL_QA_20261203\build-escape-pursuit-qa` | 34.9 |
| `D:\ZB_PL_QA_20261203\build-firelord-apostle-parity` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-ash-suicide` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-ash-waves-final` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-aurora` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-core-contact` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-escape-failure` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-escape-pursuit` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-escape-pursuit-final` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-firelord-apostle-shelter` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-firelord-apostle-shelter-final` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-gold-thrower` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-golem-ground-swing` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-golem-landing` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-full-golem-missile` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-full-veil-golem` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-gold-thrower` | 34.9 |
| `D:\ZB_PL_QA_20261203\build-golem-defeat` | 45.5 |
| `D:\ZB_PL_QA_20261203\build-golem-ground` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-golem-landing` | 35.1 |
| `D:\ZB_PL_QA_20261203\build-golem-missile` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-golem-swing` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-native-3a-client` | 54.0 |
| `D:\ZB_PL_QA_20261203\build-native-3a-server` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-native-escape-client` | 54.0 |
| `D:\ZB_PL_QA_20261203\build-native-escape-server` | 38.1 |
| `D:\ZB_PL_QA_20261203\build-veil-client` | 35.0 |
| `D:\ZB_PL_QA_20261203\build-veil-server` | 38.0 |
| `D:\ZB_PL_QA_20261203\function-laser-qa\build` | 38.5 |
| `D:\ZB_PL_QA_20261203\gun-event-motion-qa\build` | 35.1 |
| `D:\ZB_PL_QA_20261203\gun-knockback-qa\build` | 39.0 |
| `D:\ZB_PL_QA_20261203\lamda-defeat-qa\build` | 35.4 |
| `D:\ZB_PL_QA_20261203\lamda-landing-qa\build` | 38.4 |
| `D:\ZB_PL_QA_20261203\lamda-laser-qa\build` | 35.1 |
| `D:\ZB_PL_QA_20261203\lamda-melee-qa\build` | 35.3 |
| `D:\ZB_PL_QA_20261203\lamda-missile-qa\build` | 35.2 |
| `D:\ZB_PL_QA_20261203\lamda-sprint-qa\build` | 35.0 |
| `D:\ZB_PL_QA_20261203\lava-column-recovery-qa\build` | 35.1 |
| `D:\ZB_PL_QA_20261203\magnetic-hitscan-qa\build` | 36.8 |
| `D:\ZB_PL_QA_20261203\magnetic-projectile-qa\build` | 35.5 |
| `D:\ZB_PL_QA_20261203\musicgun-angle-qa\build` | 35.1 |
| `D:\ZB_PL_QA_20261203\musicgun-parity-qa\build` | 38.7 |
| `D:\ZB_PL_QA_20261203\musicgun-shot-isolation-qa\build` | 35.1 |
| `D:\ZB_PL_QA_20261203\nether-hitbox-qa\build` | 35.4 |
| `D:\ZB_PL_QA_20261203\normal-gun-parity-qa\build` | 36.8 |
| `D:\ZB_PL_QA_20261203\nuclearbomb-parity-qa\build` | 35.0 |
| `D:\ZB_PL_QA_20261203\observereye-parity-qa\build` | 35.0 |
| `D:\ZB_PL_QA_20261203\origin-dash-qa\build` | 38.5 |
| `D:\ZB_PL_QA_20261203\origin-laser-qa\build` | 38.4 |
| `D:\ZB_PL_QA_20261203\origin-pickaxe-qa\build` | 38.6 |
| `D:\ZB_PL_QA_20261203\origin-shovel-qa\build` | 38.4 |
| `D:\ZB_PL_QA_20261203\origin-sword-qa\build` | 35.7 |
| `D:\ZB_PL_QA_20261203\parallax-sample-qa\build` | 35.2 |
| `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\arena-records-qa\build` | 35.6 |
| `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\exact-windows-qa\build` | 35.6 |
| `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\giant-laser-qa\build` | 43.4 |
| `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\powerup-qa\build` | 35.6 |
| `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\wall-shops-qa\build` | 35.6 |
| `D:\ZB_PL_QA_20261203\resonance-pulse-qa\build` | 46.1 |
| `D:\ZB_PL_QA_20261203\shotgun-spread-qa\build` | 36.7 |
| `D:\ZB_PL_QA_20261203\titan-scatter-qa\build` | 38.5 |
| `D:\ZB_PL_QA_20261203\weapon-sampled-regression\build` | 38.3 |

## D 盘已结束的客户端副本

这些客户端实例所在的上一级目录保留跑图记录或截图以及独立的客户端和服务日志。可删除下表的 `client` 子目录释放重复运行依赖。

共 88 项，约 5.74 GiB 文件数据。

| 路径 | 大小（MiB） |
| --- | ---: |
| `D:\ZB_PL_QA_20261203\native-escape-aa-3etwwly5\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-7jw29o_l\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-checkpoint1137-5n33pwrp\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-checkpoint1137-8vk23l5j\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-checkpoint1137-uo_qw3ea\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-checkpoint1540-exbnhumb\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-checkpoint1822-61jp6bll\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-ddd0dr8s\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-ee_9rne2\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-g9cueo7i\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-n0rmms7k\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-npql8mkr\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-ow7pgyfa\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-q0np0qi7\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-vqt7ffk1\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-aa-wxb_zuqs\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ab-yfdgbeui\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-66wmb5fe\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-cer1822h\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-1aezkwyu\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-2j1q_k3o\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-37s31hd0\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-4_4xyfvr\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-5crmhvis\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-5gfqsdoj\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-5h4erfp6\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-936iq3d1\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-96z4ydc1\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-9wmdt4cc\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-_dflbxyz\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-_hleo269\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-di9onqb6\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-feyvhn41\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-gc0orsyo\client` | 54.6 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-hpe68ixv\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-iix6xzzm\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-l4cwvgsz\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-ou8v2q0_\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-pxrm5txn\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-r7_c3n78\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-rnk090qg\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-tdsaac7f\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-uashqe7s\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-xfjn47yb\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-y910db8m\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint1742-zzvcc__7\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-2fok0xzj\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-2jjc2m4z\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-30hc6jqp\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-4zmynafy\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-63h74nqj\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-7zeckj1j\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-ackguzj7\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-cvcxv2bl\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-e67i4z9i\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-lmomkxyj\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-ml6hyh8l\client` | 57.9 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-nqo46lb8\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-t03z2_m9\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-u_hjnqqz\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-uu6b9rtu\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-vnztxdbr\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-vy93gypt\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-wd_wo6x2\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-checkpoint2005-wynpf27t\client` | 58.0 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-gpsewtrj\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-hwkl1w0i\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-lycygy7d\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-ncbvroqx\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-p0ips9lm\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-ba-w_vbqn81\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-2govy7mt\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-45587i43\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-6y_v__ms\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-7aqj817b\client` | 25.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-7sezu25_\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-checkpoint1879-54qt2wcw\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-checkpoint1879-djhyv45c\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-checkpoint1879-v5elpqvr\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-checkpoint1879-y9eiq8kp\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-checkpoint1879-zu6x9zhq\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-e60zsr0e\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-eezsq78m\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-key5p8v8\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-w8ix7ba1\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\native-escape-bb-wla0jjyg\client` | 72.4 |
| `D:\ZB_PL_QA_20261203\veil-candidate-n3idf6ai\client` | 71.7 |
| `D:\ZB_PL_QA_20261203\veil-reference-er6qm1_5\client` | 71.7 |

## C 盘历史构建输出

共 33 项，约 1.16 GiB 文件数据。

| 路径 | 大小（MiB） |
| --- | ---: |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-eclipse-sunflare-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-ghast-bomb-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-legion-parity` | 37.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-legion-soul-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-meteors-parity` | 34.8 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-p3-cycle-qa` | 37.8 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-shield-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-firelord-travel-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-circle` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-eclipse-sunflare` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-ghast-bomb` | 37.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-ghast-bomb-final` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-legion` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-legion-soul` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-meteors` | 37.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-shield` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-firelord-travel` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-guardian-down-tide` | 37.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-guardian-tail-laser` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-full-native-east` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-guardian-down-tide-parity` | 34.9 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\build-guardian-tail-laser-parity` | 35.0 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\dropship-probe-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\elemental-qa-build` | 36.3 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\equipment-qa-build` | 37.5 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\machine-probe-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\magma-probe-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\melee-probe-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\ranged-probe-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\release-clean-build` | 47.5 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\result-qa-build` | 35.6 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\skills-probe-build` | 37.5 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r70-r40-revision\teleporter-probe-build` | 35.6 |

## 第三轮复查

2026 年 12 月 5 日先找到两处已退役的 C 盘测试输出，合计约 171.5 MiB；随后确认一处 D 盘停用的 R70 原版客户端副本，截图保存在客户端目录之外。三处均已按下方 12 月 6 日的记录清理。

`PL #14` 的全关辅助 JAR 已在停服后移除。后续专项继续复用 `PL #12` 的房间和客户端，临时测试 JAR 在各场景结束后移除。`.codex` 的临时目录和工作树未匹配到本次 PL 专项副本。

### R70 画面对照清理

- 画面对照和联机回归均已停机，`PL #12`、`PL #14`、`PL #17` 保留用于下次复用。已删除本轮服务器和客户端的临时测试 JAR，以及 `D:/ZB_PL_QA_20261203/r70-floats-visual/build`（39.65 MiB）和 `D:/ZB_PL_QA_20261203/r70-floats-visual/release-build`（47.44 MiB）。保留画面、日志、源脚本和摘要。

### 2026 年 12 月 6 日清理结果

- 场地碰撞对照结束后，本轮的 `D:\ZB_PL_QA_20261203\r70-floats-visual\build` 和 `D:\ZB_PL_QA_20261203\r70-floats-visual\release-build` 已从运行盘移除，原大小 39.94 和 43.62 MiB。`PL #14` 的 `mods/snow-zombies-qa.jar` 已删除。三个隔离房各保留 Fabric API 和正式游戏包。截图、逐拍对照、结算摘要和复测脚本归在 `D:\ZB_PL_QA_20261203\r70-floats-visual`。
- 四窗与常速开局专项使用同一批隔离房。专项后再次移除两处重新生成的编译目录（35.90 和 55.10 MiB）、11 个过渡日志／副本文件（1.66 MiB）及联机夹具 JAR。`PL #12`、`PL #14`、`PL #17` 均已停止，游戏包同步到该次正式发布，保留其验收日志和结算。
- R10 开门对照和常速复跑结束后，已移除两处本轮编译输出（35.91 和 47.43 MiB）以及 8 个过渡日志或脚本副本（0.23 MiB）。保留实际开门声、门面方块对照、成功购枪补弹的联机日志与发布校验。
- R10 和 R20 出场对照及新包回归结束后，清理两处重复生成的编译目录（39.98 和 47.43 MiB）及 3 个过渡日志。保留首领出场坐标比对、R10 正常战斗的失利及成功记录、发布校验和 SQLite 摘要。三间复用测试房已停机并同步至本版包。
- 下表三处已全部删除，逐项复查无残留。实测可用空间合计增加约 204.28 MiB（C 盘 171.55 MiB，D 盘 32.73 MiB）。删除前核对旧编号专项四个端口均未监听、锁文件未被占用；现用的 `PL #12`、`PL #14`、`PL #17` 和运行登记库不在删除范围内。保留的 R40 源码、R70 对照图及结算摘要中，共 8 个文件的 SHA-256 前后一致。

| 已清理的完整路径 | 原大小（MiB） | 核对结果 |
| --- | ---: | --- |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\room-number-parity-kcv55b6s` | 135.79 | 旧编号栈专项，共四份测试房目录，两条旧登记。旧库检查为 `ok`，未含玩家存档或结算。 |
| `C:\Users\Safolour\AppData\Local\Temp\zb-pl-wire-qa\r40-adapt-client\build` | 35.63 | 跑酷客户端的可重建编译产物；同级复测源码保留。 |
| `D:\ZB_PL_QA_20261203\r70-floats-visual\client` | 32.62 | 停用的原版客户端副本；同级场景目录及对照图保留。 |

- 0% 受伤分段及 R21 温度提示对照完成后，已清理 `D:\ZB_PL_QA_20261203\r70-floats-visual\build` 与 `D:\ZB_PL_QA_20261203\r70-floats-visual\release-build`，原大小 40.05 和 47.54 MiB。`PL #12`、`PL #14`、`PL #17` 已确认停机，三间隔离房的 `mods` 中均为正式游戏包及 Fabric API。保留复测源码、客户端片段、发布校验和 SQLite 结果。

- R30 开幕及双守卫者对照后，清理 `D:\ZB_PL_QA_20261203\r70-floats-visual\build` 和 `D:\ZB_PL_QA_20261203\r70-floats-visual\release-build`，分别为 40.61 和 47.64 MiB。`PL #12`、`PL #14`、`PL #17` 均已停机，移除临时测试 JAR 并复核各隔离房装有发布包。保留逐拍结果、复测源码和 SQLite 摘要。

- R40 终端与追逐对照后，清理 `D:\ZB_PL_QA_20261203\r70-floats-visual\build` 与 `D:\ZB_PL_QA_20261203\r70-floats-visual\release-build`，分别为 41.22 和 47.44 MiB。`PL #12`、`PL #14`、`PL #17` 已停机，三间隔离房装有发布包和 Fabric API。保留比较记录、终点结算摘要和复测源码。

- R70 界蚀球专项后，清理 `D:\ZB_PL_QA_20261203\r70-floats-visual\build` 与 `D:\ZB_PL_QA_20261203\r70-floats-visual\release-build`，分别为 40.21 和 47.44 MiB。原服录像只读解包，未保留原始解包流。`PL #12`、`PL #14`、`PL #17` 均已停机，清除临时测试插件并复核发布包。复查 `.codex` 的 `tmp` 与 `worktrees`，未发现本轮需清理的独立副本。保留录像采样、专项复测入口、发布记录和 SQLite 结果。

- R70 起源支援专项结束后，清理 `D:\ZB_PL_QA_20261203\r70-origin-robots` 内可重建的 `fixture-build`、`full-build` 和 `release-build`，分别为 36.05、35.85 和 55.11 MiB。测试插件全部从复用房移除，`PL #12`、`PL #14` 和 `PL #17` 已停机并同步本版。复查 `.codex` 下临时目录和工作树，当前只见应用参数目录与工作树登记文件。保留专项源码、封包、运行日志和 SQLite 校验摘要。

- 共享展示柜与彩虹狙击专项后，清理 `D:\ZB_PL_QA_20261203\monhan-showcase-rare` 内的 `fixture-build`、`full-build` 和 `release-build`，合计 123.61 MiB。复核 `PL #12`、`PL #14`、`PL #17` 均已停机，游戏包已同步，临时测试插件已移除。检查 `.codex` 临时目录和工作树，未找到本轮生成的副本。保留对照封包、复测源码和 SQLite 校验结果。

- R41 三种补买子弹增益专项结束后，移除 `D:\ZB_PL_QA_20261203\retired-perk-qa` 中的 `fixture-build`、`full-build` 和 `release-build`，合计约 124 MiB。`PL #12`、`PL #14` 和 `PL #17` 均已停机并同步本次发布包，临时测试插件已移除。检查 `.codex` 临时目录和工作树，未发现本轮测试副本。保留复测源码、客户端封包、构建与运行日志及 SQLite 校验摘要。

- 射手断线燃烧专项结束后，再次清理 `D:\ZB_PL_QA_20261203\retired-perk-qa` 下的 `fixture-build`、`full-build` 和 `release-build`，共 123.70 MiB。`PL #12`、`PL #14` 和 `PL #17` 均已停机并同步此版游戏包。已从隔离房移除临时测试插件。复查 `.codex` 临时目录和工作树，本次无需手动清理。保留断线封包、复测源码、运行日志及 SQLite 校验摘要。

- R40 四路线常速复测结束后，删除 `D:\ZB_PL_QA_20261203\r70-floats-visual\r40-current-routes` 下的 `fixture-build` 和 `project-cache`，分别释放 47.37 MiB 和 71.05 MiB。复跑用 `escape-fixture.jar` 缩到约 36 KiB，释放约 16.14 MiB。保留夹具源码、客户端轨迹、日志与结构化结果。`PL #12`、`PL #14`、`PL #17` 均已停机，核对三房仅保留正式游戏 JAR 和 Fabric API。复用客户端已移除本轮测试插件，`.codex` 临时目录和工作树未生成本轮测试副本。

### 幸运箱、返场和回音专项清理结果

2026 年 12 月 6 日完成之前待清理的五个目录及本轮两个构建目录。先核对每个目录的绝对路径和链接属性，再清理临时输出。复查七个路径均已不存在，合计清理约 343 MiB。

| 已清理的完整路径 | MiB |
| --- | ---: |
| `D:\ZB_PL_QA_20261203\lucky-rare-qa\fixture-build` | 48.09 |
| `D:\ZB_PL_QA_20261203\lucky-rare-qa\release-build` | 47.45 |
| `D:\ZB_PL_QA_20261203\lucky-rare-qa\project-cache` | 72.19 |
| `D:\ZB_PL_QA_20261203\lucky-rare-qa\full-build` | 39.69 |
| `D:\ZB_PL_QA_20261203\entry-position-qa\release-build` | 47.45 |
| `D:\ZB_PL_QA_20261203\echo-timing-qa\fixture-build` | 40.48 |
| `D:\ZB_PL_QA_20261203\echo-timing-qa\release-build` | 47.45 |

`PL #12`、`PL #14`、`PL #17` 已停机并同步正式包。本轮移除 1 个临时插件和 16 个专用测试账号运行文件。复查 `.codex` 临时和工作树目录后，待手动清理项为 0。保留回音前后封包及源码。整局复跑默认用约 39 KiB 的 `full-run-fixture.jar`，其中三个测试类与当前已验证的全关回归类逐字节一致。 [发布摘要](/D:/ZB_PL_QA_20261203/echo-timing-qa/release.json) · [整局复跑工具](/C:/Users/Safolour/AppData/Local/Temp/zb-pl-wire-qa/r70-r40-revision/run-full.py)

### R40 首领转场专项清理结果

- `D:\ZB_PL_QA_20261203\r40-phase-flow-qa\fixture-build` 和 `D:\ZB_PL_QA_20261203\r40-phase-flow-qa\release-build` 均已删除，合计清理约 91.81 MiB。复跑保留约 17 KiB 的测试包、源码、前后封包及发布结果。
- `PL #12`、`PL #14` 和 `PL #17` 已停机，三房同步正式包。移除 1 个临时测试插件及 16 个专用测试账号文件。复查 `.codex` 临时目录和工作树后，待手动清理项为 0。 [发布摘要](/D:/ZB_PL_QA_20261203/r40-phase-flow-qa/release.json)

### R40 预警专项清理结果

- 已清理 `D:\ZB_PLUGIN_SERVER\Mods\PL\pl\$build`、`D:\ZB_PLUGIN_SERVER\Mods\PL\pl\.gradle` 及 `D:\ZB_PL_QA_20261203\r40-warnings-qa\fixture-build` 三份本轮生成目录，合计约 163.06 MiB。保留 15 KiB 复测包、对照源码、封包、运行记录和发布校验。
- `PL #12`、`PL #14`、`PL #17` 已停机并同步本次发布包。移除 1 个临时测试插件及 56 个专用测试账号文件。`.codex` 临时目录和工作树内无本轮测试副本，待手动清理项 0。 [发布和清理校验](/D:/ZB_PL_QA_20261203/r40-warnings-qa/release.json)

### 敌人配方与 R30 专项清理结果

`PL #12`、`PL #14`、`PL #17` 均已停机并同步本次发布包。移除了 `PL #14` 的临时测试插件和一份重复采样。复查 `.codex` 的临时目录及工作树没有发现本轮测试副本。小型复跑包、正式房结算和对照记录保留。

自动审核拒绝批量删除三个构建目录及 60 个专用测试账号文件。剩余约 164 MiB，按以下目录和清单手动清理即可。 [测试账号文件逐项清单](/D:/ZB_PL_QA_20261203/r30-chain-qa/cleanup.json)

| 可重新生成的目录 | 内容 |
| --- | --- |
| `D:\ZB_PL_QA_20261203\mob-recipes-qa\fixture-build` | 临时专项插件完整构建目录 |
| `D:\ZB_PL_QA_20261203\mob-recipes-qa\release-build` | 已部署的插件及编译输出 |
| `D:\ZB_PLUGIN_SERVER\Mods\PL\pl\.gradle` | 本轮重建的本地项目缓存 |

## 当前使用中的路径

- `D:\ZB_PLUGIN_SERVER\Mods`、`Server`、`Resourse Pack` 和 `Handoff` 是项目本体。
- `D:\FZB PL Revive` 属于原项目，只读参考。
- `%TEMP%\zb-pl-wire-qa\r70-r40-revision\runtime`、同级 `full-run-fixture.jar`、`full-latest-build`、`lib-release-build`、`project-cache-single` 和 `%TEMP%\zb-pl-wire-qa\node_modules` 用于当前隔离服及发布回归，清理后均已复查存在。
- 已检查 `C:\Users\Safolour\.codex` 中临时目录、缓存、电脑操作记录和工作树，没有识别到本项目的独立大型测试副本。应用会话、历史数据库、插件和配置留存。

此前用于岩浆弹出对照的 `D:\ZB_PL_QA_20261203\r70-r40-revision-20261205\lucky-qa\build`、`r30-lake-client\build` 与 `r30-lake\client` 在本次清理前已不存在。

后续优先复用现有隔离房、编译缓存及客户端，专项结束只保留需要的验收日志、封包和源脚本。蓝图专项的 `specialty-build` 输出已清理。保留专项日志及一份可复用的原版客户端配置。


## Zombies 交付清理

复查 `PL #12`、`PL #14`、`PL #17` 停机后，清除 100 个已知测试账号生成的数据文件及 `PL #14` 的测试插件。清除 6 个可重建的构建或缓存目录并移除迁移留下的空包目录。正式模板、用例入口、对照证据和对局 SQLite 结算记录已保留。`.codex` 下本轮归属 PL 的产物检出数为 0。本轮待手动清理项为 0。 [清理复查](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/cleanup-result.json) · [精简复跑包](/D:/ZB_PL_QA_20261203/mob-recipes-qa/final-zombies/fixtures.jar)

2026 年 12 月 6 日复编 R32 后，已清理本轮 `D:/ZB_PL_QA_20261203/mob-recipes-qa/r32-build` 和 `Mods/Zombies/pl/.gradle`。复编结果及发布包校验见 [R32 恢复陨星投放](PARITY.md#r32-恢复陨星投放)。
