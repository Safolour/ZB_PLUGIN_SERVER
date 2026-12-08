package zb.lib.instance;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoomNameTest {
    @Test
    void extractsExactMapCodeIndependentlyFromTheInstanceNumber() {
        for (String code : List.of("PL", "EE", "DD", "CC", "CCC", "DDE", "PHA-LB")) {
            var name = RoomName.parse(code + " #42");
            assertEquals(code, name.mapCode());
            assertEquals(42, name.number());
            assertEquals(code + " #42", name.displayName());
        }
        for (String name : List.of("PL", "PL #0", "PL #01", "PL #-3", "PL #3 other", " PL #3", "PL #2147483648")) {
            assertThrows(IllegalArgumentException.class, () -> RoomName.parse(name));
        }
    }
}
