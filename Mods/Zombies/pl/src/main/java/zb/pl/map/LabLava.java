package zb.pl.map;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.GameMode;
import zb.pl.player.PlayerMotion;
import zb.pl.settings.PlParticles;

/** Physical lava for R30 and R40; the core's displayed lava columns use a different rule. */
public final class LabLava {
    private static final int LAUNCH_DELAY = 1;
    private static final Vec3i LAUNCH = new Vec3i(0, 12_500, 0);
    private static final double ESCAPE_LAUNCH_SPEED = 1.25;
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Map<UUID, ContactClock> clocks = new HashMap<>();
    private final Map<UUID, Launch> launches = new HashMap<>();
    private long time;

    public LabLava(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    public void tick(int round, boolean escaping, List<ServerPlayerEntity> active) {
        if (!applies(round)) {
            launches.clear();
            return;
        }
        ++time;
        for (var player : active) {
            var id = player.getUuid();
            if (player.interactionManager.getGameMode() != GameMode.ADVENTURE) {
                launches.remove(id);
                continue;
            }
            boolean released = false;
            var pending = launches.get(id);
            if (pending != null) {
                if (pending.player() != player || player.hasVehicle() || pending.lift().superseded(player)) launches.remove(id);
                else if (time >= pending.earliestTick() && pending.lift().confirmed(player)) {
                    launches.remove(id);
                    // The core's deep pools can trap a falling player below the exit ledge if the impulse retains the fall.
                    if (escaping) PlayerMotion.setVerticalSpeed(player, ESCAPE_LAUNCH_SPEED);
                    else PlayerMotion.applyLiftLaunch(player, LAUNCH);
                    released = true;
                }
            }
            if (!escaping && player.hasStatusEffect(StatusEffects.LEVITATION) && !inLava(player.getPos(), -0.25)) {
                player.removeStatusEffect(StatusEffects.LEVITATION);
            }
            var at = player.getPos();
            if (!inLava(at, 0.025)) continue;
            var contact = clocks.computeIfAbsent(id, ignored -> new ContactClock())
                    .contact(time, () -> world.getRandom().nextBetween(10, 20));
            if (contact.lift && !released && !player.hasVehicle() && !launches.containsKey(id)) {
                // The authored launch is queued for the next tick and waits for the lift acknowledgement.
                launches.put(id, new Launch(player, PlayerMotion.lift(player, 1, !escaping), time + LAUNCH_DELAY));
            }
            if (contact.damageTenths > 0) {
                int reduced = round == 40 ? 1 : -1;
                PlParticles.otherLevels(world, ParticleTypes.FLAME, at.add(0, 1, 0), 3, reduced, 0.1);
                if (round == 40 && ThreadLocalRandom.current().nextBoolean()) {
                    PlParticles.otherLevels(world, ParticleTypes.FLAME, at.add(0, 1, 0), -1, 1, 0.1);
                }
                damage.accept(player, contact.damageTenths);
            }
        }
        launches.keySet().removeIf(id -> active.stream().noneMatch(player -> player.getUuid().equals(id)));
    }

    private boolean inLava(Vec3d feet, double offset) {
        return world.getBlockState(BlockPos.ofFloored(feet.add(0, offset, 0))).isOf(Blocks.LAVA);
    }

    public boolean recentlyScorched(ServerPlayerEntity player) {
        var clock = clocks.get(player.getUuid());
        return clock != null && clock.recent(time);
    }

    public void resetPlayer(ServerPlayerEntity player) {
        var id = player.getUuid();
        clocks.remove(id);
        launches.remove(id);
    }

    public void clear() {
        clocks.clear();
        launches.clear();
        time = 0;
    }

    private static boolean applies(int round) { return round == 30 || round == 40; }

    private record Launch(ServerPlayerEntity player, PlayerMotion.Lift lift, long earliestTick) {}

    record Contact(boolean lift, int damageTenths) { }

    /** The next bounce is independent from the next damage, and only damage restarts the streak. */
    static final class ContactClock {
        private static final int[] FIRST_HITS = {30, 30, 60, 90, 150};
        private long nextLift, nextDamage, streakUntil;
        private int hits;

        Contact contact(long time, IntSupplier lateDamage) {
            boolean lift = time >= nextLift;
            if (lift) nextLift = time + 3;
            if (time < nextDamage) return new Contact(lift, 0);
            if (!recent(time)) hits = 0;
            ++hits;
            nextDamage = time + 10;
            streakUntil = time + 100;
            return new Contact(lift, hits <= FIRST_HITS.length ? FIRST_HITS[hits - 1] : 10 * lateDamage.getAsInt());
        }

        boolean recent(long time) { return time < streakUntil; }
    }
}
