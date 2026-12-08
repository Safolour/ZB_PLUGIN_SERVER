package zb.pl.mob;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.server.world.ServerWorld;

/** Uses the authored item components for post-Nether fighters. Each mob receives its own stacks. */
public final class CreationGear {
    private static final Map<String, String> SOURCE = read();
    private static final Map<String, EquipmentSlot> SLOTS = Map.of("head", EquipmentSlot.HEAD, "chest", EquipmentSlot.CHEST,
            "legs", EquipmentSlot.LEGS, "feet", EquipmentSlot.FEET, "mainhand", EquipmentSlot.MAINHAND, "offhand", EquipmentSlot.OFFHAND);
    private final Map<String, Map<EquipmentSlot, ItemStack>> loadouts = new HashMap<>();
    private final ServerWorld world;

    public CreationGear(ServerWorld world) { this.world = world; }

    public void equip(MobEntity mob, String id) {
        loadouts.computeIfAbsent(id, this::decode).forEach((slot, stack) -> {
            mob.equipStack(slot, stack.copy());
            mob.setEquipmentDropChance(slot, 0);
        });
    }

    private Map<EquipmentSlot, ItemStack> decode(String id) {
        String authored = Objects.requireNonNull(SOURCE.get(id), id);
        try {
            var data = StringNbtReader.readCompound(authored);
            var ops = world.getRegistryManager().getOps(NbtOps.INSTANCE);
            Map<EquipmentSlot, ItemStack> result = new HashMap<>();
            for (String slot : data.getKeys()) {
                ItemStack stack = ItemStack.CODEC.parse(ops, data.get(slot)).getOrThrow(err -> new IllegalArgumentException(id + "/" + slot + ": " + err));
                result.put(Objects.requireNonNull(SLOTS.get(slot), slot), stack);
            }
            return Map.copyOf(result);
        } catch (CommandSyntaxException failure) {
            throw new IllegalStateException("Cannot read PL equipment for " + id, failure);
        }
    }

    private static Map<String, String> read() {
        try (var stream = Objects.requireNonNull(CreationGear.class.getResourceAsStream("/zb_pl/creation_gear.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Map.copyOf(new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType()));
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot load PL Creation equipment", failure);
        }
    }
}
