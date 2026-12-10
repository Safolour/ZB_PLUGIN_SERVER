package zb.pl.map.firelord.escape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.map.firelord.FirelordVisuals;
import zb.pl.player.SkillDamage;

/** Moves the actual ridden ghast along locally selected, authored route nodes. */
final class EscapeChase {
    private static final Set<PositionFlag> TELEPORT_FLAGS = PositionFlag.combine(PositionFlag.ROT, PositionFlag.DELTA,
            Set.of(PositionFlag.X, PositionFlag.Y, PositionFlag.Z));
    private static final int AURA_RANGE_SQUARED = 12 * 12;
    private static final int AURA_DAMAGE = 5;
    private static final Text AURA = Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.neutralization"),
            Text.translatable("zb.zombie.name.neutralization.area"));
    private final ServerWorld world;
    private final EscapeDoors doors;
    private final SkillDamage.Sink damage;
    private final Map<UUID, EscapeRooms> participants = new HashMap<>();
    private EscapeRooms ghastRoom = new EscapeRooms();
    private GhastEntity ghast;
    private Vec3d target = EscapeLayout.PL.route().get(0).point();
    private int next, hitTicks;
    private boolean firstEast, fast;

    EscapeChase(ServerWorld world, EscapeDoors doors, SkillDamage.Sink damage) {
        this.world = world;
        this.doors = doors;
        this.damage = damage;
    }

    void start(GhastEntity ghast, ZombieEntity lord) {
        clear();
        this.ghast = ghast;
        ghast.setVelocity(Vec3d.ZERO);
        if (lord != null && lord.isAlive()) lord.startRiding(ghast, true);
    }

    boolean owns(GhastEntity body) { return body != null && body == ghast; }

    void hit() {
        if (!fast && ghast != null) hitTicks = 40;
    }

    /** Returns false upon contacting a closed door or reaching the end of the chase route. */
    boolean tick(List<ServerPlayerEntity> active) {
        if (ghast == null || !ghast.isAlive()) return true;
        var at = ghast.getPos();
        steer(at);
        if (doors.touchesClosedDoor(at)) return false;
        var direction = target.subtract(at);
        var room = ghastRoom.at(at.x, at.z);
        var adventurers = active.stream().filter(player -> player.isAlive() && !player.isRemoved()
                && player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
        var adventurerRooms = new ArrayList<EscapeRooms.Room>(adventurers.size());
        for (var player : adventurers) {
            adventurerRooms.add(participants.computeIfAbsent(player.getUuid(), ignored -> new EscapeRooms())
                    .at(player.getX(), player.getZ()));
        }
        fast = EscapeRooms.fast(room, adventurerRooms, gate -> doors.state(gate) == EscapeDoors.State.OPEN);
        double speed = fast ? 0.075 : hitTicks > 0 ? 0.010 : adventurers.size() <= 1 ? 0.015 : 0.035;
        for (var player : adventurers) {
            if (player.squaredDistanceTo(at) <= AURA_RANGE_SQUARED) damage.hit(player, AURA_DAMAGE, AURA);
        }
        if (hitTicks > 0) --hitTicks;
        if (next >= 100 && direction.lengthSquared() <= speed * speed) {
            boolean terminal = EscapeLayout.PL.route().get(next).next() < 0;
            if (terminal || next < 600) {
                boolean arrived = move(target, ghast.getYaw(), ghast.getPitch());
                return !terminal || !arrived;
            }
        }
        var aim = FirelordVisuals.aim(direction);
        move(at.add(aim.forward().multiply(speed)), aim.yaw(), aim.pitch());
        return true;
    }

    private boolean move(Vec3d destination, float yaw, float pitch) {
        var offset = destination.subtract(ghast.getPos());
        float yawChange = MathHelper.wrapDegrees(yaw - ghast.getYaw());
        float pitchChange = MathHelper.wrapDegrees(pitch - ghast.getPitch());
        if (!ghast.teleport(world, offset.x, offset.y, offset.z, TELEPORT_FLAGS, yawChange, pitchChange, true)) return false;
        ghast.setVelocity(ghast.getVelocity().multiply(1, 0, 1));
        ghast.setOnGround(true);
        return true;
    }

    void clear() {
        ghast = null;
        ghastRoom = new EscapeRooms();
        participants.clear();
        next = hitTicks = 0;
        target = EscapeLayout.PL.route().get(0).point();
        firstEast = fast = false;
    }

    private void steer(Vec3d at) {
        if (next == 0 && reached(at, EscapeLayout.PL.route().get(0))) {
            firstEast = choose("1a", "1b");
            next = firstEast ? 100 : 200;
        }
        advanceWithin(at, 100, 200);
        advanceWithin(at, 200, 300);
        if (next == 300) {
            boolean east = choose("4a", "4b");
            next = east ? (firstEast ? 450 : 400) : (firstEast ? 550 : 500);
        }
        advanceWithin(at, 450, 500);
        advanceWithin(at, 400, 450);
        advanceWithin(at, 550, 600);
        advanceWithin(at, 500, 550);
        advanceWithin(at, 600, 700);
        advanceWithin(at, 700, 800);
    }

    private void advanceWithin(Vec3d at, int start, int end) {
        while (next >= start && next < end) {
            var node = EscapeLayout.PL.route().get(next);
            target = node.point();
            if (node.next() < 0 || !reached(at, node)) return;
            next = node.next();
        }
    }

    private static boolean reached(Vec3d at, EscapeLayout.Node node) {
        return at.squaredDistanceTo(node.point()) <= node.tolerance() * node.tolerance();
    }

    private boolean choose(String east, String south) {
        var a = doors.state(east);
        var b = doors.state(south);
        boolean randomChoice = world.getRandom().nextBoolean();
        return a != b ? a.ordinal() > b.ordinal() : randomChoice;
    }
}
