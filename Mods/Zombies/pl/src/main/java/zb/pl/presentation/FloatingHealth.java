package zb.pl.presentation;

import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Segmented label used for boss health, with a visible trail after damage. */
public final class FloatingHealth {
    private final Entity target;
    private final int segments, maximum, stay, fade;
    private final double height;
    private final boolean authoredClock, signedTrail;
    private final ArmorStandEntity label;
    private Fill fill;
    private int trailing, remaining, displayedHealth;

    public enum Fill {
        FLOOR, CEILING, STRICT_THRESHOLD;

        int segments(int health, int maximum, int total) {
            long scaled = (long) total * health;
            if (this == CEILING) scaled += maximum - 1L;
            if (this == STRICT_THRESHOLD) scaled += total + maximum - 1L;
            return Math.clamp((int) (scaled / maximum), 0, total);
        }
    }

    public FloatingHealth(ServerWorld world, Entity target, int segments, int maximum, double height,
                          int stay, int fade, String tag, Consumer<Entity> spawn) {
        this(world, target, segments, maximum, height, stay, fade, tag, spawn, Fill.FLOOR, false, false);
    }

    public static FloatingHealth authoredThresholds(ServerWorld world, Entity target, int segments, int maximum,
                                                     double height, int stay, int fade, String tag, Consumer<Entity> spawn) {
        return new FloatingHealth(world, target, segments, maximum, height, stay, fade, tag, spawn, Fill.STRICT_THRESHOLD, true, false);
    }

    /** Reference clock with a grey trail for both lost and restored health. */
    public static FloatingHealth authoredTrail(ServerWorld world, Entity target, int segments, int maximum,
                                                double height, int stay, int fade, String tag, Consumer<Entity> spawn, Fill fill) {
        return new FloatingHealth(world, target, segments, maximum, height, stay, fade, tag, spawn, fill, true, true);
    }

    private FloatingHealth(ServerWorld world, Entity target, int segments, int maximum, double height,
                           int stay, int fade, String tag, Consumer<Entity> spawn, Fill fill, boolean authoredClock, boolean signedTrail) {
        this.target = target;
        this.fill = fill;
        this.authoredClock = authoredClock;
        this.signedTrail = signedTrail;
        target.addCommandTag("bossbar");
        this.segments = segments;
        this.maximum = maximum;
        this.height = height;
        this.stay = stay;
        this.fade = fade;
        this.trailing = segments;
        displayedHealth = maximum;
        label = NameMarker.create(world, target.getPos().add(0, height, 0), tag, text(segments));
        spawn.accept(label);
    }

    public void damage() { remaining = stay; }

    public void damage(int health) { updateHealth(health); }

    /** Applies the labelled health without advancing the trail clock. */
    public void updateHealth(int health) {
        remaining = stay;
        displayedHealth = health;
        update(fill.segments(health, maximum, segments));
    }

    public void reset(int health, Fill fill) {
        this.fill = fill;
        displayedHealth = health;
        remaining = 0;
        trailing = fill.segments(health, maximum, segments);
        update(trailing);
    }

    public void tick(int health) {
        if (signedTrail && health != displayedHealth) {
            displayedHealth = health;
            remaining = stay;
        }
        int filled = fill.segments(health, maximum, segments);
        if (!signedTrail && trailing < filled) trailing = filled;
        if (trailing != filled) {
            int clock = authoredClock ? --remaining : remaining--;
            if (clock <= 0) {
                trailing += Integer.compare(filled, trailing);
                remaining = authoredClock ? fade : fade - 1;
            }
        }
        update(filled);
    }

    private void update(int filled) {
        if (!signedTrail && trailing < filled) trailing = filled;
        var value = text(filled);
        if (!value.equals(label.getCustomName())) label.setCustomName(value);
        label.setPosition(target.getPos().add(0, height, 0));
    }

    public void visible(boolean visible) {
        label.setCustomNameVisible(visible);
        if (visible) target.addCommandTag("bossbar");
        else target.removeCommandTag("bossbar");
    }

    public Entity entity() { return label; }
    public void clear() { label.discard(); }

    private Text text(int filled) {
        int red = Math.min(trailing, filled);
        int trailEnd = Math.max(trailing, filled);
        return Text.literal("[").formatted(Formatting.GRAY)
                .append(Text.literal("|".repeat(red)).formatted(Formatting.RED))
                .append(Text.literal("|".repeat(trailEnd - red)).formatted(Formatting.GRAY))
                .append(Text.literal("|".repeat(segments - trailEnd)).formatted(Formatting.DARK_GRAY))
                .append(Text.literal("]").formatted(Formatting.GRAY));
    }
}
