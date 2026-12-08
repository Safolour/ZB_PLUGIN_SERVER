package zb.pl.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The Crimson and Warped archers and guardian zombies share targeting, but own distinct ranged attacks. */
final class NetherRangedAttacks {
    private static final DustColorTransitionParticleEffect RED_TRAIL = new DustColorTransitionParticleEffect(0xffcc0000, 0xffffff7f, 1);
    private static final DustColorTransitionParticleEffect BLUE_TRAIL = new DustColorTransitionParticleEffect(0xff4cb2b2, 0xff0000ff, 1);
    private static final List<DustParticleEffect> RED_BEAM = List.of(
            new DustParticleEffect(0xffff0000, 1), new DustParticleEffect(0xffff7f00, 1), new DustParticleEffect(0xffffff00, 1),
            new DustParticleEffect(0xffffff7f, 1), new DustParticleEffect(0xffffffff, 1));
    // Each row traces one authored section of the beam's spiral, in the cast's local plane.
    private static final double[][] RED_SPIRAL = {
            {0, 0.5, 0.096, 0.38, 0.192, 0.26, 0.288, 0.14, 0.384, 0.02},
            {0.48, -0.1, 0.322, -0.158, 0.164, -0.216, 0.006, -0.274, -0.152, -0.332},
            {-0.31, -0.39, -0.326, -0.25, -0.342, -0.11, -0.358, 0.03, -0.374, 0.17},
            {-0.39, 0.31, -0.234, 0.31, -0.078, 0.31, 0.078, 0.31, 0.234, 0.31},
            {0.39, 0.31, 0.374, 0.17, 0.358, 0.03, 0.342, -0.11, 0.326, -0.25},
            {0.31, -0.39, 0.152, -0.332, 0.006, -0.274, -0.164, -0.216, -0.322, -0.158},
            {-0.48, -0.1, -0.384, 0.02, -0.288, 0.14, -0.192, 0.26, -0.096, 0.38}
    };
    private static final double[][] BLUE_SPIRAL = {
            {0, -0.4, -0.15, -0.37}, {-0.28, -0.28, -0.37, -0.15}, {-0.4, 0, -0.37, 0.15},
            {-0.28, 0.28, -0.15, 0.37}, {0, 0.4, 0.15, 0.37}, {0.28, 0.28, 0.37, 0.15},
            {0.4, 0, 0.37, -0.15}, {0.28, -0.28, 0.15, -0.37}
    };

    private final ServerWorld world;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;
    private final BiPredicate<Vec3d, Integer> shelter;
    private final BiPredicate<MobEntity, NetherSpec.Kind> isKind;
    private final List<Flight> flights = new ArrayList<>();
    private boolean firelord;

    NetherRangedAttacks(ServerWorld world, ElementalReactions elements, MapHazardDamage.Router damage,
                        BiPredicate<Vec3d, Integer> shelter, BiPredicate<MobEntity, NetherSpec.Kind> isKind) {
        this.world = world;
        this.elements = elements;
        this.damage = damage;
        this.shelter = shelter;
        this.isKind = isKind;
    }

    int tickCaster(MobEntity mob, NetherSpec.Kind kind, int timer, List<ServerPlayerEntity> players) {
        var attack = switch (kind) {
            case SKELETON -> Attack.FIRE_ARCHER;
            case STRAY -> Attack.WARPED_ARCHER;
            case GUARD -> Attack.CRIMSON_GUARD;
            case WARPED_GUARD -> Attack.WARPED_GUARD;
            default -> throw new IllegalArgumentException("No ranged attack for " + kind);
        };
        int jitter = world.getRandom().nextInt(6);
        ++timer;
        if (attack.guardian) {
            if (jitter == 0) timer += 3;
            int threshold = attack.warped ? 100 : 120;
            if (timer >= threshold - 20 && timer <= threshold - 16) pauseMovement(mob);
            if (timer <= threshold) return timer;
        } else if (attack.warped) {
            if (timer <= 50 && jitter <= 1) timer += 3;
            if (timer > 106) return 0;
            if (timer != 96 && timer != 106) return timer;
        } else {
            if (jitter <= 1) timer += 3;
            if (timer <= 60) return timer;
            timer = 0;
        }
        if (!(mob.getTarget() instanceof ServerPlayerEntity target) || !eligible(target) || !players.contains(target)) return timer;
        if (!attack.guardian) {
            double distance = target.squaredDistanceTo(mob);
            if (distance > 400) return timer;
            if (distance <= 100) pauseMovement(mob);
        }
        cast(attack, mob.getPos(), target.getPos());
        return attack.guardian ? 0 : timer;
    }

    private static void pauseMovement(MobEntity mob) {
        mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false, false));
    }

    private void cast(Attack attack, Vec3d feet, Vec3d targetFeet) {
        var muzzle = feet.add(0, attack.guardian ? 1.8 : 1.5, 0);
        if (attack.guardian) {
            particle(ParticleTypes.FLASH, muzzle, 1, -1, chance(1), 0, 0);
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, feet, 2, 2);
        }
        var flame = attack.warped ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
        particle(flame, muzzle, 5, -1, 2, 0, 0.1);
        if (firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, flame, muzzle, -1, 1, 0.1);
        if (attack.guardian) sound(SoundEvents.ENTITY_GUARDIAN_ATTACK, feet, 1, 1);
        else sound(SoundEvents.ENTITY_ALLAY_HURT, feet, 1.5f, 2);
        flights.add(new Flight(attack, muzzle, Aim.between(feet, targetFeet)));
    }

    void tick(List<ServerPlayerEntity> players, boolean firelordRound) {
        firelord = firelordRound;
        flights.removeIf(flight -> flight.tick(players));
    }

    void clear() { flights.clear(); }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void hurt(ServerPlayerEntity player, Attack attack) {
        if (!attack.warped) elements.ignite(player, firelord);
        elements.applyToPlayer(player, attack.element(), false);
        damage.hit(attack.hazard, player, attack.tenths);
    }

    private int chance(int count) { return firelord && world.getRandom().nextBoolean() ? count : -1; }

    private void particle(ParticleEffect effect, Vec3d at, int all, int normalFewer, int firelordFewer, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, all, firelord ? firelordFewer : normalFewer, spread, spread, spread, speed);
    }

    private void detection(Attack attack, Vec3d at, boolean first) {
        var effect = attack.warped ? ParticleTypes.TRIAL_SPAWNER_DETECTION_OMINOUS : ParticleTypes.TRIAL_SPAWNER_DETECTION;
        if (attack.warped && first && !firelord) {
            world.spawnParticles(effect, true, false, at.x, at.y, at.z, 3, 0, 0, 0, 0);
            return;
        }
        particle(effect, at, 3, -1, 1, 0, 0);
        if (firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, effect, at, -1, 1, 0);
    }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Flight {
        final Attack attack;
        final Aim aim;
        Vec3d at;
        int age;

        Flight(Attack attack, Vec3d at, Aim aim) {
            this.attack = attack;
            this.at = at;
            this.aim = aim;
        }

        boolean tick(List<ServerPlayerEntity> players) {
            ++age;
            return attack.guardian ? ray(players) : bolt(players);
        }

        private boolean bolt(List<ServerPlayerEntity> players) {
            var before = at;
            var stride = aim.forward.multiply(0.5);
            for (int sample = 0; sample < 3; sample++) {
                if (firelord && shelter.test(at.add(0, -1.5, 0), attack.tenths)) return true;
                at = at.add(stride);
                var contact = at.add(0, -1.5, 0);
                if (firelord && shelter.test(contact, attack.tenths)) return true;
                playerContacts(players, contact, 0.8);
            }
            // The visible trail and sound use the tick's starting point while contacts advance ahead of it.
            var trail = attack.warped ? BLUE_TRAIL : RED_TRAIL;
            for (int sample = 0; sample < 3; sample++) {
                particle(trail, aim.offset(before, 0, 0, sample * -0.5), 1, sample == 0 ? 1 : -1, chance(1), 0, 0);
            }
            sound(SoundEvents.ENTITY_BLAZE_SHOOT, before, 0.1f, 1);
            return age >= 20;
        }

        private boolean ray(List<ServerPlayerEntity> players) {
            if (attack.warped) {
                for (int pitch = 0; pitch <= 2; pitch++) sound(SoundEvents.BLOCK_AMETHYST_BLOCK_STEP, at, 1, pitch);
            } else {
                sound(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, at, 1, 2);
            }
            detection(attack, at, true);
            int length = attack.warped ? BLUE_SPIRAL.length : RED_SPIRAL.length;
            for (int sample = 0; sample < length; sample++) {
                var contact = aim.offset(at, 0, -1, sample);
                playerContacts(players, contact, 0.99);
                elements.markMobsMatching(contact, 0.99, attack.element(), mob -> !isKind.test(mob, attack.kind));
            }
            for (int half = 0; half < 2; half++) {
                if (half == 1) detection(attack, at, false);
                for (int step = 0; step < length; step++) {
                    if (attack.warped) blueBeam(step);
                    else redBeam(step);
                }
            }
            return age >= 5;
        }

        private void playerContacts(List<ServerPlayerEntity> players, Vec3d contact, double radius) {
            for (var player : players) {
                if (eligible(player) && player.squaredDistanceTo(contact) <= radius * radius) hurt(player, attack);
            }
        }

        private void redBeam(int step) {
            particle(ParticleTypes.DRIPPING_LAVA, at, 1, 1, chance(1), 0, 0);
            particle(ParticleTypes.DRIPPING_LAVA, aim.offset(at, 0, 0, 0.25), 1, -1, chance(1), 0, 0);
            at = aim.offset(at, 0, 0, 0.5);
            var spiral = RED_SPIRAL[step];
            for (int point = 0; point < RED_BEAM.size(); point++) {
                var position = aim.offset(at, spiral[2 * point], spiral[2 * point + 1], point * 0.1);
                particle(RED_BEAM.get(point), position, 1, -1, chance(1), 0, 0);
            }
        }

        private void blueBeam(int step) {
            particle(ParticleTypes.DRIPPING_WATER, aim.offset(at, 0, 0, 0.9), 2, -1, 1, 0.05, 0);
            particle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, aim.offset(at, 0, 0, 0.125), 2, 2, 1, 0.05, 0);
            particle(ParticleTypes.DRIPPING_WATER, aim.offset(at, 0, 0, 0.25), 2, -1, 1, 0.05, 0);
            particle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, aim.offset(at, 0, 0, 0.375), 2, -1, 1, 0.05, 0);
            at = aim.offset(at, 0, 0, 0.5);
            var spiral = BLUE_SPIRAL[step];
            particle(ParticleTypes.GLOW, aim.offset(at, spiral[0], spiral[1], 0), 1, -1, chance(1), 0, 0);
            particle(ParticleTypes.GLOW, aim.offset(at, spiral[2], spiral[3], 0.25), 1, -1, chance(1), 0, 0);
        }
    }

    private enum Attack {
        FIRE_ARCHER(NetherSpec.Kind.SKELETON, false, false, 40, MapHazardDamage.Hazard.FIRE_ARCHER),
        WARPED_ARCHER(NetherSpec.Kind.STRAY, true, false, 30, MapHazardDamage.Hazard.WARPED_ARCHER),
        CRIMSON_GUARD(NetherSpec.Kind.GUARD, false, true, 40, MapHazardDamage.Hazard.CRIMSON_GUARD_ZOMBIE),
        WARPED_GUARD(NetherSpec.Kind.WARPED_GUARD, true, true, 60, MapHazardDamage.Hazard.WARPED_GUARD_ZOMBIE);

        final NetherSpec.Kind kind;
        final boolean warped, guardian;
        final int tenths;
        final MapHazardDamage.Hazard hazard;

        Attack(NetherSpec.Kind kind, boolean warped, boolean guardian, int tenths, MapHazardDamage.Hazard hazard) {
            this.kind = kind;
            this.warped = warped;
            this.guardian = guardian;
            this.tenths = tenths;
            this.hazard = hazard;
        }

        FireElement element() { return warped ? FireElement.WARPED : FireElement.CRIMSON; }
    }

    private record Aim(Vec3d forward, Vec3d up, Vec3d left) {
        static Aim between(Vec3d origin, Vec3d target) {
            var delta = target.subtract(origin);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            var forward = FunctionLaserEffects.forward(yaw, pitch);
            var up = FunctionLaserEffects.forward(yaw, pitch - 90);
            return new Aim(forward, up, forward.crossProduct(up).negate());
        }

        Vec3d offset(Vec3d origin, double x, double y, double z) {
            return origin.add(forward.multiply(z).add(up.multiply(y)).add(left.multiply(x)));
        }
    }
}
