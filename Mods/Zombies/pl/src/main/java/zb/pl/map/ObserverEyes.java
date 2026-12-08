package zb.pl.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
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
import net.minecraft.world.GameMode;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.WeaponBlocks;

/** The paired R50 eyes share one moving aim point and suspend their clocks below four enemies. */
public final class ObserverEyes {
    public static final String SPAWN = "machine/observereye/init";
    private static final String TAG = "zb.pl.observer_eye";
    private static final String TEXT = "zb.zombe.observereye.";
    private static final Text NAME = Text.translatable("zb.zombie.name.observereye");
    private static final DustColorTransitionParticleEffect BEAM = new DustColorTransitionParticleEffect(0xffff0000, 0xffffff00, 0.8f);
    private static final List<Vec3d> CENTERS = List.of(new Vec3d(310.5, 101, 150.5), new Vec3d(290.5, 101, 150.5));
    private static final List<Formatting> CHARGE_COLORS = List.of(Formatting.DARK_RED, Formatting.RED,
            Formatting.GOLD, Formatting.YELLOW, Formatting.WHITE);
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final List<Eye> eyes = new ArrayList<>(2);
    private UUID tracked;
    private Vec3d cursor;
    private Vec3d heading;
    private boolean awake;

    public ObserverEyes(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    public void start(Vec3d spawner) {
        clear();
        for (var point : CENTERS) {
            var name = NameMarker.create(world, point.subtract(0, 0.5, 0), TAG, NAME, false);
            var status = NameMarker.create(world, point.subtract(0, 0.8, 0), TAG, status(5), false);
            eyes.add(new Eye(point, name, status));
            world.spawnEntity(name);
            world.spawnEntity(status);
        }
        CENTERS.forEach(point -> lightning(point, false));
        CENTERS.forEach(point -> particle(ParticleTypes.EXPLOSION, point, 1, 0));
        CENTERS.forEach(point -> particle(ParticleTypes.FIREWORK, point, 50, 0.2));
        for (var player : world.getPlayers()) {
            player.sendMessage(Text.translatable(TEXT + "tellraw.0", NAME), false);
            ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
        eyes.get(world.getRandom().nextInt(eyes.size())).age = 1;
        cursor = spawner;
        heading = new Vec3d(0, 0, 1);
        awake = true;
    }

    public boolean present() { return !eyes.isEmpty(); }

    public void tick(List<ServerPlayerEntity> active, int enemies) {
        if (!present()) return;
        boolean next = enemies >= 4;
        if (next != awake) {
            awake = next;
            if (awake) {
                for (var eye : eyes) if (eye.age > 0) eye.repaint();
            } else {
                // The original shutdown selector switches executor without changing the source position.
                Vec3d source = world.getServer().getCommandSource().getPosition();
                for (var eye : eyes) {
                    eye.status.setCustomName(status(11));
                    extinguish(source);
                }
            }
        }
        var struck = new HashSet<ServerPlayerEntity>();
        if (awake) {
            // The eyes were inserted east then west, followed by their shared aim point.
            for (var eye : eyes) eye.tick(active, struck);
        }
        track(active);
        for (var player : active) {
            if (!struck.contains(player)) continue;
            Vec3d at = player.getPos();
            particle(ParticleTypes.LAVA, at.add(0, 1, 0), 2, 0);
            sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1, 1, 0);
            damage.accept(player, 50);
        }
    }

    private void track(List<ServerPlayerEntity> active) {
        var player = active.stream().filter(target -> target.getUuid().equals(tracked)).findFirst().orElse(null);
        if (player == null) {
            select(active, false);
            return;
        }
        cursor = cursor.add(heading.multiply(0.2));
        heading = direction(cursor, player.getPos());
    }

    private void select(List<ServerPlayerEntity> active, boolean relocate) {
        var candidates = active.stream().filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
        if (candidates.isEmpty()) {
            tracked = null;
            return;
        }
        var player = candidates.get(world.getRandom().nextInt(candidates.size()));
        tracked = player.getUuid();
        if (!relocate) return;
        cursor = player.getPos();
        heading = forward(player.getPitch(), player.getYaw());
    }

    public void clear() {
        for (var eye : eyes) {
            eye.name.discard();
            eye.status.discard();
        }
        eyes.clear();
        tracked = null;
        cursor = null;
        heading = null;
        awake = false;
    }

    public void destroyForOrigin() {
        clear();
        for (var at : CENTERS) {
            lightning(at, true);
            particle(ParticleTypes.EXPLOSION, at, 1, 0);
            particle(ParticleTypes.FIREWORK, at, 50, 0.2);
        }
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && eyes.stream().noneMatch(eye -> entity == eye.name || entity == eye.status)) entity.discard();
    }

    private void lightning(Vec3d at, boolean cosmetic) {
        for (int index = 0; index < 2; index++) {
            var strike = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (strike == null) continue;
            strike.setPosition(at);
            strike.setCosmetic(cosmetic);
            world.spawnEntity(strike);
        }
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch, float minimum) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch, minimum);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, speed);
    }

    private void extinguish(Vec3d at) {
        particle(ParticleTypes.LARGE_SMOKE, at, 5, 0.1);
        sound(SoundEvents.BLOCK_FIRE_EXTINGUISH, at, 2, 1, 0);
    }

    private static Text status(int state) { return status(Text.translatable(TEXT + state)); }
    private static Text status(Text content) { return Text.translatable(TEXT + "0", content); }

    private static Vec3d direction(Vec3d from, Vec3d to) {
        Vec3d delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float pitch = (float) (-MathHelper.atan2(delta.y, horizontal) * MathHelper.DEGREES_PER_RADIAN);
        float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        return forward(MathHelper.wrapDegrees(pitch), MathHelper.wrapDegrees(yaw));
    }

    /** Forward movement in the original local-coordinate basis. Used for both ray and aim point. */
    private static Vec3d forward(float pitch, float yaw) {
        float azimuth = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float inclination = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float horizontal = MathHelper.cos(inclination);
        return new Vec3d(MathHelper.cos(azimuth) * horizontal, MathHelper.sin(inclination), MathHelper.sin(azimuth) * horizontal);
    }

    static void trace(Vec3d origin, Vec3d step, Predicate<Vec3d> solid, BiConsumer<Vec3d, Boolean> sample) {
        Vec3d point = origin;
        // The loop samples before applying its next step. Solid blocks reset the count to 95.
        // Unloaded positions are passable, so the straight ray also terminates outside the loaded map.
        for (int counter = 0; counter <= 100; point = point.add(step)) {
            counter++;
            boolean blocked = solid.test(point);
            sample.accept(point, blocked);
            if (blocked) counter = 95;
        }
    }

    private final class Eye {
        private final Vec3d at;
        private final ArmorStandEntity name, status;
        private int age;

        Eye(Vec3d at, ArmorStandEntity name, ArmorStandEntity status) {
            this.at = at;
            this.name = name;
            this.status = status;
        }

        void repaint() {
            Text caption;
            if (age >= 281) caption = status(1);
            else if (age >= 241) caption = status(4);
            else if (age >= 81) {
                int charge = Math.min(4, (age - 81) / 30);
                caption = status(Text.translatable(TEXT + "3", Text.translatable(TEXT + (6 + charge)).formatted(CHARGE_COLORS.get(charge))));
            } else caption = status(5);
            status.setCustomName(caption);
        }

        void tick(List<ServerPlayerEntity> active, Set<ServerPlayerEntity> struck) {
            if (age == 0) return;
            switch (++age) {
                case 81, 111, 141, 171, 201, 281 -> repaint();
                case 200 -> eyes.stream().filter(eye -> eye.age == 0).findFirst().ifPresent(eye -> eye.age = 1);
                case 241, 261 -> {
                    if (age == 241) repaint();
                    for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, at, 2, 2, 0);
                    particle(ParticleTypes.EXPLOSION, at, 1, 0);
                }
                case 280 -> select(active, true);
                case 401 -> {
                    extinguish(at);
                    age = 1;
                    repaint();
                }
                default -> { }
            }
            if (age < 301 || tracked == null || world.getPlayerByUuid(tracked) == null) return;
            if (age % 10 == 1) {
                sound(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, at, 0.5f, 1.4f, 0.5f);
                particle(ParticleTypes.LAVA, at, 2, 0);
                particle(ParticleTypes.FLASH, at, 1, 0);
                particle(ParticleTypes.FLAME, at, 2, 0.05);
            }
            if (age % 5 == 1) fire(active, struck);
        }

        void fire(List<ServerPlayerEntity> active, Set<ServerPlayerEntity> struck) {
            Vec3d step = direction(at.subtract(0, 1, 0), cursor);
            Vec3d half = step.multiply(0.5);
            trace(at, step, point -> {
                BlockPos block = BlockPos.ofFloored(point);
                return !world.isOutOfHeightLimit(block) && world.isChunkLoaded(block) && !WeaponBlocks.penetrable(world.getBlockState(block));
            }, (point, blocked) -> {
                PlParticles.otherLevels(world, BEAM, point, 1, 1, 0);
                particle(BEAM, point.add(half), 1, 0);
                for (var player : active) if (player.squaredDistanceTo(point) <= 2.25) struck.add(player);
                if (blocked) particle(ParticleTypes.LAVA, point, 1, 0);
            });
        }
    }
}
