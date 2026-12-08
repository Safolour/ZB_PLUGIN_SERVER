package zb.lobby.settings;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;

/** Applies the committed night-vision preference on the game thread. */
public final class NightVisionModule {
    private static final int DURATION = 30 * 20;
    private static final int REFRESH_AFTER = 5 * 20;
    private final Predicate<UUID> enabled;
    private final Set<UUID> granted = new HashSet<>();

    public NightVisionModule(Predicate<UUID> enabled) {
        this.enabled = enabled;
    }

    public void tick(Iterable<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            if (!enabled.test(player.getUuid())) {
                clear(player);
                continue;
            }
            StatusEffectInstance current = player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (current == null || (!current.isInfinite() && current.getDuration() <= DURATION - REFRESH_AFTER)) {
                if (player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, DURATION,
                        0, false, false, false))) {
                    granted.add(player.getUuid());
                }
            }
        }
    }

    public void clear(ServerPlayerEntity player) {
        if (granted.remove(player.getUuid())) {
            player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }
}
