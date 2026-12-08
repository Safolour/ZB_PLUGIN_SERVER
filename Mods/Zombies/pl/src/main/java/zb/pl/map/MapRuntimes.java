package zb.pl.map;

import zb.pl.PortalLabRuntime;

/** Dispatch uses the whole map code, so a variant can register a distinct runtime. */
public final class MapRuntimes {
    private MapRuntimes() {}

    public static MapRuntime create(String mapCode) {
        return switch (mapCode) {
            case "PL" -> new PortalLabRuntime();
            default -> throw new IllegalArgumentException("No map runtime registered for " + mapCode);
        };
    }
}
