package zb.pl.result;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import zb.lib.stats.MatchResult;

/** Immutable local result, keyed by a new stable ID for each started match. */
public record CompletedMatch(UUID matchId, Instant endedAt, boolean won, int reachedRound, long durationMillis,
                             List<Player> players) {
    public CompletedMatch {
        Objects.requireNonNull(matchId);
        endedAt = Instant.ofEpochMilli(endedAt.toEpochMilli());
        players = players.stream().sorted(Comparator.comparing(Player::uuid)).toList();
        if (reachedRound < 1 || durationMillis < 1 || players.isEmpty()
                || players.stream().map(Player::uuid).distinct().count() != players.size()) {
            throw new IllegalArgumentException("Invalid PL result");
        }
    }

    public MatchResult toSettlement(String gameId) {
        return new MatchResult(matchId, gameId, endedAt, won, reachedRound, durationMillis,
                players.stream().map(player -> new MatchResult.Player(player.uuid(), player.name(), player.kills(),
                        player.revives(), player.knockdowns(), player.deaths(), player.doors(), player.windows(),
                        player.shots(), player.hits(), player.headshots())).toList());
    }

    public record Player(UUID uuid, String name, int kills, int revives, int knockdowns, int deaths, int doors,
                         int windows, int shots, int hits, int headshots) {
        public Player {
            Objects.requireNonNull(uuid);
            Objects.requireNonNull(name);
            if (kills < 0 || revives < 0 || knockdowns < 0 || deaths < 0 || doors < 0
                    || windows < 0 || shots < 0 || hits < 0 || headshots < 0 || headshots > hits) {
                throw new IllegalArgumentException("Invalid PL player counters");
            }
        }
    }
}
