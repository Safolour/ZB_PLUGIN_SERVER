package zb.pl.map.firelord.escape;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.util.math.MathHelper;

/** The branch overlap depends on each actor's own history. Only X and Z define a room. */
final class EscapeRooms {
    enum Branch { NONE, EAST, SOUTH }
    enum Room {
        OUTSIDE(0, 0, 0, -1, 0, -1), LAB(10, 1, 287, 314, 129, 179),
        FIRST_HUB(1, 2, 291, 309, 180, 203), FIRST_EAST(21, 3, 310, 359, 185, 199),
        FIRST_SOUTH(22, 3, 293, 307, 204, 256), SECOND_EAST(31, 4, 332, 361, 200, 226),
        SECOND_SOUTH(32, 4, 308, 328, 227, 258), SECOND_HUB(4, 5, 329, 348, 227, 245),
        OUTER_SOUTH(52, 6, 331, 352, 247, 277), OUTER_EAST(51, 6, 349, 366, 230, 256),
        FINAL_EAST(61, 7, 367, 391, 245, 302), FINAL_SOUTH(62, 7, 338, 391, 278, 300);

        final int id, order, minX, maxX, minZ, maxZ;

        Room(int id, int order, int minX, int maxX, int minZ, int maxZ) {
            this.id = id;
            this.order = order;
            this.minX = minX;
            this.maxX = maxX;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        boolean contains(int x, int z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ; }
    }

    /**
     * Computes the existing chase acceleration. With at most one living adventurer, an open
     * transit-room exit and its next room share the original 0.3 blocks/second pace.
     */
    static boolean fast(Room ghast, List<Room> adventurers, Predicate<String> gateOpen) {
        if (ghast.order <= 0) return false;
        if (adventurers.size() <= 1) {
            return adventurers.stream().noneMatch(player -> sameOpenTransitSpace(ghast, player, gateOpen));
        }

        int oldestRoom = 99;
        boolean occupied = false;
        for (var player : adventurers) {
            if (player.order > 0) oldestRoom = Math.min(oldestRoom, player.order);
            if (player == ghast) occupied = true;
        }
        return !occupied || ghast.order != oldestRoom;
    }

    static boolean sameOpenTransitSpace(Room first, Room second, Predicate<String> gateOpen) {
        if (first == second) return true;
        var gate = transitGate(first, second);
        return gate != null && gateOpen.test(gate);
    }

    private static String transitGate(Room first, Room second) {
        if (pair(first, second, Room.FIRST_HUB, Room.FIRST_EAST)) return "1a";
        if (pair(first, second, Room.FIRST_HUB, Room.FIRST_SOUTH)) return "1b";
        if (pair(first, second, Room.SECOND_HUB, Room.OUTER_EAST)) return "4a";
        if (pair(first, second, Room.SECOND_HUB, Room.OUTER_SOUTH)) return "4b";
        return null;
    }

    private static boolean pair(Room first, Room second, Room transit, Room next) {
        return first == transit && second == next || first == next && second == transit;
    }

    private Branch history = Branch.NONE;

    Room at(double x, double z) {
        int blockX = MathHelper.floor(x);
        int blockZ = MathHelper.floor(z);
        if (Room.FINAL_EAST.contains(blockX, blockZ) && Room.FINAL_SOUTH.contains(blockX, blockZ)) {
            return switch (history) {
                case EAST -> Room.FINAL_EAST;
                case SOUTH -> Room.FINAL_SOUTH;
                case NONE -> Room.OUTSIDE;
            };
        }
        for (var room : Room.values()) {
            if (!room.contains(blockX, blockZ)) continue;
            if (room.order <= 5) history = Branch.NONE;
            else if (room == Room.OUTER_EAST) history = Branch.EAST;
            else if (room == Room.OUTER_SOUTH) history = Branch.SOUTH;
            return room;
        }
        return Room.OUTSIDE;
    }
}
