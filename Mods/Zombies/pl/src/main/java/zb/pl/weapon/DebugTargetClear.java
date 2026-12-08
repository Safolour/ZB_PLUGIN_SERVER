package zb.pl.weapon;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Dispatches a debug-clear action without iterating a registry callbacks may mutate. */
final class DebugTargetClear {
    private DebugTargetClear() {}

    static <T> int dispatch(Collection<T> targets, Predicate<T> eligible, Consumer<T> clear) {
        int count = 0;
        for (T target : List.copyOf(targets)) {
            if (!eligible.test(target)) continue;
            clear.accept(target);
            count++;
        }
        return count;
    }
}
