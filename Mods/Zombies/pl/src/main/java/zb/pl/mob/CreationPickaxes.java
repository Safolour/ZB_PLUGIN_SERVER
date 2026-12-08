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
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.MobEntity;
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
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Room-owned Defend and Benediction boomerangs. Only a catch rearms the original wielder. */
final class CreationPickaxes {
    static final int READY = 150;
    private static final int TURN = 50;
    private static final int EXPIRE = 200;
    private static final String PART = "zb.pl.creation_pickaxe";
    private final ServerWorld world;
    private final GunModule guns;
    private final MapHazardDamage.Router damage;
    private final List<Flight> flights = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();

    CreationPickaxes(ServerWorld world, GunModule guns, MapHazardDamage.Router damage) {
        this.world = world;
        this.guns = guns;
        this.damage = damage;
    }

    static int charge(int current, int health, int fullHealth) {
        return (long) health * 100 / fullHealth <= 70 ? Math.min(READY, current + 1) : current;
    }

    boolean launch(MobEntity owner, Vec3d from, List<ServerPlayerEntity> active, boolean diamond, Runnable rearm) {
        if (!(owner.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)
                || target.squaredDistanceTo(owner) > 225) return false;
        var aim = nearest(active, from);
        if (aim == null) return false;
        var flight = new Flight(owner, from, aim.getEyePos(), diamond, rearm);
        if (!flight.spawn()) return false;
        flights.add(flight);
        owner.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        sound(SoundEvents.ITEM_SHIELD_BREAK.value(), owner.getPos(), 2, 1);
        full(ParticleTypes.FIREWORK, from, 5, 0.1);
        return true;
    }

    void tick(List<ServerPlayerEntity> active) { flights.removeIf(flight -> flight.advance(active)); }

    int alive() { return (int) flights.stream().filter(flight -> flight.hull.isAlive()).count(); }

    void clear() {
        flights.forEach(Flight::discard);
        flights.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !parts.contains(entity)) entity.discard();
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> active, Vec3d at) {
        return active.stream().filter(CreationPickaxes::eligible)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
    }

    private void full(ParticleEffect particle, Vec3d at, int count, double spread) {
        PlParticles.otherLevels(world, particle, at, count, -1, spread, spread, spread, 0);
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Flight {
        private static final DustParticleEffect RED = new DustParticleEffect(0xffff0000, 1);
        private static final ParticleEffect STONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
        private static final ParticleEffect REDSTONE = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
        private final MobEntity owner;
        private final Runnable rearm;
        private final boolean diamond;
        private final ItemStack tool;
        private final ItemDisplayEntity display;
        private final SlimeEntity hull;
        private int age;

        Flight(MobEntity owner, Vec3d from, Vec3d eyes, boolean diamond, Runnable rearm) {
            this.owner = owner;
            this.rearm = rearm;
            this.diamond = diamond;
            tool = new ItemStack(diamond ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
            display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
            ((DisplayItem) display).zb$item(tool);
            ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(0, 0, -0.25f), null, new Vector3f(0.8f), null));
            display.refreshPositionAndAngles(from, 0, -90);

            hull = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
            hull.setSize(1, true);
            hull.setAiDisabled(true);
            hull.setSilent(true);
            hull.setInvulnerable(true);
            ActorVisibility.hide(hull);
            hull.setNoGravity(true);
            hull.setPosition(from);
            hull.lookAt(EntityAnchor.FEET, eyes);
            ActorVisibility.setCombatName(hull, Text.translatable(diamond ? "zb.zombie.name.diamondpickaxe" : "zb.zombie.name.ironpickaxe")
                    .formatted(diamond ? Formatting.AQUA : Formatting.WHITE));
            hull.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }

        boolean spawn() {
            for (var entity : List.of(hull, display)) {
                entity.addCommandTag(PART);
                parts.add(entity);
            }
            if (!display.startRiding(hull, true) || !world.spawnNewEntityAndPassengers(hull)) {
                discard();
                return false;
            }
            guns.track(hull, (player, strike, hit) -> {
                if (!strike.isGun()) return;
                guns.recordCombatHit(player, GunModule.criticalHit(hit));
                age = Math.max(age, TURN);
            }, 447_010, new CombatArmor(100));
            guns.gunResistance(hull, 100);
            return true;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (!hull.isAlive()) {
                discard();
                return true;
            }
            var at = hull.getPos();
            var trail = at.add(0, 0.25, 0);
            if (diamond) full(ParticleTypes.CRIT, trail, 1, 0);
            else world.spawnParticles(ParticleTypes.CRIT, false, false, trail.x, trail.y, trail.z, 0, 0, 0, 0, 0);
            boolean mounted = display.isAlive() && display.getVehicle() == hull;
            if (mounted) display.setYaw(display.getYaw() + 30);
            ++age;
            // The command keeps this frame's rotation for both steering calls and the final move.
            var forward = FunctionLaserEffects.forward(hull.getYaw(), hull.getPitch());
            var tip = at.add(forward);
            if (age <= TURN) {
                var target = nearest(active, tip);
                if (target != null) steer(tip, target.getEyePos(), 7.5f, 0.25);
            }
            var contact = at.subtract(0, 1.5, 0);
            boolean caught = false;
            if (age >= TURN && owner.isAlive()) {
                steer(tip, owner.getEyePos(), 10, 0.5);
                caught = owner.squaredDistanceTo(contact) <= 2.25;
            }
            for (var player : active) {
                if (!eligible(player) || player.squaredDistanceTo(contact) > 1) continue;
                full(RED, at, 10, 0.3);
                full(REDSTONE, at, 10, 0.3);
                sound(SoundEvents.ENTITY_PLAYER_HURT, contact, 1.5f, 0);
                damage.hit(diamond ? MapHazardDamage.Hazard.BENEDICTION_PICKAXE : MapHazardDamage.Hazard.DEFEND_PICKAXE, player, 40);
            }
            hull.setPosition(at.add(forward.multiply(0.6)));
            if (mounted) hull.updatePassengerPosition(display);
            if (!caught && mounted && age < EXPIRE) return false;
            if (caught) {
                owner.equipStack(EquipmentSlot.MAINHAND, tool.copy());
                rearm.run();
            } else {
                full(STONE, trail, 10, 0.05);
                full(new ItemStackParticleEffect(ParticleTypes.ITEM, tool), trail, 10, 0.05);
                for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, at, 1.5f, 2);
            }
            discard();
            return true;
        }

        private void steer(Vec3d tip, Vec3d eyes, float dip, double weight) {
            var delta = eyes.subtract(tip);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            hull.lookAt(EntityAnchor.FEET, tip.add(FunctionLaserEffects.forward(yaw, pitch + dip).multiply(weight)));
        }

        void discard() {
            guns.untrack(hull);
            for (var entity : List.of(display, hull)) {
                parts.remove(entity);
                entity.discard();
            }
        }
    }
}
