package zb.lobby;

import zb.lib.games.GameDirectory;
import zb.lib.settings.SettingsStore;
import zb.lib.stats.StatisticsModule;
import zb.lib.tab.TabListModule;

/** The local Java integration point for the future child-server bridge. */
public record LobbyServices(StatisticsModule statistics, GameDirectory games, SettingsStore settings, TabListModule tabList) {
    public static final String KEY = "zb_lobby:services";
}
