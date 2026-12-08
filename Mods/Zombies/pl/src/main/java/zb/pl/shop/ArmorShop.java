package zb.pl.shop;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.ServerTask;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.equipment.ArmorGrade;
import zb.pl.equipment.ArmorModule;
import zb.pl.mixin.MarkerArmorStand;
import zb.pl.presentation.NameMarker;

/** The original armor machine's 27-slot presentation, with the next piece in slot 13. */
public final class ArmorShop {
    private static final String TAG = "zb.pl.armor_shop";
    private static final String TEXT = "zb.shop.armor_shop.";
    private static final int ICON_SLOT = 13;
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final ArmorModule armor;
    private final Set<Entity> parts = new HashSet<>();
    private Entity hitbox;
    private int shift;

    public ArmorShop(ServerWorld world, MatchEconomy economy, ArmorModule armor) {
        this.world = world;
        this.economy = economy;
        this.armor = armor;
    }

    public void start() {
        stop();
        var interaction = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        if (interaction == null) throw new IllegalStateException("Cannot create PL armor interaction");
        interaction.refreshPositionAndAngles(290.5, 93, 130.6375, 0, 0);
        hitbox = interaction;
        add(interaction);
        add(NameMarker.create(world, new Vec3d(291.5, 96, 131.5), TAG, Text.translatable(TEXT + "0")));
        add(NameMarker.create(world, new Vec3d(291.5, 95.5, 131.5), TAG, Text.translatable(TEXT + "1")));
        var display = new ArmorStandEntity(world, 292, 93, 130.5);
        var tracked = (MarkerArmorStand) display;
        tracked.zb$setMarker(true);
        tracked.zb$setArms(true);
        display.setNoGravity(true);
        display.setInvulnerable(true);
        var scale = display.getAttributeInstance(EntityAttributes.SCALE);
        if (scale != null) scale.setBaseValue(0.7);
        for (int index = 0; index < ArmorGrade.SLOTS.size(); index++) {
            display.equipStack(ArmorGrade.SLOTS.get(index), new ItemStack(ArmorGrade.LEATHER.item(index)));
        }
        add(display);
    }

    public boolean owns(Entity entity) { return entity == hitbox; }

    public void open(ServerPlayerEntity player, Predicate<ServerPlayerEntity> eligible) {
        if (player.currentScreenHandler instanceof ArmorScreen) return;
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, inventory, executor) ->
                new ArmorScreen(syncId, inventory, player, eligible, new SimpleInventory(27)), Text.empty()));
    }

    private ItemStack offer(ServerPlayerEntity player, ArmorGrade current) {
        var next = current.next();
        boolean available = next != null;
        boolean affordable = available && economy.balance(player.getUuid()) >= next.price();
        var shown = available ? next : current;
        var icon = new ItemStack(shown.icon());
        icon.set(DataComponentTypes.CUSTOM_NAME, gradeName(shown, available ? shown.ordinal() : 8,
                !available ? Formatting.GREEN : affordable ? Formatting.YELLOW : Formatting.RED));
        icon.set(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.ATTRIBUTE_MODIFIERS, true));
        List<Text> lore = new ArrayList<>();
        lore.add(Text.empty());
        for (int index = 0; index < ArmorGrade.SLOTS.size(); index++) {
            int before = current.piece(index);
            int after = shown.piece(index);
            boolean change = before != 0 && before != after;
            var oldPiece = piece(change ? before : 0, Formatting.DARK_GRAY);
            var arrow = Text.translatable(TEXT + "armor.lore." + (change ? 1 : 0));
            lore.add(Text.translatable(TEXT + "armor.lore.2", oldPiece, arrow, piece(after, Formatting.BLUE)));
        }
        lore.add(Text.empty());
        if (available) {
            var cost = Text.literal(String.format(Locale.US, "%,d", next.price())).formatted(Formatting.GOLD);
            lore.add(Text.translatable(TEXT + "lore0", cost));
            lore.add(Text.empty());
            lore.add(Text.translatable(TEXT + (affordable ? "lore3" : "lore2")));
        } else lore.add(Text.translatable(TEXT + "lore1"));
        lore.replaceAll(line -> line.copy().styled(style -> style.withItalic(false)));
        icon.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return icon;
    }

    private void buy(ServerPlayerEntity player, ArmorScreen screen) {
        var next = armor.grade(player.getUuid()).next();
        if (next == null) {
            reject(player, "1");
            return;
        }
        if (!economy.spend(player.getUuid(), next.price())) {
            reject(player, "2");
            screen.render(player);
            return;
        }
        armor.set(player, next);
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
        player.sendMessage(Text.translatable(TEXT + "tellraw.0", gradeName(next, next.ordinal(), Formatting.BLUE)), false);
        screen.render(player);
    }

    private static Text gradeName(ArmorGrade grade, int index, Formatting color) {
        return Text.translatable(TEXT + "armor.name." + index).formatted(color).styled(style -> style.withItalic(false));
    }

    private static Text piece(int index, Formatting color) {
        return Text.translatable(TEXT + "armor.lore.armor." + index).formatted(color).styled(style -> style.withItalic(false));
    }

    private static void reject(ServerPlayerEntity player, String key) {
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
        player.sendMessage(Text.translatable(TEXT + "tellraw." + key), false);
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    public void moveArena(int offset) {
        if (shift == offset) return;
        int delta = offset - shift;
        parts.forEach(entity -> entity.setPosition(entity.getPos().add(delta, 0, 0)));
        shift = offset;
    }

    public void stop() {
        shift = 0;
        parts.forEach(Entity::discard);
        parts.clear();
        hitbox = null;
    }

    private final class ArmorScreen extends GenericContainerScreenHandler {
        private final SimpleInventory icons;
        private final Predicate<ServerPlayerEntity> eligible;

        private ArmorScreen(int syncId, PlayerInventory inventory, ServerPlayerEntity player,
                            Predicate<ServerPlayerEntity> eligible, SimpleInventory icons) {
            super(ScreenHandlerType.GENERIC_9X3, syncId, inventory, icons, 3);
            this.icons = icons;
            this.eligible = eligible;
            render(player);
        }

        void render(ServerPlayerEntity player) { icons.setStack(ICON_SLOT, offer(player, armor.grade(player.getUuid()))); }

        @Override
        public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
            if (!(player instanceof ServerPlayerEntity viewer)) return;
            var server = world.getServer();
            server.send(new ServerTask(server.getTicks(), () -> {
                if (viewer.currentScreenHandler != this) return;
                if (hitbox == null || !eligible.test(viewer)) { viewer.closeHandledScreen(); return; }
                if (slot == ICON_SLOT && type == SlotActionType.PICKUP && (button == 0 || button == 1)) {
                    buy(viewer, this);
                }
                if (viewer.currentScreenHandler == this) syncState();
            }));
        }

        @Override
        public ItemStack quickMove(PlayerEntity player, int slot) { return ItemStack.EMPTY; }
    }
}
