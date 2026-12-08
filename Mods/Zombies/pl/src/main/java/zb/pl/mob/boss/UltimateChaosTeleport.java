package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** R20 short teleport and the damaging path projected in its windup. */
final class UltimateChaosTeleport {
    private static final List<GridPoint> NEIGHBORS = List.of(new GridPoint(0, 1), new GridPoint(0, -1),
            new GridPoint(1, 0), new GridPoint(-1, 0), new GridPoint(1, 1), new GridPoint(-1, 1),
            new GridPoint(1, -1), new GridPoint(-1, -1));
    private static final List<Vec2f> PATH_OFFSETS = List.of(new Vec2f(1, 0), new Vec2f(-1, 0),
            new Vec2f(0, 1), new Vec2f(0, -1), new Vec2f(1, 1), new Vec2f(1, -1),
            new Vec2f(-1, 1), new Vec2f(-1, -1));
    private final ServerWorld world;
    private final ZombieEntity body;
    private final ObjIntConsumer<ServerPlayerEntity> genericDamage;
    private Vec3d destination;

    UltimateChaosTeleport(ServerWorld world, ZombieEntity body, ObjIntConsumer<ServerPlayerEntity> genericDamage) {
        this.world = world;
        this.body = body;
        this.genericDamage = genericDamage;
    }

    boolean start(List<ServerPlayerEntity> active) {
        var at = body.getPos();
        var players = active.stream().filter(UltimateChaosTeleport::eligible).map(ServerPlayerEntity::getPos).toList();
        var targets = candidates(at, players, pos -> GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(pos))));
        if (targets.isEmpty()) return false;
        destination = targets.get(world.getRandom().nextInt(targets.size()));
        body.lookAt(EntityAnchor.FEET, destination);
        body.setBodyYaw(body.getYaw());
        body.getNavigation().stop();
        body.setAiDisabled(true);
        UltimateChaos.outline(world, body, Formatting.AQUA);
        body.setGlowing(true);
        return true;
    }

    boolean tick(int age, List<ServerPlayerEntity> active) {
        switch (age) {
            case 2 -> {
                UltimateChaos.outline(world, body, Formatting.WHITE);
                var from = body.getPos();
                flash(from);
                sound(from);
                trace(from, active);
            }
            case 3 -> body.refreshPositionAndAngles(destination.x, destination.y, destination.z, body.getYaw(), body.getPitch());
            case 4 -> {
                var arrival = body.getPos();
                sound(arrival);
                flash(arrival);
            }
            case 5 -> UltimateChaos.outline(world, body, Formatting.AQUA);
            case 6 -> {
                clear();
                return true;
            }
            default -> { }
        }
        return false;
    }

    void clear() {
        if (destination == null) return;
        destination = null;
        UltimateChaos.clearOutline(world, body);
        body.setAiDisabled(false);
        body.setGlowing(false);
    }

    static List<Vec3d> candidates(Vec3d origin, List<Vec3d> players, Predicate<Vec3d> passable) {
        Set<GridPoint> visited = new LinkedHashSet<>();
        var start = new GridPoint(0, 0);
        visited.add(start);
        List<GridPoint> frontier = List.of(start);
        for (int distance = 0; distance < 6 && !frontier.isEmpty(); distance++) {
            var next = new ArrayList<GridPoint>();
            for (var base : frontier) {
                for (var neighbor : NEIGHBORS) {
                    var point = new GridPoint(base.x + neighbor.x, base.z + neighbor.z);
                    if (visited.contains(point) || !passable.test(point.at(origin))) continue;
                    visited.add(point);
                    next.add(point);
                }
            }
            frontier = next;
        }
        return visited.stream().map(point -> point.at(origin)).filter(point -> point.squaredDistanceTo(origin) > 36
                || players.stream().anyMatch(player -> player.squaredDistanceTo(point) <= 9)).toList();
    }

    private void trace(Vec3d from, List<ServerPlayerEntity> active) {
        var targets = new LinkedHashSet<ServerPlayerEntity>();
        var random = world.getRandom();
        for (var at : tracePoints(from, destination, () -> random.nextInt(PATH_OFFSETS.size()))) {
            for (var player : active) if (eligible(player) && player.squaredDistanceTo(at) <= 1) targets.add(player);
            var cloud = at.add(0, 1.2, 0);
            PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, cloud, 0, 0, 0);
            PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, cloud, 0, -1, 0.3, 0.3, 0.3, 0);
        }
        for (var player : targets) genericDamage.accept(player, 50);
        for (var player : targets) {
            var feet = player.getPos();
            world.spawnParticles(ParticleTypes.FLASH, false, false, feet.x, feet.y, feet.z, 0, 0, 0, 0, 0);
        }
        for (var player : targets) if (eligible(player)) genericDamage.accept(player, 40);
    }

    static List<Vec3d> tracePoints(Vec3d from, Vec3d destination, IntSupplier nextOffset) {
        float yaw = 0, pitch = 0;
        var at = from;
        var points = new ArrayList<Vec3d>();
        do {
            points.add(at);
            var forward = FunctionLaserEffects.forward(yaw, pitch);
            var up = FunctionLaserEffects.forward(yaw, pitch - 90);
            var left = forward.crossProduct(up).negate();
            var step = PATH_OFFSETS.get(nextOffset.getAsInt());
            at = at.add(forward.multiply(0.1)).add(left.multiply(step.x * 0.07)).add(up.multiply(step.y * 0.07));
            var delta = destination.subtract(at);
            yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        } while (at.squaredDistanceTo(destination) > 0.25);
        return points;
    }

    private void flash(Vec3d at) {
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 0, -1, 0);
    }

    private void sound(Vec3d at) {
        ArenaSound.at(world, at, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.RECORDS, 1, 1);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private record GridPoint(int x, int z) {
        Vec3d at(Vec3d origin) { return origin.add(x, 0, z); }
    }
}
