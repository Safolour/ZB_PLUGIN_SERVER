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
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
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
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Sample and Calamity throw paired visuals and hitboxes that can be shot out of the air. */
final class CreationSwords {
    private static final String PART = "zb.pl.creation_sword";
    private static final DustParticleEffect RED = new DustParticleEffect(0xffff0000, 1);
    private static final ParticleEffect STONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
    private static final ParticleEffect REDSTONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
    private final ServerWorld world;
    private final GunModule guns;
    private final MapHazardDamage.Router damage;
    private final List<Sword> swords = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();

    CreationSwords(ServerWorld world, GunModule guns, MapHazardDamage.Router damage) {
        this.world = world;
        this.guns = guns;
        this.damage = damage;
    }

    boolean throwSword(Vec3d feet, Vec3d from, List<ServerPlayerEntity> active, boolean diamond) {
        var targets = active.stream().filter(CreationSwords::eligible).toList();
        if (targets.isEmpty()) return false;
        var target = targets.get(world.getRandom().nextInt(targets.size()));
        var sword = new Sword(from, target.getEyePos(), diamond);
        if (!sword.spawn()) return false;
        sound(SoundEvents.ITEM_SHIELD_BREAK.value(), feet, 2, 1);
        full(ParticleTypes.FIREWORK, from, 5, 0.1, 0);
        swords.add(sword);
        return true;
    }

    void tick(List<ServerPlayerEntity> active) { swords.removeIf(sword -> sword.tick(active)); }

    boolean slash(Entity target) {
        for (var sword : swords) {
            if (sword.hull != target || sword.removed) continue;
            sword.destroy();
            return true;
        }
        return false;
    }

    int alive() { return (int) swords.stream().filter(sword -> !sword.removed && sword.hull.isAlive()).count(); }

    void clear() {
        swords.forEach(Sword::discard);
        swords.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !parts.contains(entity)) entity.discard();
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private final class Sword {
        private final boolean diamond;
        private final ItemStack item;
        private final ArmorStandEntity anchor;
        private final ItemDisplayEntity display;
        private final SlimeEntity hull;
        private final Vec3d stride;
        private int age;
        private boolean removed;

        Sword(Vec3d from, Vec3d eyes, boolean diamond) {
            this.diamond = diamond;
            item = new ItemStack(diamond ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
            anchor = NameMarker.create(world, from, PART, null, false);
            anchor.lookAt(EntityAnchor.FEET, eyes);
            stride = FunctionLaserEffects.forward(anchor.getYaw(), anchor.getPitch());
            anchor.setPosition(from.subtract(0, 0.3, 0));

            display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
            ((DisplayItem) display).zb$item(item);
            var axis = new AxisAngle4f(90, 1, 0, -0.7f);
            var transform = new AffineTransformation(new Vector3f(0, 0.2f, 0), new Quaternionf(axis).normalize(), new Vector3f(0.8f), null);
            ((DisplayTransform) display).zb$transform(transform);
            display.refreshPositionAndAngles(from.x, from.y, from.z, anchor.getYaw(), anchor.getPitch());

            hull = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
            hull.setSize(1, true);
            hull.setAiDisabled(true);
            ActorVisibility.hide(hull);
            hull.setInvulnerable(true);
            hull.setNoGravity(true);
            hull.setSilent(true);
            hull.setPosition(from);
            ActorVisibility.setCombatName(hull, Text.translatable(diamond ? "zb.zombie.name.diamondsword" : "zb.zombie.name.ironsword")
                    .formatted(diamond ? Formatting.AQUA : Formatting.WHITE));
            hull.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }

        boolean spawn() {
            for (var entity : List.of(anchor, display, hull)) {
                entity.addCommandTag(PART);
                parts.add(entity);
            }
            if (!display.startRiding(anchor, true) || !hull.startRiding(anchor, true) || !world.spawnNewEntityAndPassengers(anchor)) {
                discard();
                return false;
            }
            guns.track(hull, (player, strike, hit) -> {
                if (removed) return;
                if (strike.isGun()) guns.recordCombatHit(player, GunModule.criticalHit(hit));
                destroy();
            }, 100_000, new CombatArmor(100));
            return true;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (removed) return true;
            if (!anchor.isAlive() || !display.isAlive() || !hull.isAlive()) {
                discard();
                return true;
            }
            ++age;
            var from = anchor.getPos();
            full(ParticleTypes.CRIT, from.add(0, 0.3, 0), 1, 0, 0);
            anchor.setPosition(from.add(stride));
            anchor.updatePassengerPosition(display);
            anchor.updatePassengerPosition(hull);
            var target = active.stream().filter(CreationSwords::eligible).filter(player -> player.squaredDistanceTo(from) <= 4)
                    .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(from))).orElse(null);
            if (target != null) {
                var feet = target.getPos();
                full(RED, feet.add(0, 1.5, 0), 10, 0.3, 0);
                full(REDSTONE, feet.add(0, 1.5, 0), 10, 0.3, 0);
                sound(SoundEvents.ENTITY_PLAYER_HURT, feet, 1.5f, 0);
                damage.hit(diamond ? MapHazardDamage.Hazard.CALAMITY_SWORD : MapHazardDamage.Hazard.SAMPLE_SWORD, target, 80);
            }
            if (target == null && GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(from))) && age <= 100) return false;
            full(ParticleTypes.EXPLOSION, from, 1, 0, 0);
            fragments(from);
            sound(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, from, 1, 2);
            discard();
            return true;
        }

        void destroy() {
            var at = hull.getPos();
            fragments(at.add(0, 0.3, 0));
            for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, at, 1.5f, 2);
            discard();
        }

        private void fragments(Vec3d at) {
            full(STONE, at, 10, 0.05, 0);
            full(new ItemStackParticleEffect(ParticleTypes.ITEM, item), at, 10, 0.05, 0);
        }

        private void discard() {
            if (removed) return;
            removed = true;
            guns.untrack(hull);
            for (var entity : List.of(display, hull, anchor)) {
                parts.remove(entity);
                entity.discard();
            }
        }
    }
}
