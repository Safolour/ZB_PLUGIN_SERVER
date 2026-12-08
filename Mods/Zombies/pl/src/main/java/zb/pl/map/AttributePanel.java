package zb.pl.map;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import zb.pl.match.MatchMultipliers;
import zb.pl.mixin.DisplayText;

/** Editable match multipliers in the preparation area, behind the practice zombie. */
public final class AttributePanel {
    private static final String TAG = "zb.pl.match_attributes";
    private static final String KEY = "zb.mainlobby.setting.attribute_modifier.";
    private static final double X = 300.5, TITLE_Y = 95.75, Z = 154.7;
    private static final double RESISTANCE_Y = TITLE_Y - 0.95;
    private static final double DAMAGE_Y = TITLE_Y - 1.75;
    private static final byte LABEL_OPACITY = (byte) 210;
    private static final byte VALUE_OPACITY = (byte) 185;
    // Original palette indexed by percent from 20 through 180, inclusive.
    private static final int[] PERCENT_COLORS = {
        0xFF0000, 0xFF0500, 0xFF0B00, 0xFF1000, 0xFF1600, 0xFF1B00, 0xFF2100, 0xFF2600, 0xFF2C00, 0xFF3100,
        0xFF3700, 0xFF3C00, 0xFF4200, 0xFF4800, 0xFF4D00, 0xFF5300, 0xFF5800, 0xFF5E00, 0xFF6300, 0xFF6900,
        0xFF6E00, 0xFF7400, 0xFF7900, 0xFF7F00, 0xFF8500, 0xFF8A00, 0xFF9000, 0xFF9500, 0xFF9B00, 0xFFA000,
        0xFFA600, 0xFFAB00, 0xFFB100, 0xFFB600, 0xFFBC00, 0xFFC200, 0xFFC700, 0xFFCD00, 0xFFD200, 0xFFD800,
        0xFFDD00, 0xFFE300, 0xFFE800, 0xFFEE00, 0xFFF300, 0xFFF900, 0xFFFE00, 0xF9FF00, 0xF3FF00, 0xEEFF00,
        0xE8FF00, 0xE3FF00, 0xDDFF00, 0xD8FF00, 0xD2FF00, 0xCDFF00, 0xC7FF00, 0xC2FF00, 0xBCFF00, 0xB6FF00,
        0xB1FF00, 0xABFF00, 0xA6FF00, 0xA0FF00, 0x9BFF00, 0x95FF00, 0x90FF00, 0x8AFF00, 0x85FF00, 0x7FFF00,
        0x79FF00, 0x74FF00, 0x6EFF00, 0x69FF00, 0x63FF00, 0x5EFF00, 0x58FF00, 0x53FF00, 0x4DFF00, 0x48FF00,
        0x42FF00, 0x3CFF00, 0x37FF00, 0x31FF00, 0x2CFF00, 0x26FF00, 0x21FF00, 0x1BFF00, 0x16FF00, 0x10FF00,
        0x0BFF00, 0x05FF00, 0x00FF00, 0x00FF05, 0x00FF0B, 0x00FF10, 0x00FF16, 0x00FF1B, 0x00FF21, 0x00FF26,
        0x00FF2C, 0x00FF31, 0x00FF37, 0x00FF3C, 0x00FF42, 0x00FF48, 0x00FF4D, 0x00FF53, 0x00FF58, 0x00FF5E,
        0x00FF63, 0x00FF69, 0x00FF6E, 0x00FF74, 0x00FF79, 0x00FF7F, 0x00FF85, 0x00FF8A, 0x00FF90, 0x00FF95,
        0x00FF9B, 0x00FFA0, 0x00FFA6, 0x00FFAB, 0x00FFB1, 0x00FFB6, 0x00FFBC, 0x00FFC2, 0x00FFC7, 0x00FFCD,
        0x00FFD2, 0x00FFD8, 0x00FFDD, 0x00FFE3, 0x00FFE8, 0x00FFEE, 0x00FFF3, 0x00FFF9, 0x00FFFE, 0x00FFFF,
        0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF,
        0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF, 0x00FFFF,
        0x00FFFF,
    };
    private final ServerWorld world;
    private final ArrayList<Entity> entities = new ArrayList<>();
    private final Map<Entity, Change> buttons = new LinkedHashMap<>();
    private MatchMultipliers values = MatchMultipliers.STANDARD;
    private TextDisplayEntity resistanceText, damageText, warningText;

    private record Change(boolean resistance, int direction) {}

    public AttributePanel(ServerWorld world) { this.world = world; }
    public MatchMultipliers values() { return values; }

    public void show() {
        if (!entities.isEmpty()) return;
        label(X, TITLE_Y, translated("0", "§d§l乘数设置§r"), LABEL_OPACITY);
        label(X, TITLE_Y - 0.70, translated("1", "§f玩家抗性§r"), LABEL_OPACITY);
        resistanceText = label(X, RESISTANCE_Y, percentage(values.resistance()), VALUE_OPACITY);
        label(X, TITLE_Y - 1.50, translated("2", "§f玩家伤害§r"), LABEL_OPACITY);
        damageText = label(X, DAMAGE_Y, percentage(values.damage()), VALUE_OPACITY);
        for (int direction : new int[]{-1, 1}) {
            button(RESISTANCE_Y, true, direction);
            button(DAMAGE_Y, false, direction);
        }
        updateWarning();
    }

    public void hide() {
        for (var entity : entities) entity.discard();
        entities.clear();
        buttons.clear();
        resistanceText = damageText = warningText = null;
    }

    public void reset() {
        values = MatchMultipliers.STANDARD;
        hide();
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !entities.contains(entity)) entity.discard();
    }

    public boolean owns(Entity entity) { return buttons.containsKey(entity); }

    public void click(ServerPlayerEntity player, Entity entity) {
        var change = buttons.get(entity);
        if (change == null) return;
        int step = change.direction * (player.isSneaking() ? 10 : 1);
        values = change.resistance ? new MatchMultipliers(values.resistance() + step, values.damage())
                : new MatchMultipliers(values.resistance(), values.damage() + step);
        ((DisplayText) resistanceText).zb$text(percentage(values.resistance()));
        ((DisplayText) damageText).zb$text(percentage(values.damage()));
        updateWarning();
        player.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1, 1);
    }

    private void updateWarning() {
        if (values.equals(MatchMultipliers.STANDARD)) {
            if (warningText != null) {
                warningText.discard();
                entities.remove(warningText);
                warningText = null;
            }
        } else if (warningText == null) {
            warningText = label(X, TITLE_Y - 2.90,
                    translated("warning.display", "§c非100属性乘数时§r\n§c不计入数据！§r"), VALUE_OPACITY);
        }
    }

    private void button(double y, boolean resistance, int direction) {
        double x = X + direction;
        Text symbol = direction < 0 ? translated("100", "§b<§r") : translated("101", "§b>§r");
        label(x, y, symbol, LABEL_OPACITY);
        var hitbox = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        hitbox.setPosition(x, y, Z);
        hitbox.setInteractionWidth(0.25f);
        hitbox.setInteractionHeight(0.25f);
        hitbox.setResponse(true);
        buttons.put(hitbox, new Change(resistance, direction));
        spawn(hitbox);
    }

    private TextDisplayEntity label(double x, double y, Text text, byte opacity) {
        var display = EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND);
        display.refreshPositionAndAngles(x, y, Z, 0, 0);
        var content = (DisplayText) display;
        content.zb$text(text);
        content.zb$background(0);
        content.zb$opacity(opacity);
        content.zb$flags((byte) 1);
        spawn(display);
        return display;
    }

    private void spawn(Entity entity) {
        entity.addCommandTag(TAG);
        entities.add(entity);
        world.spawnEntity(entity);
    }

    private static Text translated(String key, String fallback) {
        return Text.translatableWithFallback(KEY + key, fallback);
    }

    private static Text percentage(int value) {
        return Text.literal(value + "%").withColor(PERCENT_COLORS[value - 20]);
    }
}
