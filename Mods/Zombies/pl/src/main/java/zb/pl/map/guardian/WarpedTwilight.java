package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** Sweeping twilight beams along the perimeter of the R30 lava sea. */
final class WarpedTwilight {
    private static final List<Route> ROUTES = List.of(
            new Route(290, 131, -95, false), new Route(290, 131, 10, true),
            new Route(311, 131, -10, false), new Route(311, 131, 95, true),
            new Route(290, 171, 170, false), new Route(290, 171, -85, true),
            new Route(310, 171, 85, false), new Route(310, 171, -170, true));
    private static final Text NAME = Text.translatable("zb.zombie.name.twilight").formatted(Formatting.AQUA);
    private static final Text WARNING = Text.translatable("zb.zombie.guardian.twilight.tellraw.0");
    private static final int LAST_AGE = 400, BEAM_STEPS = 41;
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Consumer<Entity> spawn, remove;
    private final List<Sweep> sweeps = new ArrayList<>();

    WarpedTwilight(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.damage = damage;
        this.spawn = spawn;
        this.remove = remove;
    }

    void battle(int phase) {
        switch (phase) {
            case 1, 3 -> waves(2, 87.7);
            case 2 -> waves(1, 83.7);
            default -> { }
        }
    }

    void recession() { waves(3, 83.7); }

    void transition(int phase, int tick) {
        var cue = transitionCue(phase, tick);
        if (cue != null) waves(cue.count(), cue.height());
    }

    static Cue transitionCue(int phase, int tick) {
        // The later schedule of the same function replaced its earlier timer.
        if (phase == 2) return switch (tick) {
            case 180, 420 -> new Cue(2, 85.7);
            case 778, 1018 -> new Cue(2, 87.7);
            default -> null;
        };
        if (phase == 3) return switch (tick) {
            case 160, 360 -> new Cue(3, 89.7);
            case 738, 938 -> new Cue(3, 91.7);
            default -> null;
        };
        return null;
    }

    void tick(List<ServerPlayerEntity> active) {
        sweeps.removeIf(sweep -> {
            if (!sweep.tick(active)) return false;
            remove.accept(sweep.body);
            return true;
        });
    }

    void clear() {
        sweeps.forEach(sweep -> remove.accept(sweep.body));
        sweeps.clear();
    }

    private void waves(int count, double height) {
        var random = world.getRandom();
        for (int i = 0; i < count; i++) spawn(ROUTES.get(random.nextInt(ROUTES.size())), height);
        for (var spectator : world.getPlayers()) {
            spectator.sendMessage(WARNING, false);
            spectator.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    private void spawn(Route route, double height) {
        var at = route.origin(height);
        var elder = Objects.requireNonNull(EntityType.ELDER_GUARDIAN.create(world, SpawnReason.COMMAND));
        elder.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        elder.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(0.4);
        elder.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        ActorVisibility.setCombatName(elder, NAME);
        elder.setAiDisabled(true);
        elder.setInvulnerable(true);
        elder.setNoGravity(true);
        elder.setSilent(true);
        elder.setPersistent();
        elder.noClip = true;
        spawn.accept(elder);
        sweeps.add(new Sweep(elder, route, at));
        full(ParticleTypes.FLASH, at.add(0, 0.5, 0), 1, 0, 0);
        full(ParticleTypes.EXPLOSION, at.add(0, 0.5, 0), 1, 0, 0);
        full(ParticleTypes.END_ROD, at.add(0, 0.5, 0), 10, 0, 0.05);
    }

    private void beam(Vec3d muzzle, Vec3d forward, List<ServerPlayerEntity> active) {
        full(ParticleTypes.END_ROD, muzzle, 5, 0, 0.05);
        full(ParticleTypes.EXPLOSION, muzzle, 1, 0, 0);
        var half = forward.multiply(0.5);
        var sample = muzzle;
        for (int i = 0; i < BEAM_STEPS; i++) {
            PlParticles.otherLevels(world, ParticleTypes.SCRAPE, sample, 1, 1, 0);
            full(ParticleTypes.SCRAPE, sample.subtract(half), 1, 0, 0);
            strike(sample, active);
            strike(sample.add(half), active);
            if (!passable(sample)) break;
            sample = sample.add(forward);
        }
    }

    private void strike(Vec3d sample, List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (player.squaredDistanceTo(sample) > 0.25) continue;
            full(ParticleTypes.SOUL_FIRE_FLAME, player.getPos(), 1, 0, 0.05);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
            damage.accept(player, 130);
        }
    }

    private boolean passable(Vec3d position) { return GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(position))); }

    private void full(ParticleEffect particle, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, particle, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent kind, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, kind, SoundCategory.RECORDS, volume, pitch);
    }

    static boolean beamsAt(int age) { return age > 30 && age % 10 == 0 && age % 3 != 0; }

    record Cue(int count, double height) { }

    record Route(int x, int z, int yaw, boolean left) {
        Vec3d origin(double height) { return new Vec3d(x + 0.5, height, z + 0.5); }
        Vec3d forward() {
            float angle = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
            return new Vec3d(MathHelper.cos(angle), 0, MathHelper.sin(angle));
        }
        Vec3d drift() { return forward().crossProduct(new Vec3d(0, 1, 0)).multiply(left ? -0.1 : 0.1); }
    }

    private final class Sweep {
        private final ElderGuardianEntity body;
        private final Vec3d forward, drift;
        private Vec3d position;
        private int age;

        Sweep(ElderGuardianEntity body, Route route, Vec3d position) {
            this.body = body;
            this.forward = route.forward();
            this.drift = route.drift();
            this.position = position;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (!body.isAlive()) return true;
            Vec3d at = position;
            ++age;
            full(ParticleTypes.SCRAPE, at.add(0, 0.5, 0), 1, 0.2, 0.9);
            if (age == 2 || age == 12 || age == 22) sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), at, 1.5f, 2);
            if (age % 10 == 0) sound(SoundEvents.ENTITY_ELDER_GUARDIAN_AMBIENT, at, 1, 1);
            if (beamsAt(age)) beam(at.add(forward).add(0, 0.5, 0), forward, active);
            if (age > 35) {
                position = at.add(drift);
                body.setPosition(position);
            }
            return age == LAST_AGE || age > 150 && !passable(at.add(0, 2, 0));
        }
    }
}
