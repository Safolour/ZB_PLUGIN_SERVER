package zb.pl.weapon;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.ParticleAudience;

/** The authored 14-frame Erosion cut and the inside-facing dream sky. */
final class ParadoxVisuals {
    private static final String TAG = "zb.pl.paradox_visual";
    private static final float[] WIDTH = {6, 6.7f, 8.19f, 10.58f, 13.97f, 18.47f, 24.16f, 29.85f, 35.55f, 41.24f, 46.94f, 52.63f, 58.33f, 64.03f};
    private static final float[] HEIGHT = {15, 14.6f, 14.2f, 13.44f, 12.68f, 11.63f, 10.58f, 9.27f, 7.97f, 6.46f, 4.96f, 3.46f, 1.96f, 0.46f};
    private final Map<ItemDisplayEntity, Integer> slashes = new LinkedHashMap<>();
    private final Set<Entity> visuals = new HashSet<>();
    private final ParticleAudience particles;

    ParadoxVisuals(ParticleAudience particles) { this.particles = particles; }

    void slash(ServerWorld world, Vec3d at, boolean impact) {
        var display = spawn(world, at, "slash0");
        var transform = (DisplayTransform) display;
        transform.zb$billboard(DisplayEntity.BillboardMode.CENTER);
        transform.zb$brightness(new Brightness(15, 0));
        transform.zb$transform(scale(WIDTH[0], HEIGHT[0], 0.1f));
        slashes.put(display, 0);
        if (!impact) return;
        var center = at.add(0, -0.2, 0);
        particles.weaponFixed(world, ParticleTypes.EXPLOSION, true, true, center, 1, 0, 0);
        particles.weaponFixed(world, ParticleTypes.FLASH, true, true, center, 1, 0, 0);
        particles.weaponFixed(world, ParticleTypes.WITCH, true, true, center, 20, 0, 1);
        particles.weaponFixed(world, ParticleTypes.SQUID_INK, true, true, center, 20, 0, 0.2);
    }

    Entity sky(ServerWorld world, Vec3d at) {
        var display = spawn(world, at, "color/8");
        var transform = (DisplayTransform) display;
        transform.zb$viewRange(4);
        transform.zb$transform(scale(-140, -140, -140));
        return display;
    }

    void tick() {
        visuals.removeIf(Entity::isRemoved);
        var iterator = slashes.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var display = entry.getKey();
            int frame = entry.getValue() + 1;
            if (frame >= WIDTH.length || display.isRemoved()) {
                display.discard();
                iterator.remove();
            } else {
                ((DisplayTransform) display).zb$transform(scale(WIDTH[frame], HEIGHT[frame], 0.1f));
                entry.setValue(frame);
            }
        }
    }

    private ItemDisplayEntity spawn(ServerWorld world, Vec3d at, String model) {
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        var stack = Items.DIAMOND.getDefaultStack();
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", model));
        ((DisplayItem) display).zb$item(stack);
        display.setPosition(at);
        display.addCommandTag(TAG);
        visuals.add(display);
        world.spawnEntity(display);
        return display;
    }

    private static AffineTransformation scale(float x, float y, float z) {
        return new AffineTransformation(null, null, new Vector3f(x, y, z), null);
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !visuals.contains(entity)) entity.discard();
    }

    void clear() {
        visuals.forEach(Entity::discard);
        visuals.clear();
        slashes.clear();
    }
}
