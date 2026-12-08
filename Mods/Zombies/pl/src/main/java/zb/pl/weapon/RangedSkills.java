package zb.pl.weapon;

import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.RangedSkill;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import java.util.function.ToIntFunction;

/** Players' skill slot, cooldowns and the effects of active healing, lightning and attraction. */
public final class RangedSkills {
    private static final int AIM_SAMPLES = 40;
    private final GunModule guns;
    private final GravityVortices vortices;
    private final LightningStrike lightning;
    private final Predicate<ServerPlayerEntity> active;
    private final ToIntFunction<ServerPlayerEntity> emptySlot;
    private final Map<UUID, EnumMap<RangedSkill, Integer>> cooldowns = new HashMap<>();
    private final Set<UUID> pressed = new HashSet<>();

    public RangedSkills(GunModule guns, GravityVortices vortices, LightningStrike lightning, Predicate<ServerPlayerEntity> active, ToIntFunction<ServerPlayerEntity> emptySlot) {
        this.guns = guns;
        this.vortices = vortices;
        this.lightning = lightning;
        this.active = active;
        this.emptySlot = emptySlot;
    }

    public int grant(ServerPlayerEntity player, RangedSkill skill) {
        int empty = emptySlot.applyAsInt(player);
        if (empty < 0 && RangedSkill.of(player.getMainHandStack()) == null
                && RangedSkill.of(player.getOffHandStack()) == null) return 14;
        int slot = empty;
        for (int index = 0; index < 9; index++) {
            if (RangedSkill.of(player.getInventory().getStack(index)) != null) {
                slot = index;
                break;
            }
        }
        if (slot < 0) return 14;
        if (RangedSkill.of(player.getInventory().getStack(slot)) == RangedSkill.ECHO) guns.clearEcho(player);
        equip(player, slot, skill);
        return 0;
    }

    public void equip(ServerPlayerEntity player, int slot, RangedSkill skill) {
        var clocks = cooldowns.get(player.getUuid());
        if (clocks != null) clocks.remove(skill);
        player.getInventory().setStack(slot, skill.item());
        if (skill == RangedSkill.ECHO) guns.prepareEcho(player, slot);
    }

    public boolean use(ServerPlayerEntity player) {
        if (!active.test(player)) return false;
        var skill = RangedSkill.of(player.getMainHandStack());
        if (skill == null || skill == RangedSkill.ECHO) return false;
        if (!pressed.add(player.getUuid())) return true;
        int remaining = remaining(player, skill);
        if (remaining > 0) {
            int suffix = switch (skill) {
                case HEAL -> 6;
                case LIGHTNING_ROD, GYROKINETIC_WAND -> 3;
                default -> throw new IllegalStateException("Unknown cooldown for " + skill);
            };
            error(player, skill, suffix, Text.literal(Integer.toString(remaining / 20 + 1)).formatted(Formatting.RED),
                    Text.translatable("zb.item.skill.tellraw." + skill.id() + ".1"));
            return true;
        }
        boolean cast = switch (skill) {
            case HEAL -> heal(player);
            case LIGHTNING_ROD -> lightning(player);
            case GYROKINETIC_WAND -> attract(player);
            default -> false;
        };
        if (cast) {
            int ticks = switch (skill) {
                case HEAL -> guns.hasPerk(player, WeaponPerks.Kind.FAST_REGENERATION) ? 400 : skill.cooldown();
                case LIGHTNING_ROD -> guns.hasPerk(player, WeaponPerks.Kind.LIGHTNING_BULLET) ? 100 : skill.cooldown();
                case GYROKINETIC_WAND -> guns.hasPerk(player, WeaponPerks.Kind.GRAVITY_BULLET) ? 300 : skill.cooldown();
                default -> skill.cooldown();
            };
            cooldowns.computeIfAbsent(player.getUuid(), ignored -> new EnumMap<>(RangedSkill.class)).put(skill, ticks);
            var stack = player.getMainHandStack();
            skill.displayCooldown(stack, ticks - 1);
            player.getInventory().markDirty();
        }
        return true;
    }

    public void tick(List<ServerPlayerEntity> players) {
        for (var player : players) {
            if (!active.test(player)) continue;
            var clocks = cooldowns.get(player.getUuid());
            if (clocks == null) continue;
            clocks.replaceAll((skill, ticks) -> Math.max(0, ticks - 1));
            for (int slot = 0; slot < 9; slot++) {
                var item = player.getInventory().getStack(slot);
                var skill = RangedSkill.of(item);
                if (skill == null || skill == RangedSkill.ECHO) continue;
                int ticks = clocks.getOrDefault(skill, 0);
                if (ticks % 20 == 19 || ticks == 0) {
                    int before = item.getCount();
                    skill.displayCooldown(item, ticks);
                    if (before != item.getCount() || ticks == 0 && clocks.containsKey(skill)) player.getInventory().markDirty();
                }
            }
            clocks.values().removeIf(ticks -> ticks == 0);
            if (clocks.isEmpty()) cooldowns.remove(player.getUuid());
        }
        pressed.clear();
        vortices.tick();
    }

    public void onLoad(Entity entity) { vortices.onLoad(entity); }

    public void clear() {
        cooldowns.clear();
        pressed.clear();
        vortices.clear();
    }

    private int remaining(ServerPlayerEntity player, RangedSkill skill) {
        var clocks = cooldowns.get(player.getUuid());
        return clocks == null ? 0 : clocks.getOrDefault(skill, 0);
    }

    private boolean heal(ServerPlayerEntity player) {
        var world = player.getWorld();
        Text skill = Text.translatable("zb.item.skill.tellraw.heal.0");
        boolean self = player.getHealth() < player.getMaxHealth();
        if (self) player.heal(16);
        int others = 0;
        for (var other : world.getPlayers()) {
            if (other == player || !active.test(other) || other.squaredDistanceTo(player) > 25 || other.getHealth() >= other.getMaxHealth()) continue;
            other.heal(8);
            other.sendMessage(Text.translatable("zb.item.skill.heal.tellraw.5", player.getDisplayName(), skill), false);
            others++;
        }
        if (!self && others == 0) {
            error(player, RangedSkill.HEAL, 7);
            return false;
        }
        int suffix = others == 0 ? 0 : self ? (others == 1 ? 3 : 4) : (others == 1 ? 1 : 2);
        Text count = Text.literal(Integer.toString(others)).formatted(Formatting.GREEN);
        player.sendMessage(others == 0 ? Text.translatable("zb.item.skill.heal.tellraw.0", skill)
                : Text.translatable("zb.item.skill.heal.tellraw." + suffix, count, skill), false);
        return true;
    }

    private boolean lightning(ServerPlayerEntity player) {
        var target = guns.lightningRodTarget(player, AIM_SAMPLES);
        if (target == null) {
            error(player, RangedSkill.LIGHTNING_ROD, 2);
            return false;
        }
        lightning.fromRod(player, target);
        return true;
    }

    private boolean attract(ServerPlayerEntity player) {
        var world = player.getWorld();
        var sample = player.getEyePos();
        var forward = FunctionLaserEffects.forward(player.getYaw(), player.getPitch());
        var step = forward.multiply(0.5);
        for (int index = 0; index < AIM_SAMPLES; index++, sample = sample.add(step)) {
            if (GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(sample)))) continue;
            vortices.forWand(world, sample.subtract(forward));
            return true;
        }
        return false;
    }

    private static void error(ServerPlayerEntity player, RangedSkill skill, int option, Object... arguments) {
        player.sendMessage(Text.translatable("zb.item.skill." + skill.id() + ".tellraw." + option, arguments), false);
        player.playSoundToPlayer(SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }
}
