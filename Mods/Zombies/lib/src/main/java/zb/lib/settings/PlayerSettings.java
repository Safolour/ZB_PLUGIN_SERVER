package zb.lib.settings;

import java.util.Locale;

public record PlayerSettings(Music music, boolean nightVision, Particles weaponParticles, Particles otherParticles) {
    public static final PlayerSettings DEFAULT = new PlayerSettings(Music.MUTED, false, Particles.ALL, Particles.ALL);

    public enum Music { NORMAL, SURROUND, MUTED }

    public enum Particles { FEWER, ALL, OFF }

    public enum Key {
        MUSIC("music", Music.values()),
        NIGHT_VISION("night-vision", new String[]{"on", "off"}),
        WEAPON_PARTICLES("weapon-particles", Particles.values()),
        OTHER_PARTICLES("other-particles", Particles.values());

        private final String id;
        private final String[] options;

        Key(String id, Enum<?>[] options) {
            this(id, java.util.Arrays.stream(options).map(option -> option.name().toLowerCase(Locale.ROOT)).toArray(String[]::new));
        }

        Key(String id, String[] options) {
            this.id = id;
            this.options = options;
        }

        public String id() {
            return id;
        }

        public String[] options() {
            return options.clone();
        }

        public String value(PlayerSettings settings) {
            return (switch (this) {
                case MUSIC -> settings.music.name();
                case NIGHT_VISION -> settings.nightVision ? "ON" : "OFF";
                case WEAPON_PARTICLES -> settings.weaponParticles.name();
                case OTHER_PARTICLES -> settings.otherParticles.name();
            }).toLowerCase(Locale.ROOT);
        }

        public PlayerSettings update(PlayerSettings current, String option) {
            if (!java.util.Arrays.asList(options).contains(option)) {
                throw new IllegalArgumentException("Invalid setting " + id + "=" + option);
            }
            String value = option.toUpperCase(Locale.ROOT);
            return switch (this) {
                case MUSIC -> new PlayerSettings(Music.valueOf(value), current.nightVision, current.weaponParticles, current.otherParticles);
                case NIGHT_VISION -> new PlayerSettings(current.music, option.equals("on"), current.weaponParticles, current.otherParticles);
                case WEAPON_PARTICLES -> new PlayerSettings(current.music, current.nightVision, Particles.valueOf(value), current.otherParticles);
                case OTHER_PARTICLES -> new PlayerSettings(current.music, current.nightVision, current.weaponParticles, Particles.valueOf(value));
            };
        }
    }
}
