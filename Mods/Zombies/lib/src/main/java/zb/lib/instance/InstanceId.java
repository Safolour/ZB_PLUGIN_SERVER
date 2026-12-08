package zb.lib.instance;

import java.util.Objects;
import java.util.UUID;

/** A reusable display name paired with the stable identity of this particular room. */
public record InstanceId(RoomName name, UUID roomId) {
    public InstanceId {
        Objects.requireNonNull(name);
        Objects.requireNonNull(roomId);
    }

    public int number() { return name.number(); }
    public String serverName() { return name.displayName(); }
}
