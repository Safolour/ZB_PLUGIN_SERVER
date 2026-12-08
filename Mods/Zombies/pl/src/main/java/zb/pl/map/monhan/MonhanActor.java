package zb.pl.map.monhan;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.InteractionBounds;

/** Position, original head frames and click bounds of the Lab vendor. */
final class MonhanActor {
    static final Text NAME = Text.translatable("zb.zombie.name.monhan").styled(style -> style.withColor(0xff674e).withShadowColor(0xff660000));
    private static final String TAG = "zb.pl.monhan";
    private static final Vec3d POSITION = new Vec3d(291.5, 93.1, 170.5);
    private final ServerWorld world;
    private final Set<Entity> entities = new HashSet<>();
    private Entity interaction;
    private ItemDisplayEntity head;
    private TextDisplayEntity name;
    private int blink, bob, shift;

    MonhanActor(ServerWorld world) { this.world = world; }

    void start() {
        stop();
        interaction = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        head = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        name = EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND);
        if (interaction == null || head == null || name == null) throw new IllegalStateException("Cannot create Monhan");
        ((InteractionBounds) interaction).zb$width(0.8f);
        ((InteractionBounds) interaction).zb$height(0.8f);
        interaction.setPosition(POSITION);
        head.setPosition(POSITION.x, 93.7, POSITION.z);
        head.setYaw(-96);
        head.setTeleportDuration(3);
        ((DisplayTransform) head).zb$transform(new AffineTransformation(new Vector3f(-0.25f, 0.25f, -0.25f), null, null, null));
        frame(0);
        name.setPosition(POSITION.x, 94.1, POSITION.z);
        name.setViewRange(0.2f);
        name.setTeleportDuration(20);
        name.setText(NAME);
        ((DisplayTransform) name).zb$billboard(DisplayEntity.BillboardMode.CENTER);
        for (var part : Set.of(interaction, head, name)) {
            entities.add(part);
            part.addCommandTag(TAG);
            world.spawnEntity(part);
        }
        blink = 100;
    }

    private void frame(int number) {
        var stack = Items.DIAMOND.getDefaultStack();
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "monhan/" + number));
        ((DisplayItem) head).zb$item(stack);
    }

    void tick(Predicate<ServerPlayerEntity> active) {
        if (interaction == null) return;
        switch (--blink) {
            case 8, 4 -> frame(1);
            case 6 -> frame(2);
            case 2 -> frame(0);
            case 0 -> blink = world.getRandom().nextBetween(100, 200);
            default -> { }
        }
        bob = (bob + 1) % 40;
        if (bob % 20 == 0) {
            double rise = bob == 0 ? 0 : 0.1;
            head.setPosition(POSITION.x + shift, 93.7 + rise, POSITION.z);
            name.setPosition(POSITION.x + shift, 94.1 + rise, POSITION.z);
        }
        if (bob % 4 == 0) {
            world.getPlayers(active).stream().filter(player -> player.squaredDistanceTo(head) <= 64)
                    .min(Comparator.comparingDouble(head::squaredDistanceTo)).ifPresent(target -> {
                        Vec3d vector = target.getEyePos().subtract(head.getPos());
                        head.setYaw((float) Math.toDegrees(Math.atan2(-vector.x, vector.z)));
                    });
        }
    }

    boolean owns(Entity target) { return interaction != null && interaction == target; }
    boolean nearby(Entity player) { return interaction != null && player.squaredDistanceTo(interaction) <= 25; }
    Vec3d position() { return POSITION.add(shift, 0, 0); }

    void moveArena(int offset) {
        if (offset == shift) return;
        int delta = offset - shift;
        entities.forEach(part -> part.setPosition(part.getPos().add(delta, 0, 0)));
        shift = offset;
    }

    void stop() {
        entities.forEach(Entity::discard);
        entities.clear();
        interaction = null;
        head = null;
        name = null;
        blink = bob = shift = 0;
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !entities.contains(entity)) entity.discard();
    }
}
