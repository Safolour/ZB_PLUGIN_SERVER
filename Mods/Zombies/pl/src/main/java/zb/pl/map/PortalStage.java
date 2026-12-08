package zb.pl.map;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.ArenaSound;

/** Replays the laboratory portal's authored block strips at the original intervals. */
public final class PortalStage {
    private static final int FIRST_SOURCE_X = 296;
    private static final int LAST_SOURCE_X = 304;
    private static final int SOURCE_BASE_Y = 105;
    private static final int DESTINATION_Y = 100;
    private static final int DESTINATION_Z = 130;
    private static final Vec3d PORTAL_CUE_ORIGIN = new Vec3d(300.5, 99, 131.5);
    private static final int[] CUES = {0, 5, 10, 40, 45, 50, 80, 85, 90, 120, 125, 130, 160, 165, 170};

    private static final List<Vec3d> SPAWNERS = List.of(new Vec3d(299.5, 100, 127.5), new Vec3d(300.5, 100, 127.5),
            new Vec3d(301.5, 100, 127.5), new Vec3d(299.5, 100, 127.5), new Vec3d(300.5, 100, 127.5), new Vec3d(301.5, 100, 127.5));
    private static final List<Vec3d> GIANT_POINTS = List.of(new Vec3d(300.5, 92, 136.5), new Vec3d(300.5, 92, 150.5), new Vec3d(300.5, 92, 143.5));
    private static final List<Clamp> PLAYER_CLAMPS = List.of(
            new Clamp(new Box(296.5, 100, 127.999, 305.5, 105, 131.999), 132.5),
            new Clamp(new Box(291.5, 105, 160.999, 310.5, 110, 162.499), 163.5),
            new Clamp(new Box(291.5, 105, 160.5, 310.5, 110, 162), 159.5),
            new Clamp(new Box(291.5, 105, 138.999, 310.5, 110, 140.499), 141.5),
            new Clamp(new Box(291.5, 105, 138.5, 310.5, 110, 140), 137.5));
    private static final int[] GIANT_CUES = {20, 40, 60, 100, 120, 140};
    private final ServerWorld world;
    private int warningTick;
    private int giantTick;
    private int giantCue = GIANT_CUES.length;
    private boolean open;
    private int elapsed;
    private int nextCue;

    public PortalStage(ServerWorld world) { this.world = world; }

    public void open() {
        if (open) return;
        open = true;
        elapsed = 0;
        nextCue = 0;
        tick();
    }

    public void warnGiant() {
        giantTick = 0;
        giantCue = 0;
    }

    public void warnMagma() {
        var warning = Text.translatableWithFallback("zb.zombie.omegagma.warning.round", "§c本回合有巨型岩浆怪。看到爆炸预警时，远离它并转开视线，可避开致命伤害。§r");
        for (var player : world.getPlayers()) player.sendMessage(warning, false);
    }

    public void warnDropship(boolean group) {
        warningTick = 40;
        for (var player : world.getPlayers()) {
            MatchNotices.titleThenSubtitle(player, Text.literal("\uf005").formatted(Formatting.RED),
                    Text.translatable("zb.zombie.dropship.title." + (group ? "1" : "0")), 60, 0);
        }
        warningSound();
    }

    private void warningSound() {
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
    }

    public void tick() {
        if (warningTick > 0 && --warningTick % 20 == 0) {
            warningSound();
            if (warningTick == 20) for (var player : world.getPlayers()) {
                player.sendMessage(Text.translatable("zb.zombie.dropship.tellraw.0"), false);
            }
        }
        if (giantCue < GIANT_CUES.length && ++giantTick == GIANT_CUES[giantCue]) {
            giantCue++;
            ArenaSound.at(world, PORTAL_CUE_ORIGIN, SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, SoundCategory.AMBIENT, 10, 2);
        }
        if (!open || nextCue >= CUES.length) return;
        if (elapsed++ != CUES[nextCue]) return;
        int cue = nextCue++;
        ArenaSound.at(world, PORTAL_CUE_ORIGIN, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.AMBIENT, 10, 1.4f);
        if (cue % 3 == 0 && cue < 12) copyLayer(123 - cue / 3);
    }

    public void constrainPlayers(List<ServerPlayerEntity> players) {
        for (var player : players) {
            if (player.isCreative() || player.isSpectator()) continue;
            for (var clamp : PLAYER_CLAMPS) {
                if (!clamp.trigger().intersects(player.getBoundingBox())) continue;
                PlayerMotion.repelAtZ(player, clamp.exitZ());
                break;
            }
        }
    }

    public boolean isOpen() { return open; }

    public void enterRound(int round, boolean jumped) {
        if (round < 10) {
            if (open) reset();
        } else if (jumped && round > 10) {
            // Later waves may already spawn on the far side. Never reinsert an earlier
            // animated slab if the gate is already fully open.
            if (!open || nextCue <= 9) {
                copyLayer(120);
                open = true;
                nextCue = CUES.length;
            }
        } else if (!open) open();
    }

    public void reset() {
        copyLayer(125);
        open = false;
        elapsed = 0;
        nextCue = 0;
        clearWarnings();
    }

    public void clearWarnings() {
        warningTick = 0;
        giantTick = 0;
        giantCue = GIANT_CUES.length;
    }

    public static List<Vec3d> laserPoints() {
        var points = new java.util.ArrayList<Vec3d>();
        for (int x = 298; x <= 302; x++) points.add(new Vec3d(x + 0.5, 101, 131.5));
        for (int x : new int[]{294, 296, 299, 302, 304, 307}) points.add(new Vec3d(x + 0.5, 106, 161.5));
        for (int x : new int[]{294, 297, 299, 302, 304, 305}) points.add(new Vec3d(x + 0.5, 106, 139.5));
        for (int z : new int[]{164, 160, 155, 152, 148, 143, 139, 137, 132}) points.add(new Vec3d(291.5, 92, z + 0.5));
        for (int x : new int[]{296, 299, 305, 308}) points.add(new Vec3d(x + 0.5, 92, 132.5));
        for (int z : new int[]{134, 138, 142, 146, 150, 153, 157, 160, 164}) points.add(new Vec3d(309.5, 92, z + 0.5));
        return List.copyOf(points);
    }

    public static List<Vec3d> magmaPoints() {
        var points = new ArrayList<Vec3d>();
        for (int z : new int[]{134, 142, 150, 158, 166}) {
            for (int x : new int[]{308, 300, 292}) points.add(new Vec3d(x + 0.5, 92, z + 0.5));
        }
        for (int z : new int[]{162, 154, 146, 138}) {
            for (int x : new int[]{296, 304}) points.add(new Vec3d(x + 0.5, 92, z + 0.5));
        }
        return List.copyOf(points);
    }

    public List<Vec3d> giantPoints() { return GIANT_POINTS; }

    public List<Vec3d> spawners() { return SPAWNERS; }

    public static boolean nearPortal(Vec3d position, double radius) {
        double squared = radius * radius;
        return SPAWNERS.stream().anyMatch(spawner -> spawner.squaredDistanceTo(position) <= squared);
    }

    public static Vec3d monsterDropPosition(Vec3d at) {
        Vec3d nearest = null;
        double best = 49.0;
        for (var center : SPAWNERS) {
            double distance = center.squaredDistanceTo(at);
            if (distance > best || nearest != null && distance == best) continue;
            nearest = center;
            best = distance;
        }
        return nearest == null ? at : nearest.add(0, 0, 6);
    }

    private record Clamp(Box trigger, double exitZ) {}

    private void copyLayer(int z) {
        List<BlockState> source = new ArrayList<>(36);
        for (int y = 0; y < 4; y++) {
            for (int x = FIRST_SOURCE_X; x <= LAST_SOURCE_X; x++) {
                source.add(world.getBlockState(new BlockPos(x, SOURCE_BASE_Y + y, z)));
            }
        }
        int index = 0;
        for (int y = 0; y < 4; y++) {
            for (int x = FIRST_SOURCE_X; x <= LAST_SOURCE_X; x++) {
                world.setBlockState(new BlockPos(x, DESTINATION_Y + y, DESTINATION_Z), source.get(index++), Block.NOTIFY_ALL);
            }
        }
    }
}
