package zb.pl.mob;

import java.util.Comparator;
import java.util.List;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** Original flight to one hover point and subsequent fireball cadence. */
final class BlazeFlight {
    private final ServerWorld world;
    private final MobEntity blaze;
    private final NetherProjectiles projectiles;
    private final Vec3d destination;
    private final double flightStep;
    private final int shotDamage;
    private boolean arrived;
    private int charge;

    BlazeFlight(ServerWorld world, MobEntity blaze, NetherProjectiles projectiles, Vec3d destination,
                boolean guardian, boolean firstRecession) {
        this.world = world;
        this.blaze = blaze;
        this.projectiles = projectiles;
        this.destination = destination;
        this.flightStep = firstRecession ? 0.4 : 0.1;
        this.shotDamage = guardian ? 50 : 80;
        face(destination);
    }

    static Vec3d destination(ServerWorld world, boolean guardian) {
        var random = world.getRandom();
        return new Vec3d((float) (random.nextBetween(2920, 3080) * 0.1), (float) (random.nextBetween(980, 1030) * 0.1),
                (float) (random.nextBetween(1340, guardian ? 1670 : 1430) * 0.1));
    }

    void tick(List<ServerPlayerEntity> active) {
        if (!arrived) {
            var at = blaze.getPos();
            blaze.setPosition(at.add(forward(blaze.getYaw(), blaze.getPitch()).multiply(flightStep)));
            arrived = at.squaredDistanceTo(destination) <= 1;
            if (!arrived) return;
        }
        active.stream().filter(BlazeFlight::adventuring).min(Comparator.comparingDouble(blaze::squaredDistanceTo))
                .ifPresent(player -> face(player.getPos()));
        charge += switch (world.getRandom().nextInt(10)) {
            case 0 -> 4;
            case 1 -> -2;
            default -> 1;
        };
        if (charge < 100 || active.isEmpty()) return;
        charge = 0;
        var at = blaze.getPos();
        var target = active.get(world.getRandom().nextInt(active.size()));
        for (var player : world.getPlayers()) {
            var direction = at.subtract(player.getPos());
            var source = direction.lengthSquared() <= 24 * 24 ? at : player.getPos().add(direction.normalize().multiply(2));
            float volume = direction.lengthSquared() <= 24 * 24 ? 1.5f : 1;
            player.networkHandler.sendPacket(new PlaySoundS2CPacket(
                    RegistryEntry.of(SoundEvents.ENTITY_BLAZE_SHOOT), SoundCategory.RECORDS,
                    source.x, source.y, source.z, volume, 1, world.getRandom().nextLong()));
        }
        projectiles.blazeFireball(at.add(0, 1.2, 0), target.getPos(), shotDamage);
    }

    static Vec3d toward(Vec3d from, Vec3d to) {
        var delta = to.subtract(from);
        float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
        float pitch = (float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN);
        return forward(MathHelper.wrapDegrees(yaw), MathHelper.wrapDegrees(pitch));
    }

    private static Vec3d forward(float yaw, float pitch) {
        float heading = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        float elevation = -pitch * MathHelper.RADIANS_PER_DEGREE;
        var horizontal = MathHelper.cos(elevation);
        return new Vec3d(MathHelper.cos(heading) * horizontal, MathHelper.sin(elevation), MathHelper.sin(heading) * horizontal);
    }

    static boolean adventuring(ServerPlayerEntity player) { return player.interactionManager.getGameMode() == GameMode.ADVENTURE; }

    private void face(Vec3d target) {
        blaze.lookAt(EntityAnchor.FEET, target);
        blaze.setHeadYaw(blaze.getYaw());
        blaze.setBodyYaw(blaze.getYaw());
    }
}
