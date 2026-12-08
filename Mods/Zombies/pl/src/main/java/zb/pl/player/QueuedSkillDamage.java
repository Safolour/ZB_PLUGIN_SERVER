package zb.pl.player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** One strongest pending skill per player, timed from the last submission's HurtTime. */
public final class QueuedSkillDamage implements SkillDamage.Sink {
    @FunctionalInterface
    public interface Settlement {
        /** False keeps this ready hit for the next tick (one-hit revive protection). */
        boolean consume(ServerPlayerEntity player, int tenths, Text cause);
    }

    record Hit(int tenths, Text cause, int remainingTicks) {
        static Hit submit(Hit old, int tenths, Text cause, int hurtTime) {
            // Even a weaker or tied submission writes the current HurtTime in the original.
            if (old != null && tenths <= old.tenths) return new Hit(old.tenths, old.cause, hurtTime);
            return tenths > 0 ? new Hit(tenths, cause, hurtTime) : null;
        }

        Hit advance() { return remainingTicks > 0 ? new Hit(tenths, cause, remainingTicks - 1) : this; }
        boolean ready() { return remainingTicks == 0; }
    }

    private final Map<UUID, Hit> pending = new HashMap<>();
    private final Settlement settle;

    public QueuedSkillDamage(Settlement settle) { this.settle = settle; }

    @Override
    public void hit(ServerPlayerEntity player, int tenths, Text cause) {
        pending.compute(player.getUuid(), (id, old) -> Hit.submit(old, tenths, cause, player.hurtTime));
    }

    public void tick(List<ServerPlayerEntity> active) {
        if (pending.isEmpty()) return;
        var present = new HashSet<UUID>();
        for (var player : active) {
            if (player.isSpectator()) continue;
            UUID id = player.getUuid();
            present.add(id);
            Hit hit = pending.computeIfPresent(id, (ignored, old) -> old.advance());
            if (hit != null && hit.ready() && settle.consume(player, hit.tenths(), hit.cause())) {
                if (pending.get(id) == hit) pending.remove(id);
            }
        }
        pending.keySet().retainAll(present);
    }

    public void clear(ServerPlayerEntity player) { pending.remove(player.getUuid()); }
    public void clear() { pending.clear(); }
}
