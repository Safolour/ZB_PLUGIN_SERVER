package zb.pl.map.monhan;

import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.perk.PerkCatalog;
import zb.pl.perk.PerkCatalog.Perk;
import zb.pl.perk.PlayerPerks;
import zb.pl.presentation.ArenaSound;
import static zb.pl.map.monhan.MonhanDialogue.*;

/** Monhan's late offer for the three retired inventory perks. */
final class MonhanPerks {
    private static final int PRICE = 10_000;
    private static final String PAGE = "perk.";
    private final ServerWorld world;
    private final MonhanDialogue dialogue;
    private final PlayerPerks perks;
    private final IntSupplier round;
    private final Consumer<ServerPlayerEntity> main;
    private final BiPredicate<ServerPlayerEntity, Integer> pay;

    MonhanPerks(ServerWorld world, MonhanDialogue dialogue, PlayerPerks perks, IntSupplier round,
                Consumer<ServerPlayerEntity> main, BiPredicate<ServerPlayerEntity, Integer> pay) {
        this.world = world;
        this.dialogue = dialogue;
        this.perks = perks;
        this.round = round;
        this.main = main;
        this.pay = pay;
    }

    void mainChoice(ServerPlayerEntity player) {
        if (round.getAsInt() >= 41) button(player, 3, 0, 8, () -> offer(player));
    }

    private void offer(ServerPlayerEntity player) {
        if (round.getAsInt() < 41) {
            main.accept(player);
            return;
        }
        dialogue.begin(player);
        say(player, PAGE + 1);
        button(player, 3, 2, 1, () -> list(player));
        gap(player);
        back(player, 4, 2);
        gap(player);
    }

    private void list(ServerPlayerEntity player) {
        if (round.getAsInt() < 41) {
            main.accept(player);
            return;
        }
        dialogue.begin(player);
        say(player, PAGE + 3, Monhan.gold(PRICE));
        item(player, "flame_bullet", Formatting.RED, 10);
        item(player, "neutralization_bullet", Formatting.WHITE, 11);
        item(player, "ashes_bullet", Formatting.DARK_GRAY, 12);
        gap(player);
        back(player, 7, 1);
        gap(player);
    }

    private void item(ServerPlayerEntity player, String id, Formatting color, int index) {
        var entry = PerkCatalog.named(id);
        dialogue.choice(player, 3, entry.name().copy().formatted(color), index, () -> buy(player, entry));
    }

    private void buy(ServerPlayerEntity player, Perk perk) {
        if (round.getAsInt() < 41) {
            main.accept(player);
            return;
        }
        if (perks.slot(player, perk) >= 0) {
            reject(player, 8, 9, 10);
            return;
        }
        int slot = perks.free(player);
        if (slot < 0 && PerkCatalog.held(player.getMainHandStack()) != null) slot = player.getInventory().getSelectedSlot();
        if (slot < 0) {
            reject(player, 5, 6, 7);
            return;
        }
        if (!pay.test(player, PRICE)) return;
        perks.equip(player, slot, perk, 1);
        ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.AMBIENT, 1, 2);
        send(player, perk.purchaseMessage(1));
        var notice = caption("buy.0", player.getDisplayName(), name(), perk.name());
        world.getPlayers().forEach(viewer -> send(viewer, notice));
        ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
        dialogue.begin(player);
        say(player, PAGE + 13);
        back(player, 14, 1);
        gap(player);
    }

    private void reject(ServerPlayerEntity player, int response, int list, int back) {
        dialogue.begin(player);
        say(player, PAGE + response);
        button(player, 3, list, 1, () -> list(player));
        gap(player);
        back(player, back, 2);
        gap(player);
        ArenaSound.personal(player, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }

    private void back(ServerPlayerEntity player, int option, int index) { button(player, 1, option, index, () -> main.accept(player)); }

    private void button(ServerPlayerEntity player, int color, int option, int index, Runnable action) {
        dialogue.choice(player, color, PAGE + option, index, action);
    }
}
