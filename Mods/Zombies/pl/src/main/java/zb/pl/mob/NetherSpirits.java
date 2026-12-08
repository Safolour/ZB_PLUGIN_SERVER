package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.BatEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** Ash and soul effects and the flying skulls released by Annihilate. */
final class NetherSpirits {
    private static final String PART = "zb.pl.nether_spirit";
    private static final String SKULL_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTJiNWVhYmE2N2ZkZWU5OTM5MzQ3ZDQzMGMwNGFhNDZjYzhhMWFhZjdlNDhjZGJlZThkZWM5YzFkMjEyNiJ9fX0=";
    private static final ParticleEffect SKULL_TRAIL = new DustColorTransitionParticleEffect(0x0084ff, 0xffffff, 2);
    private static final Vec3d WHITE_ASH_CENTER = new Vec3d(300.5, 97, 150.5);
    private static final List<Vec3d> DEATH_DIRECTIONS = ImpactRing.directions(25, 2);
    private final ServerWorld world;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;
    private final List<FlyingSkull> skulls = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();
    private boolean firelord;

    NetherSpirits(ServerWorld world, ElementalReactions elements, MapHazardDamage.Router damage) {
        this.world = world;
        this.elements = elements;
        this.damage = damage;
    }

    int tickBody(Vec3d feet, int age, boolean soul) {
        ++age;
        if (!soul) {
            var at = feet.add(0, 1, 0);
            for (var particle : List.of(ParticleTypes.ASH, ParticleTypes.WHITE_ASH)) {
                PlParticles.otherLevels(world, particle, at, 10, firelord ? 5 : -1, 0.5, 1, 0.5, 0.2);
            }
        }
        if (age >= 3) {
            int frame = age - 3;
            boolean broad = frame % 4 == 0;
            boolean fewer = frame % 2 == 0;
            var particle = soul ? (fewer ? ParticleTypes.SOUL : ParticleTypes.SCULK_SOUL) : ParticleTypes.LARGE_SMOKE;
            var direction = ImpactRing.BODY_SPIRAL[frame];
            for (int height = 0; height <= 1; height++) {
                for (int index = 0; index < direction.length; index += 2) {
                    var at = feet.add(0, height, 0);
                    double x = direction[index];
                    double z = direction[index + 1];
                    if (broad && !firelord) PlParticles.mapCue(world, particle, at, 0, x, 1.5, z, 0.1);
                    else PlParticles.otherLevels(world, particle, at, 0, firelord ? chance(0) : fewer ? 0 : -1, x, 1.5, z, 0.1);
                }
            }
        }
        return age == 10 ? 3 : age;
    }

    void hurt(Vec3d at, boolean soul) {
        var particlesAt = at.add(0, 1, 0);
        PlParticles.otherLevels(world, soul ? ParticleTypes.END_ROD : ParticleTypes.LARGE_SMOKE, particlesAt,
                soul ? 3 : 20, firelord ? soul ? 1 : 10 : -1, 0.1);
        if (firelord && soul && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, ParticleTypes.END_ROD, particlesAt, -1, 1, 0.1);
        sound(SoundEvents.BLOCK_FIRE_EXTINGUISH, at, SoundCategory.RECORDS, 1, 2);
        sound(SoundEvents.ENTITY_PLAYER_HURT, at, SoundCategory.RECORDS, 1.5f, 1);
    }

    void death(Vec3d at, boolean soul, List<ServerPlayerEntity> players) {
        for (var player : players) {
            if (!eligible(player) || player.squaredDistanceTo(at) > 9) continue;
            elements.applyToPlayer(player, soul ? FireElement.SPIRIT : FireElement.ASHES, false);
            damage.hit(soul ? MapHazardDamage.Hazard.SOUL_BURST : MapHazardDamage.Hazard.ASHES_BURST, player, soul ? 100 : 60);
        }
        sound(SoundEvents.ENTITY_BLAZE_SHOOT, at, SoundCategory.RECORDS, 1.5f, 0);
        sound(SoundEvents.BLOCK_LAVA_EXTINGUISH, at, SoundCategory.RECORDS, 1.5f, 1);
        sound(SoundEvents.ENTITY_CAT_HISS, at, SoundCategory.RECORDS, 1.5f, 1);
        var center = at.add(0, 1, 0);
        var first = soul ? ParticleTypes.EXPLOSION : ParticleTypes.FLASH;
        var second = soul ? ParticleTypes.FLASH : ParticleTypes.EXPLOSION;
        PlParticles.otherLevels(world, first, center, 1, chance(1), 0);
        PlParticles.otherLevels(world, second, center, 1, chance(1), 0);
        var ring = at.add(0, 0.1, 0);
        PlParticles.otherLevels(world, soul ? ParticleTypes.END_ROD : ParticleTypes.LARGE_SMOKE, ring, 10, firelord ? 5 : -1, 0.2);
        for (var dir : DEATH_DIRECTIONS) {
            PlParticles.otherLevels(world, soul ? ParticleTypes.SCULK_SOUL : ParticleTypes.LARGE_SMOKE,
                    ring, 0, chance(0), dir.x, 0, dir.z, 0.1);
        }
    }

    void annihilate(Vec3d at, List<ServerPlayerEntity> players) {
        for (int i = 0; i < 3; i++) spawnSkull(at);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at.add(0, 1.1, 0), 1, 1, 0);
        for (int pitch = 2; pitch >= 0; pitch--) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, SoundCategory.HOSTILE, 10, pitch);
        PlParticles.otherLevels(world, ParticleTypes.WHITE_ASH, WHITE_ASH_CENTER, 5000, 2500, 7, 3, 10, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 0.3, 0), 100, 50, 0.2);
        for (var player : players) {
            if (!eligible(player) || player.squaredDistanceTo(at) > 10_000) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 0, false, true, true));
            elements.applyToPlayer(player, FireElement.SPIRIT, false);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, player.getPos().add(0, 1, 0), 20, firelord ? 10 : -1, 0.1);
            damage.hit(MapHazardDamage.Hazard.ANNIHILATE_BURST, player, 80);
        }
    }

    private void spawnSkull(Vec3d at) {
        var carrier = Objects.requireNonNull(EntityType.BAT.create(world, SpawnReason.COMMAND));
        carrier.setRoosting(false);
        carrier.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(0.7);
        prepare(carrier, at);
        var rider = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        rider.setBaby(true);
        rider.setAiDisabled(true);
        rider.setCanPickUpLoot(false);
        rider.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(0.23f);
        rider.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        rider.equipStack(EquipmentSlot.HEAD, NetherAppearance.head(SKULL_SKIN));
        rider.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        prepare(rider, at);
        if (!rider.startRiding(carrier, true) || !world.spawnNewEntityAndPassengers(carrier)) {
            discard(rider);
            discard(carrier);
            return;
        }
        skulls.add(new FlyingSkull(carrier, rider, world.getRandom().nextBetween(95, 130)));
    }

    private void prepare(net.minecraft.entity.mob.MobEntity mob, Vec3d at) {
        mob.setPosition(at);
        mob.setSilent(true);
        mob.setPersistent();
        mob.setInvulnerable(true);
        mob.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, true, false, false));
        mob.addCommandTag(PART);
        parts.add(mob);
    }

    void tick(boolean firelordRound) {
        firelord = firelordRound;
        skulls.removeIf(FlyingSkull::tick);
    }

    void clear() {
        skulls.forEach(FlyingSkull::discard);
        skulls.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !parts.contains(entity)) entity.discard();
    }

    private void discard(Entity entity) {
        parts.remove(entity);
        entity.discard();
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private int chance(int count) { return firelord && world.getRandom().nextBoolean() ? count : -1; }

    private void sound(SoundEvent sound, Vec3d at, SoundCategory category, float volume, float pitch) {
        ArenaSound.at(world, at, sound, category, volume, pitch);
    }

    private final class FlyingSkull {
        private final BatEntity carrier;
        private final ZombieEntity rider;
        private int lifetime;

        FlyingSkull(BatEntity carrier, ZombieEntity rider, int lifetime) {
            this.carrier = carrier;
            this.rider = rider;
            this.lifetime = lifetime;
        }

        boolean tick() {
            if (!carrier.isAlive() || !rider.isAlive()) {
                discard();
                return true;
            }
            var at = carrier.getPos();
            var head = at.add(0, 1.65, 0);
            PlParticles.otherLevels(world, SKULL_TRAIL, head, 1, 1, 0);
            if (--lifetime > 0) return false;
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, head, 1, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.CLOUD, head, 10, 5, 0.1);
            sound(SoundEvents.BLOCK_BEACON_POWER_SELECT, at.add(0, 0.55, 0), SoundCategory.HOSTILE, 1, 2);
            discard();
            return true;
        }

        void discard() {
            NetherSpirits.this.discard(rider);
            NetherSpirits.this.discard(carrier);
        }
    }
}
