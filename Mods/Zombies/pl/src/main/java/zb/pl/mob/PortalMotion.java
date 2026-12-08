package zb.pl.mob;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.entity.mob.MobEntity;
import zb.pl.map.PortalStage;

/** Moves portal-born monsters when they remain inside the portal passage long enough. */
final class PortalMotion {
    private static final Map<String, int[]> RANGES = load();
    private final Map<MobEntity, Launch> pending = new HashMap<>();

    void register(MobEntity mob, String id) {
        var range = RANGES.get(id);
        if (range != null && PortalStage.nearPortal(mob.getPos(), 3)) pending.put(mob, new Launch(range[0], range[1]));
    }

    void tick() {
        for (var entries = pending.entrySet().iterator(); entries.hasNext();) {
            var entry = entries.next();
            var mob = entry.getKey();
            if (!mob.isAlive()) {
                entries.remove();
                continue;
            }
            if (mob.isAiDisabled()) continue;
            if (!PortalStage.nearPortal(mob.getPos(), 5)) {
                entries.remove();
                continue;
            }
            entry.getValue().tick(mob);
        }
    }

    void clear() { pending.clear(); }

    private static Map<String, int[]> load() {
        try (var stream = Objects.requireNonNull(PortalMotion.class.getResourceAsStream("/zb_pl/mob_portal_motion.json"));
                var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Map.copyOf(new Gson().fromJson(reader, new TypeToken<Map<String, int[]>>() {}.getType()));
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid PL portal movement table", failure);
        }
    }

    private static final class Launch {
        private final int min, max;
        // Old entity ticks create the 20-tick timer after path processing on the tick after spawning.
        private int ticksUntilLaunch = 23;

        Launch(int min, int max) {
            this.min = min;
            this.max = max;
        }

        void tick(MobEntity mob) {
            if (ticksUntilLaunch-- > 0) return;
            ticksUntilLaunch = 61;
            mob.setYaw(0);
            mob.setPitch(0);
            mob.setHeadYaw(0);
            mob.setBodyYaw(0);
            var velocity = mob.getVelocity();
            mob.setVelocity(velocity.x, 0.1, mob.getRandom().nextBetween(min, max) * 0.0175);
        }
    }
}
