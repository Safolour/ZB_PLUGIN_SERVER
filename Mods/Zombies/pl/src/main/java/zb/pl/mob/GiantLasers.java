package zb.pl.mob;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Paired Death Eye beams shared by the laser and mutant giants. */
final class GiantLasers {
    private static final DustColorTransitionParticleEffect LIGHT = new DustColorTransitionParticleEffect(0xffff0000, 0xffffff00, 1);
    private final ServerWorld world;
    private final MapHazardDamage.Router damage;
    private final List<Beam> beams = new ArrayList<>();

    GiantLasers(ServerWorld world, MapHazardDamage.Router damage) {
        this.world = world;
        this.damage = damage;
    }

    void cast(MobEntity giant, List<ServerPlayerEntity> active, boolean mutant) {
        if (!(giant.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)
                || target.squaredDistanceTo(giant) > 900) return;
        var eye = giant.getEyePos();
        for (double shift : new double[]{-0.8, 0.8}) {
            var from = eye.add(FunctionLaserEffects.localOffset(giant.getYaw(), giant.getPitch(), shift, -1.5, 2));
            var path = FunctionLaserEffects.face(from, target.getPos());
            beams.add(new Beam(from.add(0, 1.5, 0), path, mutant));
        }
    }

    void tick(List<ServerPlayerEntity> active) { beams.removeIf(beam -> beam.advance(active)); }
    void clear() { beams.clear(); }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private boolean passable(Vec3d at) { return GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at))); }

    private final class Beam {
        private final Vec3d forward;
        private final MapHazardDamage.Hazard hazard;
        private Vec3d at;
        private int age;

        Beam(Vec3d at, Vec3d forward, boolean mutant) {
            this.at = at;
            this.forward = forward;
            hazard = mutant ? MapHazardDamage.Hazard.MUTATE_LASER : MapHazardDamage.Hazard.GIANT_LASER;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            for (int sample = 0; sample < 10; sample++) {
                var half = at.add(forward.multiply(0.5));
                PlParticles.otherLevels(world, LIGHT, at, 1, 1, 0);
                PlParticles.otherLevels(world, LIGHT, half, 1, -1, 0);
                PlParticles.otherLevels(world, LIGHT, at, 1, -1, 0);
                PlParticles.otherLevels(world, LIGHT, half, 1, -1, 0);
                if (!passable(at)) return true;
                boolean hit = false;
                for (var player : active) {
                    if (!eligible(player) || player.squaredDistanceTo(at) > 2.25) continue;
                    damage.hit(hazard, player, 40);
                    hit = true;
                }
                if (hit) return true;
                var next = at.add(forward);
                if (!passable(next)) return true;
                at = next.add(forward);
            }
            return ++age >= 5;
        }
    }
}
