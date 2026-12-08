package zb.pl.powerup;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.weapon.GunModule;

/** Match-scoped drops, temporary modifiers and the original pickup presentation. */
public final class PowerupModule {
    private static final Map<String, String> SKINS = loadSkins();
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final GunModule guns;
    private final String entityTag;
    private final UnaryOperator<Vec3d> alignMonsterDrop;
    private final BiConsumer<ServerPlayerEntity, Text> showPickupTitle;
    private final BiConsumer<Vec3d, Integer> purificationSmoke;
    private final Map<Powerup, Integer> timers = new LinkedHashMap<>();
    private final Set<Entity> parts = new HashSet<>();
    private final List<Drop> drops = new ArrayList<>();
    private final ServerBossBar bar = new ServerBossBar(Text.empty(), BossBar.Color.PINK, BossBar.Style.PROGRESS);
    private Runnable repairWindows = () -> {};
    private Runnable refillStoredWeapon = () -> {};
    private Runnable purify = () -> {};
    private Function<ItemEntity, Vec3d> windowDropPosition = Entity::getPos;

    public PowerupModule(ServerWorld world, MatchEconomy economy, GunModule guns, String entityTag,
                         UnaryOperator<Vec3d> alignMonsterDrop, BiConsumer<ServerPlayerEntity, Text> showPickupTitle,
                         BiConsumer<Vec3d, Integer> purificationSmoke) {
        this.world = world;
        this.economy = economy;
        this.guns = guns;
        this.entityTag = entityTag;
        this.alignMonsterDrop = alignMonsterDrop;
        this.showPickupTitle = showPickupTitle;
        this.purificationSmoke = purificationSmoke;
    }

    public void effects(Runnable repairWindows, Runnable purify, Function<ItemEntity, Vec3d> windowDropPosition,
                        Runnable refillStoredWeapon) {
        this.repairWindows = repairWindows;
        this.refillStoredWeapon = refillStoredWeapon;
        this.purify = purify;
        this.windowDropPosition = windowDropPosition;
    }

    public boolean active(Powerup effect) { return timers.containsKey(effect); }

    public int gold(int base) {
        if (base <= 0) return base;
        if (active(Powerup.DOUBLEGOLD)) base *= 2;
        if (active(Powerup.TRIPLEGOLD)) base *= 3;
        if (active(Powerup.QUADRUPLEGOLD)) base *= 4;
        return base;
    }

    public void dropFromMonster(Powerup effect, Vec3d at) { dropFromMonster(effect, at, false); }

    public void dropFromMonster(Powerup effect, Vec3d at, boolean shorter) {
        var point = alignMonsterDrop.apply(at);
        var ground = BlockPos.ofFloored(point).down();
        while (ground.getY() >= world.getBottomY() && world.isAir(ground)) ground = ground.down();
        if (ground.getY() >= world.getBottomY()) {
            drop(effect, new Vec3d(point.x, ground.getY() + 2.5, point.z), shorter);
        }
    }

    public void drop(Powerup effect, Vec3d at, boolean shorter) {
        var item = new ItemStack(effect.icon);
        String skin = SKINS.get(effect.id);
        if (skin != null) {
            var properties = new PropertyMap();
            properties.put("textures", new Property("textures", skin));
            item.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
        }
        var entity = new ItemEntity(world, at.x, at.y, at.z, item, 0, 0, 0);
        entity.addCommandTag(entityTag);
        entity.setNoGravity(true);
        entity.setInvulnerable(true);
        entity.setNeverDespawn();
        entity.setPickupDelayInfinite();
        entity.setCustomName(caption(effect, 0));
        entity.setCustomNameVisible(true);
        parts.add(entity);
        world.spawnEntity(entity);
        drops.add(new Drop(effect, entity, shorter ? 200 : 1200));
    }

    public void tick(int round, List<ServerPlayerEntity> activePlayers, List<ServerPlayerEntity> audience) {
        if (activePlayers.isEmpty()) return;
        timers.replaceAll((effect, remaining) -> remaining - 1);
        timers.values().removeIf(remaining -> remaining <= 0);
        drops.removeIf(drop -> tickDrop(drop, round, activePlayers, audience));
        updateBar(audience);
    }

    public void clearDrops() {
        drops.forEach(drop -> {
            drop.entity.discard();
            parts.remove(drop.entity);
        });
        drops.clear();
    }

    public void clear() {
        parts.forEach(Entity::discard);
        parts.clear();
        drops.clear();
        timers.clear();
        bar.clearPlayers();
        bar.setVisible(false);
    }

    public void onLoad(Entity entity) {
        if (entity.getWorld() == world && entity.getCommandTags().contains(entityTag) && !parts.contains(entity)) entity.discard();
    }

    private boolean tickDrop(Drop drop, int round, List<ServerPlayerEntity> activePlayers, List<ServerPlayerEntity> audience) {
        if (drop.entity.isRemoved()) {
            parts.remove(drop.entity);
            return true;
        }
        drop.ticks--;
        if ((drop.ticks >= 100 && drop.ticks <= 200 && drop.ticks % 20 == 0)
                || drop.ticks > 0 && drop.ticks < 100 && drop.ticks % 10 == 0) {
            drop.white = !drop.white;
            drop.entity.setCustomName(caption(drop.effect, drop.white ? 1 : 0));
        }
        Vec3d previous = drop.entity.getPos();
        Vec3d pos = windowDropPosition.apply(drop.entity);
        if (!pos.equals(previous)) drop.entity.setPosition(pos);
        Box pickup = new Box(pos.x - 0.5, pos.y - 1, pos.z - 0.5, pos.x + 0.5, pos.y + 2, pos.z + 0.5);
        var picker = activePlayers.stream().filter(player -> player.isAlive() && !player.isSpectator()
                && pickup.intersects(player.getBoundingBox()))
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(pos))).orElse(null);
        if (picker != null) apply(drop.effect, round, picker, audience);
        if (picker == null && drop.ticks >= 0) return false;
        parts.remove(drop.entity);
        drop.entity.discard();
        return true;
    }

    private void apply(Powerup effect, int round, ServerPlayerEntity picker, List<ServerPlayerEntity> audience) {
        Text pickerName = Text.literal(picker.getGameProfile().getName());
        Text effectName = Text.translatable(key(effect, 2), Text.empty());
        Text chat = effect.duration > 0 ? Text.translatable("zb.powerup.tellraw.0", pickerName, effectName,
                Text.literal(seconds(effect.duration)).formatted(Formatting.RED))
                : Text.translatable("zb.powerup.tellraw.1", pickerName, effectName);
        for (var player : audience) player.sendMessage(chat, false);
        for (var player : audience) showPickupTitle.accept(player, caption(effect, 3));
        switch (effect) {
            case MAXAMMO -> {
                audience.forEach(guns::refillAll);
                refillStoredWeapon.run();
                audience.forEach(player -> player.playSoundToPlayer(SoundEvents.ENTITY_WOLF_SHAKE, SoundCategory.RECORDS, 10, 1));
            }
            case CARPENTER -> {
                repairWindows.run();
                distributeGold(audience, 100, "zb.powerup.tellraw.4");
                audience.forEach(player -> player.playSoundToPlayer(SoundEvents.BLOCK_ANVIL_USE, SoundCategory.RECORDS, 10, 0));
            }
            case BONUSGOLD -> {
                distributeGold(audience, 500, "zb.powerup.tellraw.3");
                audience.forEach(player -> player.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 10, 0));
            }
            case PURIFICATION -> {
                purify.run();
                for (var player : audience) {
                    player.playSoundToPlayer(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.RECORDS, 10, 2);
                    if (!player.isSpectator()) purificationSmoke.accept(player.getPos(), round);
                }
                for (var mob : guns.targets(world, picker.getPos(), Double.POSITIVE_INFINITY)) purificationSmoke.accept(mob.getPos(), round);
            }
            case INSTAKILL -> audience.forEach(player -> player.playSoundToPlayer(SoundEvents.ENTITY_ZOMBIE_HORSE_DEATH, SoundCategory.RECORDS, 10, 0));
            case DOUBLEGOLD, TRIPLEGOLD, QUADRUPLEGOLD, SHOPPINGSPREE -> {
                if (effect == Powerup.SHOPPINGSPREE) audience.forEach(player -> player.sendMessage(Text.translatable("zb.powerup.tellraw.2"), false));
                audience.forEach(player -> player.playSoundToPlayer(SoundEvents.ENTITY_HORSE_ARMOR.value(), SoundCategory.RECORDS, 10, 0));
            }
        }
        if (effect.duration > 0) timers.put(effect, effect.duration);
    }

    private void distributeGold(List<ServerPlayerEntity> audience, int base, String key) {
        int reward = gold(base);
        for (var player : audience) {
            if (economy.hasAccount(player.getUuid())) economy.award(player.getUuid(), reward);
            player.sendMessage(Text.translatable("zb.item.gold", Text.literal(Integer.toString(reward)).formatted(Formatting.GOLD))
                    .append(Text.translatable(key)), false);
        }
    }

    private void updateBar(List<ServerPlayerEntity> audience) {
        if (timers.isEmpty()) {
            bar.clearPlayers();
            bar.setVisible(false);
            return;
        }
        var name = Text.empty();
        boolean first = true;
        int time = 0;
        for (var timer : timers.entrySet()) {
            name.append(Text.translatable(key(timer.getKey(), 2), first ? Text.empty() : Text.literal(",").formatted(Formatting.GRAY).append(" ")));
            time = Math.max(time, timer.getValue());
            first = false;
        }
        name.append(" ").append(Text.literal("- ").formatted(Formatting.GRAY));
        name.append(Text.literal(seconds(time) + "s").formatted(Formatting.GREEN));
        if (!name.equals(bar.getName())) bar.setName(name);
        for (var member : List.copyOf(bar.getPlayers())) if (!audience.contains(member)) bar.removePlayer(member);
        for (var member : audience) bar.addPlayer(member);
        bar.setVisible(true);
    }

    private static Text caption(Powerup effect, int form) { return Text.translatable(key(effect, form)); }
    private static String key(Powerup effect, int form) { return "zb.powerup." + effect.id + "." + form; }
    private static String seconds(int ticks) { return ticks / 20 + "." + ticks % 20 / 2; }

    private static Map<String, String> loadSkins() {
        try (var stream = Objects.requireNonNull(PowerupModule.class.getResourceAsStream("/zb_pl/powerup_skins.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Map.copyOf(new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType()));
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read power-up skins", failure);
        }
    }

    private static final class Drop {
        final Powerup effect;
        final ItemEntity entity;
        int ticks;
        boolean white;

        Drop(Powerup effect, ItemEntity entity, int ticks) {
            this.effect = effect;
            this.entity = entity;
            this.ticks = ticks;
        }
    }
}
