package zb.pl.map.firelord;

import zb.pl.settings.PlParticles;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.presentation.MatchNotices;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;

/** Owns the encounter's client-visible displays, particles and sound delivery. */
public final class FirelordVisuals {
    static final String TAG = "zb.pl.firelord";
    static final Clips CLIPS = loadClips();
    private final ServerWorld world;
    private final Set<Entity> parts = new HashSet<>();

    FirelordVisuals(ServerWorld world) { this.world = world; }

    public void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    public void remove(Entity entity) {
        parts.remove(entity);
        entity.discard();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    void clear() {
        parts.forEach(Entity::discard);
        parts.clear();
    }

    BlockDisplayEntity flame(Vec3d at, boolean large) {
        var offset = large ? new Vector3f(-0.75f, -0.5f, -0.75f) : new Vector3f(-0.25f, -0.4f, -0.25f);
        var scale = large ? new Vector3f(1.5f) : new Vector3f(0.5f, 0.8f, 0.5f);
        return block(at, Blocks.FIRE.getDefaultState(), new AffineTransformation(offset, null, scale, null), true);
    }

    BlockDisplayEntity block(Vec3d at, BlockState state, AffineTransformation transform, boolean fullBright) {
        var display = Objects.requireNonNull(EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND));
        display.setPosition(at);
        ((DisplayBlock) display).zb$state(state);
        var pose = (DisplayTransform) display;
        if (fullBright) pose.zb$brightness(new Brightness(15, 15));
        pose.zb$transform(transform);
        add(display);
        return display;
    }

    public ItemDisplayEntity model(Vec3d at, Item type, Identifier model, ItemDisplayContext context,
                            Vector3f scale, boolean defaultVariant) {
        var display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
        display.setPosition(at);
        var stack = new ItemStack(type);
        stack.set(DataComponentTypes.ITEM_MODEL, model);
        if (defaultVariant) stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of("default"), List.of()));
        var item = (DisplayItem) display;
        item.zb$item(stack);
        item.zb$itemContext(context);
        var pose = (DisplayTransform) display;
        pose.zb$width(48);
        pose.zb$height(48);
        pose.zb$transform(new AffineTransformation(null, null, scale, null));
        add(display);
        return display;
    }

    public void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.other(world, effect, true, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    int fewerChance(int count) { return ThreadLocalRandom.current().nextBoolean() ? count : -1; }

    public void sound(SoundEvent sound, SoundCategory category, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, sound, category, volume, pitch);
    }

    void chat(Text text) { world.getPlayers().forEach(player -> player.sendMessage(text, false)); }

    void warning(Text subtitle, Text message, int stay) {
        var title = Text.translatable("zb.zombie.fire");
        for (var player : world.getPlayers()) MatchNotices.directTitle(player, title, subtitle, 0, stay, 0);
        chat(message);
    }

    void warningChime() {
        for (var player : world.getPlayers()) {
            if (FirelordArena.inArena(player)) {
                player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            }
        }
    }

    static Vec3d local(Vec3d ahead, double left, double up, double forward) {
        var sideways = new Vec3d(ahead.z, 0, -ahead.x).normalize();
        var vertical = ahead.crossProduct(sideways).normalize();
        return sideways.multiply(left).add(vertical.multiply(up)).add(ahead.multiply(forward));
    }

    /** Vanilla's local axes use its float angle and trigonometry tables. */
    public static Aim aim(Vec3d difference) {
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(difference.z, difference.x) * 57.2957763671875) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(difference.y, difference.horizontalLength()) * 57.2957763671875));
        float heading = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float elevation = -pitch * MathHelper.RADIANS_PER_DEGREE;
        float up = (90 - pitch) * MathHelper.RADIANS_PER_DEGREE;
        float x = MathHelper.cos(heading);
        float z = MathHelper.sin(heading);
        float aheadXZ = MathHelper.cos(elevation);
        float upXZ = MathHelper.cos(up);
        return new Aim(new Vec3d(x * aheadXZ, MathHelper.sin(elevation), z * aheadXZ),
                new Vec3d(x * upXZ, MathHelper.sin(up), z * upXZ), yaw, pitch);
    }

    public record Aim(Vec3d forward, Vec3d up, float yaw, float pitch) { }

    private static Clips loadClips() {
        try (var stream = Objects.requireNonNull(FirelordVisuals.class.getResourceAsStream("/zb_pl/firelord_clips.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Clips.class);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load R40 presentation data", error);
        }
    }

    static Vec3d vector(double[] point) { return new Vec3d(point[0], point[1], point[2]); }

    record Clips(double[][][] travel, double[][][] charge, float[][][] beam, double[][] beamColumn, double[][] beamImpact, double[][] circleBurst,
                 double[][][] meteors, double[][][][] summonArcs, float[][][] eclipse, double[][][] flare, double[][][] shelter) {}
}
