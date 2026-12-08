package zb.pl.map.monhan;

import java.util.function.Consumer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import zb.pl.shop.lucky.LuckyChest;
import zb.pl.shop.lucky.LuckyGuarantee.Selection;
import zb.pl.shop.lucky.LuckyPrizes.Prize;
import static zb.pl.map.monhan.MonhanDialogue.*;

/** Original reservation pages backed by the chest's shared draw counter and pool. */
final class MonhanLuck {
    private static final String PAGE = "luckychest.";
    private final LuckyChest chest;
    private final MonhanDialogue dialogue;
    private final Consumer<ServerPlayerEntity> main;
    private final Consumer<ServerPlayerEntity> insufficientGold;

    MonhanLuck(LuckyChest chest, MonhanDialogue dialogue, Consumer<ServerPlayerEntity> main,
               Consumer<ServerPlayerEntity> insufficientGold) {
        this.chest = chest;
        this.dialogue = dialogue;
        this.main = main;
        this.insufficientGold = insufficientGold;
    }

    void mainChoices(ServerPlayerEntity player) {
        var state = chest.guarantee();
        var id = player.getUuid();
        if (state.reserved(id) != null) button(player, 3, 12, 7, () -> manage(player));
        else if (state.canReserve(id)) button(player, 3, 0, 6, () -> offer(player));
    }

    private void offer(ServerPlayerEntity player) {
        var state = chest.guarantee();
        if (state.reserved(player.getUuid()) != null) {
            manage(player);
            return;
        }
        if (!state.canReserve(player.getUuid())) {
            main.accept(player);
            return;
        }
        dialogue.begin(player);
        say(player, PAGE + 1, Monhan.gold(chest.guarantee().price()));
        button(player, 3, 2, 1, () -> list(player, false));
        gap(player);
        back(player, 10, 2);
        gap(player);
    }

    private void list(ServerPlayerEntity player, boolean change) {
        dialogue.begin(player);
        say(player, PAGE + (change ? 15 : 3));
        var pool = chest.pool();
        for (int index = 0; index < pool.size(); index += 2) {
            var left = pool.get(index);
            var name = buttonText(player, left, index + 10, change);
            Text row = name;
            if (index + 1 < pool.size()) row = caption(PAGE + "item", name, buttonText(player, pool.get(index + 1), index + 11, change));
            send(player, Text.translatable("zb.dialog.monhan.3", row));
        }
        gap(player);
        back(player, change ? 20 : 9, 1);
        gap(player);
    }

    private Text buttonText(ServerPlayerEntity player, Prize prize, int index, boolean change) {
        return dialogue.clickable(player, shopName(prize), index, () -> choose(player, prize, change));
    }

    private void choose(ServerPlayerEntity player, Prize prize, boolean change) {
        var selection = chest.chooseReservation(player.getUuid(), prize, change);
        if (selection == Selection.NOT_AVAILABLE) {
            main.accept(player);
            return;
        }
        if (selection == Selection.INSUFFICIENT_FUNDS) {
            insufficientGold.accept(player);
            return;
        }
        if (!change) player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
        dialogue.begin(player);
        say(player, PAGE + 4, shopName(prize));
        button(player, 3, 11, 1, () -> manage(player));
        back(player, 5, 2);
    }

    private void manage(ServerPlayerEntity player) {
        if (chest.guarantee().reserved(player.getUuid()) == null) {
            main.accept(player);
            return;
        }
        dialogue.begin(player);
        say(player, PAGE + 13);
        button(player, 3, 14, 1, () -> list(player, true));
        button(player, 3, 17, 2, () -> refund(player));
        gap(player);
        back(player, 16, 3);
        gap(player);
    }

    private void refund(ServerPlayerEntity player) {
        if (!chest.guarantee().cancel(player.getUuid())) {
            main.accept(player);
            return;
        }
        player.playSoundToPlayer(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.RECORDS, 1, 1);
        dialogue.begin(player);
        say(player, PAGE + 18, Monhan.gold(chest.guarantee().price()));
        button(player, 3, 19, 1, () -> main.accept(player));
        gap(player);
    }

    private void back(ServerPlayerEntity player, int option, int index) { button(player, 1, option, index, () -> main.accept(player)); }

    private void button(ServerPlayerEntity player, int color, int option, int index, Runnable action) {
        dialogue.choice(player, color, PAGE + option, index, action);
    }

    private static Text shopName(Prize prize) { return Text.translatable("zb.shop." + prize.id()); }
}
