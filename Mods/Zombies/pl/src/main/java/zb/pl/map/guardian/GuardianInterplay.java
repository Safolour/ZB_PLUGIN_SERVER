package zb.pl.map.guardian;

import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.NameMarker;

/** Distance-dependent armor and the labels above the paired R30 guardians. */
final class GuardianInterplay {
    private static final Text FORTIFIED = Text.translatable("zb.zombie.guardian.interplay.0").withColor(0xff7f7f);
    private static final Text WEAK = Text.translatable("zb.zombie.guardian.interplay.1").withColor(0x7fffcc);
    private final ServerWorld world;
    private final Consumer<Entity> spawn, remove;
    private ArmorStandEntity crimsonLabel, warpedLabel;
    private int age;

    GuardianInterplay(ServerWorld world, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.spawn = spawn;
        this.remove = remove;
    }

    void tick(GuardianFighter crimson, GuardianFighter warped) {
        if (crimsonLabel == null) {
            crimsonLabel = label(crimson);
            warpedLabel = label(warped);
        }
        position(crimsonLabel, crimson);
        position(warpedLabel, warped);
        if (++age <= 20) return;
        double distanceSquared = crimson.body().squaredDistanceTo(warped.body());
        update(crimsonLabel, crimson, crimsonFortified(distanceSquared));
        update(warpedLabel, warped, warpedFortified(distanceSquared));
    }

    static boolean crimsonFortified(double distanceSquared) { return distanceSquared <= 12 * 12; }
    static boolean warpedFortified(double distanceSquared) { return distanceSquared > 15 * 15; }

    void clear() {
        if (crimsonLabel == null) return;
        remove.accept(crimsonLabel);
        remove.accept(warpedLabel);
        crimsonLabel = null;
        warpedLabel = null;
        age = 0;
    }

    private ArmorStandEntity label(GuardianFighter fighter) {
        var marker = NameMarker.create(world, fighter.body().getPos(), GuardianEncounter.TAG, Text.empty(), false);
        spawn.accept(marker);
        return marker;
    }

    private static void position(ArmorStandEntity label, GuardianFighter fighter) {
        if (fighter.body().getCommandTags().contains("bossbar")) label.setPosition(fighter.body().getPos().add(0, 3, 0));
        else label.setPosition(Vec3d.ZERO);
    }

    private static void update(ArmorStandEntity label, GuardianFighter fighter, boolean fortified) {
        var text = fortified ? FORTIFIED : WEAK;
        if (text.equals(label.getCustomName())) return;
        label.setCustomName(text);
        if (!fighter.shielded()) fighter.armor().setPoints(fortified ? 50 : 0);
    }
}
