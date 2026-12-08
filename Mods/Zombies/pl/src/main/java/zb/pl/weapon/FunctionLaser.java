package zb.pl.weapon;

import zb.pl.presentation.ParticleAudience;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunRayAim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchActionBar;
import zb.pl.player.PlayerMotion;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_CHARGE;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_STATUS;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;

/** Charged release of the evolved Function and its per-hit threshold reduction. */
final class FunctionLaser {
    private static final String TAG = "zb.pl.function_laser";
    private static final String KEY = "zb.item.gun.function.actionbar.";
    static final int CAPACITY = 1000;
    private static final String THRESHOLD = "zb.pl.laser_threshold";
    private static final CombatStrike DAMAGE = new CombatStrike.ModifiedGun(30_000, 100, 100, true, "zb.item.gun.tellraw.function.0", Gun.FUNCTION, 100);
    private final GunModule guns;
    private final ParticleAudience particles;
    private final MatchActionBar actionBar;
    private final Predicate<ServerPlayerEntity> active;
    private final Map<UUID, Charge> players = new HashMap<>();
    private final Map<ItemDisplayEntity, Layer> layers = new HashMap<>();

    FunctionLaser(GunModule guns, MatchActionBar actionBar, Predicate<ServerPlayerEntity> active) {
        this.guns = guns;
        this.particles = guns.particles();
        this.actionBar = actionBar;
        this.active = active;
    }

    void hit(ServerPlayerEntity player) {
        var charge = players.computeIfAbsent(player.getUuid(), id -> new Charge());
        charge.amount = Math.min(CAPACITY, charge.amount + 1);
    }

    void request(ServerPlayerEntity player) {
        if (!active.test(player)) return;
        var charge = players.computeIfAbsent(player.getUuid(), id -> new Charge());
        if (charge.windup > 0) return;
        if (charge.amount < threshold(player.getMainHandStack())) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.RECORDS, 1, 0.5f);
            return;
        }
        charge.windup = 1;
        charge.slot = player.getInventory().getSelectedSlot();
        charge.yaw = (float) (MathHelper.floor(player.getYaw() * 1000.0) * 0.001);
        charge.pitch = (float) (MathHelper.floor(player.getPitch() * 1000.0) * 0.001);
        charge.caster = player;
        var jump = player.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
        if (jump != null) {
            charge.jumpStrength = jump.getBaseValue();
            jump.setBaseValue(-1);
        }
        var previous = player.getStatusEffect(StatusEffects.SLOWNESS);
        charge.previousSlow = previous == null ? null : new StatusEffectInstance(previous);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 255, false, false, false));
        var at = player.getPos();
        player.getWorld().playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.RECORDS, 2, 1.5f);
    }

    boolean windingUp(ServerPlayerEntity player) {
        var charge = players.get(player.getUuid());
        return charge != null && charge.windup > 0;
    }

    void tick(List<ServerPlayerEntity> online, Function<ServerPlayerEntity, Gun> selected) {
        layers.entrySet().removeIf(entry -> entry.getValue().tick(entry.getKey()));
        for (var charge : players.values()) {
            if (charge.caster != null && charge.caster.isRemoved()) stop(charge, true);
        }
        for (var player : online) {
            var charge = players.get(player.getUuid());
            if (!active.test(player) || selected.apply(player) != Gun.FUNCTION) {
                if (charge != null) stop(charge, true);
                continue;
            }
            if (charge == null) {
                charge = new Charge();
                players.put(player.getUuid(), charge);
            }
            if (charge.windup > 0 && (charge.caster != player || charge.slot != player.getInventory().getSelectedSlot())) {
                stop(charge, true);
            }
            if (charge.windup > 0) {
                PlayerMotion.look(player, charge.yaw, charge.pitch);
                var world = player.getWorld();
                var look = GunRayAim.localForward(charge.yaw, charge.pitch);
                var eyes = player.getEyePos();
                var from = eyes.add(look.multiply(1.25));
                FunctionLaserEffects.windup(particles, world, from, charge.yaw, charge.pitch, charge.windup);
                if (charge.windup == 28) release(player, charge, eyes, from, GunRayAim.facing(from, look));
                else charge.windup++;
            }
            showCharge(player, charge);
        }
    }

    private void stop(Charge charge, boolean cancelled) {
        var player = charge.caster;
        if (player == null) return;
        var jump = player.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
        if (jump != null && jump.getBaseValue() == -1) jump.setBaseValue(charge.jumpStrength);
        var slow = player.getStatusEffect(StatusEffects.SLOWNESS);
        if (cancelled && slow != null && slow.getAmplifier() == 255) {
            player.removeStatusEffect(StatusEffects.SLOWNESS);
            var previous = charge.previousSlow;
            if (previous != null) {
                int duration = previous.isInfinite() ? -1 : previous.getDuration() - (charge.windup - 1);
                if (previous.isInfinite() || duration > 0) {
                    player.addStatusEffect(new StatusEffectInstance(previous.getEffectType(), duration, previous.getAmplifier(),
                            previous.isAmbient(), previous.shouldShowParticles(), previous.shouldShowIcon()));
                }
            }
        }
        charge.caster = null;
        charge.previousSlow = null;
        charge.windup = 0;
    }

    private static int threshold(ItemStack weapon) {
        var data = weapon.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return 1000;
        var nbt = data.copyNbt();
        return Math.clamp(nbt.getInt(THRESHOLD, nbt.getInt("laser_threshold", nbt.getInt("laser_cap", 1000))), 200, 1000);
    }

    private static void lowerThreshold(ItemStack weapon, int hits) {
        if (hits == 0) return;
        setThreshold(weapon, threshold(weapon) - 2 * hits);
    }

    static void setThreshold(ItemStack weapon, int threshold) {
        var data = weapon.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        data.putInt(THRESHOLD, Math.clamp(threshold, 200, 1000));
        weapon.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
    }

    private void release(ServerPlayerEntity player, Charge charge, Vec3d eyes, Vec3d from, GunRayAim.Rotation aim) {
        stop(charge, false);
        var weapon = player.getMainHandStack();
        int threshold = threshold(weapon);
        if (charge.amount < threshold) return;
        charge.amount -= threshold;
        guns.requestEchoCopy(player, Gun.FUNCTION);
        var world = player.getWorld();
        var at = player.getPos();
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.RECORDS, 2, 1);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, SoundCategory.RECORDS, 2, 1);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_DOLPHIN_DEATH, SoundCategory.RECORDS, 2, 0);
        FunctionLaserEffects.flash(particles, world, eyes);
        for (int width = 100; width >= 20; width -= 20) {
            var entity = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
            if (entity == null) continue;
            entity.refreshPositionAndAngles(from.x, from.y, from.z, aim.yaw(), aim.pitch());
            var stack = Items.STICK.getDefaultStack();
            stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "laser1"));
            ((DisplayItem) entity).zb$item(stack);
            ((DisplayTransform) entity).zb$brightness(new Brightness(15, 0));
            var layer = new Layer(width);
            layer.transform(entity);
            layers.put(entity, layer);
            entity.addCommandTag(TAG);
            world.spawnEntity(entity);
        }
        guns.oneShot(player, () -> releaseTrace(player, weapon, from, aim.forward()));
    }

    private boolean releaseTrace(ServerPlayerEntity player, ItemStack weapon, Vec3d from, Vec3d look) {
        var world = player.getWorld();
        var candidates = guns.targets(world, from, Double.POSITIVE_INFINITY);
        Set<LivingEntity> hit = new HashSet<>();
        var at = from;
        for (int sample = 0; sample < 200; sample++) {
            var cell = BlockPos.ofFloored(at);
            if (!world.isChunkLoaded(cell) || !GunModule.penetrable(world.getBlockState(cell))) break;
            if (sample % 2 == 0) FunctionLaserEffects.ray(particles, world, at);
            var volume = new Box(at, at).expand(2);
            for (var target : candidates) {
                if (!guns.hittable(target) || guns.shieldBody(target) || !target.getBoundingBox().intersects(volume)
                        || !hit.add(target)) continue;
                if (guns.allowsWeaponCharge(target)) hit(player);
                if (!guns.touchContactTarget(player, target, DAMAGE, at)) guns.hitAt(player, target, DAMAGE, at, look);
            }
            at = at.add(look.multiply(0.5));
        }
        lowerThreshold(weapon, hit.size());
        return !hit.isEmpty();
    }

    private void showCharge(ServerPlayerEntity player, Charge charge) {
        actionBar.show(player, charge.windup > 0 ? WEAPON_STATUS : WEAPON_CHARGE,
                chargeText(charge.amount, threshold(player.getMainHandStack()), charge.windup > 0));
    }

    static Text chargeText(int amount, int threshold, boolean windingUp) {
        if (windingUp) return Text.translatable(KEY + 2);
        // The selected gun's threshold allows an early cast. Only a full meter shows the Q hint.
        if (amount >= CAPACITY) return Text.translatable(KEY + 1, Text.keybind("key.drop").formatted(Formatting.RED, Formatting.BOLD));
        return Text.translatable(KEY + 0, Text.literal(Integer.toString(amount)).formatted(Formatting.AQUA),
                Text.literal(Integer.toString(threshold)).formatted(Formatting.AQUA));
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !layers.containsKey(entity)) entity.discard();
    }

    void clear() {
        layers.keySet().forEach(Entity::discard);
        layers.clear();
        players.values().forEach(charge -> stop(charge, true));
        players.clear();
    }

    private static final class Charge {
        int amount, windup, slot;
        float yaw, pitch;
        double jumpStrength;
        ServerPlayerEntity caster;
        StatusEffectInstance previousSlow;
    }

    private static final class Layer {
        int age, width;

        Layer(int width) { this.width = width; }

        boolean tick(ItemDisplayEntity display) {
            if (++age <= 2) width += 30;
            if (age >= 4) width -= 15;
            if (width <= 2) {
                display.discard();
                return true;
            }
            transform(display);
            return false;
        }

        void transform(ItemDisplayEntity display) {
            ((DisplayTransform) display).zb$transform(new AffineTransformation(null, null, new Vector3f((float) (width * 0.01), (float) (width * 0.01), 100), null));
        }
    }
}
