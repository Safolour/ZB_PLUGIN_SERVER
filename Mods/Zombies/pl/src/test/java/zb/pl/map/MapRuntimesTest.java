package zb.pl.map;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import zb.lib.instance.RoomName;
import zb.pl.PortalLabRuntime;

class MapRuntimesTest {
    @Test
    void onlyResolvesImplementedMaps() {
        assertInstanceOf(PortalLabRuntime.class, MapRuntimes.create(RoomName.parse("PL #3").mapCode()));
        assertThrows(IllegalArgumentException.class, () -> MapRuntimes.create("PLX"));
        assertThrows(IllegalArgumentException.class, () -> MapRuntimes.create("CCC"));
    }
}
