package zb.pl.map.origin;

import java.util.List;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.perk.PlayerPerks;
import zb.pl.player.PlayerMotion;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** One greatsword climbs, hovers and hits three times. The warning shadow follows its XZ position. */
final class OriginSwords {
    private static final double FLOOR = 92.1;
    private static final Vec3d PARKED_SHADOW = new Vec3d(300.5, 72, 150.5);
    private static final Brightness FULL_LIGHT = new Brightness(15, 15);
    private static final Text TITLE = Text.translatable("zb.zombie.laser");
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final PlayerMotion.Launches launches = new PlayerMotion.Launches();
    private Strike sword;

    OriginSwords(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    boolean start(OriginFighter fighter, List<ServerPlayerEntity> active) {
        if (sword != null) return false;
        var origin = fighter.body.getPos();
        var target = OriginTargeting.nearest(active, origin, 80);
        if (target == null) return false;
        warning(origin, "zb.zombie.origin.title.5", true);
        sword = new Strike(target.getPos().add(0, 2, 0), fighter.name, active);
        return true;
    }

    void tick(List<ServerPlayerEntity> active) {
        launches.tick();
        if (sword != null && sword.tick(active)) removeSword();
    }

    void clear() {
        launches.clear();
        removeSword();
    }

    private void removeSword() {
        if (sword == null) return;
        effects.remove(sword.display);
        effects.remove(sword.shadow);
        sword = null;
    }

    private void warning(Vec3d at, String subtitle, boolean opening) {
        for (var player : world.getPlayers()) {
            if (player.squaredDistanceTo(at) > 80 * 80) continue;
            ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            var label = Text.translatable(subtitle);
            if (opening) MatchNotices.titleCue(player, TITLE, label, 0, 60, 10);
            else {
                MatchNotices.titleCue(player, TITLE, label);
                player.sendMessage(Text.translatable("zb.zombie.origin.tellraw.0"), false);
            }
        }
    }

    private void particles(ParticleEffect type, Vec3d from, Vec3d at, int count, double x, double y, double z, double speed) {
        PlParticles.otherLevelsWithin(world, type, from, at, 80, count, count, x, y, z, speed);
    }

    private static AffineTransformation swordPose(float scale) {
        return new AffineTransformation(null, new Quaternionf(0, 0, -0.9238795f, -0.38268346f), new Vector3f(scale), null);
    }

    private enum Phase { FLYING, HOVERING, FALLING, RECOVERY }

    final class Strike {
        final ItemDisplayEntity display, shadow;
        final Text cause;
        Vec3d at, destination;
        Phase phase = Phase.FLYING;
        int lifetime, age, strikes;

        Strike(Vec3d at, Text source, List<ServerPlayerEntity> active) {
            this.at = at;
            cause = Text.translatable("zb.zombie.name.using", source, Text.translatable("zb.zombie.name.diamondsword"));
            display = effects.itemDisplay(at, Items.DIAMOND_SWORD.getDefaultStack(), null);
            var pose = (DisplayTransform) display;
            pose.zb$transform(swordPose(0.3f));
            pose.zb$brightness(FULL_LIGHT);
            effects.add(display);
            shadow = effects.itemDisplay(new Vec3d(at.x, FLOOR, at.z), Items.DIAMOND.getDefaultStack(), "shadow");
            var marker = (DisplayTransform) shadow;
            marker.zb$transform(new AffineTransformation(null, null, new Vector3f(4, 0, 4), null));
            marker.zb$brightness(FULL_LIGHT);
            marker.zb$teleportDuration(1);
            effects.add(shadow);
            effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at.subtract(0, 2, 0), 2, 2);
            retarget(active);
            particles(ParticleTypes.END_ROD, at, at, 10, 0, 0, 0, 0.2);
        }

        private void retarget(List<ServerPlayerEntity> active) {
            phase = Phase.FLYING;
            age = 0;
            if (OriginTargeting.nearest(active, at, 80) == null) {
                destination = null;
                return;
            }
            var random = world.getRandom();
            destination = new Vec3d(random.nextBetween(2900, 3110) * 0.1, 107.5, random.nextBetween(1320, 1680) * 0.1);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (OriginTargeting.nearest(active, at, 100) == null) return true;
            if (++lifetime <= 25) ((DisplayTransform) display).zb$transform(swordPose((float)(lifetime * 0.3)));
            ++age;
            if (phase == Phase.FLYING || phase == Phase.HOVERING) display.setYaw(display.getYaw() + 8);
            if (phase != Phase.RECOVERY) particles(ParticleTypes.ENCHANTED_HIT, at, at, 2, 1, 3, 1, 0.5);
            if (phase == Phase.FLYING && !fly()) return true;
            if (phase == Phase.HOVERING) hover();
            if (phase == Phase.FALLING) fall(active);
            if (phase == Phase.RECOVERY) {
                if (strikes >= 3 && age >= 4) return true;
                if (strikes < 3 && age >= 20) retarget(active);
            }
            display.setPosition(at);
            if (phase != Phase.RECOVERY) shadow.setPosition(at.x, FLOOR, at.z);
            return false;
        }

        private boolean fly() {
            for (var axis : OriginGeometry.swordSpiral(age)) {
                particles(ParticleTypes.CLOUD, at, at, 0, axis[0], 0, axis[1], 0.3);
            }
            if (age == 2 || age == 11 || age == 20) effects.sound(SoundEvents.BLOCK_BEACON_POWER_SELECT, at, 1.5f, 0);
            if (destination == null) return false;
            if (at.squaredDistanceTo(destination) > 0.25) {
                var rotation = OriginTargeting.Rotation.facing(at, destination);
                at = at.add(FunctionLaserEffects.forward(rotation.yaw(), rotation.pitch()).multiply(0.5));
            }
            if (at.squaredDistanceTo(destination) <= 0.25) {
                phase = Phase.HOVERING;
                age = 0;
            }
            return true;
        }

        private void hover() {
            if (age == 9) {
                effects.sound(SoundEvents.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, at, 3, 1);
                var burst = at.subtract(0, 1.15, 0);
                particles(ParticleTypes.END_ROD, burst, burst, 50, 0, 0, 0, 0.5);
                particles(ParticleTypes.FIREWORK, burst, burst, 35, 0, 0, 0, 0.85);
                effects.sound(SoundEvents.ENTITY_ALLAY_DEATH, at, 3, 0);
                warning(at, "zb.zombie.origin.title.0", false);
            }
            if (age == 18) {
                effects.sound(SoundEvents.ENTITY_WITHER_SHOOT, at, 2, 0);
                phase = Phase.FALLING;
                age = 0;
            }
        }

        private void fall(List<ServerPlayerEntity> active) {
            for (var line : OriginGeometry.swordFall()) {
                particles(ParticleTypes.END_ROD, at, at.add(0, line[0], 0), 0, line[1], line[2], line[3], 0.3);
            }
            at = at.subtract(0, 2, 0);
            if (MathHelper.floor(at.y * 100) <= 9210) impact(active);
        }

        private void impact(List<ServerPlayerEntity> active) {
            ++strikes;
            phase = Phase.RECOVERY;
            age = 0;
            at = new Vec3d(at.x, FLOOR, at.z);
            shadow.setPosition(PARKED_SHADOW);
            effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 0);
            effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
            effects.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 0);
            var burst = at.add(0, 1.1, 0);
            particles(ParticleTypes.EXPLOSION, at, burst, 10, 0, 0, 0, 10);
            particles(ParticleTypes.EXPLOSION_EMITTER, at, burst, 1, 0, 0, 0, 0);
            particles(ParticleTypes.END_ROD, at, burst, 20, 0, 0, 0, 0.5);
            particles(ParticleTypes.FLASH, at, burst, 1, 0, 0, 0, 0);
            effects.light(at, strikes == 3 ? 7 : 2, true);
            for (var player : active) {
                double range = player.squaredDistanceTo(at);
                if (range > 25) continue;
                int amount = range <= 1.25 * 1.25 ? 1000 : range >= 1.250001 * 1.250001 ? 200 : 0;
                if (amount == 0) continue;
                if (!PlayerPerks.has(player, "no_knockback")) launches.enqueue(player, kick(player.getPos(), at));
                damage.hit(player, amount, cause);
            }
        }
    }

    private static Vec3i kick(Vec3d feet, Vec3d at) {
        float yaw = OriginTargeting.Rotation.facing(feet, at).yaw();
        var axis = FunctionLaserEffects.forward(MathHelper.wrapDegrees(yaw + 180), -16.5f);
        return new Vec3i(MathHelper.floor(axis.x * 40_000), MathHelper.floor(axis.y * 40_000), MathHelper.floor(axis.z * 40_000));
    }
}
