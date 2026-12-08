package zb.pl.map.firelord;

import java.util.List;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.player.PlayerAbsorption;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** Sunflare's windup runs alongside ordinary attacks. Only the active pursuit interrupts them. */
final class FirelordSunflare {
    private static final int WINDUP = 100;
    private static final int DURATION = 200;
    private static final int RADIUS_CENTI = 700;
    private static final DustColorTransitionParticleEffect RING = new DustColorTransitionParticleEffect(0xff0000, 0xfff281, 1);
    private static final Text CAUSE = FirelordEncounter.ability("sunflare");
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final SkillDamage.Sink damage;
    private int pending = -1;
    private int frame;

    FirelordSunflare(ServerWorld world, FirelordVisuals visuals, SkillDamage.Sink damage) {
        this.world = world;
        this.visuals = visuals;
        this.damage = damage;
    }

    void queue() { pending = 0; }
    boolean busy() { return pending >= 0 || frame > 0; }

    /** Returns whether ordinary actions must wait after this beat. */
    boolean tick(ZombieEntity body, List<ServerPlayerEntity> active, boolean traveling, Runnable interruptAssault) {
        if (pending >= 0) {
            if (pending < WINDUP) ++pending;
            if (pending < WINDUP || traveling) return false;
            pending = -1;
            visuals.chat(Text.translatable("zb.zombie.firelord.0"));
            interruptAssault.run();
        } else if (frame == 0) return false;

        ++frame;
        var from = body.getPos();
        for (var offset : FirelordVisuals.CLIPS.flare()[frame - 1]) {
            var at = from.add(FirelordVisuals.vector(offset));
            PlParticles.otherLevels(world, RING, at, 1, visuals.fewerChance(1), 0.01, 0.01, 0.01, 0);
        }
        var chest = from.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.FLAME, chest, 1, visuals.fewerChance(1), 0.1);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, chest, 1, visuals.fewerChance(1), 0.1);
        if (frame % 5 == 0) {
            for (var player : active) {
                if (player.interactionManager.getGameMode() != GameMode.ADVENTURE) continue;
                if (inside(from, player.getPos())) damage.hit(player, 10, CAUSE);
                else PlayerAbsorption.add(player, 1);
            }
        }
        if (frame == DURATION) frame = 0;
        return frame > 0;
    }

    static boolean inside(Vec3d source, Vec3d target) {
        int dx = MathHelper.floor(target.x * 100) - MathHelper.floor(source.x * 100);
        int dz = MathHelper.floor(target.z * 100) - MathHelper.floor(source.z * 100);
        if (dx < -RADIUS_CENTI || dx > RADIUS_CENTI || dz < -RADIUS_CENTI || dz > RADIUS_CENTI) return false;
        return dx * dx + dz * dz <= RADIUS_CENTI * RADIUS_CENTI;
    }

    void clear() {
        pending = -1;
        frame = 0;
    }
}
