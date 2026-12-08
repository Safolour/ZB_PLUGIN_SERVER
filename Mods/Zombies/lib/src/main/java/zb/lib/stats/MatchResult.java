package zb.lib.stats;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Immutable settlement submitted by a trusted game server, once per finished match. */
public record MatchResult(UUID matchId, String gameId, Instant endedAt, boolean won, int reachedRound,
                          long durationMillis, List<Player> players, String modeId) {
    private static final Pattern GAME_ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,47}");
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    public MatchResult(UUID matchId, String gameId, Instant endedAt, boolean won, int reachedRound,
                       long durationMillis, List<Player> players) {
        this(matchId, gameId, endedAt, won, reachedRound, durationMillis, players, null);
    }

    public MatchResult {
        Objects.requireNonNull(matchId);
        requireGameId(gameId);
        if (modeId != null) {
            requireModeId(modeId);
        }
        Objects.requireNonNull(endedAt);
        if (endedAt.toEpochMilli() < 0 || reachedRound < 0 || durationMillis <= 0) {
            throw new IllegalArgumentException("Invalid end time, round or duration");
        }
        players = List.copyOf(players).stream().sorted(Comparator.comparing(Player::uuid)).toList();
        if (players.isEmpty() || players.stream().map(Player::uuid).distinct().count() != players.size()) {
            throw new IllegalArgumentException("Settle a non-empty list of distinct player UUIDs");
        }
    }

    public static String requireGameId(String gameId) {
        if (gameId == null || !GAME_ID.matcher(gameId).matches()) {
            throw new IllegalArgumentException("Invalid game ID: " + gameId);
        }
        return gameId;
    }

    public static void requireModeId(String modeId) {
        if (modeId == null || !GAME_ID.matcher(modeId).matches()) {
            throw new IllegalArgumentException("Invalid mode ID: " + modeId);
        }
    }

    public record Player(UUID uuid, String name, long zombieKills, long revives, long knockdowns,
                         long deaths, long doorsOpened, long windowsRepaired, long shots, long hits,
                         long headshots) {
        public Player {
            Objects.requireNonNull(uuid);
            if (name == null || !PLAYER_NAME.matcher(name).matches()) {
                throw new IllegalArgumentException("Invalid Minecraft player name");
            }
            if (zombieKills < 0 || revives < 0 || knockdowns < 0 || deaths < 0 || doorsOpened < 0
                    || windowsRepaired < 0 || shots < 0 || hits < 0 || headshots < 0 || headshots > hits) {
                throw new IllegalArgumentException("Invalid player counters");
            }
        }
    }
}
