package zb.pl.lifecycle;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import zb.pl.map.PortalLabMap;
import zb.pl.match.MatchLifecycle;

class MatchLifecycleTest {
    @Test
    void manualStartKeepsWaitingAndRespectsTheConfiguredCapacity() {
        var match = new MatchLifecycle(PortalLabMap.MATCH_RULES.withCapacity(25), true);
        assertNull(match.startNow());
        for (int i = 0; i < 25; i++) assertEquals(MatchLifecycle.Admission.WAITING, match.join(UUID.randomUUID()));
        assertNull(match.waitingArrival());
        for (int i = 0; i < 3000; i++) assertNull(match.tick());
        assertEquals(MatchLifecycle.Admission.FULL, match.join(UUID.randomUUID()));
        assertEquals(25, match.startNow().players().size());
    }

    @Test
    void startsAfter120SecondsAndResumesAnUnattendedMatch() {
        var match = new MatchLifecycle(PortalLabMap.MATCH_RULES);
        var first = UUID.randomUUID();
        assertEquals(MatchLifecycle.Admission.WAITING, match.join(first));
        assertEquals(new MatchLifecycle.Event.Countdown(120), match.waitingArrival());
        for (int tick = 1; tick < 2400; tick++) assertNotEquals(MatchLifecycle.Phase.RUNNING, advance(match));
        assertEquals(new MatchLifecycle.Event.Started(List.of(first)), match.tick());
        match.tick();
        var elapsed = match.elapsedTicks();
        match.leave(first);
        assertEquals(MatchLifecycle.Admission.SPECTATOR, match.join(UUID.randomUUID()));
        for (int second = 0; second < 20; second++) match.tick();
        assertEquals(elapsed, match.elapsedTicks());
        assertEquals(MatchLifecycle.Admission.RETURNING, match.join(first));
        match.tick();
        assertEquals(elapsed + 1, match.elapsedTicks());
    }

    @Test
    void aReturningMemberWaitsForRespawnWhileAnotherMemberIsPresent() {
        var match = new MatchLifecycle(PortalLabMap.MATCH_RULES);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        match.join(first);
        match.waitingArrival();
        match.join(second);
        for (int tick = 0; tick < 2400; tick++) match.tick();
        match.leave(first);
        assertFalse(match.isPresent(first));
        assertTrue(match.isParticipant(first));
        assertEquals(MatchLifecycle.Admission.RETURNING, match.join(first));
        assertTrue(match.isPresent(first));
    }

    @Test
    void fourthPlayerShortensCountdownAndOrderingSurvivesALeave() {
        var match = new MatchLifecycle(PortalLabMap.MATCH_RULES);
        var players = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        for (int i = 0; i < players.size(); i++) {
            assertEquals(MatchLifecycle.Admission.WAITING, match.join(players.get(i)));
            var event = match.waitingArrival();
            if (i == 3) assertEquals(new MatchLifecycle.Event.Countdown(20), event);
        }
        assertEquals(MatchLifecycle.Admission.FULL, match.join(UUID.randomUUID()));
        match.leave(players.get(1));
        assertEquals(20, match.countdown());
        for (int tick = 1; tick < 400; tick++) match.tick();
        assertEquals(new MatchLifecycle.Event.Started(List.of(players.get(0), players.get(2), players.get(3), players.get(4))), match.tick());
    }

    @Test
    void lastWaitingPlayerLeavingStopsCountdown() {
        var match = new MatchLifecycle(PortalLabMap.MATCH_RULES);
        var player = UUID.randomUUID();
        match.join(player);
        match.waitingArrival();
        assertInstanceOf(MatchLifecycle.Event.Cancelled.class, match.leave(player));
        for (int i = 0; i < 2420; i++) assertNull(match.tick());
        match.join(player);
        assertEquals(new MatchLifecycle.Event.Countdown(120), match.waitingArrival());
    }

    private MatchLifecycle.Phase advance(MatchLifecycle match) {
        match.tick();
        return match.phase();
    }
}
