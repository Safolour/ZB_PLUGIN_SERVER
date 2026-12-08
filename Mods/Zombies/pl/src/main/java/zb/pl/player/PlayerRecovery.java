package zb.pl.player;

import zb.pl.player.PlayerAbsorption;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.equipment.LoadoutModule;
import zb.pl.map.PortalLabMap;
import zb.pl.perk.PlayerPerks;
import zb.pl.presentation.ActorVisibility;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.MatchActionBar;
import static zb.pl.presentation.MatchActionBar.Priority.RECOVERY;
import zb.pl.presentation.NameMarker;
import zb.pl.presentation.SleepingPlayer;
import zb.pl.weapon.GunModule;

/** Participant health transitions, downed seat, inventory restore and recovery prompts. */
public final class PlayerRecovery {
    public enum State { ACTIVE, DOWNED, DEAD }
    public record Counts(int downs, int deaths, int saves) {}
    private static final String MARKER_TAG = "zb.pl.recovery";
    private static final double RESCUE_RANGE_SQUARED = 2.5 * 2.5;
    private final Map<UUID, Participant> participants = new HashMap<>();
    private final Set<Entity> markers = new HashSet<>();
    private final Map<Entity, Participant> rescueTargets = new HashMap<>();
    private final ServerWorld world;
    private final MatchActionBar actionBar;
    private final Consumer<ServerPlayerEntity> onDown, onDeath;

    public PlayerRecovery(ServerWorld world, MatchActionBar actionBar, Consumer<ServerPlayerEntity> onDown, Consumer<ServerPlayerEntity> onDeath) {
        this.world = world;
        this.actionBar = actionBar;
        this.onDown = onDown;
        this.onDeath = onDeath;
    }

    public void begin(ServerPlayerEntity player) {
        participants.put(player.getUuid(), new Participant(player));
        player.removeStatusEffect(StatusEffects.INVISIBILITY);
        player.removeStatusEffect(StatusEffects.WEAKNESS);
        player.setHealth(player.getMaxHealth());
        applyCombatEffects(player);
    }

    private static void applyCombatEffects(ServerPlayerEntity player) {
        player.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        player.extinguish();
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SATURATION, -1, 0, false, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, -1, 2, false, false, false));
    }

    public static void clearCombatEffects(ServerPlayerEntity player) {
        player.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(EntityAttributes.BURNING_TIME.value().getDefaultValue());
        player.extinguish();
        player.removeStatusEffect(StatusEffects.SATURATION);
        player.removeStatusEffect(StatusEffects.MINING_FATIGUE);
        player.removeStatusEffect(StatusEffects.REGENERATION);
        PlayerAbsorption.clear(player);
    }

    public State state(UUID player) {
        var member = participants.get(player);
        return member == null ? null : member.state;
    }

    public boolean active(ServerPlayerEntity player) { return state(player.getUuid()) == State.ACTIVE; }

    public Counts counts(UUID player) {
        var member = participants.get(player);
        return member == null ? new Counts(0, 0, 0) : new Counts(member.downs, member.deaths, member.saves);
    }

    public boolean allowsDamage(ServerPlayerEntity player) {
        var member = participants.get(player.getUuid());
        return member != null && member.state == State.ACTIVE && member.grace == 0;
    }

    public boolean consumeDamageGrace(ServerPlayerEntity player) {
        var member = participants.get(player.getUuid());
        if (member == null || member.state != State.ACTIVE || member.grace <= 0) return false;
        member.grace = 0;
        return true;
    }

    public void down(ServerPlayerEntity player, DamageSource damage, List<ServerPlayerEntity> audience) {
        var killer = damage.getAttacker() instanceof net.minecraft.entity.mob.MobEntity enemy ? ActorVisibility.combatName(enemy) : null;
        downWithCause(player, killer, audience);
    }

    public void downWithCause(ServerPlayerEntity player, Text killer, List<ServerPlayerEntity> audience) {
        Participant member = participants.get(player.getUuid());
        if (member == null || member.state != State.ACTIVE) return;
        onDown.accept(player);
        PlayerAbsorption.clear(player);
        member.state = State.DOWNED;
        member.downs++;
        player.closeHandledScreen();
        member.timer = new RecoveryTimer();
        saveEquipment(player, member);
        member.killer = killer;
        member.anchor = PortalLabMap.recoverySeat(world, player.getPos());
        var area = PortalLabMap.areaAt(player.getBoundingBox());
        if (!member.anchor.equals(player.getPos())) {
            player.teleport(world, member.anchor.x, member.anchor.y, member.anchor.z, Set.of(), player.getYaw(), player.getPitch(), true);
        }
        member.yaw = player.getYaw();
        member.pitch = player.getPitch();
        member.player = player;
        player.getInventory().clear();
        PlayerPerks.syncHealthLimit(player);
        player.setHealth(player.getMaxHealth());
        player.changeGameMode(GameMode.SPECTATOR);
        ensureMarkers(player, member);
        member.sleeper.sync(audience);
        Text name = name(player);
        Text areaName = switch (area) {
            case LAB -> Text.translatable("zb.revive.area.lab");
            case CORE -> Text.translatable("zb.revive.area.core").withColor(0xff0000);
            case UNKNOWN -> Text.translatable("zb.revive.area.unknown");
        };
        Text seconds = Text.literal(Integer.toString(RecoveryTimer.BLEED_OUT_TICKS / 20)).formatted(Formatting.YELLOW);
        for (var watcher : audience) {
            String key = watcher == player ? "zb.revive.tellraw.3" : "zb.revive.tellraw.1";
            if (member.killer != null) watcher.sendMessage(Text.translatable(key, name, member.killer, areaName, seconds), false);
            else watcher.sendMessage(Text.translatable(key + "_0", name, areaName, seconds), false);
            MatchNotices.title(watcher, Text.empty(), Text.translatable("zb.revive.title.0", name, Text.empty(), areaName), 20, 60, 20);
            if (watcher != player) watcher.playSoundToPlayer(SoundEvents.ENTITY_ENDER_DRAGON_AMBIENT, SoundCategory.RECORDS, 1, 0);
        }
    }

    public void rejoin(ServerPlayerEntity player) {
        var member = participants.get(player.getUuid());
        if (member == null) return;
        member.player = player;
        if (member.state == State.DOWNED) ensureMarkers(player, member);
        if (member.state == State.DEAD) player.changeGameMode(GameMode.SPECTATOR);
    }

    public void rejoinForNextRound(ServerPlayerEntity player) {
        var member = participants.get(player.getUuid());
        if (member == null) return;
        member.player = player;
        player.getInventory().clear();
        if (member.state != State.DEAD) throw new IllegalStateException("Returning participant was not marked dead on disconnect");
        player.changeGameMode(GameMode.SPECTATOR);
        player.sendMessage(Text.translatable("zb.revive.tellraw.5"), false);
    }

    public void disconnect(ServerPlayerEntity player) {
        var member = participants.get(player.getUuid());
        if (member != null) removeMarkers(member);
    }

    public boolean hasPendingRescue() {
        return participants.values().stream().anyMatch(member -> member.state == State.DOWNED && member.timer.rescuer() != null);
    }

    public boolean clickRescue(ServerPlayerEntity player, Entity clicked) {
        var member = rescueTargets.get(clicked);
        if (member == null) return false;
        if (active(player) && member.timer.rescuer() == null && !rescuing(player.getUuid())) {
            beginRescue(member, player, RecoveryTimer.Method.CLICK);
        }
        return true;
    }

    private boolean rescuing(UUID playerId) {
        return participants.values().stream().anyMatch(member -> member.state == State.DOWNED && playerId.equals(member.timer.rescuer()));
    }

    private void beginRescue(Participant member, ServerPlayerEntity rescuer, RecoveryTimer.Method method) {
        member.timer.start(rescuer.getUuid(), method, PlayerPerks.has(rescuer, "fast_revive"), member.reviveCooldown);
        member.rescuerName = name(rescuer);
    }

    public void tick(List<ServerPlayerEntity> online, boolean naturalHealing) {
        Set<UUID> busy = new HashSet<>();
        for (var player : online) {
            var member = participants.get(player.getUuid());
            if (member == null) continue;
            if (member.grace > 0) member.grace--;
            if (member.reviveCooldown > 0) member.reviveCooldown--;
            if (member.state == State.DOWNED && member.timer.rescuer() != null) busy.add(member.timer.rescuer());
        }
        for (var player : online) {
            var member = participants.get(player.getUuid());
            if (member == null) continue;
            switch (member.state) {
                case DOWNED -> downedTick(player, member, online, busy);
                case DEAD -> actionBar.show(player, RECOVERY, Text.translatable("zb.player.actionbar.0"));
                case ACTIVE -> regenerate(player, member, naturalHealing);
            }
        }
    }

    private static void regenerate(ServerPlayerEntity player, Participant member, boolean naturalHealing) {
        var update = member.regeneration.tick(naturalHealing, PlayerPerks.has(player, "fast_regeneration"));
        if (update == RegenerationClock.Update.IDLE) return;
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 20, 0, false, false, false));
        if (update == RegenerationClock.Update.HEAL && player.getHealth() < player.getMaxHealth()) player.heal(1);
    }

    private void downedTick(ServerPlayerEntity victim, Participant member, List<ServerPlayerEntity> online,
                            Set<UUID> busy) {
        ensureMarkers(victim, member);
        member.sleeper.sync(online);
        List<ServerPlayerEntity> nearby = online.stream()
                .filter(rescuer -> active(rescuer) && !rescuer.isSpectator() && !rescuer.isDisconnected()
                        && rescuer.squaredDistanceTo(member.anchor) <= RESCUE_RANGE_SQUARED)
                .sorted(Comparator.comparingDouble(player -> player.squaredDistanceTo(member.anchor))).toList();
        var timer = member.timer;
        if (timer.method() != RecoveryTimer.Method.SNEAK) {
            if (timer.rescuer() == null) nearby.stream().filter(player -> !player.isSneaking() && !busy.contains(player.getUuid()))
                    .findFirst().ifPresent(player -> actionBar.show(player, RECOVERY, Text.translatable("zb.revive.actionbar.0", name(victim))));
            nearby.stream().filter(player -> player.isSneaking() && (!busy.contains(player.getUuid())
                            || player.getUuid().equals(timer.rescuer())))
                    .findFirst().ifPresent(player -> {
                        busy.remove(timer.rescuer());
                        beginRescue(member, player, RecoveryTimer.Method.SNEAK);
                        busy.add(player.getUuid());
                    });
        }
        UUID rescuerId = timer.rescuer();
        ServerPlayerEntity rescuer = rescuerId == null ? null : online.stream()
                .filter(player -> player.getUuid().equals(rescuerId) && !player.isDisconnected()).findFirst().orElse(null);
        if (timer.method() == RecoveryTimer.Method.SNEAK && (rescuer == null || !rescuer.isSneaking() || !nearby.contains(rescuer))) {
            timer.cancel();
            busy.remove(rescuerId);
        }
        if (timer.rescuer() != null) MatchNotices.refreshTitle(victim, Text.translatable("zb.revive.title.1"), 0, 2, 0);
        switch (timer.tick()) {
            case CONTINUING -> showDownedCountdown(victim, member, rescuer);
            case DEAD -> die(victim, online);
            case RESCUED -> {
                var helper = participants.get(rescuerId);
                if (helper != null) helper.saves++;
                if (rescuer != null && active(rescuer)) {
                    rescuer.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 1, false, false, false));
                }
                Text message = Text.translatable("zb.revive.tellraw.0", member.rescuerName, name(victim));
                online.forEach(player -> player.sendMessage(message, false));
                busy.remove(rescuerId);
                recover(victim);
            }
        }
    }

    private void showDownedCountdown(ServerPlayerEntity victim, Participant member, ServerPlayerEntity rescuer) {
        String seconds = member.timer.seconds();
        boolean rescuing = member.timer.rescuer() != null;
        if (!rescuing) {
            actionBar.show(victim, RECOVERY, Text.translatable("zb.revive.actionbar.1", Text.literal(seconds + "s").formatted(Formatting.YELLOW)));
        } else {
            var remaining = Text.literal(seconds).formatted(Formatting.RED);
            actionBar.show(victim, RECOVERY, Text.translatable("zb.revive.actionbar.3", member.rescuerName, remaining));
            if (rescuer != null && active(rescuer)) actionBar.show(rescuer, RECOVERY, Text.translatable("zb.revive.actionbar.2", name(victim), remaining));
        }
        Text label = Text.translatable(rescuing ? "zb.revive.text.1_0" : "zb.revive.text.1");
        var statusLabel = member.labels.get(1);
        if (!label.equals(statusLabel.getCustomName())) statusLabel.setCustomName(label);
        Text countdown = Text.literal(seconds + "s").formatted(Formatting.RED);
        var countdownLabel = member.labels.get(3);
        if (!countdown.equals(countdownLabel.getCustomName())) countdownLabel.setCustomName(countdown);
    }

    public void die(ServerPlayerEntity victim, List<ServerPlayerEntity> audience) {
        Participant member = participants.get(victim.getUuid());
        if (member == null || member.state != State.DOWNED) return;
        death(victim, member, audience);
    }

    public void eliminate(ServerPlayerEntity victim, Text cause, List<ServerPlayerEntity> audience) {
        Participant member = participants.get(victim.getUuid());
        if (member == null || member.state == State.DEAD) return;
        if (member.state == State.ACTIVE) {
            saveEquipment(victim, member);
            victim.getInventory().clear();
        }
        member.killer = cause;
        death(victim, member, audience);
    }

    private static void saveEquipment(ServerPlayerEntity player, Participant member) {
        member.equipment = new ItemStack[player.getInventory().size()];
        for (int slot = 0; slot < member.equipment.length; slot++) {
            member.equipment[slot] = player.getInventory().getStack(slot).copy();
        }
    }

    private void prepareDeath(ServerPlayerEntity victim, Participant member) {
        victim.closeHandledScreen();
        PlayerAbsorption.clear(victim);
        removeMarkers(member);
        victim.removeStatusEffect(StatusEffects.INVISIBILITY);
        victim.removeStatusEffect(StatusEffects.WEAKNESS);
        member.state = State.DEAD;
        for (int slot = PlayerPerks.FIRST_SLOT; slot <= PlayerPerks.LAST_SLOT; slot++) member.equipment[slot] = LoadoutModule.perkSlot(slot);
        onDeath.accept(victim);
        member.deaths++;
        victim.changeGameMode(GameMode.SPECTATOR);
    }

    private void death(ServerPlayerEntity victim, Participant member, List<ServerPlayerEntity> audience) {
        prepareDeath(victim, member);
        MatchNotices.title(victim, Text.translatable("zb.revive.death.1"), Text.translatable("zb.revive.death.2"), 10, 70, 20);
        actionBar.show(victim, RECOVERY, Text.literal(" "));
        for (var watcher : audience) {
            if (member.killer != null) watcher.sendMessage(Text.translatable("zb.revive.tellraw.2", name(victim), member.killer), false);
            else watcher.sendMessage(Text.translatable("zb.revive.tellraw.4", name(victim)), false);
            watcher.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.RECORDS, 1, 1);
        }
        victim.sendMessage(Text.translatable("zb.revive.tellraw.5"), false);
    }

    public void recover(ServerPlayerEntity player) {
        Participant member = participants.get(player.getUuid());
        if (member == null || member.state == State.ACTIVE) return;
        boolean wasDowned = member.state == State.DOWNED;
        removeMarkers(member);
        if (wasDowned) {
            Vec3d at = member.anchor;
            player.teleport(world, at.x, at.y, at.z, Set.of(), member.yaw, member.pitch, true);
        }
        if (!world.getBlockState(BlockPos.ofFloored(player.getPos())).isAir()) {
            player.teleport(world, player.getX(), player.getY() + 1, player.getZ(), Set.of(), player.getYaw(), player.getPitch(), true);
        }
        player.changeGameMode(GameMode.ADVENTURE);
        player.removeStatusEffect(StatusEffects.INVISIBILITY);
        player.removeStatusEffect(StatusEffects.WEAKNESS);
        applyCombatEffects(player);
        var inventory = player.getInventory();
        inventory.clear();
        for (int slot = 0; slot < member.equipment.length; slot++) inventory.setStack(slot, member.equipment[slot]);
        PlayerPerks.syncHealthLimit(player);
        player.setHealth(player.getMaxHealth() * 0.5f);
        member.equipment = null;
        member.timer = null;
        member.state = State.ACTIVE;
        member.grace = 8;
        member.regeneration.reset(PlayerPerks.has(player, "fast_regeneration"));
        member.reviveCooldown = RecoveryTimer.REVIVE_COOLDOWN_TICKS;
        MatchNotices.resetTitle(player);
        actionBar.withdraw(player, RECOVERY);
    }

    public void relocate(ServerPlayerEntity player, int offsetX) {
        var member = participants.get(player.getUuid());
        Vec3d start = member != null && member.state == State.DOWNED ? member.anchor : player.getPos();
        relocate(player, start.add(offsetX, 0, 0), player.getYaw(), player.getPitch());
    }

    public void relocate(ServerPlayerEntity player, Vec3d destination, float yaw, float pitch) {
        var member = participants.get(player.getUuid());
        boolean downed = member != null && member.state == State.DOWNED;
        if (downed) {
            removeMarkers(member);
            member.anchor = destination;
            member.yaw = yaw;
            member.pitch = pitch;
        }
        player.teleport(world, destination.x, destination.y, destination.z, Set.of(), yaw, pitch, true);
        if (downed) ensureMarkers(player, member);
    }

    public boolean lowerDownedDuringTide(List<ServerPlayerEntity> online) {
        boolean hasDowned = false;
        for (var player : online) {
            var member = participants.get(player.getUuid());
            if (member == null || member.state != State.DOWNED) continue;
            hasDowned = true;
            if (!GunModule.penetrable(world.getBlockState(player.getBlockPos()))) continue;
            member.anchor = member.anchor.add(0, -1, 0);
            if (member.labels != null) member.labels.forEach(label -> label.setPosition(label.getPos().add(0, -1, 0)));
            if (member.hitbox != null) member.hitbox.setPosition(member.anchor);
            if (member.sleeper != null) member.sleeper.move(member.anchor, member.yaw);
        }
        return hasDowned;
    }

    private void ensureMarkers(ServerPlayerEntity victim, Participant member) {
        if (member.labels != null) return;
        Vec3d anchor = member.anchor;
        member.labels = List.of(marker(anchor.add(0, 2.5, 0), Text.translatable("zb.revive.text.0")),
                marker(anchor.add(0, 2.25, 0), Text.translatable("zb.revive.text.1")),
                marker(anchor.add(0, 2, 0), Text.translatable("zb.revive.text.2")),
                marker(anchor.add(0, 1.75, 0), Text.empty()));
        member.sleeper = new SleepingPlayer(world, victim, anchor, member.yaw);
        var hitbox = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        hitbox.setPosition(anchor);
        hitbox.setInteractionWidth(0.7f);
        hitbox.setInteractionHeight(0.3f);
        hitbox.setResponse(true);
        hitbox.addCommandTag(MARKER_TAG);
        markers.add(hitbox);
        rescueTargets.put(hitbox, member);
        member.hitbox = hitbox;
        world.spawnEntity(hitbox);
        var camera = NameMarker.create(world, anchor.add(0, 1.5, 0), MARKER_TAG, null);
        camera.setYaw(member.yaw);
        camera.setPitch(member.pitch);
        markers.add(camera);
        member.camera = camera;
        world.spawnEntity(camera);
        ((DownedCamera) victim).zb$lockCamera(camera);
    }

    private ArmorStandEntity marker(Vec3d position, Text name) {
        var marker = NameMarker.create(world, position, MARKER_TAG, name);
        markers.add(marker);
        world.spawnEntity(marker);
        return marker;
    }

    private void removeMarkers(Participant member) {
        if (member.camera != null) {
            ((DownedCamera) member.player).zb$unlockCamera();
            markers.remove(member.camera);
            member.camera.discard();
            member.camera = null;
        }
        if (member.hitbox != null) {
            rescueTargets.remove(member.hitbox);
            markers.remove(member.hitbox);
            member.hitbox.discard();
            member.hitbox = null;
        }
        if (member.sleeper != null) {
            member.sleeper.discard();
            member.sleeper = null;
        }
        if (member.labels == null) return;
        for (var label : member.labels) {
            markers.remove(label);
            label.discard();
        }
        member.labels = null;
    }

    public void onLoad(Entity entity) {
        if ((entity.getCommandTags().contains(MARKER_TAG) || entity.getCommandTags().contains("zb.pl.recovery_rig"))
                && !markers.contains(entity)) entity.discard();
    }

    public void clear() {
        participants.values().forEach(this::removeMarkers);
        participants.clear();
    }

    private static Text name(ServerPlayerEntity player) { return Text.literal(player.getGameProfile().getName()); }

    private static final class Participant {
        final RegenerationClock regeneration = new RegenerationClock();
        State state = State.ACTIVE;
        RecoveryTimer timer;
        Vec3d anchor;
        float yaw, pitch;
        SleepingPlayer sleeper;
        ArmorStandEntity camera;
        InteractionEntity hitbox;
        ServerPlayerEntity player;
        Text rescuerName;
        ItemStack[] equipment;
        Text killer;
        List<ArmorStandEntity> labels;
        int downs, deaths, saves, grace, reviveCooldown;

        Participant(ServerPlayerEntity player) { this.player = player; }
    }
}
