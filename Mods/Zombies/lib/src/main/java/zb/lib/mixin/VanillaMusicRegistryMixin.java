package zb.lib.mixin;

import com.mojang.serialization.DynamicOps;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.SerializableRegistries;
import net.minecraft.registry.SerializableRegistries.SerializedRegistryEntry;
import net.minecraft.registry.VersionedIdentifier;
import net.minecraft.server.network.SynchronizeRegistriesTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Send an explicit empty biome playlist to vanilla clients during Zombies server registry sync. */
@Mixin(SynchronizeRegistriesTask.class)
abstract class VanillaMusicRegistryMixin {
    @Redirect(method = "syncRegistryAndTags", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/registry/SerializableRegistries;forEachSyncedRegistry(Lcom/mojang/serialization/DynamicOps;Lnet/minecraft/registry/DynamicRegistryManager;Ljava/util/Set;Ljava/util/function/BiConsumer;)V"))
    private void muteAutomaticMusic(DynamicOps<NbtElement> ops, DynamicRegistryManager registries, Set<VersionedIdentifier> knownPacks,
                                    BiConsumer<RegistryKey<?>, List<SerializedRegistryEntry>> sink) {
        // Known vanilla entries would otherwise be omitted and rebuilt locally with unmodified music settings.
        SerializableRegistries.forEachSyncedRegistry(ops, registries, Set.of(), (key, entries) ->
                sink.accept(key, key.equals(RegistryKeys.BIOME) ? entries.stream().map(VanillaMusicRegistryMixin::mute).toList() : entries));
    }

    private static SerializedRegistryEntry mute(SerializedRegistryEntry entry) {
        if (entry.data().orElse(null) instanceof NbtCompound data) {
            NbtCompound muted = data.copy();
            muted.getCompound("effects").ifPresent(effects -> {
                effects.put("music", new NbtList());
                effects.putFloat("music_volume", 0);
            });
            return new SerializedRegistryEntry(entry.id(), Optional.of(muted));
        }
        return entry;
    }
}
