package zb.pl.settings;

/** The three mutable preferences available inside a Portal Lab room. */
public record PlPreferences(boolean nightVision, Detail weaponParticles, Detail otherParticles) {
    public static final PlPreferences DEFAULT = new PlPreferences(false, Detail.ALL, Detail.ALL);

    public enum Detail {
        ALL, FEWER, OFF;

        static Detail decode(int value) {
            return switch (value) {
                case 1 -> FEWER;
                case 2 -> OFF;
                default -> ALL;
            };
        }
    }

    public enum Preference { VISION, WEAPON, OTHER }

    PlPreferences change(Preference preference, int value) {
        return switch (preference) {
            case VISION -> new PlPreferences(value == 1, weaponParticles, otherParticles);
            case WEAPON -> new PlPreferences(nightVision, Detail.decode(value), otherParticles);
            case OTHER -> new PlPreferences(nightVision, weaponParticles, Detail.decode(value));
        };
    }
}
