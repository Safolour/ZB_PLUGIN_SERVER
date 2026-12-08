package zb.pl.element;

import java.util.List;
import static zb.pl.element.FireElement.*;
import static zb.pl.element.FireReaction.Effect.*;

/** Authored reaction tables keyed by target, source allegiance and the unordered element pair. */
final class FireReaction {
    enum Effect {
        BURN, ROTATE, PURIFY, NO_GOLD, HURT_CUE, STRENGTH_CUE,
        SPEED, HIDDEN_SPEED, ABSORPTION, WITHER, WEAKNESS, STRENGTH, STRONG_STRENGTH,
        SLOW, STRONG_SLOW, FREEZE_SHORT, FREEZE_LONG
    }

    enum Pattern {
        ASH, CRIMSON_ONLY, SPIRIT_ONLY, WARPED_ONLY,
        ASH_CRIMSON, ASH_SPIRIT, ASH_WARPED, CRIMSON_SPIRIT, CRIMSON_WARPED, SPIRIT_WARPED;

        static Pattern of(FireElement a, FireElement b) {
            var first = a.ordinal() <= b.ordinal() ? a : b;
            var second = a.ordinal() <= b.ordinal() ? b : a;
            return switch (first) {
                case ASHES -> switch (second) {
                    case ASHES -> ASH;
                    case CRIMSON -> ASH_CRIMSON;
                    case SPIRIT -> ASH_SPIRIT;
                    case WARPED -> ASH_WARPED;
                };
                case CRIMSON -> switch (second) {
                    case CRIMSON -> CRIMSON_ONLY;
                    case SPIRIT -> CRIMSON_SPIRIT;
                    case WARPED -> CRIMSON_WARPED;
                    default -> throw new IllegalArgumentException("Unsorted fire pair");
                };
                case SPIRIT -> second == WARPED ? SPIRIT_WARPED : SPIRIT_ONLY;
                case WARPED -> WARPED_ONLY;
            };
        }
    }

    record Result(int damage, int healing, FireElement particles, int bursts, List<Effect> effects) {}

    private FireReaction() {}

    static Result resolve(FireElement first, FireElement second, boolean targetPlayer, boolean fromPlayer) {
        var pattern = Pattern.of(first, second);
        if (targetPlayer) return fromPlayer ? playerPositive(pattern) : playerNegative(pattern);
        return fromPlayer ? mobNegative(pattern) : mobPositive(pattern);
    }

    private static Result playerPositive(Pattern pattern) {
        return switch (pattern) {
            case ASH -> reaction(0, 4, ASHES, 1, PURIFY);
            case CRIMSON_ONLY -> reaction(0, 4, CRIMSON, 1);
            case SPIRIT_ONLY -> reaction(0, 4, SPIRIT, 1, ABSORPTION);
            case WARPED_ONLY -> reaction(0, 0, WARPED, 1, SPEED);
            case ASH_CRIMSON -> reaction(0, 8, WARPED, 2, PURIFY);
            case ASH_SPIRIT -> reaction(0, 8, CRIMSON, 2, PURIFY, ABSORPTION);
            case ASH_WARPED -> reaction(50, 4, null, 0, SPEED, PURIFY, HURT_CUE);
            case CRIMSON_SPIRIT -> reaction(50, 8, null, 0, ABSORPTION, HURT_CUE);
            case CRIMSON_WARPED -> reaction(0, 4, SPIRIT, 2, HIDDEN_SPEED);
            case SPIRIT_WARPED -> reaction(0, 4, ASHES, 2, SPEED, ABSORPTION);
        };
    }

    private static Result playerNegative(Pattern pattern) {
        return switch (pattern) {
            case ASH -> reaction(20, 0, ASHES, 1, WITHER);
            case CRIMSON_ONLY -> reaction(20, 0, CRIMSON, 1, BURN);
            case SPIRIT_ONLY -> reaction(30, 0, SPIRIT, 1, ROTATE);
            case WARPED_ONLY -> reaction(30, 0, WARPED, 1, SLOW);
            case ASH_CRIMSON -> reaction(40, 0, SPIRIT, 2, BURN, WITHER);
            case ASH_SPIRIT -> reaction(50, 0, WARPED, 2, WITHER, ROTATE);
            case ASH_WARPED -> reaction(10, 8, null, 0, SLOW, WITHER);
            case CRIMSON_SPIRIT -> reaction(10, 8, null, 0, BURN, ROTATE);
            case CRIMSON_WARPED -> reaction(50, 0, ASHES, 2, BURN, SLOW);
            case SPIRIT_WARPED -> reaction(60, 0, CRIMSON, 2, SLOW, ROTATE);
        };
    }

    private static Result mobPositive(Pattern pattern) {
        return switch (pattern) {
            case ASH -> reaction(0, 0, ASHES, 1, NO_GOLD);
            case CRIMSON_ONLY -> reaction(0, 0, CRIMSON, 1, STRENGTH);
            case SPIRIT_ONLY -> reaction(0, 0, SPIRIT, 1, PURIFY);
            case WARPED_ONLY -> reaction(0, 0, WARPED, 1, SPEED);
            case ASH_CRIMSON -> reaction(0, 0, WARPED, 2, NO_GOLD, STRENGTH);
            case ASH_SPIRIT -> reaction(0, 0, CRIMSON, 2, NO_GOLD, PURIFY);
            case ASH_WARPED -> reaction(3, 0, null, 0, SPEED, NO_GOLD, STRONG_SLOW, HURT_CUE);
            case CRIMSON_SPIRIT -> reaction(3, 0, null, 0, STRENGTH, PURIFY, STRONG_SLOW, HURT_CUE);
            case CRIMSON_WARPED -> reaction(0, 0, SPIRIT, 2, STRENGTH, SPEED);
            case SPIRIT_WARPED -> reaction(0, 0, ASHES, 2, SPEED, PURIFY);
        };
    }

    private static Result mobNegative(Pattern pattern) {
        return switch (pattern) {
            case ASH -> reaction(6, 0, ASHES, 1, WEAKNESS);
            case CRIMSON_ONLY -> reaction(10, 0, CRIMSON, 1);
            case SPIRIT_ONLY -> reaction(6, 0, SPIRIT, 1, FREEZE_SHORT);
            case WARPED_ONLY -> reaction(6, 0, WARPED, 1, STRONG_SLOW);
            case ASH_CRIMSON -> reaction(16, 0, SPIRIT, 2, WEAKNESS);
            case ASH_SPIRIT -> reaction(12, 0, WARPED, 2, WEAKNESS, FREEZE_SHORT);
            case ASH_WARPED -> reaction(12, 0, null, 0, STRONG_SLOW, WEAKNESS, STRONG_STRENGTH, STRENGTH_CUE);
            case CRIMSON_SPIRIT -> reaction(16, 0, null, 0, FREEZE_SHORT, STRONG_STRENGTH, STRENGTH_CUE);
            case CRIMSON_WARPED -> reaction(16, 0, ASHES, 2, STRONG_SLOW);
            case SPIRIT_WARPED -> reaction(12, 0, CRIMSON, 2, FREEZE_LONG);
        };
    }

    private static Result reaction(int damage, int healing, FireElement particle, int bursts, Effect... effects) {
        return new Result(damage, healing, particle, bursts, List.of(effects));
    }
}
