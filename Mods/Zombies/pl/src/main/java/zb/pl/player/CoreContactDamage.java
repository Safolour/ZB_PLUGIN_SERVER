package zb.pl.player;

import zb.pl.player.PlayerAbsorption;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** Direct damage used by the ridden ghast and the core's display-only lava columns. */
public final class CoreContactDamage {
    private final Map<UUID, Integer> retainedAuraHealth = new HashMap<>();
    private final Predicate<ServerPlayerEntity> active;
    private final BiConsumer<ServerPlayerEntity, Text> down;

    public CoreContactDamage(Predicate<ServerPlayerEntity> active, BiConsumer<ServerPlayerEntity, Text> down) {
        this.active = active;
        this.down = down;
    }

    public void aura(ServerPlayerEntity player, int tenths, Text cause) {
        apply(player, tenths, cause, true);
    }

    public void lava(ServerPlayerEntity player, int tenths, Text cause) {
        apply(player, tenths, cause, false);
    }

    private void apply(ServerPlayerEntity player, int tenths, Text cause, boolean aura) {
        if (!active.test(player)) return;
        var id = player.getUuid();
        float health = player.getHealth();
        int displayed = (int) (health * 10.0);
        int red = displayed;
        if (aura) {
            if (displayed == 10) red = retainedAuraHealth.getOrDefault(id, displayed);
            else retainedAuraHealth.remove(id);
        }
        int goldHundredths = PlayerAbsorption.hundredths(player);
        int gold = goldHundredths / 10;
        if (red + gold <= tenths) {
            retainedAuraHealth.remove(id);
            down.accept(player, cause);
            return;
        }
        int goldSpent = Math.min(gold, tenths);
        if (goldSpent != 0) PlayerAbsorption.spendAtHundredths(player, goldHundredths, goldSpent);
        int redSpent = tenths - goldSpent;
        // The old health helper reaches Minecraft's minimum max-health attribute of one.
        if (aura && red - redSpent < 10) retainedAuraHealth.put(id, red - redSpent);
        if (redSpent != 0) {
            double before = (int) (health * 100_000.0) / 100_000.0;
            player.setHealth((float) Math.max(1, before - redSpent / 10.0));
        }
    }

    public void clear() { retainedAuraHealth.clear(); }
}
