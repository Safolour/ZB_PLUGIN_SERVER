package zb.pl.map;

import java.util.Objects;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Temporarily overrides a server world's warning distance without clobbering its configured value. */
final class WorldBorderWarningLease {
    private final IntSupplier read;
    private final IntConsumer write;
    private int original;
    private boolean active;

    WorldBorderWarningLease(IntSupplier read, IntConsumer write) {
        this.read = Objects.requireNonNull(read);
        this.write = Objects.requireNonNull(write);
    }

    void acquire(int warningBlocks) {
        if (!active) {
            original = read.getAsInt();
            active = true;
        }
        write.accept(warningBlocks);
    }

    void restore() {
        if (!active) return;
        write.accept(original);
        active = false;
    }
}
