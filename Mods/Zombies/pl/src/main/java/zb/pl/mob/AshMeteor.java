package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.ObjIntConsumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** The walking meteor caster and the magma blocks it fires from above. */
final class AshMeteor {
    private static final String NAVIGATION = "zb.pl.meteor_navigation";
    private static final int WINDUP = 200;
    private final ServerWorld world;
    private final NetherProjectiles displays;
    private final ElementalReactions elements;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Set<ZombieEntity> navigation = new HashSet<>();
    private final List<Comet> comets = new ArrayList<>();
    private final PlayerMotion.Launches launches = new PlayerMotion.Launches();
    private boolean firelord;

    AshMeteor(ServerWorld world, NetherProjectiles displays, ElementalReactions elements,
              ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.displays = displays;
        this.elements = elements;
        this.damage = damage;
    }

    Caster create(MobEntity hull) {
        var navigator = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        navigator.setPosition(hull.getPos());
        navigator.setSilent(true);
        navigator.setPersistent();
        navigator.setCanPickUpLoot(false);
        navigator.setInvulnerable(true);
        navigator.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, false, false, false));
        for (var attribute : List.of(EntityAttributes.BURNING_TIME, EntityAttributes.ATTACK_DAMAGE, EntityAttributes.KNOCKBACK_RESISTANCE)) {
            navigator.getAttributeInstance(attribute).setBaseValue(0);
        }
        navigator.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.2);
        navigator.getAttributeInstance(EntityAttributes.SAFE_FALL_DISTANCE).setBaseValue(10);
        navigator.addCommandTag(NAVIGATION);
        navigation.add(navigator);
        if (!world.spawnEntity(navigator)) {
            navigation.remove(navigator);
            throw new IllegalStateException("Could not create meteor navigation");
        }
        return new Caster(navigator, hull);
    }

    void tickCaster(Caster caster, List<ServerPlayerEntity> players) {
        var navigator = caster.navigator;
        var body = caster.hull;
        var feet = navigator.getPos();
        body.refreshPositionAndAngles(feet.x, feet.y, feet.z, navigator.getYaw(), navigator.getPitch());
        body.setHeadYaw(navigator.getHeadYaw());
        body.setBodyYaw(navigator.getBodyYaw());
        ServerPlayerEntity target = navigator.getTarget() instanceof ServerPlayerEntity player && players.contains(player)
                && eligible(player) ? player : null;
        if (target != null) {
            double distance = target.squaredDistanceTo(feet);
            if (distance <= 100) navigator.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false, false));
            if (distance <= 400) ++caster.charge;
        }
        if (caster.charge <= 150 && world.getRandom().nextInt(6) == 0) caster.charge += 3;
        if (caster.charge <= WINDUP || target == null) return;
        caster.charge = 0;
        cast(feet, target.getPos());
    }

    void cast(Vec3d feet, Vec3d target) {
        var cue = feet.add(0, 2, 0);
        particle(ParticleTypes.WITCH, cue, 10, 5, 0, 0.1);
        sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, feet, 2, 0);
        particle(ParticleTypes.FLASH, cue, 1, chance(1), 0, 0);
        particle(ParticleTypes.EXPLOSION, cue, 1, chance(1), 0, 0);
        var start = feet.add(0, 17, 0);
        var model = displays.display(Blocks.MAGMA_BLOCK, start, 1.5f, 1.5f, 1.5f);
        ((DisplayTransform) model).zb$transform(new AffineTransformation(new Vector3f(0.25f, 0, -1),
                new Quaternionf(new AxisAngle4f(45, 1, 0, 0)), new Vector3f(1.5f),
                new Quaternionf(new AxisAngle4f(45, 0, 0, 1))));
        comets.add(new Comet(model, start, face(start, target)));
    }

    void tickComets(List<ServerPlayerEntity> active, boolean firelordRound) {
        firelord = firelordRound;
        launches.tick();
        comets.removeIf(comet -> comet.tick(active));
    }

    void removeCaster(Caster caster) {
        navigation.remove(caster.navigator);
        caster.navigator.discard();
    }

    void clear() {
        navigation.forEach(Entity::discard);
        navigation.clear();
        comets.forEach(comet -> displays.remove(comet.model));
        comets.clear();
        launches.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(NAVIGATION) && !navigation.contains(entity)) entity.discard();
    }

    private void explode(Vec3d sample, Vec3d center, List<ServerPlayerEntity> active) {
        var targets = active.stream().filter(player -> eligible(player) && player.squaredDistanceTo(sample) <= 9).toList();
        for (var player : targets) {
            var feet = player.getPos();
            launches.enqueue(player, new Vec3i(horizontalImpulse(feet.x, center.x), 4000, horizontalImpulse(feet.z, center.z)));
        }
        for (var player : targets) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1, false, false, false));
            elements.applyToPlayer(player, FireElement.CRIMSON, false);
            damage.accept(player, 80);
        }
        if (!firelord) PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, sample, -1, 1, 0);
        particle(ParticleTypes.EXPLOSION_EMITTER, sample, 1, chance(1), 0, 0);
        particle(ParticleTypes.FLASH, sample, 1, chance(1), 0, 0);
        particle(ParticleTypes.LARGE_SMOKE, sample, 30, 15, 0, 0.2);
        particle(ParticleTypes.LAVA, sample, 10, 5, 0.5, 0);
        particle(ParticleTypes.FLAME, sample, 30, 15, 0, 0.2);
        for (var direction : ImpactRing.DIRECTIONS) {
            PlParticles.otherLevels(world, ParticleTypes.FLAME, sample, 0, firelord ? chance(0) : -1, direction.x, 0, direction.z, 0.1);
        }
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, sample, 1.5f, 0);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, sample, 1.5f, 1);
    }

    private static int horizontalImpulse(double player, double center) {
        int delta = MathHelper.floor(player * 3000) - MathHelper.floor(center * 3000);
        return (delta > 0 ? 9000 : -9000) - delta;
    }

    private static Vec3d face(Vec3d from, Vec3d target) {
        var delta = target.subtract(from);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        return FunctionLaserEffects.forward(yaw, pitch);
    }

    private int chance(int count) { return firelord && world.getRandom().nextBoolean() ? count : -1; }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void particle(ParticleEffect type, Vec3d at, int all, int fewer, double spread, double speed) {
        PlParticles.otherLevels(world, type, at, all, firelord ? fewer : -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    static final class Caster {
        final ZombieEntity navigator;
        final MobEntity hull;
        int charge;

        Caster(ZombieEntity navigator, MobEntity hull) {
            this.navigator = navigator;
            this.hull = hull;
        }
    }

    private final class Comet {
        final BlockDisplayEntity model;
        final Vec3d stride;
        Vec3d at;
        int age;

        Comet(BlockDisplayEntity model, Vec3d at, Vec3d stride) {
            this.model = model;
            this.at = at;
            this.stride = stride;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            var sample = at;
            particle(ParticleTypes.FLAME, sample, 2, 1, 0, 0.1);
            particle(ParticleTypes.LARGE_SMOKE, sample, 2, 1, 0, 0.1);
            at = at.add(stride);
            model.setPosition(sample);
            ++age;
            if (age >= 5 && !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(sample.subtract(0, 1, 0))))) {
                explode(sample, at, active);
            } else if (age <= 100) return false;
            displays.remove(model);
            return true;
        }
    }
}
