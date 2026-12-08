package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;
import java.util.function.IntPredicate;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** Charge cues and independent traveling pulses for the two R30 guardian lasers. */
final class GuardianLasers {
    private static final int SAMPLES_PER_TICK = 15;
    private static final Text FIRE = Text.translatable("zb.zombie.guardian.title.fire");
    private static final DustParticleEffect[] CRIMSON_DUST = {
            new DustParticleEffect(0xffff0000, 1), new DustParticleEffect(0xffff7f00, 1), new DustParticleEffect(0xffffff00, 1),
            new DustParticleEffect(0xffffff7f, 1), new DustParticleEffect(0xffffffff, 1)
    };
    private static final double[][][] CRIMSON_TRACE = {
            {{0, 0.096, 0.192, 0.288, 0.384}, {0.5, 0.38, 0.26, 0.14, 0.02}},
            {{0.48, 0.322, 0.164, 0.006, -0.152}, {-0.1, -0.158, -0.216, -0.274, -0.332}},
            {{-0.31, -0.326, -0.342, -0.358, -0.374}, {-0.39, -0.25, -0.11, 0.03, 0.17}},
            {{-0.39, -0.234, -0.078, 0.078, 0.234}, {0.31, 0.31, 0.31, 0.31, 0.31}},
            {{0.39, 0.374, 0.358, 0.342, 0.326}, {0.31, 0.17, 0.03, -0.11, -0.25}},
            {{0.31, 0.152, 0.006, -0.164, -0.322}, {-0.39, -0.332, -0.274, -0.216, -0.158}}
    };
    private static final double[][] WARPED_TRACE = {
            {0, -0.4, -0.15, -0.37}, {-0.28, -0.28, -0.37, -0.15}, {-0.4, 0, -0.37, 0.15},
            {-0.28, 0.28, -0.15, 0.37}, {0, 0.4, 0.15, 0.37}, {0.28, 0.28, 0.37, 0.15}
    };
    private static final List<BlockPos> WALL_PROBES = List.of(new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0),
            new BlockPos(0, 1, 0), new BlockPos(0, -1, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1));
    private final ServerWorld world;
    private final GuardianTerrain terrain;
    private final GuardianPulseVisuals visuals;
    private final ObjIntConsumer<ServerPlayerEntity> warpedDamage;
    private final List<Pulse> pulses = new ArrayList<>();

    GuardianLasers(ServerWorld world, GuardianTerrain terrain, GuardianPulseVisuals visuals, ObjIntConsumer<ServerPlayerEntity> warpedDamage) {
        this.world = world;
        this.terrain = terrain;
        this.visuals = visuals;
        this.warpedDamage = warpedDamage;
    }

    Charge start(GuardianEntity caster, boolean warped, boolean finalPhase) {
        GuardianPulseVisuals.glow(caster, warped ? "zombie.warpedguardian" : "zombie.crimsonguardian",
                warped ? Formatting.DARK_AQUA : Formatting.DARK_RED);
        var subtitle = Text.translatable("zb.zombie.guardian.laser.title." + (warped ? 1 : 0));
        var message = Text.translatable("zb.zombie.guardian.laser.tellraw." + (warped ? 1 : 0));
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
            MatchNotices.resetTitle(player);
            MatchNotices.refreshTitle(player, FIRE, 0, 30, 0);
            player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
            player.sendMessage(message, false);
        }
        return new Charge(caster, warped, finalPhase);
    }

    void launch(GuardianEntity caster, boolean warped, Vec3d origin, GuardianAim aim, boolean finalPhase) {
        pulses.add(new Pulse(caster, warped, origin, aim, finalPhase));
    }

    void tick(List<ServerPlayerEntity> players) { pulses.removeIf(pulse -> pulse.tick(players)); }

    void clear() { pulses.clear(); }

    static boolean fires(int tick, boolean finalPhase) {
        return tick >= 70 && tick <= 170 && tick % (finalPhase ? 10 : 5) == 0;
    }

    static int nextCurve(int curve) {
        curve += 23;
        if (curve >= 5250) curve -= 6;
        if (curve >= 5500) curve -= 5;
        if (curve >= 5625) curve -= 4;
        if (curve >= 5750) curve -= 3;
        if (curve >= 6000) curve -= 2;
        if (curve >= 6125) curve--;
        if (curve >= 6500) curve--;
        return curve;
    }

    final class Charge {
        private final GuardianEntity caster;
        private final boolean warped, finalPhase;
        private float yaw;
        private int tick;

        Charge(GuardianEntity caster, boolean warped, boolean finalPhase) {
            this.caster = caster;
            this.warped = warped;
            this.finalPhase = finalPhase;
            yaw = caster.getYaw();
        }

        void tick(ServerPlayerEntity target) {
            ++tick;
            var at = caster.getPos();
            float previousHeading = yaw;
            // The tail sweep shows the previous heading and emits from the guardian's incoming rotation.
            var aim = new GuardianAim(finalPhase ? caster.getYaw() : MathHelper.floor(previousHeading), 0);
            var muzzle = at.add(aim.offset(0, 1, 2));
            if (tick == 70) caster.setGlowing(false);
            if (tick == 20 || tick == 25 || tick == 30 || tick == 40) {
                visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, at, 10, tick == 30 ? 1.5f : tick == 40 ? 2 : 1);
            }
            if (tick == 20 || tick == 30) visuals.particle(ParticleTypes.SONIC_BOOM, muzzle, 1, 0, 0);
            if (tick == 30 || tick == 40) visuals.particle(ParticleTypes.GUST, muzzle, 1, 0, 0);
            if (tick >= 60 && tick <= 170 && tick % 5 == 0) {
                if (tick < 170 && tick % 10 == 0) visuals.particle(ParticleTypes.EXPLOSION, muzzle, 1, 0, 0);
                visuals.particle(ParticleTypes.FLASH, muzzle, 1, 0, 0);
            }
            if (tick >= 60 && tick <= 160 && tick % 10 == 0) visuals.sound(SoundEvents.BLOCK_BEACON_AMBIENT, at, 10, 2);
            switch (tick) {
                case 50 -> visuals.sound(SoundEvents.BLOCK_BEACON_ACTIVATE, at, 10, 1);
                case 60 -> visuals.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 10, 0);
                case 70 -> visuals.sound(SoundEvents.ENTITY_WITHER_SPAWN, at, 10, 0);
                case 170 -> visuals.sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, at, 10, 1);
                default -> { }
            }
            if (fires(tick, finalPhase)) {
                var origin = at.add(0, 1.25, 0);
                var heading = finalPhase ? GuardianAim.toward(origin, origin.add(aim.offset(0, 0, 1))) : aim;
                launch(caster, warped, origin, heading, finalPhase);
            }
            if (tick == 8 || tick == 18 || tick == 28 || tick == 38 || tick == 40 || (warped || finalPhase) && (tick == 50 || tick == 60)) {
                yaw = GuardianAim.toward(at, target.getPos()).yaw();
            }
            if (finalPhase) {
                if (tick >= 160) tick = 70;
                if (tick >= 70) yaw = (yaw + (warped ? -1 : 0.2f)) % 360;
            }
            float visible = MathHelper.floor(finalPhase ? previousHeading : yaw) % 360;
            caster.setYaw(visible);
            caster.setBodyYaw(visible);
            caster.setHeadYaw(visible);
            caster.setPitch(0);
        }
    }

    private final class Pulse {
        private final GuardianEntity caster;
        private final boolean warped, finalPhase;
        private Vec3d position;
        private GuardianAim aim;
        private int age, traceStep;
        private int reflections = 2, curve = 1000;

        Pulse(GuardianEntity caster, boolean warped, Vec3d position, GuardianAim aim, boolean finalPhase) {
            this.caster = caster;
            this.warped = warped;
            this.finalPhase = finalPhase;
            this.position = position;
            this.aim = aim;
        }

        boolean tick(List<ServerPlayerEntity> players) {
            ++age;
            boolean blocked = false;
            for (int step = 0; step < SAMPLES_PER_TICK; step++) {
                var frame = aim;
                trail(frame);
                terrain.queuePlatformBreak(position, 2);
                hitPlayers(players);
                if (warped) {
                    curve = nextCurve(curve);
                    if (step < SAMPLES_PER_TICK - 1) {
                        int remaining = 7750 - curve;
                        aim = new GuardianAim((frame.yaw() + (float) (remaining * remaining * 0.000001)) % 360, frame.pitch());
                        frame = aim;
                    }
                } else {
                    // The final-stage entry bypasses reflection before the ordinary recursive samples.
                    if (reflections > 0 && (!finalPhase || step > 0)) reflect(frame);
                    if (reflections <= 0 && !passable(position)) blocked = true;
                }
                if (step < SAMPLES_PER_TICK - 1) position = position.add(frame.offset(0, 0, 1));
            }
            return blocked || age >= (warped ? 30 : 25);
        }

        private void hitPlayers(List<ServerPlayerEntity> players) {
            double radiusSquared = warped ? 2.25 : 1;
            for (var player : players) {
                if (player.squaredDistanceTo(position) > radiusSquared) continue;
                visuals.particle(warped ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, player.getPos().add(0, 1, 0), 1, 0, 0.1);
                if (warped) warpedDamage.accept(player, 100);
                else if (caster != null && caster.isAlive()) player.damage(world, world.getDamageSources().mobAttack(caster), 20);
            }
        }

        private void reflect(GuardianAim frame) {
            var forward = frame.offset(0, 0, 1);
            var ahead = position.add(forward);
            aim = reflected(aim, axis -> {
                var offset = WALL_PROBES.get(axis);
                var probe = ahead.add(offset.getX(), offset.getY(), offset.getZ());
                if (passable(probe)) return false;
                reflections = Math.max(0, reflections - 1);
                var impact = probe.subtract(forward);
                visuals.particle(ParticleTypes.FLASH, impact, 1, 0, 0);
                visuals.particle(ParticleTypes.EXPLOSION, impact, 1, 0, 0);
                return true;
            });
        }

        private boolean passable(Vec3d at) { return GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at))); }

        private void trail(GuardianAim frame) {
            if (warped) {
                if (age >= 2) {
                    droplet(ParticleTypes.DRIPPING_WATER, position, 0.02, false);
                    droplet(ParticleTypes.DRIPPING_WATER, position.add(frame.offset(0, 0, -0.5)), 0.02, true);
                }
            } else {
                var ahead = position.add(frame.offset(0, 0, 0.5));
                droplet(ParticleTypes.FLAME, position, 0.05, false);
                droplet(ParticleTypes.DRIPPING_LAVA, position, 0.05, true);
                visuals.particle(ParticleTypes.FLAME, ahead, 1, 0.05, 0);
                visuals.particle(ParticleTypes.DRIPPING_LAVA, ahead, 1, 0.05, 0);
            }
            int index = traceStep++ % 7;
            if (index == 6) return;
            if (!warped) {
                var points = CRIMSON_TRACE[index];
                for (int i = 0; i < CRIMSON_DUST.length; i++) {
                    var point = position.add(frame.offset(points[0][i], points[1][i], i * 0.1));
                    visuals.particle(CRIMSON_DUST[i], point, 1, 0, 0);
                }
            } else if (age >= 10) {
                var points = WARPED_TRACE[index];
                visuals.particle(ParticleTypes.GLOW, position.add(frame.offset(points[0], points[1], 0)), 1, 0, 0);
                visuals.particle(ParticleTypes.GLOW, position.add(frame.offset(points[2], points[3], 0.25)), 1, 0, 0);
            }
        }
    }

    private void droplet(ParticleEffect particle, Vec3d at, double spread, boolean everyLevel) {
        if (everyLevel) PlParticles.mapCue(world, particle, at, 1, spread, spread, spread, 0);
        else PlParticles.otherLevels(world, particle, at, 1, 1, spread, spread, spread, 0);
    }

    static GuardianAim reflected(GuardianAim aim, IntPredicate blocked) {
        float yaw = aim.yaw(), pitch = aim.pitch();
        for (int index = 0; index < WALL_PROBES.size(); index++) {
            if (!blocked.test(index)) continue;
            if (index < 2) yaw = MathHelper.floor(-yaw);
            else if (index < 4) pitch = MathHelper.floor(-pitch);
            else {
                int inverted = MathHelper.floor(-yaw * 10_000.0);
                yaw = (float) ((inverted + (inverted >= 0 ? -1_800_000 : 1_800_000)) * 0.0001);
            }
        }
        return new GuardianAim(yaw, pitch);
    }
}
