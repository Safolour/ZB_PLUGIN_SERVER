package zb.pl.map.temperature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayText;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.InteractionBounds;

/** Original five-layer temperature display and click region at the west wall. */
final class TemperatureDisplay {
    private static final String TAG = "zb.pl.temperature_display";
    private final ServerWorld world;
    private final Set<Entity> parts = new HashSet<>();
    private final List<TextDisplayEntity> digits = new ArrayList<>();
    private Entity hitbox;

    TemperatureDisplay(ServerWorld world) { this.world = world; }

    void show(int temperature) {
        if (hitbox == null) create();
        var value = Text.translatable("zb.area.temperature.display.1", Text.literal(temperature + ".0").formatted(Formatting.DARK_RED));
        for (var digit : digits) ((DisplayText) digit).zb$text(value);
    }

    boolean owns(Entity entity) { return entity == hitbox; }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    void clear() {
        parts.forEach(Entity::discard);
        parts.clear();
        digits.clear();
        hitbox = null;
    }

    private void create() {
        var casing = create(EntityType.BLOCK_DISPLAY);
        casing.refreshPositionAndAngles(289.3, 93.35, 165.0, 0, 0);
        ((DisplayBlock) casing).zb$state(Blocks.POLISHED_DIORITE_SLAB.getDefaultState());
        style(casing, new Vector3f(0.8f, 1, 0.8f), 10);
        add(casing);
        text(290.0001, 93.45, 165.51, 1, 10, 0xff000000, (byte) -1, false, Text.literal("      "));
        text(290.0002, 93.73, 165.51, 0.2f, 10, 0, (byte) -1, true, Text.translatable("zb.area.temperature.display.0"));
        digits.add(text(290.00025, 93.485, 165.51, 0.7f, 15, 0, (byte) -1, false, Text.empty()));
        digits.add(text(290.00021, 93.485, 165.4927, 0.7f, 15, 0, (byte) 70, false, Text.empty()));
        digits.add(text(290.00022, 93.485, 165.5273, 0.7f, 15, 0, (byte) 70, false, Text.empty()));
        digits.add(text(290.00023, 93.4677, 165.51, 0.7f, 15, 0, (byte) 70, false, Text.empty()));
        digits.add(text(290.00024, 93.5023, 165.51, 0.7f, 15, 0, (byte) 70, false, Text.empty()));
        var interaction = create(EntityType.INTERACTION);
        interaction.refreshPositionAndAngles(289.7, 93.35, 165.5, 0, 0);
        ((InteractionBounds) interaction).zb$width(0.8f);
        ((InteractionBounds) interaction).zb$height(0.5f);
        hitbox = interaction;
        add(interaction);
    }

    private TextDisplayEntity text(double x, double y, double z, float scale, int brightness, int background,
                                   byte opacity, boolean shadow, Text caption) {
        var entity = create(EntityType.TEXT_DISPLAY);
        entity.refreshPositionAndAngles(x, y, z, -90, 0);
        style(entity, new Vector3f(scale), brightness);
        var text = (DisplayText) entity;
        text.zb$text(caption);
        text.zb$background(background);
        text.zb$opacity(opacity);
        text.zb$flags((byte) (shadow ? 1 : 0));
        add(entity);
        return entity;
    }

    private static void style(DisplayEntity entity, Vector3f scale, int brightness) {
        var display = (DisplayTransform) entity;
        display.zb$brightness(new Brightness(brightness, 0));
        display.zb$transform(new AffineTransformation(new Vector3f(0, 0, 0.1f), null, scale, null));
    }

    private <T extends Entity> T create(EntityType<T> type) {
        var entity = type.create(world, SpawnReason.COMMAND);
        if (entity == null) throw new IllegalStateException("Cannot create PL temperature display " + type);
        return entity;
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }
}
