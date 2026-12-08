package zb.pl.map.firelord.escape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.InteractionBounds;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;

/** Owns terminal availability, one-at-a-time use, its dialog and the room progress totals. */
final class EscapeTerminals {
    static final String TAG = "zb.pl.escape_terminal";
    private static final String TEXT = "zb.zombie.firelord.";
    private final ServerWorld world;
    private final EscapeDoors doors;
    private final Map<Entity, Terminal> interactions = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<String, Integer> progress = new HashMap<>();
    private final List<Entity> parts = new ArrayList<>();
    private int players, serial;
    private boolean powered;

    EscapeTerminals(ServerWorld world, EscapeDoors doors) {
        this.world = world;
        this.doors = doors;
    }

    void start(int partySize) {
        players = Math.clamp(partySize, 1, 4);
        var broken = new HashMap<String, Integer>();
        EscapeLayout.PL.broken().forEach((room, values) -> broken.put(room, values[players - 1]));
        var layout = EscapeLayout.PL.consoles();
        var candidates = new ArrayList<EscapeLayout.Console>();
        var disabled = new ArrayList<String>();
        for (var entry : broken.entrySet()) {
            candidates.clear();
            layout.stream().filter(point -> !point.lever() && point.group().equals(entry.getKey())).forEach(candidates::add);
            for (int index = 0; index < entry.getValue(); index++) {
                disabled.add(candidates.remove(world.getRandom().nextInt(candidates.size())).id());
            }
        }
        for (var point : layout) add(point, disabled.contains(point.id()));
    }

    void power() {
        powered = true;
        for (var terminal : interactions.values()) {
            if (!terminal.broken && !terminal.console.lever()) terminal.subtitle.setCustomName(Text.translatable(TEXT + "11.2"));
        }
    }

    boolean owns(Entity entity) { return interactions.containsKey(entity); }

    boolean useBlock(ServerPlayerEntity player, BlockPos position) {
        for (var terminal : interactions.values()) {
            if (!terminal.console.lever() || !BlockPos.ofFloored(terminal.console.position()).equals(position)) continue;
            use(player, terminal);
            return true;
        }
        return false;
    }

    void use(ServerPlayerEntity player, Entity target) { use(player, interactions.get(target)); }

    private void use(ServerPlayerEntity player, Terminal terminal) {
        if (!powered) {
            player.sendMessage(Text.translatable(TEXT + "11.5"), false);
            return;
        }
        if (terminal.console.lever()) {
            if (terminal.done) {
                for (var watcher : world.getPlayers()) MatchNotices.refreshTitle(watcher, Text.empty(), 0, 60, 0);
                player.sendMessage(Text.translatable(TEXT + "11.8"), false);
            } else complete(player, terminal);
            return;
        }
        if (terminal.broken || terminal.done) return;
        if (terminal.owner != null) {
            player.sendMessage(Text.translatable(TEXT + "16"), false);
            return;
        }
        if (sessions.containsKey(player.getUuid())) return;
        terminal.owner = player.getUuid();
        var puzzle = new TerminalPuzzle(terminal.mode, limit -> world.getRandom().nextInt(limit));
        var session = new Session(Integer.toUnsignedString(++serial, 36), terminal, puzzle);
        sessions.put(player.getUuid(), session);
        TerminalDialog.show(player, session.token, puzzle);
    }

    boolean click(ServerPlayerEntity player, String token, int cell) {
        var session = sessions.get(player.getUuid());
        if (session == null || !session.token.equals(token) || cell != -1 && !session.puzzle.accepts(cell)) return false;
        // The original trigger was re-enabled once per tick. Store only the first valid input.
        return session.submit(cell);
    }

    void tick(List<ServerPlayerEntity> active) {
        if (sessions.isEmpty()) return;
        for (var id : List.copyOf(sessions.keySet())) {
            var player = world.getServer().getPlayerManager().getPlayer(id);
            if (player == null || !active.contains(player)) {
                close(id, true);
                continue;
            }
            var session = sessions.get(id);
            int button = session.consume();
            switch (button) {
                case 0 -> { }
                case -1 -> close(id, false); // The vanilla Escape action already closed the player's screen.
                default -> {
                    player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
                    if (session.puzzle.click(button - 1)) {
                        close(id, true);
                        complete(player, session.terminal);
                    } else TerminalDialog.show(player, session.token, session.puzzle);
                }
            }
        }
    }

    void leave(ServerPlayerEntity player) { close(player.getUuid(), false); }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !parts.contains(entity)) entity.discard();
    }

    void restoreLevers() {
        for (var console : EscapeLayout.PL.consoles()) {
            if (console.lever()) setLever(console.position(), false);
        }
    }

    void clear() {
        for (var id : List.copyOf(sessions.keySet())) close(id, true);
        for (var terminal : interactions.values()) if (terminal.console.lever()) setLever(terminal.console.position(), false);
        parts.forEach(Entity::discard);
        parts.clear();
        interactions.clear();
        progress.clear();
        powered = false;
    }

    private void close(UUID id, boolean notify) {
        var session = sessions.remove(id);
        if (session == null) return;
        session.terminal.owner = null;
        var player = world.getServer().getPlayerManager().getPlayer(id);
        if (notify && player != null) TerminalDialog.close(player);
    }

    private void complete(ServerPlayerEntity player, Terminal terminal) {
        terminal.done = true;
        var point = terminal.console;
        if (point.lever()) {
            setLever(point.position(), true);
            terminal.subtitle.setCustomName(Text.translatable(TEXT + "15.0"));
        } else {
            terminal.title.setCustomName(Text.translatable(TEXT + "11.1"));
            terminal.subtitle.discard();
            parts.remove(terminal.subtitle);
        }
        String group = point.group();
        String direction = group.length() == 1 ? group + point.branch() : group;
        int count = progress.merge(direction, 1, Integer::sum);
        int shown = group.length() == 1 ? Math.max(progress.getOrDefault(group + "a", 0), progress.getOrDefault(group + "b", 0)) : count;
        int total = EscapeLayout.PL.thresholds().get(group)[players - 1];
        var message = Text.translatable(TEXT + (point.lever() ? "11.7" : "11.6"), player.getDisplayName(),
                Text.literal(Integer.toString(shown)).formatted(Formatting.RED), Text.literal(Integer.toString(total)).formatted(Formatting.GREEN));
        for (var watcher : world.getPlayers()) {
            MatchNotices.refreshTitle(watcher, Text.empty(), 0, 60, 0);
            watcher.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.HOSTILE, 2, 2);
            watcher.sendMessage(message, false);
            MatchNotices.replaceSubtitle(watcher, message);
        }
        if (count >= total) doors.queue(direction);
    }

    private void add(EscapeLayout.Console point, boolean broken) {
        var hitbox = Objects.requireNonNull(EntityType.INTERACTION.create(world, SpawnReason.COMMAND));
        hitbox.setPosition(point.position());
        var bounds = (InteractionBounds) hitbox;
        bounds.zb$width(1);
        bounds.zb$height(1);
        Entity title = point.lever() ? null : label(point.title(), "11.0");
        var subtitle = label(point.subtitle(), point.lever() ? "15" : broken ? "11.4" : "11.3");
        var mode = point.lever() ? null : TerminalPuzzle.pickMode(world.getRandom()::nextInt);
        interactions.put(hitbox, new Terminal(point, title, subtitle, mode, broken));
        add(hitbox);
        if (point.lever()) setLever(point.position(), false);
        if (broken) {
            var at = point.position().add(0, 0.1, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, at, 5, 5, 0);
        }
    }

    private void setLever(Vec3d at, boolean powered) {
        world.setBlockState(BlockPos.ofFloored(at), Blocks.LEVER.getDefaultState().with(LeverBlock.FACE, BlockFace.FLOOR)
                .with(LeverBlock.FACING, Direction.NORTH).with(LeverBlock.POWERED, powered), Block.NOTIFY_ALL);
    }

    private Entity label(double[] position, String key) {
        var label = NameMarker.create(world, EscapeLayout.vector(position), TAG, Text.translatable(TEXT + key), false);
        add(label);
        return label;
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private static final class Terminal {
        final EscapeLayout.Console console;
        final Entity title, subtitle;
        final TerminalPuzzle.Mode mode;
        final boolean broken;
        UUID owner;
        boolean done;

        private Terminal(EscapeLayout.Console console, Entity title, Entity subtitle, TerminalPuzzle.Mode mode, boolean broken) {
            this.console = console;
            this.title = title;
            this.subtitle = subtitle;
            this.mode = mode;
            this.broken = broken;
        }
    }

    private static final class Session {
        final String token;
        final Terminal terminal;
        final TerminalPuzzle puzzle;
        private int pending;

        Session(String token, Terminal terminal, TerminalPuzzle puzzle) {
            this.token = token;
            this.terminal = terminal;
            this.puzzle = puzzle;
        }

        boolean submit(int cell) {
            if (pending != 0) return false;
            pending = cell;
            return true;
        }

        int consume() {
            int accepted = pending;
            pending = 0;
            return accepted;
        }
    }
}
