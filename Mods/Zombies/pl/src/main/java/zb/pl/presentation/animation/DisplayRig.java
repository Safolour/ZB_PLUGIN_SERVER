package zb.pl.presentation.animation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;

/** A set of tracked item display bones at one shared world transform. */
public final class DisplayRig {
    private final Map<String, ItemDisplayEntity> bones = new HashMap<>();
    private List<Map<String, AffineTransformation>> clip;
    private int frame;

    public DisplayRig(ServerWorld world, Vec3d position, float yaw, ItemDisplayContext itemContext,
                      List<Map<String, AffineTransformation>> clip, Function<String, ItemStack> items,
                      Consumer<Entity> spawn) {
        this.clip = clip;
        clip.getFirst().forEach((bone, matrix) -> {
            var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
            if (display == null) throw new IllegalStateException("Cannot create animation bone " + bone);
            display.refreshPositionAndAngles(position.x, position.y, position.z, yaw, 0);
            var item = (DisplayItem) display;
            item.zb$item(items.apply(bone));
            item.zb$itemContext(itemContext);
            var transform = (DisplayTransform) display;
            transform.zb$width(48);
            transform.zb$height(48);
            transform.zb$interpolateFor(1);
            transform.zb$transform(matrix);
            bones.put(bone, display);
            spawn.accept(display);
        });
    }

    public void play(List<Map<String, AffineTransformation>> next) { play(next, 0); }

    public void play(List<Map<String, AffineTransformation>> next, int firstFrame) {
        clip = next;
        frame = firstFrame;
        apply();
    }

    public int frame() { return frame; }

    public void move(Vec3d at, float yaw) {
        bones.values().forEach(display -> display.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0));
    }

    public void showItems(Function<String, ItemStack> items) {
        bones.forEach((bone, display) -> ((DisplayItem) display).zb$item(items.apply(bone)));
    }

    public void tick() {
        if (frame + 1 >= clip.size()) return;
        frame++;
        apply();
    }

    public void discard(Consumer<Entity> remove) { bones.values().forEach(remove); }

    private void apply() {
        clip.get(frame).forEach((bone, matrix) -> {
            var display = (DisplayTransform) bones.get(bone);
            display.zb$transform(matrix);
            display.zb$interpolateFrom(0);
        });
    }
}
