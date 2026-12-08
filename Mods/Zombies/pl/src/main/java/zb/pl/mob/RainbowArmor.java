package zb.pl.mob;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** The authored giant palette and the two inventory dye cycles. */
final class RainbowArmor {
    static final int SPAWN_FRAME = -2;
    private static final int GUNNER_PHASE_FRAMES = 51;

    private RainbowArmor() { }

    static int slow(MobEntity mob, int frame) {
        int next = frame == 1531 ? 1 : frame + 1;
        dye(mob, slowColor(next));
        return next;
    }

    static int inventory(MobEntity mob, int frame, boolean rapid) {
        // The old inventory tick runs before the newly spawned mob registers for recoloring.
        if (frame < 0) {
            if (frame == -1) setLeatherDye(mob, null);
            return frame + 1;
        }
        int cycle = rapid ? 12 : 6 * GUNNER_PHASE_FRAMES;
        int next = frame == cycle ? 1 : frame + 1;
        dye(mob, rapid ? rapidColor(next) : gunnerColor(next));
        return next;
    }

    static int slowColor(int frame) {
        if (frame == 1531) return 255;
        int phase = (frame - 1) / 255;
        int step = frame - phase * 255;
        return switch (phase) {
            case 0 -> (step << 8) | 0xff;
            case 1 -> 0xff00 | (255 - step);
            case 2 -> (step << 16) | 0xff00;
            case 3 -> 0xff0000 | ((255 - step) << 8);
            case 4 -> 0xff0000 | step;
            default -> ((255 - step) << 16) | 0xff;
        };
    }

    static int rapidColor(int frame) {
        return inventoryColor((frame - 1) / 2, frame % 2 == 1 ? 200 : 255);
    }

    static int gunnerColor(int frame) {
        int index = frame - 1;
        return inventoryColor(index / GUNNER_PHASE_FRAMES, (index % GUNNER_PHASE_FRAMES + 1) * 5);
    }

    private static int inventoryColor(int phase, int step) {
        return switch (phase) {
            case 0 -> 0xff0000 | (step << 8);
            case 1 -> ((255 - step) << 16) | 0xff00;
            case 2 -> 0xff00 | step;
            case 3 -> ((255 - step) << 8) | 0xff;
            case 4 -> (step << 16) | 0xff;
            default -> 0xff0000 | (255 - step);
        };
    }

    private static void dye(MobEntity mob, int color) {
        setLeatherDye(mob, new DyedColorComponent(color));
    }

    private static void setLeatherDye(MobEntity mob, DyedColorComponent color) {
        setLeatherDye(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET, color);
        setLeatherDye(mob, EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE, color);
        setLeatherDye(mob, EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS, color);
        setLeatherDye(mob, EquipmentSlot.FEET, Items.LEATHER_BOOTS, color);
    }

    private static void setLeatherDye(MobEntity mob, EquipmentSlot slot, Item item, DyedColorComponent color) {
        var stack = mob.getEquippedStack(slot);
        if (!stack.isOf(item)) return;
        if (color == null) stack.remove(DataComponentTypes.DYED_COLOR);
        else stack.set(DataComponentTypes.DYED_COLOR, color);
    }
}
