package zb.pl.weapon;

import zb.pl.presentation.ParticleAudience;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunHitbox;
import zb.pl.weapon.GunRayAim;
import zb.pl.weapon.GunTrails;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Advances the music gun's half-block ray using the original side probes and marker rotations. */
final class MusicGunRay {
    static final int X = 1, Y = 2, Z = 4;
    private static final List<Side> SIDES = List.of(
            new Side(X, new Vec3d(0.5, 0, 0)), new Side(X, new Vec3d(-0.5, 0, 0)),
            new Side(Y, new Vec3d(0, 0.5, 0)), new Side(Y, new Vec3d(0, -0.5, 0)),
            new Side(Z, new Vec3d(0, 0, 0.5)), new Side(Z, new Vec3d(0, 0, -0.5)));

    private MusicGunRay() {}

    static boolean trace(GunModule guns, ServerPlayerEntity player, Gun gun, GunRayAim aim, ParticleAudience particles) {
        var world = player.getWorld();
        Vec3d at = player.getEyePos();
        var rotation = GunRayAim.facing(at, aim.first());
        int steps = gun.halfBlockRange();
        var candidates = new ArrayList<Candidate>();
        var reach = new Box(at, at).expand(steps * 0.5 + 6);
        for (var entity : world.iterateEntities()) {
            if (entity instanceof LivingEntity living && guns.hittable(living) && guns.mayHit(player, living) && reach.intersects(living.getBoundingBox())) {
                candidates.add(new Candidate(living, guns.extendsProjectileHitbox(living)));
            }
        }
        var magneticTargets = guns.magnetized(player) ? candidates.stream().map(candidate -> candidate.body).toList() : List.<LivingEntity>of();
        int reflections = gun.reflection();
        int previousAxes = 0;
        boolean struck = false;
        for (int step = 0; step < steps; step++) {
            if (!world.isChunkLoaded(BlockPos.ofFloored(at))) break;
            Vec3d incoming = step == 0 ? aim.first() : rotation.forward();
            GunTrails.renderSamples(particles, world, gun, at, incoming, step, step, -1);
            if (!magneticTargets.isEmpty()) rotation = guns.steerMagnetic(magneticTargets, at, rotation);
            var front = at.add(incoming.multiply(0.5));
            if (guns.interceptBarrierAt(player, gun, front, at)) return true;
            var contacts = contacts(guns, world, candidates, front, previousAxes);
            previousAxes = contacts.axes();
            rotation = reflect(rotation, previousAxes);
            reflections = Math.max(0, reflections - Integer.bitCount(previousAxes));
            var contact = contacts.target();
            if (contact != null) {
                contact.queued = false;
                if (!guns.touchContactTarget(player, contact.body, gun, front)
                        && guns.hitAt(player, contact.body, gun, front, incoming)) {
                    struck = true;
                    if (--reflections <= 0) break;
                }
            }
            at = at.add(rotation.forward().multiply(0.5));
        }
        return struck;
    }

    private static Contacts contacts(GunModule guns, ServerWorld world, List<Candidate> candidates,
                                     Vec3d front, int previousAxes) {
        int axes = 0;
        Candidate target = null;
        Vec3d[] samples = new Vec3d[SIDES.size()];
        for (int i = 0; i < samples.length; i++) {
            var side = SIDES.get(i);
            var point = samples[i] = front.add(side.offset());
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(point)))) axes |= side.axis();
        }
        for (var candidate : candidates) {
            if (!guns.hittable(candidate.body)) continue;
            candidate.sample(front, samples, previousAxes);
            axes |= candidate.axes;
            if (candidate.queued && target == null) target = candidate;
        }
        return new Contacts(axes, target);
    }

    /** The old ray retained side results until that target entered the probe again. */
    private static final class Candidate {
        final LivingEntity body;
        final boolean extended;
        int axes;
        boolean queued;

        Candidate(LivingEntity body, boolean extended) {
            this.body = body;
            this.extended = extended;
        }

        void sample(Vec3d front, Vec3d[] samples, int previousAxes) {
            var box = body.getBoundingBox();
            double below = extended ? 5.5 : 1.5;
            if (!box.intersects(front.x - 1.5, front.y - below, front.z - 1.5,
                    front.x + 1.5, front.y + 1.5, front.z + 1.5)) return;
            // X uses the combined side result, cleared only at the end of the ray.
            axes &= X;
            for (int i = 0; i < samples.length; i++) {
                int axis = SIDES.get(i).axis();
                if ((previousAxes & axis) != 0) continue;
                var hit = GunHitbox.musicSide(samples[i], box, body.isBaby(), extended);
                queued |= hit.second();
                if (hit.first() && (axis != X || hit.second())) axes |= axis;
            }
        }
    }

    static GunRayAim.Rotation reflect(GunRayAim.Rotation incoming, int axes) {
        if (axes == 0) return incoming;
        float yaw = incoming.yaw();
        float pitch = incoming.pitch();
        // A wall changes the marker rotation in X/Y/Z order. X and Y used whole-degree scores.
        if ((axes & X) != 0) yaw = MathHelper.floor(-yaw);
        if ((axes & Y) != 0) pitch = MathHelper.floor(-pitch);
        if ((axes & Z) != 0) {
            int angle = MathHelper.floor(yaw * -10_000.0);
            yaw = (float) ((angle >= 0 ? angle - 1_800_000 : angle + 1_800_000) * 0.0001);
        }
        return new GunRayAim.Rotation(yaw, pitch);
    }

    private record Side(int axis, Vec3d offset) {}
    private record Contacts(int axes, Candidate target) {}
}
