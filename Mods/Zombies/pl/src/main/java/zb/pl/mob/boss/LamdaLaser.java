package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** Owns one Lamda's warning, displays and moving laser samples. */
final class LamdaLaser {
    private static final int FIRE_LAYERS = 5;
    private static final float[] PREVIEW_RADII = {1, 1.2f, 1.4f, 1.6f, 1.8f, 2, 2.2f, 2.4f, 2.6f, 2.1f, 1.6f, 1.1f, 0.6f, 0.1f};
    private final ServerWorld world;
    private final Consumer<Entity> spawn, remove;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final List<Vec3d> rings = new ArrayList<>();
    private final List<Beam> beams = new ArrayList<>();
    private final List<ItemDisplayEntity> layers = new ArrayList<>();
    private ItemDisplayEntity preview;
    private int previewAge, layerAge;

    LamdaLaser(ServerWorld world, Consumer<Entity> spawn, Consumer<Entity> remove, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.spawn = spawn;
        this.remove = remove;
        this.damage = damage;
    }

    void warnPlayers() {
        for (var player : world.getPlayers()) {
            MatchNotices.laserWarning(player, Text.translatable("zb.zombie.lamda.title"), 40);
            player.sendMessage(Text.translatable("zb.zombie.lamda.tellraw"), false);
            ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
    }

    void cast(int tick, LamdaPose start) {
        Vec3d at = start.at();
        if (tick == 1 || tick == 6 || tick == 11) sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, at, 1);
        if (tick == 41) {
            sound(SoundEvents.ENTITY_WITHER_SPAWN, at, 0);
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 0);
        }
        if (tick >= 41 && tick <= 96 && tick % 5 == 1) sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, at, 1);
        if (tick == 100) sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, at, 1);
        if (tick == 1 || tick == 11 || tick == 21) {
            rings.add((tick == 11 ? start.forward(1) : at).add(0, 2, 0));
        }
        if ((tick <= 33 && tick % 4 == 1) || tick == 39) {
            PlParticles.otherLevels(world, ParticleTypes.GUST_EMITTER_LARGE, at.add(0, 1, 0), 1, -1, 0);
        }
        if (tick == 1) {
            // The legacy spawn transform omits both rotations, so 1.21.8 starts it at identity.
            preview = model("laser0", start.offset(0, 2.5, 7), start.yaw());
            previewAge = 0;
        }
        if (tick == 40) {
            sound(SoundEvents.BLOCK_BELL_USE, at, 0);
            Vec3d origin = start.offset(0, 2.5, 1);
            for (int index = 0; index < FIRE_LAYERS; index++) layers.add(model("laser", origin, start.yaw()));
            layerAge = 0;
        }
        if (tick >= 40 && tick <= 100 && tick % 10 == 0) beams.add(new Beam(start.horizontal()));
    }

    void tick(List<ServerPlayerEntity> active) {
        rings.forEach(this::ring);
        rings.clear();
        if (preview != null) {
            if (++previewAge == 40) {
                remove.accept(preview);
                preview = null;
            } else if (previewAge % 3 == 0) {
                resize(preview, 1, PREVIEW_RADII[previewAge / 3]);
            }
        }
        if (!layers.isEmpty()) {
            if (++layerAge == 80) {
                layers.forEach(remove);
                layers.clear();
            } else if (layerAge >= 3 && layerAge <= 10) {
                for (var layer : layers) resize(layer, 1 + 5 * (layerAge - 2), 1);
            }
        }
        beams.removeIf(beam -> beam.tick(active));
    }

    void clear() {
        if (preview != null) remove.accept(preview);
        preview = null;
        rings.clear();
        layers.forEach(remove);
        layers.clear();
        beams.clear();
    }

    private void ring(Vec3d center) {
        var random = world.getRandom();
        int yaw = random.nextBetween(-180, 180);
        int pitch = random.nextBetween(-90, 90);
        for (Vec3d direction : ringDirections(yaw, pitch)) {
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, center, 0, -1, direction.x, direction.y, direction.z, 0.2);
        }
    }

    static List<Vec3d> ringDirections(int yaw, int pitch) {
        var tilt = new LamdaPose(Vec3d.ZERO, yaw, pitch);
        // The source starts its loop counter at one and emits through the thirty-fifth step.
        var directions = new ArrayList<Vec3d>(35);
        for (int angle = 10; angle <= 350; angle += 10) {
            Vec3d horizontal = new LamdaPose(Vec3d.ZERO, angle, 0).forward(1);
            Vec3d rotated = tilt.offset(fixedParticleAxis(horizontal.x), fixedParticleAxis(horizontal.y), fixedParticleAxis(horizontal.z));
            directions.add(new Vec3d(fixedParticleAxis(rotated.x), fixedParticleAxis(rotated.y), fixedParticleAxis(rotated.z)));
        }
        return directions;
    }

    private static double fixedParticleAxis(double value) {
        return Double.parseDouble(Float.toString((float) (Math.floor(value * 10_000) * 0.0001)));
    }

    private ItemDisplayEntity model(String name, Vec3d at, float yaw) {
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) throw new IllegalStateException("Cannot create Lamda laser display");
        var item = Items.DIAMOND.getDefaultStack();
        item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", name));
        ((DisplayItem) display).zb$item(item);
        ((DisplayTransform) display).zb$brightness(new Brightness(15, 0));
        display.refreshPositionAndAngles(at.x, at.y, at.z, yaw + 90, 0);
        spawn.accept(display);
        return display;
    }

    private static void resize(ItemDisplayEntity display, float length, float radius) {
        var pose = new AffineTransformation(null, null, new Vector3f(length, radius, radius), null);
        ((DisplayTransform) display).zb$transform(pose);
    }

    private void sound(SoundEvent effect, Vec3d at, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.HOSTILE, 3, pitch);
    }

    private final class Beam {
        private LamdaPose pose;
        private int age;

        Beam(LamdaPose pose) { this.pose = pose; }

        boolean tick(List<ServerPlayerEntity> active) {
            PlParticles.otherLevels(world, ParticleTypes.FLAME, pose.at().add(0, 2.2, 0), 10, 10, 0.1);
            Vec3d at = pose.forward(2);
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) return true;
            pose = new LamdaPose(at, pose.yaw(), 0);
            for (var player : active) {
                if (player.interactionManager.getGameMode() != GameMode.ADVENTURE || player.squaredDistanceTo(at) > 25) continue;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 40, 0));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 40, 0));
                damage.accept(player, 400);
            }
            return ++age >= 20;
        }
    }
}
