package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** Small and charged flames can outlive the fighter's current action. */
final class FirelordProjectiles {
    private static final DustColorTransitionParticleEffect CHARGE_GLOW = new DustColorTransitionParticleEffect(0xff6600, 0xfff2b2, 1);
    private static final Text SMALL_FIRE = FirelordEncounter.ability("fire");
    private static final Text LARGE_FIRE = FirelordEncounter.ability("fire.0");
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final SkillDamage.Sink flameDamage;
    private final FirelordShelter shelter;
    private final List<Flame> flames = new ArrayList<>();

    FirelordProjectiles(ServerWorld world, FirelordVisuals visuals, SkillDamage.Sink flameDamage, FirelordShelter shelter) {
        this.world = world;
        this.visuals = visuals;
        this.flameDamage = flameDamage;
        this.shelter = shelter;
    }

    void volley(Vec3d from, List<ServerPlayerEntity> active, boolean thirdPhase) {
        var target = fireTarget(from, active);
        if (target == null) return;
        for (int offset : volleyOffsets(thirdPhase)) {
            flames.add(new Flame(from, fireDirection(from, target.getEyePos(), offset, true), false));
        }
    }

    static int[] volleyOffsets(boolean thirdPhase) {
        return thirdPhase ? new int[]{-30, -15, 0, 15, 30} : new int[]{-8, 0, 8};
    }

    private static ServerPlayerEntity fireTarget(Vec3d from, List<ServerPlayerEntity> players) {
        return players.stream().filter(player -> player.squaredDistanceTo(from) <= 1600)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(from))).orElse(null);
    }

    static Vec3d fireDirection(Vec3d from, Vec3d eye, int yawOffset, boolean horizontal) {
        return fireDirection(from, eye, yawOffset, 0, horizontal);
    }

    private static Vec3d fireDirection(Vec3d from, Vec3d eye, float yawOffset, float pitchOffset, boolean horizontal) {
        var delta = eye.subtract(from);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = horizontal ? 0 : (float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN);
        return direction(yaw + yawOffset, pitch + pitchOffset);
    }

    static Vec3d direction(float yaw, float pitch) {
        float heading = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float elevation = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(elevation);
        return new Vec3d(MathHelper.cos(heading) * horizontal, MathHelper.sin(elevation), MathHelper.sin(heading) * horizontal);
    }

    void eclipseFlames(Vec3d from, List<ServerPlayerEntity> active) {
        var target = active.stream().filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE)
                .filter(player -> player.squaredDistanceTo(from) <= 6400)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(from))).orElse(null);
        if (target == null) return;
        var rng = world.getRandom();
        var aim = target.getPos().add(0, 0.9, 0);
        flames.add(new Flame(from, fireDirection(from, aim, rng.nextBetween(-80, 80) / 10f,
                rng.nextBetween(-80, 80) / 10f, false), false));
        flames.add(new Flame(from, direction(rng.nextBetween(-1800, 1799) / 10f, rng.nextBetween(-100, 900) / 10f), false));
    }

    void drop(Vec3d body, List<ServerPlayerEntity> active, boolean thirdPhase) {
        Vec3d[] origins = { body.add(-1.5, 5, -0.5), body.add(1.5, 4, 0.5), body.add(0, 6, 1.5), body.add(1, 5.5, -1.5) };
        int count = thirdPhase ? world.getRandom().nextBetween(2, 4) : 3;
        for (int index = 0; index < count; index++) {
            var from = origins[index];
            var target = fireTarget(from, active);
            if (target == null) continue;
            fireParticle(ParticleTypes.EXPLOSION, from, 1, 0, 0, true);
            fireParticle(ParticleTypes.FLASH, from, 1, 0, 0, true);
            fireParticle(ParticleTypes.FLAME, from, 20, 10, 0.1, false);
            flames.add(new Flame(from, fireDirection(from, target.getEyePos(), 0, false), false));
        }
    }

    private void fireParticle(ParticleEffect particle, Vec3d at, int all, int fewer, double speed, boolean extraAtFewer) {
        PlParticles.otherLevels(world, particle, at, all, fewer == 0 ? -1 : fewer, speed);
        if (extraAtFewer) PlParticles.otherLevels(world, particle, at, -1, visuals.fewerChance(1), speed);
    }

    void showCharge(Vec3d from, Vec3d aim, int frame) {
        var center = from.add(aim);
        for (var point : FirelordVisuals.CLIPS.charge()[frame]) {
            var at = center.add(FirelordVisuals.local(aim, point[1], point[2], point[3]));
            visuals.particle(point[0] == 0 ? ParticleTypes.FLAME : CHARGE_GLOW, at, 1, 0, 0);
        }
    }

    void charged(Vec3d from, Vec3d aim, boolean shoot) {
        if (shoot) flames.add(new Flame(from, aim, true));
        visuals.sound(SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, from, 1.5f, 0.5f);
        visuals.sound(SoundEvents.ITEM_TOTEM_USE, SoundCategory.HOSTILE, from, 1.5f, 0.5f);
    }

    void tick(List<ServerPlayerEntity> active) {
        var fragments = new ArrayList<Flame>();
        flames.removeIf(flame -> flame.tick(active, fragments));
        flames.addAll(fragments);
    }

    void clear() {
        flames.forEach(flame -> visuals.remove(flame.display));
        flames.clear();
    }

    private final class Flame {
        private final BlockDisplayEntity display;
        private final Vec3d direction;
        private final boolean large;
        private int age;

        Flame(Vec3d from, Vec3d direction, boolean large) {
            this.direction = direction;
            this.large = large;
            display = visuals.flame(from, large);
            if (!large) {
                fireParticle(ParticleTypes.FLAME, from, 3, 1, 0.1, true);
                fireParticle(ParticleTypes.LARGE_SMOKE, from, 3, 1, 0.1, true);
                fireParticle(ParticleTypes.FLASH, from, 1, 0, 0, true);
            }
        }

        boolean tick(List<ServerPlayerEntity> active, List<Flame> fragments) {
            Vec3d at = display.getPos();
            int steps = large ? 1 : 3;
            boolean removed = false;
            for (int step = 0; step < steps; step++) {
                // The next authored sub-step still runs at the last position after the carrier is discarded.
                if (!removed) at = at.add(direction.multiply(large ? 0.3 : 0.5));
                removed |= contact(at, active, fragments);
            }
            age++;
            if (large) {
                // Discarding the original carrier reset its ring counter before the impact's last emission.
                largeRing(at, removed ? 1 : age);
                fireParticle(ParticleTypes.FLAME, at, 2, 1, 0.03, false);
            }
            fireParticle(ParticleTypes.LARGE_SMOKE, at, 1, 0, 0.01, true);
            if (removed || age >= (large ? 80 : 30)) {
                visuals.remove(display);
                return true;
            }
            display.setPosition(at);
            return false;
        }

        private boolean contact(Vec3d at, List<ServerPlayerEntity> active, List<Flame> fragments) {
            var feet = at.subtract(0, 1, 0);
            int amount = large ? 240 : 60;
            if (shelter.intercept(feet, amount)) return true;
            double radius = large ? 0.9 : 0.65;
            boolean hit = false;
            for (var player : active) {
                if (player.interactionManager.getGameMode() != GameMode.ADVENTURE || player.squaredDistanceTo(feet) > radius * radius) continue;
                if (!shelter.intercept(player.getPos(), amount)) flameDamage.hit(player, amount, large ? LARGE_FIRE : SMALL_FIRE);
                hit = true;
            }
            var block = world.getBlockState(BlockPos.ofFloored(at));
            boolean wall = !block.isAir() && !block.isOf(Blocks.FIRE);
            if (large && hit) split(at, fragments);
            if (large && wall) split(at.subtract(direction.multiply(0.4)), fragments);
            return hit || wall;
        }

        private void split(Vec3d at, List<Flame> fragments) {
            fireParticle(ParticleTypes.FLAME, at, 50, 25, 0.4, false);
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            for (int angle = 0; angle < 360; angle += 30) {
                var heading = direction(yaw + angle, 0);
                var from = at.add(heading.multiply(1.5));
                if (world.getBlockState(BlockPos.ofFloored(from)).isOf(Blocks.AIR)) {
                    fragments.add(new Flame(from, heading, false));
                }
            }
        }
    }

    private void largeRing(Vec3d at, int age) {
        double angle = Math.floorMod(age - 1, 20) * Math.PI / 10;
        double x = Math.round(-10 * Math.sin(angle)) / 10.0;
        double z = Math.round(10 * Math.cos(angle)) / 10.0;
        PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 0, visuals.fewerChance(0), x, 1, z, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 0, visuals.fewerChance(0), -x, 1, -z, 0.2);
    }
}
