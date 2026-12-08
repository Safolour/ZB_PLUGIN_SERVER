package zb.pl.shop;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.mixin.InteractionBounds;
import zb.pl.presentation.NameMarker;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.KnifeModule;
import zb.pl.weapon.Puncher;

/** PL's paid upgrade machine. Weapons own their upgrade state and replacement. */
public final class UpgradeMachine {
    private static final String TAG = "zb.pl.upgrade_machine";
    private static final int PRICE = 1500;
    private static final String[] RANKS = {"i", "ii", "iii", "iv", "v"};
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final GunModule guns;
    private final KnifeModule knives;
    private final Puncher puncher;
    private final Set<Entity> parts = new HashSet<>();
    private Entity interaction;
    private int shift;

    public UpgradeMachine(ServerWorld world, MatchEconomy economy, GunModule guns, KnifeModule knives, Puncher puncher) {
        this.world = world;
        this.economy = economy;
        this.guns = guns;
        this.knives = knives;
        this.puncher = puncher;
    }

    public void start() {
        stop();
        var hitbox = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        if (hitbox == null) throw new IllegalStateException("Cannot create PL upgrade machine");
        hitbox.refreshPositionAndAngles(307.75, 92.5, 171.5, 180, 0);
        ((InteractionBounds) hitbox).zb$width(1.5f);
        ((InteractionBounds) hitbox).zb$height(1.5f);
        interaction = hitbox;
        add(hitbox);
        add(NameMarker.create(world, new Vec3d(307.5, 95.25, 171.5), TAG, Text.translatable("zb.shop.ultimatemachine")));
        var price = Text.literal("1,500").formatted(Formatting.GOLD).append(Text.translatable("zb.shop.gold"));
        add(NameMarker.create(world, new Vec3d(307.5, 94.875, 171.5), TAG, price));
    }

    public boolean owns(Entity target) { return target == interaction; }

    public void use(ServerPlayerEntity player) {
        if (economy.balance(player.getUuid()) < PRICE) {
            reject(player, "zb.shop.tellraw.1");
            return;
        }
        var held = guns.heldAmmo(player);
        boolean knife = knives.held(player);
        boolean punch = puncher.held(player);
        if (held != null && held.gun().maximum() || knife && knives.upgraded(player) || punch && puncher.upgraded(player)) {
            reject(player, "zb.shop.tellraw.14");
            return;
        }
        if (!knife && !punch && (held == null || held.gun().upgrade() == null)) {
            reject(player, "zb.shop.tellraw.12");
            return;
        }
        if (!economy.spend(player.getUuid(), PRICE)) return;
        String current = knife ? "knife" : punch ? "puncher" : held.gun().id();
        int rank = held == null ? 1 : held.gun().upgradeRank();
        if (knife) knives.upgrade(player);
        else if (punch) puncher.upgrade(player);
        else guns.upgradeHeld(player);
        player.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 1, 1);
        if ("blueprint".equals(current)) return;
        player.sendMessage(Text.translatable("zb.shop.tellraw.13", Text.translatable("zb.shop.tellraw." + current),
                Text.translatable("zb.shop.tellraw." + RANKS[Math.clamp(rank - 1, 0, RANKS.length - 1)])), false);
    }

    public void moveArena(int offset) {
        if (shift == offset) return;
        int delta = offset - shift;
        parts.forEach(entity -> entity.setPosition(entity.getPos().add(delta, 0, 0)));
        shift = offset;
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    public void stop() {
        parts.forEach(Entity::discard);
        parts.clear();
        interaction = null;
        shift = 0;
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private static void reject(ServerPlayerEntity player, String key) {
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
        player.sendMessage(Text.translatable(key), false);
    }
}
