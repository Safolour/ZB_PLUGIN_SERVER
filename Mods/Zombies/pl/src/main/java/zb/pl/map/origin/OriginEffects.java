package zb.pl.map.origin;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.settings.PlParticles;

/** Owns the Origin encounter's temporary entities, particle and sound emission. */
final class OriginEffects {
    static final String TAG = "zb.pl.origin";
    private static final EntityAttributeModifier ARRIVAL_SLOW = new EntityAttributeModifier(Identifier.of("zb_pl", "arrival_slow"),
            -0.15, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final TintedParticleEffect ARRIVAL_DUST = TintedParticleEffect.create(ParticleTypes.ENTITY_EFFECT, -7622688);
    private final ServerWorld world;
    private static final String[] DEBRIS = {"block", "block0", "block1", "block2"};
    private final Set<Entity> entities = new HashSet<>();
    private final Map<Entity, Team> glowing = new HashMap<>();
    private final List<Debris> debris = new ArrayList<>();

    OriginEffects(ServerWorld world) { this.world = world; }

    void add(Entity entity) {
        entities.add(entity);
        entity.addCommandTag(TAG);
        world.spawnEntity(entity);
    }

    void remove(Entity entity) {
        if (entity == null) return;
        entities.remove(entity);
        Team team = glowing.remove(entity);
        if (team != null) world.getScoreboard().removeScoreHolderFromTeam(entity.getNameForScoreboard(), team);
        entity.discard();
    }

    void clear() {
        List.copyOf(entities).forEach(this::remove);
        debris.clear();
    }

    void glow(Entity entity, Formatting color) {
        var board = world.getScoreboard();
        var old = glowing.get(entity);
        if (old != null && old.getColor() == color) return;
        if (old != null) {
            board.removeScoreHolderFromTeam(entity.getNameForScoreboard(), old);
            glowing.remove(entity);
        }
        entity.setGlowing(color != null);
        if (color == null) return;
        String name = "zbpl_orig_" + color.ordinal();
        var team = board.getTeam(name);
        if (team == null) {
            team = board.addTeam(name);
            team.setColor(color);
        }
        board.addScoreHolderToTeam(entity.getNameForScoreboard(), team);
        glowing.put(entity, team);
    }

    void tick() { debris.removeIf(Debris::tick); }

    void clearDebris() {
        debris.forEach(part -> remove(part.entity));
        debris.clear();
    }

    void teleportDebris(Vec3d at, boolean titan) {
        debrisBatch(at, titan);
        if (!titan) return;
        sound(SoundEvents.ENTITY_MAGMA_CUBE_HURT, at, 1.5f, 1);
        var random = world.getRandom();
        var above = at.add(0, 5, 0);
        if (random.nextInt(3) == 0) concreteMotes(above, Blocks.BLACK_CONCRETE);
        if (random.nextInt(3) == 0) concreteMotes(above, Blocks.RED_CONCRETE);
        if (random.nextInt(3) == 0) concreteMotes(above, Blocks.WHITE_CONCRETE);
    }

    void debrisBatch(Vec3d at, boolean large) {
        var random = world.getRandom();
        for (int index = 0; index < (large ? 4 : 3); index++) {
            int min = large ? 20 : 5, max = large ? 40 : 10;
            var scale = new Vector3f(random.nextBetween(min, max), random.nextBetween(min, max), random.nextBetween(min, max));
            var spawn = large ? at.add(random.nextBetween(-20, 20) / 10.0, random.nextBetween(0, 100) / 10.0,
                    random.nextBetween(-20, 20) / 10.0) : at;
            var translation = large ? new Vector3f() : new Vector3f(random.nextBetween(-6, 6) / 10f,
                    random.nextBetween(0, 25) / 10f, random.nextBetween(-6, 6) / 10f);
            var transform = new AffineTransformation(translation, null, scale, null);
            var part = authoredDisplay(spawn, DEBRIS[random.nextInt(DEBRIS.length)], transform, 0);
            debris.add(new Debris(part, translation, scale, large));
        }
    }

    void concreteMotes(Vec3d at, Block... colors) {
        for (Block color : colors) fullParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK_MARKER, color.getDefaultState()), at, 2, 2, 4, 2, 0);
    }

    void fullParticle(ParticleEffect effect, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, dx, dy, dz, speed);
    }

    void teleportDeparture(Vec3d at, boolean titan) {
        sound(SoundEvents.ENTITY_ENDER_EYE_DEATH, at, 2, 0);
        sound(SoundEvents.BLOCK_BELL_RESONATE, at, 2, 1);
        sound(SoundEvents.ENTITY_WARDEN_DEATH, at, 2, 1);
        PlParticles.otherFullWithin(world, ParticleTypes.SQUID_INK, true, at, titan ? Double.POSITIVE_INFINITY : 64,
                at.add(0, 1, 0), 50, 0, 0, 0, 0.2);
    }

    void arrivalDust(Vec3d at, boolean titan) {
        double width = titan ? 1.8 : 0.24;
        PlParticles.otherFullWithin(world, ARRIVAL_DUST, false, at, titan ? Double.POSITIVE_INFINITY : 48,
                at.add(0, titan ? 5 : 0.95, 0), 2, width, titan ? 4.5 : 0.45, width, 0);
    }

    static void arrivalSlow(OriginFighter fighter, boolean active) {
        var speed = fighter.body.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (active) {
            if (!speed.hasModifier(ARRIVAL_SLOW.id())) speed.addTemporaryModifier(ARRIVAL_SLOW);
        } else speed.removeModifier(ARRIVAL_SLOW.id());
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !entities.contains(entity)) entity.discard();
    }

    ItemDisplayEntity display(Vec3d at, ItemStack stack, String model, Vector3f scale) {
        var display = itemDisplay(at, stack, model);
        var pose = (DisplayTransform) display;
        pose.zb$brightness(new Brightness(15, 0));
        pose.zb$width(48);
        pose.zb$height(48);
        pose.zb$transform(new AffineTransformation(null, null, scale, null));
        add(display);
        return display;
    }

    ItemDisplayEntity authoredDisplay(Vec3d at, String model, AffineTransformation transform, float yaw) {
        return authoredDisplay(at, model, transform, yaw, null);
    }

    ItemDisplayEntity authoredDisplay(Vec3d at, String model, AffineTransformation transform, float yaw, Brightness brightness) {
        var display = itemDisplay(at, Items.DIAMOND.getDefaultStack(), model);
        display.setYaw(yaw);
        var pose = (DisplayTransform) display;
        pose.zb$transform(transform);
        if (brightness != null) pose.zb$brightness(brightness);
        add(display);
        return display;
    }

    ItemDisplayEntity itemDisplay(Vec3d at, ItemStack stack, String model) {
        var display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
        if (model != null) stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", model));
        ((DisplayItem) display).zb$item(stack);
        display.setPosition(at);
        return display;
    }

    void light(Vec3d at, int count, boolean silent) {
        for (int index = 0; index < count; index++) {
            var lightning = Objects.requireNonNull(EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND));
            lightning.setCosmetic(true);
            lightning.setSilent(silent);
            lightning.setPosition(at);
            world.spawnEntity(lightning);
        }
    }

    void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        particle(effect, at, count, spread, spread, spread, speed);
    }

    void particle(ParticleEffect effect, Vec3d at, int count, double x, double y, double z, double speed) {
        PlParticles.other(world, effect, true, false, at.x, at.y, at.z, count, x, y, z, speed);
    }

    void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    void soundAtPlayers(SoundEvent sound, float volume, float pitch) {
        for (var player : world.getPlayers()) player.playSoundToPlayer(sound, SoundCategory.HOSTILE, volume, pitch);
    }

    List<ServerPlayerEntity> audience() { return world.getPlayers(); }

    private final class Debris {
        final ItemDisplayEntity entity;
        final Vector3f translation, scale;
        final boolean large;
        int age;

        Debris(ItemDisplayEntity entity, Vector3f translation, Vector3f scale, boolean large) {
            this.entity = entity;
            this.translation = translation;
            this.scale = scale;
            this.large = large;
        }

        boolean tick() {
            ++age;
            int x = advance(scale.x, 512, 1000);
            int y = advance(scale.y, 256, 500);
            int z = advance(scale.z, 256, 500);
            boolean expired = large ? age >= 14 || age >= 4 && x < 1000 && y < 500 && z < 500 : x <= 57 && y <= 57 && z <= 57;
            if (expired) {
                remove(entity);
                return true;
            }
            scale.set(x / 100f, y / 100f, z / 100f);
            ((DisplayTransform) entity).zb$transform(new AffineTransformation(translation, null, scale, null));
            return false;
        }

        private int advance(float scale, int grow, int shrink) {
            int value = (int) Math.floor(scale * 100.0);
            if (age <= 2) value += large ? grow : 30;
            if (age >= 4) {
                if (!large) value -= 101;
                else if (value >= shrink) value -= shrink;
            }
            return large ? value : Math.max(57, value);
        }
    }

    static void billboard(DisplayEntity display) {
        ((DisplayTransform) display).zb$billboard(DisplayEntity.BillboardMode.CENTER);
    }
}
