package zb.pl.mob;

import zb.pl.presentation.ActorVisibility;
import zb.pl.mob.CombatArmor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** Elude and Avert's shovels follow item physics and are deflected by gunfire. */
final class CreationShovels {
    private static final String PART = "zb.pl.creation_shovel";
    private static final DustParticleEffect RED = new DustParticleEffect(0xffff0000, 1);
    private static final ParticleEffect STONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
    private static final ParticleEffect REDSTONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
    private final ServerWorld world;
    private final GunModule guns;
    private final MapHazardDamage.Router damage;
    private final List<Shovel> shovels = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();

    CreationShovels(ServerWorld world, GunModule guns, MapHazardDamage.Router damage) {
        this.world = world;
        this.guns = guns;
        this.damage = damage;
    }

    boolean launch(Vec3d feet, Vec3d from, ServerPlayerEntity target, List<ServerPlayerEntity> active, boolean diamond) {
        var nearest = active.stream().filter(CreationShovels::eligible)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(from))).orElse(target);
        var shovel = new Shovel(from, target.getPos(), nearest.getEyePos(), diamond);
        if (!shovel.spawn()) return false;
        sound(SoundEvents.ITEM_SHIELD_BREAK.value(), feet, 2, 1);
        full(ParticleTypes.FIREWORK, from, 5, 0.1, 0.05);
        shovels.add(shovel);
        return true;
    }

    void tick(List<ServerPlayerEntity> active) { shovels.removeIf(shovel -> shovel.advance(active)); }

    boolean slash(Entity target) {
        for (var shovel : shovels) {
            if (shovel.hull != target || shovel.removed) continue;
            shovel.deflect();
            return true;
        }
        return false;
    }

    int alive() { return (int) shovels.stream().filter(shovel -> !shovel.removed && shovel.hull.isAlive()).count(); }

    void clear() {
        shovels.forEach(Shovel::discard);
        shovels.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !parts.contains(entity)) entity.discard();
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Shovel {
        private final boolean diamond;
        private final ItemStack item;
        private final ItemEntity carrier;
        private final ItemDisplayEntity display;
        private final SlimeEntity hull;
        private int age;
        private boolean removed;

        Shovel(Vec3d from, Vec3d target, Vec3d eyes, boolean diamond) {
            this.diamond = diamond;
            item = new ItemStack(diamond ? Items.DIAMOND_SHOVEL : Items.IRON_SHOVEL);
            var velocity = ItemBallistics.velocity(from, target, 40);
            carrier = new ItemEntity(world, from.x, from.y, from.z, new ItemStack(Items.SLIME_BALL), velocity.x, velocity.y, velocity.z);
            carrier.setPickupDelayInfinite();
            carrier.setInvulnerable(true);

            display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
            var pose = new AffineTransformation(new Vector3f(0, 0, -0.25f), null, new Vector3f(1), new Quaternionf().rotationY(1.57f));
            ((DisplayTransform) display).zb$transform(pose);
            ((DisplayItem) display).zb$item(item);
            display.setPosition(from);
            display.lookAt(EntityAnchor.FEET, eyes);

            hull = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
            hull.setSize(1, true);
            hull.setAiDisabled(true);
            hull.setSilent(true);
            ActorVisibility.hide(hull);
            hull.setInvulnerable(true);
            hull.setNoGravity(true);
            hull.setPosition(from);
            ActorVisibility.setCombatName(hull, Text.translatable(diamond ? "zb.zombie.name.diamondshovel" : "zb.zombie.name.ironshovel")
                    .formatted(diamond ? Formatting.AQUA : Formatting.WHITE));
            hull.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }

        boolean spawn() {
            for (var part : List.of(carrier, display, hull)) {
                part.addCommandTag(PART);
                parts.add(part);
            }
            if (!display.startRiding(carrier, true) || !hull.startRiding(carrier, true) || !world.spawnNewEntityAndPassengers(carrier)) {
                discard();
                return false;
            }
            guns.track(hull, (player, strike, hit) -> {
                if (removed) return;
                if (strike.isGun()) guns.recordCombatHit(player, GunModule.criticalHit(hit));
                deflect();
            }, 447_010, new CombatArmor(100));
            return true;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (removed) return true;
            if (!carrier.isAlive()) {
                discard();
                return true;
            }
            if (!display.isRemoved() && display.getVehicle() == carrier) {
                display.setPitch(MathHelper.wrapDegrees(display.getPitch() + 10));
            }
            var at = carrier.getPos();
            full(ParticleTypes.CRIT, at.add(0, 0.25, 0), 1, 0, 0);
            boolean hit = false;
            for (var player : active) {
                if (!eligible(player) || player.squaredDistanceTo(at) > 1) continue;
                var sparks = at.add(0, 1.5, 0);
                full(RED, sparks, 10, 0.3, 0);
                full(REDSTONE, sparks, 10, 0.3, 0);
                sound(SoundEvents.ENTITY_PLAYER_HURT, at, 1.5f, 0);
                damage.hit(diamond ? MapHazardDamage.Hazard.AVERT_SHOVEL : MapHazardDamage.Hazard.ELUDE_SHOVEL, player, 60);
                hit = true;
            }
            if (++age < 200 && !hit && !carrier.isOnGround() && carrier.hasPassengers()) return false;
            var fragments = at.add(0, 0.25, 0);
            full(STONE, fragments, 10, 0.05, 0);
            full(new ItemStackParticleEffect(ParticleTypes.ITEM, item), fragments, 10, 0.05, 0);
            sound(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, at, 1.5f, 1);
            discard();
            return true;
        }

        void deflect() {
            var old = carrier.getVelocity();
            carrier.setVelocity(deflectionAxis(), old.y, deflectionAxis());
            carrier.velocityModified = true;
        }

        private double deflectionAxis() {
            var random = world.getRandom();
            int amount = random.nextBetween(2500, 5000);
            return (float) ((random.nextBoolean() ? amount : -amount) * 0.0001);
        }

        void discard() {
            if (removed) return;
            removed = true;
            guns.untrack(hull);
            for (var entity : List.of(display, hull, carrier)) {
                parts.remove(entity);
                entity.discard();
            }
        }
    }
}
