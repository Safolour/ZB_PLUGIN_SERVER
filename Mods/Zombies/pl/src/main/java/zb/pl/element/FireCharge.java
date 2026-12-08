package zb.pl.element;

/** Two elemental marks share one expiration clock and a separate four-tick intake delay. */
final class FireCharge {
    enum Source { PLAYER, MOB }
    record Mark(FireElement element, Source source) {}
    record Pair(Mark first, Mark second) {
        boolean fromPlayer() { return first.source == Source.PLAYER || second.source == Source.PLAYER; }
    }

    private int timeout, cooldown;
    private Mark first, second;

    FireCharge(boolean mob) { cooldown = mob ? 4 : 0; }

    Mark first() { return first; }

    void add(FireElement type, Source source) {
        if (cooldown > 0 || second != null) return;
        var mark = new Mark(type, source);
        if (first == null) first = mark;
        else second = mark;
        if (timeout <= 0) timeout = 200;
        cooldown = 4;
    }

    Pair tick(FireElement innate, boolean mob) {
        Pair reaction = null;
        if (second != null && cooldown == 0) {
            reaction = new Pair(first, second);
            first = second = null;
            cooldown = 10;
        }
        // A monster's expiry is deferred when its second mark still has an intake delay.
        if (timeout > 0 && --timeout == 0 && (!mob || second == null)) {
            if (second == null) first = null;
            second = null;
            if (first != null) timeout = 4;
        }
        if (cooldown > 0) --cooldown;
        if (mob && first == null && cooldown == 0) {
            if (innate != null) add(innate, Source.MOB);
            else cooldown = 4;
        }
        return reaction;
    }

    boolean idle() { return first == null && timeout == 0 && cooldown == 0; }
}
