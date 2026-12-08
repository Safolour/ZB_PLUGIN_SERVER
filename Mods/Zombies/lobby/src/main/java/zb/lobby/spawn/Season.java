package zb.lobby.spawn;

import java.time.Month;

public enum Season {
    SPRING(new SpawnPoint(161, 101, 660, 0, 0)),
    SUMMER(new SpawnPoint(482, 101, 660, 0, 0)),
    AUTUMN(new SpawnPoint(803, 101, 646, 0, 0)),
    WINTER(new SpawnPoint(1113, 101, 671, -135, 0));

    private final SpawnPoint spawnPoint;

    Season(SpawnPoint spawnPoint) {
        this.spawnPoint = spawnPoint;
    }

    public static Season fromMonth(Month month) {
        return switch (month) {
            case MARCH, APRIL, MAY -> SPRING;
            case JUNE, JULY, AUGUST -> SUMMER;
            case SEPTEMBER, OCTOBER, NOVEMBER -> AUTUMN;
            case DECEMBER, JANUARY, FEBRUARY -> WINTER;
        };
    }

    public SpawnPoint spawnPoint() {
        return spawnPoint;
    }

    public record SpawnPoint(int x, int y, int z, float yaw, float pitch) {}
}
