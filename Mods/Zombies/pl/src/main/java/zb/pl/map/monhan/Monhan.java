package zb.pl.map.monhan;

import zb.pl.settings.PlParticles;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.economy.MatchEconomy;
import zb.pl.shop.lucky.LuckyChest;
import zb.pl.perk.PlayerPerks;
import zb.pl.weapon.GunModule;
import static zb.pl.map.monhan.MonhanDialogue.*;

/** Drives the original in-match dialogue, prices and services through their owning modules. */
public final class Monhan {
    public record Services(Predicate<ServerPlayerEntity> active, IntSupplier round, IntSupplier onlineParticipants,
                           BooleanSupplier hasDead, Runnable revive, BooleanSupplier coreSealed,
                           IntConsumer raiseTemperature, Runnable purify, IntSupplier temperature) {}

    private static final int[] HEAT_CHOICES = {80, 50, 40, 30, 20, 10};
    private static final int AMMO_PRICE = 2000;
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final GunModule guns;
    private final MonhanActor actor;
    private final MonhanDialogue dialogue;
    private final WeaponShowcase showcase;
    private final MonhanLuck luck;
    private final MonhanPerks retiredPerks;
    private final Services services;

    public Monhan(ServerWorld world, MatchEconomy economy, GunModule guns, LuckyChest chest, PlayerPerks perks, Services services) {
        this.world = world;
        this.economy = economy;
        this.guns = guns;
        this.services = services;
        actor = new MonhanActor(world);
        dialogue = new MonhanDialogue(world);
        showcase = new WeaponShowcase(world, guns);
        luck = new MonhanLuck(chest, dialogue, this::main, this::insufficientGold);
        retiredPerks = new MonhanPerks(world, dialogue, perks, services.round, this::main, this::pay);
    }

    public void start() {
        actor.start();
        dialogue.start();
    }

    public boolean use(ServerPlayerEntity player, Entity entity, boolean plainInteraction) {
        if (!actor.owns(entity) && !showcase.owns(entity)) return false;
        if (!plainInteraction || !services.active.test(player)) return true;
        if (actor.owns(entity)) {
            if (actor.nearby(player)) main(player);
        } else {
            showcase.use(player);
        }
        return true;
    }

    public void tick() {
        actor.tick(services.active);
        showcase.tick();
        dialogue.tick(services.active, actor, services.round.getAsInt());
    }

    public void leave(ServerPlayerEntity player) { dialogue.close(player); }

    public void refillStoredWeapon() { showcase.refill(); }

    public void moveArena(int offsetX) {
        actor.moveArena(offsetX);
        // The original case has its own fixed location by the core gate.
    }

    public void onLoad(Entity entity) {
        actor.onLoad(entity);
        showcase.onLoad(entity);
    }

    public void stop() {
        actor.stop();
        dialogue.stop();
        showcase.stop();
    }

    private void main(ServerPlayerEntity player) {
        dialogue.begin(player);
        say(player, "intro." + world.getRandom().nextInt(46));
        choice(player, 3, "ammo.0", 1, () -> ammo(player));
        if (!showcase.exists()) choice(player, 3, "showcase.0", 2, () -> requestShowcase(player));
        else choice(player, 3, "showcase.5", 3, () -> clearShowcase(player));
        if (services.hasDead.getAsBoolean()) choice(player, 3, "revive.0", 4, () -> revive(player));
        if (heatRound()) choice(player, 3, "temperature.0", 5, () -> heatMenu(player));
        luck.mainChoices(player);
        retiredPerks.mainChoice(player);
        gap(player);
        choice(player, 5, "tips.0", 9, () -> tips(player));
        gap(player);
    }

    private void ammo(ServerPlayerEntity player) {
        dialogue.begin(player);
        say(player, "ammo.1", gold(AMMO_PRICE));
        choice(player, 4, "ammo.2", 1, () -> buyAmmo(player));
        gap(player);
        back(player, "ammo.5", 2);
        gap(player);
    }

    private void buyAmmo(ServerPlayerEntity player) {
        if (!pay(player, AMMO_PRICE)) return;
        world.getPlayers().forEach(guns::refillAll);
        refillStoredWeapon();
        announce(player, "ammo");
        world.getPlayers().forEach(recipient -> recipient.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 2, 2));
        dialogue.begin(player);
        say(player, "ammo.3");
        back(player, "ammo.4", 1);
        gap(player);
    }

    private void requestShowcase(ServerPlayerEntity player) {
        if (showcase.exists()) {
            response(player, "showcase.3", 3, "showcase.4");
            return;
        }
        dialogue.begin(player);
        say(player, "showcase.1");
        choice(player, 3, "showcase.2", 1, () -> {
            if (!showcase.exists()) showcase.spawn(player, services.round.getAsInt());
            main(player);
        });
        gap(player);
    }

    private void clearShowcase(ServerPlayerEntity player) {
        if (!showcase.filled()) {
            response(player, "showcase.10", 3, "showcase.4");
            return;
        }
        dialogue.begin(player);
        say(player, "showcase.6");
        choice(player, 4, "showcase.7", 1, () -> {
            if (!showcase.filled()) {
                response(player, "showcase.10", 3, "showcase.4");
                return;
            }
            showcase.clearContents();
            response(player, "showcase.8", 3, "showcase.9");
        });
        gap(player);
        back(player, "showcase.11", 2);
        gap(player);
    }

    private void revive(ServerPlayerEntity player) {
        if (!services.hasDead.getAsBoolean()) return;
        dialogue.begin(player);
        say(player, "revive.1");
        choice(player, 3, "revive.2", 1, () -> revivePrice(player));
        gap(player);
        back(player, "revive.9", 2);
        gap(player);
    }

    private void revivePrice(ServerPlayerEntity player) {
        if (!services.hasDead.getAsBoolean()) {
            response(player, "revive.10", 3, "revive.11");
            return;
        }
        dialogue.begin(player);
        say(player, "revive.3", gold(reviveCost()));
        choice(player, 4, "revive.4", 1, () -> buyRevive(player));
        gap(player);
        back(player, "revive.8", 2);
        gap(player);
    }

    private int reviveCost() { return 1500 + 1000 * services.onlineParticipants.getAsInt(); }

    private void buyRevive(ServerPlayerEntity player) {
        if (!services.hasDead.getAsBoolean()) {
            response(player, "revive.10", 3, "revive.11");
            return;
        }
        if (!pay(player, reviveCost())) return;
        services.revive.run();
        world.getPlayers().forEach(viewer -> viewer.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 1, 1));
        announce(player, "revive");
        player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
        response(player, "revive.5", 3, "revive.6");
    }

    private boolean heatRound() {
        int round = services.round.getAsInt();
        return round >= 21 && round <= 40;
    }

    private void heatMenu(ServerPlayerEntity player) {
        if (!heatRound()) {
            main(player);
            return;
        }
        dialogue.begin(player);
        say(player, "temperature.1");
        choice(player, 3, "temperature.2", 1, () -> heatAmounts(player));
        choice(player, 3, "temperature.19", 2, () -> purificationPrice(player));
        gap(player);
        back(player, "temperature.27", 3);
        gap(player);
    }

    private void heatAmounts(ServerPlayerEntity player) {
        if (!heatRound()) {
            main(player);
            return;
        }
        dialogue.begin(player);
        say(player, "temperature.3");
        for (int i = 0; i < HEAT_CHOICES.length; i++) {
            int degrees = HEAT_CHOICES[i];
            choice(player, 3, "temperature." + (9 - i), i + 1, () -> heatConfirm(player, degrees));
        }
        gap(player);
        back(player, "temperature.18", 7);
        gap(player);
    }

    private void heatConfirm(ServerPlayerEntity player, int degrees) {
        dialogue.begin(player);
        say(player, "temperature." + world.getRandom().nextBetween(10, 11));
        choice(player, 4, "temperature.12", 1, () -> applyHeat(player, degrees));
        gap(player);
        back(player, "temperature.17", 2);
        gap(player);
    }

    private void applyHeat(ServerPlayerEntity player, int degrees) {
        if (!heatRound() || services.coreSealed.getAsBoolean()) {
            main(player);
            return;
        }
        dialogue.begin(player);
        say(player, "temperature." + world.getRandom().nextBetween(13, 14));
        choice(player, 3, "temperature.15", 1, () -> heatAmounts(player));
        gap(player);
        back(player, "temperature.16", 2);
        gap(player);
        for (var viewer : world.getPlayers()) {
            send(viewer, caption("buy.1", player.getDisplayName(), name(), Text.literal(Integer.toString(degrees)).formatted(Formatting.GREEN)));
            viewer.playSoundToPlayer(SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.RECORDS, 1, 0.8f);
        }
        services.raiseTemperature.accept(degrees);
    }

    private void purificationPrice(ServerPlayerEntity player) {
        if (!heatRound()) {
            main(player);
            return;
        }
        dialogue.begin(player);
        say(player, "temperature.20", gold(purificationCost()));
        choice(player, 4, "temperature.21", 1, () -> buyPurification(player));
        gap(player);
        back(player, "temperature.26", 2);
        gap(player);
    }

    private int purificationCost() {
        int round = services.round.getAsInt();
        return round >= 40 ? 3000 : round >= 35 ? 2000 : round >= 30 ? 1500 : round >= 25 ? 1000 : 500;
    }

    private void buyPurification(ServerPlayerEntity player) {
        if (!heatRound()) {
            main(player);
            return;
        }
        if (!pay(player, purificationCost())) return;
        announce(player, "purification");
        for (var viewer : world.getPlayers()) {
            viewer.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 2, 2);
            viewer.playSoundToPlayer(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.PLAYERS, 10, 2);
            PlParticles.other(world, ParticleTypes.CLOUD, true, false, viewer.getX(), viewer.getY() + 1, viewer.getZ(), 30, 0, 0, 0, 0.1);
        }
        services.purify.run();
        var message = Text.translatable("zb.powerup.tellraw.5", services.temperature.getAsInt());
        world.getPlayers().forEach(viewer -> send(viewer, message));
        dialogue.begin(player);
        say(player, "temperature.22");
        choice(player, 3, "temperature.23", 1, () -> heatAmounts(player));
        gap(player);
        back(player, "temperature.24", 2);
        gap(player);
    }

    private void tips(ServerPlayerEntity player) {
        dialogue.begin(player);
        say(player, "tips.1");
        choice(player, 3, "tips.2", 1, () -> tip(player));
        choice(player, 3, "tips.6", 2, () -> enemies(player));
        gap(player);
        back(player, "tips.10", 3);
        gap(player);
    }

    private void tip(ServerPlayerEntity player) {
        dialogue.begin(player);
        var authored = MonhanTips.DATA.tips();
        say(player, authored.get(world.getRandom().nextInt(authored.size())).text());
        choice(player, 3, "tips.3", 1, () -> tip(player));
        choice(player, 3, "tips.4", 2, () -> enemies(player));
        gap(player);
        back(player, "tips.9", 3);
        gap(player);
    }

    private void enemies(ServerPlayerEntity player) {
        dialogue.begin(player);
        say(player, "tips.7");
        for (var enemy : MonhanTips.DATA.enemies()) {
            choice(player, 3, "tips.enemy." + enemy.name() + ".name", enemy.index(), () -> enemy(player, enemy));
        }
        gap(player);
        choice(player, 3, "tips.8", 1, () -> tip(player));
        gap(player);
        back(player, "tips.5", 2);
        gap(player);
    }

    private void enemy(ServerPlayerEntity player, MonhanTips.Enemy enemy) {
        dialogue.begin(player);
        say(player, "tips.enemy.0");
        for (int i = 0; i < enemy.rows().size(); i++) {
            if (i == 2) gap(player);
            send(player, enemy.rows().get(i).text());
        }
        gap(player);
        choice(player, 1, "tips.enemy.1", 1, () -> enemies(player));
        gap(player);
    }

    private boolean pay(ServerPlayerEntity player, int price) {
        if (economy.spend(player.getUuid(), price)) return true;
        insufficientGold(player);
        return false;
    }

    private void insufficientGold(ServerPlayerEntity player) {
        response(player, "nogold." + world.getRandom().nextInt(6), 1, "temperature.27");
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }

    private void response(ServerPlayerEntity player, String message, int color, String next) {
        dialogue.begin(player);
        say(player, message);
        choice(player, color, next, 1, () -> main(player));
        gap(player);
    }

    private void back(ServerPlayerEntity player, String key, int index) { choice(player, 1, key, index, () -> main(player)); }

    private void choice(ServerPlayerEntity player, int color, String key, int index, Runnable action) {
        dialogue.choice(player, color, key, index, action);
    }

    private void announce(ServerPlayerEntity player, String purchase) {
        var line = caption("buy.0", player.getDisplayName(), name(), caption("buy." + purchase));
        world.getPlayers().forEach(viewer -> send(viewer, line));
    }

    static Text gold(int value) {
        return Text.literal(String.format(Locale.US, "%,d", value)).formatted(Formatting.GOLD);
    }
}
