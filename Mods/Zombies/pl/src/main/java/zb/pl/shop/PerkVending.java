package zb.pl.shop;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.equipment.EquipmentItems;
import zb.pl.mixin.DisplayItem;
import zb.pl.perk.PerkCatalog;
import zb.pl.perk.PerkCatalog.Perk;
import zb.pl.perk.PlayerPerks;
import zb.pl.presentation.NameMarker;

/** The Lab's five shop layouts share one purchase flow, including the original replacement page. */
public final class PerkVending {
    private static final String TAG = "zb.pl.perk_vending";
    // The old marker/minecart is spawned at (311,93,144), faces west and moves 0.1375 forward.
    // Shift that legacy block-origin position to the block-centered Interaction coordinates used by ArmorShop.
    private static final Vec3d INTERACTION = new Vec3d(311.3625, 93, 144.5);
    private static final int[] REPLACE_SLOTS = {11, 13, 15};
    private static final int BACK = 22;
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final PlayerPerks perks;
    private final IntSupplier round;
    private final Set<Entity> parts = new HashSet<>();
    private Entity hitbox;
    private int displacement;

    public PerkVending(ServerWorld world, MatchEconomy economy, PlayerPerks perks, IntSupplier round) {
        this.world = world;
        this.economy = economy;
        this.perks = perks;
        this.round = round;
    }

    public void start() {
        stop();
        hitbox = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        if (hitbox == null) throw new IllegalStateException("Cannot create perk vending interaction");
        hitbox.setPosition(INTERACTION);
        add(hitbox);
        add(NameMarker.create(world, new Vec3d(310, 95.5, 145), TAG, Text.translatable("zb.shop.perk_shop.1")));
        add(NameMarker.create(world, new Vec3d(310, 96, 145), TAG, Text.translatable("zb.shop.perk_shop.0")));
        for (var source : PerkCatalog.decoration()) {
            var decor = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
            if (decor == null) throw new IllegalStateException("Cannot create PL vending display");
            var stack = Items.PLAYER_HEAD.getDefaultStack();
            var properties = new PropertyMap();
            properties.put("textures", new Property("textures", source.skin()));
            stack.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
            ((DisplayItem) decor).zb$item(stack);
            decor.refreshPositionAndAngles(source.x(), source.y(), source.z(), -90, 0);
            add(decor);
        }
    }

    public boolean owns(Entity target) { return target == hitbox; }

    public void open(ServerPlayerEntity player, Predicate<ServerPlayerEntity> eligible) {
        if (hitbox == null || !eligible.test(player) || player.currentScreenHandler instanceof PerkScreen) return;
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, inventory, viewer) ->
                new PerkScreen(syncId, inventory, player, eligible, new SimpleInventory(27)), Text.empty()));
    }

    private void buy(ServerPlayerEntity player, PerkScreen screen, Perk perk, int replacement) {
        int owned = perks.slot(player, perk);
        int level = owned < 0 ? 0 : PerkCatalog.level(player.getInventory().getStack(owned));
        int price = perk.price(level);
        if (price > economy.balance(player.getUuid())) {
            reject(player, Text.translatable("zb.shop.tellraw.1"));
            return;
        }
        if (price == 0 && owned >= 0) {
            Text label = perk.id().equals("extra_health") ? Text.translatable("zb.shop.tellraw.extra_health.2") : perk.name();
            reject(player, Text.translatable("zb.shop.tellraw.10", label.copy().formatted(Formatting.RED)));
            return;
        }
        int slot = owned >= 0 ? owned : replacement >= 0 ? replacement : perks.free(player);
        if (slot < 0) {
            screen.chooseReplacement(perk);
            return;
        }
        if (!economy.spend(player.getUuid(), price)) return;
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
        perks.equip(player, slot, perk, level + 1);
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.AMBIENT, 1, 2);
        player.sendMessage(perk.purchaseMessage(level + 1), false);
        player.closeHandledScreen();
    }

    public void moveArena(int offset) {
        if (offset == displacement) return;
        int delta = offset - displacement;
        for (var entity : parts) entity.setPosition(entity.getPos().add(delta, 0, 0));
        displacement = offset;
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    public void stop() {
        for (var player : world.getPlayers()) if (player.currentScreenHandler instanceof PerkScreen) player.closeHandledScreen();
        parts.forEach(Entity::discard);
        parts.clear();
        hitbox = null;
        displacement = 0;
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private static void reject(ServerPlayerEntity player, Text text) {
        player.sendMessage(text, false);
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }

    private final class PerkScreen extends GenericContainerScreenHandler {
        private final ServerPlayerEntity viewer;
        private final Predicate<ServerPlayerEntity> eligible;
        private final SimpleInventory icons;
        private Perk replacing;
        private int tier;

        PerkScreen(int syncId, PlayerInventory inventory, ServerPlayerEntity viewer, Predicate<ServerPlayerEntity> eligible, SimpleInventory icons) {
            super(ScreenHandlerType.GENERIC_9X3, syncId, inventory, icons, 3);
            this.viewer = viewer;
            this.eligible = eligible;
            this.icons = icons;
            render();
        }

        void chooseReplacement(Perk perk) {
            replacing = perk;
            render();
        }

        private void render() {
            icons.clear();
            int gold = economy.balance(viewer.getUuid());
            if (replacing == null) {
                tier = round.getAsInt();
                var title = Items.DIAMOND.getDefaultStack();
                title.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "minecarttext/vendingmachine"));
                title.set(DataComponentTypes.TOOLTIP_DISPLAY, new TooltipDisplayComponent(true, TooltipDisplayComponent.DEFAULT.hiddenComponents()));
                icons.setStack(0, title);
                PerkCatalog.sheet(tier).forEach((slot, id) -> {
                    var perk = PerkCatalog.named(id);
                    icons.setStack(slot, perk.offer(PlayerPerks.level(viewer, id), gold));
                });
            } else {
                icons.setStack(BACK, EquipmentItems.named(Items.ARROW, "zb.shop.item.back", "zb.shop.item.back.0"));
                for (int index = 0; index < REPLACE_SLOTS.length; index++) {
                    var equipped = viewer.getInventory().getStack(PlayerPerks.FIRST_SLOT + index);
                    icons.setStack(REPLACE_SLOTS[index], replacing.replacementOffer(equipped, gold));
                }
            }
        }

        @Override
        public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
            if (!(player instanceof ServerPlayerEntity member)) return;
            var server = world.getServer();
            server.send(new ServerTask(server.getTicks(), () -> {
                if (member.currentScreenHandler != this) return;
                if (hitbox == null || !eligible.test(member)) { member.closeHandledScreen(); return; }
                if (type == SlotActionType.PICKUP && (button == 0 || button == 1)) select(slot);
                if (member.currentScreenHandler == this) syncState();
            }));
        }

        private void select(int slot) {
            if (replacing == null) {
                var perk = PerkCatalog.named(PerkCatalog.sheet(tier).get(slot));
                if (perk != null) buy(viewer, this, perk, -1);
                return;
            }
            if (slot == BACK) {
                replacing = null;
                render();
                return;
            }
            for (int index = 0; index < REPLACE_SLOTS.length; index++) if (slot == REPLACE_SLOTS[index]) {
                buy(viewer, this, replacing, PlayerPerks.FIRST_SLOT + index);
                return;
            }
        }

        @Override
        public ItemStack quickMove(PlayerEntity player, int slot) { return ItemStack.EMPTY; }
    }
}
