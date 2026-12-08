package zb.pl.mob;

import java.util.List;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Each dropship follows an authored circuit and hands its bomb off over the centre of the arena. */
final class DropshipFlight {
    static final Vec3d SPAWN = new Vec3d(300.5, 101, 126.5);
    private static final List<Vec3d> ROUTE = List.of(new Vec3d(297.5, 101, 137.5), new Vec3d(294.5, 102, 142.5),
            new Vec3d(293.5, 103, 148.5), new Vec3d(293.5, 102, 155.5), new Vec3d(295.5, 101, 163.5), new Vec3d(299.5, 102, 167.5),
            new Vec3d(305.5, 102, 166.5), new Vec3d(307.5, 101, 160.5), new Vec3d(308.5, 102, 155.5), new Vec3d(307.5, 103, 149.5),
            new Vec3d(306.5, 102, 144.5), new Vec3d(304.5, 101, 138.5));
    private static final Vec3d DROP = new Vec3d(300.5, 104, 150.5);
    private static final int APPROACH_TICK = 1000;
    private static final int RELEASE_TICK = 10;
    private static final int RETREAT_TICK = 20;

    private final ServerWorld world;
    private final MobEntity ship;
    private final DropshipPayloads.Bomb bomb;
    private final int direction;
    private int waypoint;
    private int age;
    private int hoverAge = -1;

    DropshipFlight(ServerWorld world, MobEntity ship, DropshipPayloads bombs, NetherSpec spec) {
        this.world = world;
        this.ship = ship;
        direction = switch (spec) {
            case DROPSHIP_LEFT -> 1;
            case DROPSHIP_RIGHT -> -1;
            default -> world.getRandom().nextBoolean() ? 1 : -1;
        };
        age = spec == NetherSpec.DROPSHIP_MIDDLE ? APPROACH_TICK - 5 : 0;
        waypoint = direction > 0 ? 0 : ROUTE.size() - 1;
        face(ship.getPos(), ROUTE.get(waypoint));
        bomb = bombs.attach(ship);
        DropshipPayloads.lightning(world, new Vec3d(300.5, 110, 120.5), false);
        var notice = Text.translatable("zb.zombie.spawn", Text.translatable("zb.zombie.name.remains.dropship")).formatted(Formatting.RED);
        for (var player : world.getPlayers()) player.sendMessage(notice, false);
    }

    void tick() {
        if (hoverAge >= 0) {
            if (++hoverAge == RELEASE_TICK) bomb.release();
            if (hoverAge == RETREAT_TICK) retreat();
            return;
        }
        var start = ship.getPos();
        var heading = FunctionLaserEffects.forward(ship.getYaw(), ship.getPitch());
        if (++age <= APPROACH_TICK) {
            ship.setPosition(start.add(heading.multiply(0.12)));
            if (start.squaredDistanceTo(ROUTE.get(waypoint)) <= 1) {
                waypoint = Math.floorMod(waypoint + direction, ROUTE.size());
                face(start, ROUTE.get(waypoint));
            }
        }
        if (age >= APPROACH_TICK) {
            face(start.add(heading.multiply(0.125)), DROP);
            if (start.squaredDistanceTo(DROP) <= 1) hoverAge = 0;
        }
    }

    private void face(Vec3d at, Vec3d target) {
        var delta = target.subtract(at);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        ship.refreshPositionAndAngles(at.x, at.y, at.z, yaw, pitch);
        ship.setHeadYaw(yaw);
    }

    void death() {
        var at = ship.getPos();
        DropshipPayloads.lightning(world, at, false);
        DropshipPayloads.lightning(world, at, false);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 100, -1, 0.5);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 3, -1, 3);
    }

    private void retreat() {
        Vec3d at = ship.getPos();
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 100, -1, 0.4);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 3, -1, 3);
        ArenaSound.at(world, at, SoundEvents.ITEM_TRIDENT_RETURN, SoundCategory.RECORDS, 2, 1);
        ship.discard();
    }

    void clear() { bomb.cancelAttached(); }
}
