package zb.lib.instance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;

/** Map codes are independent of the reusable number displayed after #. */
public record RoomName(String mapCode, int number) {
    private static final String MAP = "[A-Z][A-Z0-9]*(?:-[A-Z0-9]+)*";
    private static final Pattern MAP_CODE = Pattern.compile(MAP);
    private static final Pattern DISPLAY_NAME = Pattern.compile("(" + MAP + ") #([1-9][0-9]*)");

    public RoomName {
        requireMapCode(mapCode);
        if (number < 1) throw new IllegalArgumentException("Room number must be positive");
    }

    public String displayName() { return mapCode + " #" + number; }

    public static RoomName parse(String displayName) {
        var match = DISPLAY_NAME.matcher(displayName);
        if (!match.matches()) throw new IllegalArgumentException("Expected room name in the form <map> #<number>: " + displayName);
        return new RoomName(match.group(1), Integer.parseInt(match.group(2)));
    }

    static String requireMapCode(String mapCode) {
        if (!MAP_CODE.matcher(mapCode).matches()) throw new IllegalArgumentException("Invalid map code: " + mapCode);
        return mapCode;
    }

    public static RoomName read(Path roomDirectory) throws IOException {
        return parse(readMotd(roomDirectory));
    }

    static String readMotd(Path directory) throws IOException {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(directory.resolve("server.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        String motd = properties.getProperty("motd");
        if (motd == null) throw new IOException("Missing motd in " + directory.resolve("server.properties"));
        return motd;
    }
}
