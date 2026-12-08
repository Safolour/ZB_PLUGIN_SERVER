PL 传送门实验室 · 单服试玩版（Minecraft Java 1.21.8）

1. 将 ZIP 完整解压到新目录，不要覆盖旧版服。server.jar、mods/、world/ 和 zombies-standalone.txt 必须在同一级。
2. 用 Java 21 启动。Windows 可运行 start.cmd；云面板选 Java 21，启动文件填 server.jar。默认端口为 25565；面板分配了其他端口就改 server.properties 的 server-port，server-ip 保持空白。

   java -Xms128M -Xmx4096M -jar server.jar nogui

3. 首次启动需联网下载 Minecraft 和 Fabric 运行文件，不需要大厅、旧版 Mod 或 Gradle。看到 Done 后，用 Minecraft Java 1.21.8 连服。服务器会通过游戏端口自动下发随包的 resources.zip。玩家首次进入确认下载即可，不用手动装资源包或 Mod；若曾选「禁用」，请把服务器列表里的「服务器资源包」改为「询问」或「启用」。直连无需另开端口。若通过只转发 Minecraft 协议的代理入服，需让同端口的资源包 HTTP 请求也能到达本独立服，或在 config/polymer/auto-host.json 配置可达的 forced_address。
4. 本包默认启用游戏作弊、不计成绩，服务器上限 2114 人，等候区只显示当前人数。进准备区后不会自动开局，由普通权限玩家输入 /start 开局。作弊房内每位玩家获得 Minecraft level 2 的游戏管理命令权限，可使用 /round、/gold、/menu、/kit；这不是 /op level 4 或封禁等完整服务器运维权限，请仅向可信玩家开放。

房间名由 zombies-standalone.txt 的 room-name 设置（默认 PL #1），不受面板修改 motd 的影响。以后迁移这台服务器时请备份 world/、data/zb_pl/ 和两个配置文件，不要把旧版 Zombies.jar 或其他旧版 Mod 放回 mods/。
