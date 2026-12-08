package zb.pl.shop;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.AbstractTeam.CollisionRule;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.equipment.LoadoutModule;
import zb.pl.presentation.MatchActionBar;
import zb.pl.presentation.NameMarker;
import zb.pl.mixin.InteractionBounds;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunModule;

/** The opening arena's wall guns and ammo refill. Offers hold no player state. */
public final class WallShops {
    private static final String TAG = "zb.pl.wall_shop";
    private static final String ICON_TEAM = "collision";
    private static final String REFILL_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjAxMDE4YzExZGY2YzNkZTczY2E5OWNkMTgxZmNiNWFlMDlhN2QwYWY3M2NiNWMxMGY5ZTY4MzE0MzM3NTFlIn19fQ==";
    private static final List<Offer> OFFERS = List.of(
            new Offer("rifle", Gun.RIFLE, Items.STONE_HOE, 500, 288, 154, -90),
            new Offer("shotgun", Gun.SHOTGUN, Items.IRON_HOE, 500, 312, 154, 90),
            new Offer("magnum", Gun.MAGNUM, Items.GOLDEN_HOE, 750, 288, 146, -90),
            new Offer("machinegun", Gun.MACHINEGUN, Items.DIAMOND_HOE, 750, 304, 130, 180),
            new Offer("refill", null, Items.PLAYER_HEAD, 500, 312, 132, -90));
    private static final Offer SOUL = new Offer("soulflamethrower", Gun.SOUL_FLAMETHROWER, Items.STICK, 1500, 0, 0, 90);
    private static final List<Vec3d> CORE_LOCATIONS = List.of(new Vec3d(387.5, 111, 271.5), new Vec3d(353.5, 105, 255.5));

    private final ServerWorld world;
    private final MatchEconomy economy;
    private final GunModule guns;
    private final MatchActionBar actionBar;
    private final Set<Entity> parts = new HashSet<>();
    private final Set<Entity> coreParts = new HashSet<>();
    private final Map<Entity, Offer> hitboxes = new HashMap<>();
    private final Map<Entity, ItemEntity> gunIcons = new HashMap<>();
    private int shift;
    private final Map<UUID, Long> lastUseTick = new HashMap<>();

    public WallShops(ServerWorld world, MatchEconomy economy, GunModule guns, MatchActionBar actionBar) {
        this.world = world;
        this.economy = economy;
        this.guns = guns;
        this.actionBar = actionBar;
    }

    public void start() {
        stop();
        for (Offer offer : OFFERS) spawn(offer, new Vec3d(offer.x + 0.5, 93, offer.z + 0.5), false);
    }

    public void startCore() {
        stopCore();
        for (var position : CORE_LOCATIONS) spawn(SOUL, position, true);
    }

    public void stopCore() {
        gunIcons.keySet().removeAll(coreParts);
        hitboxes.keySet().removeAll(coreParts);
        for (var entity : Set.copyOf(coreParts)) removePart(entity);
    }

    private void spawn(Offer offer, Vec3d position, boolean core) {
        var interaction = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        if (interaction == null) throw new IllegalStateException("Cannot create PL wall shop interaction");
        interaction.refreshPositionAndAngles(position.x, position.y, position.z, offer.yaw, 0);
        if (core) {
            ((InteractionBounds) interaction).zb$width(3);
            ((InteractionBounds) interaction).zb$height(3);
        }
        offerPart(interaction, core);
        hitboxes.put(interaction, offer);

        var display = displayAnchor(interaction, core);
        var icon = spawnIcon(offer, display.add(0, 0.25, 0), core);
        if (offer.gun != null) gunIcons.put(interaction, icon);
        offerPart(NameMarker.create(world, display.add(0, -0.25, 0), TAG, Text.translatable("zb.shop." + offer.id)), core);
        offerPart(NameMarker.create(world, display.add(0, -0.625, 0), TAG,
                Text.literal(String.format(Locale.US, "%,d", offer.price)).formatted(Formatting.GOLD)
                        .append(Text.translatable("zb.shop.gold"))), core);
    }

    private static Vec3d displayAnchor(Entity interaction, boolean core) {
        return core ? interaction.getPos().add(-1, 1, 0) : interaction.getPos().add(0, 0.5, 0);
    }

    private ItemEntity spawnIcon(Offer offer, Vec3d position, boolean core) {
        var item = new ItemStack(offer.icon);
        if (core) item.set(DataComponentTypes.ITEM_MODEL, Identifier.ofVanilla("diamond_hoe"));
        if (offer.gun == null) {
            var properties = new PropertyMap();
            properties.put("textures", new Property("textures", REFILL_SKIN));
            item.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
        }
        var icon = new ItemEntity(world, position.x, position.y, position.z, item, 0, 0, 0);
        icon.setNoGravity(true);
        icon.setInvulnerable(true);
        icon.setNeverDespawn();
        icon.setPickupDelayInfinite();
        offerPart(icon, core);
        var board = world.getScoreboard();
        var team = board.getTeam(ICON_TEAM);
        if (team == null) team = board.addTeam(ICON_TEAM);
        if (team.getCollisionRule() != CollisionRule.NEVER) team.setCollisionRule(CollisionRule.NEVER);
        if (team.shouldShowFriendlyInvisibles()) team.setShowFriendlyInvisibles(false);
        board.addScoreHolderToTeam(icon.getNameForScoreboard(), team);
        return icon;
    }

    /** Each loaded gun stand maintains its own display, including the two identical core offers. */
    public void tickDisplays() {
        for (var entry : gunIcons.entrySet()) {
            var interaction = entry.getKey();
            if (!interaction.isAlive()) continue;
            var core = coreParts.contains(interaction);
            var display = displayAnchor(interaction, core);
            var position = display.add(0, 0.25, 0);
            if (!world.isChunkLoaded(BlockPos.ofFloored(position))) continue;
            var icon = entry.getValue();
            if (icon.isAlive()) {
                double distance = icon.squaredDistanceTo(core ? position : display);
                if (distance <= (core ? 0.25 : 1)) continue;
            }
            removePart(icon);
            entry.setValue(spawnIcon(hitboxes.get(interaction), position, core));
        }
    }

    public boolean owns(Entity entity) { return hitboxes.containsKey(entity); }

    public void tickHints(List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator()) continue;
            var held = guns.heldAmmo(player);
            Offer nearestGun = null;
            double nearestDistance = 9;
            boolean refillMachine = false;
            for (var entry : hitboxes.entrySet()) {
                var interaction = entry.getKey();
                if (!interaction.isAlive()) continue;
                double distance = interaction.squaredDistanceTo(player);
                if (distance > 9) continue;
                var offer = entry.getValue();
                if (offer.gun == null) refillMachine = true;
                else if (distance <= nearestDistance) {
                    nearestDistance = distance;
                    nearestGun = offer;
                }
            }
            var shopAmmo = nearestGun == null ? null : guns.carriedAmmo(player, nearestGun.gun);
            if (refillMachine && needsRefill(held) || needsRefill(shopAmmo)) {
                actionBar.show(player, MatchActionBar.Priority.SHOP, Text.translatable("zb.shop.actionbar.2"));
            } else if (nearestGun != null) {
                actionBar.show(player, MatchActionBar.Priority.SHOP, Text.translatable("zb.shop.actionbar.1"));
            }
        }
    }

    private static boolean needsRefill(GunModule.HeldAmmo ammo) { return ammo != null && ammo.count() < ammo.capacity(); }

    public void use(ServerPlayerEntity player, Entity entity) {
        Offer offer = hitboxes.get(entity);
        if (offer == null) return;
        long tick = world.getTime();
        if (Long.valueOf(tick).equals(lastUseTick.put(player.getUuid(), tick))) return;
        var held = guns.heldAmmo(player);
        if (offer.gun != null && guns.carriedAmmo(player, offer.gun) != null && (held == null || held.gun().family() != offer.gun)) {
            reject(player, "zb.shop.tellraw.3");
            return;
        }
        if (economy.balance(player.getUuid()) < offer.price) {
            reject(player, "zb.shop.tellraw.1");
            return;
        }
        player.sendMessage(Text.empty(), true);
        if (offer.gun == null || held != null && offer.gun == held.gun().family()) {
            refill(player, offer, held);
            return;
        }
        buy(player, offer, held);
    }

    private void refill(ServerPlayerEntity player, Offer offer, GunModule.HeldAmmo held) {
        if (held == null) {
            reject(player, "zb.shop.tellraw.8");
            return;
        }
        if (held.count() >= held.capacity()) {
            reject(player, "zb.shop.tellraw.5");
            return;
        }
        if (!economy.spend(player.getUuid(), offer.price)) return;
        guns.refillHeld(player);
        player.sendMessage(Text.translatable("zb.shop.tellraw.4", caption(held.gun())), false);
        successSound(player);
    }

    private void buy(ServerPlayerEntity player, Offer offer, GunModule.HeldAmmo held) {
        int slot = LoadoutModule.firstEmptyWeaponSlot(player);
        if (slot < 0 && held != null) slot = player.getInventory().getSelectedSlot();
        if (slot < 0) {
            reject(player, "zb.shop.tellraw.2");
            return;
        }
        if (!economy.spend(player.getUuid(), offer.price)) return;
        var delivered = guns.unlocked(player, offer.gun);
        guns.equip(player, slot, delivered);
        successSound(player);
        player.sendMessage(Text.translatable("zb.shop.tellraw.6", caption(delivered)), false);
        offer.gun.shopStatLines().forEach(line -> player.sendMessage(line, false));
    }

    private static Text caption(Gun gun) { return Text.translatable("zb.shop.tellraw." + gun.id()); }

    private static void successSound(ServerPlayerEntity player) {
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
    }

    private static void reject(ServerPlayerEntity player, String key) {
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
        player.sendMessage(Text.translatable(key), false);
    }

    private void offerPart(Entity entity, boolean core) {
        if (core) coreParts.add(entity);
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private void removePart(Entity entity) {
        parts.remove(entity);
        coreParts.remove(entity);
        if (entity instanceof ItemEntity) {
            var team = entity.getScoreboardTeam();
            if (team != null && ICON_TEAM.equals(team.getName())) {
                world.getScoreboard().removeScoreHolderFromTeam(entity.getNameForScoreboard(), team);
            }
        }
        entity.discard();
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) removePart(entity);
    }

    public void moveArena(int offset) {
        if (shift == offset) return;
        int delta = offset - shift;
        for (var entity : parts) if (!coreParts.contains(entity)) entity.setPosition(entity.getPos().add(delta, 0, 0));
        shift = offset;
    }

    public void stop() {
        stopCore();
        shift = 0;
        for (var entity : Set.copyOf(parts)) removePart(entity);
        gunIcons.clear();
        hitboxes.clear();
        lastUseTick.clear();
    }

    private record Offer(String id, Gun gun, Item icon, int price, double x, double z, float yaw) {}
}
