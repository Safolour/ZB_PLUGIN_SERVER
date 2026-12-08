package zb.pl.debug;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.serialization.JsonOps;
import zb.pl.perk.PlayerPerks;
import zb.pl.weapon.BlueprintRoll;
import zb.pl.weapon.GunModule;

/** Saves player inventory, carried effects and Java-side firearm state as one named kit. */
public final class KitModule {
    private static final Gson GSON = new Gson();
    private final KitStore store;
    private final GunModule guns;
    private final PlayerPerks perks;

    public KitModule(KitStore store, GunModule guns, PlayerPerks perks) {
        this.store = store; this.guns = guns; this.perks = perks;
    }

    public String defaultName() { return LocalDate.now(ZoneId.of("Asia/Shanghai")).toString(); }

    public void save(MinecraftServer server, ServerPlayerEntity player, String name) throws SQLException {
        store.save(player.getUuid(), name, encode(server, player));
    }

    public boolean load(MinecraftServer server, ServerPlayerEntity player, String name) throws SQLException {
        String payload = store.load(player.getUuid(), name);
        if (payload == null) return false;
        var root = GSON.fromJson(payload, JsonObject.class);
        var ops = server.getRegistryManager().getOps(JsonOps.INSTANCE);
        var inventory = player.getInventory();
        inventory.clear();
        var stacks = root.getAsJsonArray("inventory");
        for (int slot = 0; slot < Math.min(inventory.size(), stacks.size()); slot++) {
            JsonElement element = stacks.get(slot);
            if (element == null || element.isJsonNull()) continue;
            ItemStack stack = ItemStack.CODEC.parse(ops, element).getOrThrow(error -> new IllegalArgumentException("Bad kit item: " + error));
            inventory.setStack(slot, stack);
        }
        var savedEffects = root.getAsJsonArray("effects");
        player.clearStatusEffects();
        if (savedEffects != null) for (JsonElement element : savedEffects) {
            StatusEffectInstance effect = StatusEffectInstance.CODEC.parse(ops, element).getOrThrow(error -> new IllegalArgumentException("Bad kit effect: " + error));
            player.addStatusEffect(effect);
        }
        player.setExperienceLevel(root.get("level").getAsInt());
        player.setExperiencePoints(root.get("points").getAsInt());
        player.experienceProgress = root.get("progress").getAsFloat();
        var gunsData = root.getAsJsonArray("guns");
        var kitGuns = new ArrayList<GunModule.KitGun>();
        if (gunsData != null) for (JsonElement element : gunsData) {
            var gun = element.getAsJsonObject();
            int slot = gun.get("slot").getAsInt();
            BlueprintRoll blueprint = gun.has("blueprint")
                    ? BlueprintRoll.decode(gun.getAsJsonObject("blueprint"), blueprintLines(inventory.getStack(slot))) : null;
            kitGuns.add(new GunModule.KitGun(slot, gun.get("id").getAsString(),
                    gun.get("ammo").getAsInt(), gun.get("loaded").getAsInt(), gun.get("fired").getAsInt(),
                    gun.get("ash").getAsFloat(), blueprint));
        }
        perks.refresh(player);
        guns.restoreKitGuns(player, kitGuns);
        player.getInventory().markDirty();
        return true;
    }

    public List<String> list(ServerPlayerEntity player) throws SQLException { return store.list(player.getUuid()); }
    public boolean rename(ServerPlayerEntity player, String oldName, String newName) throws SQLException { return store.rename(player.getUuid(), oldName, newName); }
    public boolean delete(ServerPlayerEntity player, String name) throws SQLException { return store.delete(player.getUuid(), name); }

    private static List<net.minecraft.text.Text> blueprintLines(ItemStack item) {
        var lore = item.get(DataComponentTypes.LORE);
        if (lore == null) throw new IllegalArgumentException("Saved Blueprint has no lore");
        return BlueprintRoll.linesFromItemLore(lore.lines());
    }

    private String encode(MinecraftServer server, ServerPlayerEntity player) {
        var ops = server.getRegistryManager().getOps(JsonOps.INSTANCE);
        var root = new JsonObject();
        var inventory = new JsonArray();
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            inventory.add(stack.isEmpty() ? JsonNull.INSTANCE : ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());
        }
        root.add("inventory", inventory);
        var effects = new JsonArray();
        for (StatusEffectInstance effect : player.getStatusEffects()) effects.add(StatusEffectInstance.CODEC.encodeStart(ops, effect).getOrThrow());
        root.add("effects", effects);
        root.addProperty("level", player.experienceLevel);
        root.addProperty("points", player.totalExperience);
        root.addProperty("progress", player.experienceProgress);
        var guns = new JsonArray();
        for (var gun : this.guns.kitGuns(player)) {
            var saved = new JsonObject();
            saved.addProperty("slot", gun.slot()); saved.addProperty("id", gun.id());
            saved.addProperty("ammo", gun.ammo()); saved.addProperty("loaded", gun.loaded());
            saved.addProperty("fired", gun.fired()); saved.addProperty("ash", gun.ashReserve());
            if (gun.blueprint() != null) saved.add("blueprint", gun.blueprint().encode());
            guns.add(saved);
        }
        root.add("guns", guns);
        return GSON.toJson(root);
    }
}
