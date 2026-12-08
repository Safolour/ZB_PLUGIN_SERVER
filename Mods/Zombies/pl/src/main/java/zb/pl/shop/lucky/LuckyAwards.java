package zb.pl.shop.lucky;

import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import zb.pl.presentation.ArenaSound;
import zb.pl.shop.lucky.LuckyPrizes.Prize;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.Puncher;
import zb.pl.weapon.RangedSkill;
import zb.pl.weapon.RangedSkills;

/** Granted items use the same slot and weapon state as the other match transactions. */
public final class LuckyAwards implements LuckyChest.Awards, Predicate<Prize> {
    private final GunModule guns;
    private final Puncher puncher;
    private final RangedSkills skills;
    private final ToIntFunction<ServerPlayerEntity> firstEmptyWeaponSlot;

    public LuckyAwards(GunModule guns, Puncher puncher, RangedSkills skills,
                       ToIntFunction<ServerPlayerEntity> firstEmptyWeaponSlot) {
        this.guns = guns;
        this.puncher = puncher;
        this.skills = skills;
        this.firstEmptyWeaponSlot = firstEmptyWeaponSlot;
    }

    @Override
    public boolean test(Prize prize) {
        return switch (prize.type()) {
            case "gun" -> Gun.named(prize.id()) != null;
            case "melee" -> prize.id().equals("puncher");
            case "skill" -> RangedSkill.named(prize.id()) != null;
            default -> false;
        };
    }

    @Override
    public int claim(ServerPlayerEntity player, Prize prize) {
        if (!test(prize)) throw new IllegalArgumentException("Unsupported lucky reward " + prize.id());
        return switch (prize.type()) {
            case "melee" -> equipment(player, prize, puncher.grant(player));
            case "skill" -> equipment(player, prize, skills.grant(player, RangedSkill.named(prize.id())));
            case "gun" -> gun(player, Gun.named(prize.id()));
            default -> throw new IllegalArgumentException(prize.type());
        };
    }

    private int gun(ServerPlayerEntity player, Gun gun) {
        var held = guns.heldAmmo(player);
        if (held != null && held.gun().family() == gun.family()) {
            if (held.count() >= held.capacity()) return 8;
            announce(player, LuckyPrizes.name(held.gun().id()));
            guns.refillHeld(player);
            successSound(player);
            return 0;
        }
        if (guns.carriedAmmo(player, gun) != null) return 9;
        int free = firstEmptyWeaponSlot.applyAsInt(player);
        if (free < 0 && held == null) return 10;
        int slot = free >= 0 ? free : player.getInventory().getSelectedSlot();
        var stats = guns.equipOffer(player, slot, gun);
        successSound(player);
        announce(player, LuckyPrizes.name(gun.id()));
        stats.forEach(line -> player.sendMessage(line, false));
        return 0;
    }

    private static int equipment(ServerPlayerEntity player, Prize prize, int rejection) {
        if (rejection == 0) {
            successSound(player);
            announce(player, prize.name());
        }
        return rejection;
    }

    private static void announce(ServerPlayerEntity player, Text name) {
        player.sendMessage(Text.translatable("zb.luckychest.tellraw.11", name), false);
    }

    private static void successSound(ServerPlayerEntity player) {
        ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
    }
}
