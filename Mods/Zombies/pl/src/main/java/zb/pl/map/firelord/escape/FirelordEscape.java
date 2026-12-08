package zb.pl.map.firelord.escape;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.economy.MatchEconomy;
import zb.pl.map.ArenaTerrain;
import zb.pl.map.firelord.FirelordVisuals;
import zb.pl.map.CoreDoor;
import zb.pl.map.temperature.HeatModel;
import zb.pl.mixin.DisplayText;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.InteractionBounds;
import zb.pl.player.CoreContactDamage;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.MatchNotices;
import zb.pl.presentation.NameMarker;
import zb.pl.powerup.PowerupModule;
import zb.pl.weapon.GunModule;

/** Coordinates the core power, breach, terminal rooms and return portals. */
public final class FirelordEscape {
    private enum Stage { IDLE, EVACUATE, POWERED, RETURNING, COMPLETE, FAILED }
    private static final String TEXT = "zb.zombie.firelord.";
    private static final ChunkTicketType CORE_CHUNKS = new ChunkTicketType(0, false, ChunkTicketType.Use.LOADING_AND_SIMULATION);
    private static final String TAG = "zb.pl.escape_scene";
    private static final BlockPos SWITCH = new BlockPos(300, 88, 196);
    private static final Box CORE_SIDE = new Box(270, 50, 173, 331, 151, 301);

    private static final int[][] FRACTURES = {{299,93,171},{299,93,172},{299,94,171},{299,95,171},
            {300,92,171},{300,92,172},{300,93,171},{300,93,172},{300,94,171},{300,94,172},{300,95,171},{300,95,172},
            {301,92,171},{301,93,171},{301,94,171},{301,94,172}};
    private final ServerWorld world;
    private final CoreDoor core;
    private final HeatModel heat;
    private final Runnable shutdownCombat;
    private final List<Entity> scene = new ArrayList<>();
    private final List<Entity> guide = new ArrayList<>();
    private final EscapeDoors doors;
    private final EscapeTerminals terminals;
    private final EscapeChase chase;
    private final CoreContactDamage contactDamage;
    private final EscapeTerrain obstacles;
    private final EscapeShooters shooters;
    private final EscapeReturnPortals portals;
    private final Predicate<ServerPlayerEntity> participant;
    private final BiConsumer<ServerPlayerEntity, Vec3d> returnParticipant;
    private Stage stage = Stage.IDLE;
    private Entity switchHitbox, switchStatus;
    private int ticks, breachClock;
    private boolean warned, guideShown;

    public FirelordEscape(ServerWorld world, ArenaTerrain terrain, CoreDoor core, HeatModel heat,
                          BiConsumer<ServerPlayerEntity, Text> downCorePlayer,
                          SkillDamage.Sink skills, FirelordVisuals visuals, GunModule guns, MatchEconomy economy,
                          PowerupModule powerups, Runnable shutdownCombat, Predicate<ServerPlayerEntity> participant, Predicate<ServerPlayerEntity> activeParticipant,
                          BiConsumer<ServerPlayerEntity, Vec3d> returnParticipant) {
        this.world = world;
        this.core = core;
        this.heat = heat;
        this.shutdownCombat = shutdownCombat;
        this.participant = participant;
        this.returnParticipant = returnParticipant;
        doors = new EscapeDoors(world, terrain);
        terminals = new EscapeTerminals(world, doors);
        contactDamage = new CoreContactDamage(activeParticipant, downCorePlayer);
        chase = new EscapeChase(world, doors, contactDamage::aura);
        obstacles = new EscapeTerrain(world, visuals, contactDamage::lava, activeParticipant);
        shooters = new EscapeShooters(world, visuals, guns, economy, powerups, heat, skills);
        portals = new EscapeReturnPortals(world, activeParticipant);
    }

    public void start(int partySize) {
        stage = Stage.EVACUATE;
        keepCoreChunks(true);
        doors.prepare();
        terminals.start(partySize);
        putSwitch(false);
        obstacles.start();
        shooters.start();
    }

    public boolean failed() { return stage == Stage.FAILED; }
    public boolean complete() { return stage == Stage.COMPLETE; }

    public void tick(List<ServerPlayerEntity> active, GhastEntity ghast, ZombieEntity lord) {
        if (stage == Stage.IDLE || failed() || complete()) return;
        ++ticks;
        doors.tick();
        terminals.tick(active);
        obstacles.tick(active);
        shooters.tick(active);
        if (stage == Stage.EVACUATE) {
            if (ticks == 20) warn("9.0", "9", 40);
            if (ticks == 22) spawnSwitch();
            if (ticks == 60) warn("9.1", null, 40);
            if (ticks >= 400) {
                stage = Stage.FAILED;
                return;
            }
            if (core.isOpen()) {
                if (!guideShown) showGuide();
                var adventurers = world.getPlayers().stream().filter(player -> participant.test(player)
                        && player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
                if (!warned && (ticks >= 300 || !adventurers.isEmpty() && adventurers.stream()
                        .allMatch(player -> CORE_SIDE.intersects(player.getBoundingBox())))) {
                    warned = true;
                    warn("10", "10.0", 100);
                    world.getPlayers().forEach(player -> player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1));
                }
            }
        }
        tickBreach(ghast, lord);
        if (!chase.tick(active)) {
            stage = Stage.FAILED;
            return;
        }
        if (stage == Stage.POWERED || stage == Stage.RETURNING) {
            if (portals.tick(active)) completeReturn();
            else if (portals.returning()) stage = Stage.RETURNING;
        }
    }

    public boolean ownsInteraction(Entity target) { return target == switchHitbox || terminals.owns(target); }

    public boolean use(ServerPlayerEntity player, Entity target) {
        if (target == switchHitbox && switchHitbox != null) {
            power();
            return true;
        }
        if (!terminals.owns(target)) return false;
        terminals.use(player, target);
        return true;
    }

    public boolean useBlock(ServerPlayerEntity player, BlockPos position) {
        if (stage != Stage.IDLE && position.equals(SWITCH)) {
            power();
            return true;
        }
        return terminals.useBlock(player, position);
    }

    public boolean click(ServerPlayerEntity player, String token, int cell) { return terminals.click(player, token, cell); }

    public void leave(ServerPlayerEntity player) { terminals.leave(player); }

    public boolean slash(ServerPlayerEntity player, Entity target) { return shooters.slash(player, target); }

    public boolean chaseOwns(GhastEntity ghast) { return chase.owns(ghast); }
    public void hitPursuer() { chase.hit(); }

    public void onLoad(Entity entity) {
        terminals.onLoad(entity);
        if (entity.getCommandTags().contains(TAG) && !scene.contains(entity)) entity.discard();
    }

    public void returnForRoundChange() {
        if (stage == Stage.IDLE) return;
        for (var player : world.getPlayers()) {
            if (participant.test(player) && CORE_SIDE.intersects(player.getBoundingBox())) {
                returnParticipant.accept(player, EscapeReturnPortals.DESTINATION);
            }
        }
    }

    /** Restore authored blocks even if this process never entered the escape stage. */
    public void restoreTerrain() {
        doors.restoreClosedBlocks();
        obstacles.restoreFloors();
        terminals.restoreLevers();
        putSwitch(false);
    }

    public void clear() {
        terminals.clear();
        obstacles.clear();
        shooters.clear();
        doors.clear();
        chase.clear();
        contactDamage.clear();
        portals.clear();
        scene.forEach(Entity::discard);
        scene.clear();
        guide.clear();
        switchHitbox = null;
        switchStatus = null;
        if (stage != Stage.IDLE) {
            putSwitch(false);
            keepCoreChunks(false);
        }
        stage = Stage.IDLE;
        warned = guideShown = false;
        ticks = breachClock = 0;
    }

    private void keepCoreChunks(boolean keep) {
        var manager = world.getChunkManager();
        for (int x = 18; x <= 24; x++) {
            for (int z = 11; z <= 18; z++) {
                var pos = new ChunkPos(x, z);
                if (keep) {
                    manager.addTicket(CORE_CHUNKS, pos, 2);
                    world.getChunk(x, z);
                } else manager.removeTicket(CORE_CHUNKS, pos, 2);
            }
        }
    }

    private void spawnSwitch() {
        var at = Vec3d.ofBottomCenter(SWITCH);
        var hitbox = Objects.requireNonNull(EntityType.INTERACTION.create(world, SpawnReason.COMMAND));
        hitbox.setPosition(at);
        ((InteractionBounds) hitbox).zb$width(1);
        ((InteractionBounds) hitbox).zb$height(1);
        switchHitbox = hitbox;
        add(hitbox);
        add(NameMarker.create(world, at.add(0, 1.3, 0), TAG, Text.translatable(TEXT + "10.1")));
        switchStatus = NameMarker.create(world, at.add(0, 1, 0), TAG, Text.translatable(TEXT + "10.2"));
        add(switchStatus);
    }

    private void power() {
        if (stage != Stage.EVACUATE || !core.isOpen() || switchStatus == null) return;
        stage = Stage.POWERED;
        putSwitch(true);
        heat.suspended(true);
        shutdownCombat.run();
        core.seal();
        switchStatus.setCustomName(Text.translatable(TEXT + "10.3"));
        switchHitbox.discard();
        scene.remove(switchHitbox);
        switchHitbox = null;
        guide.forEach(Entity::discard);
        scene.removeAll(guide);
        guide.clear();
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            player.playSoundToPlayer(SoundEvents.ENTITY_BLAZE_DEATH, SoundCategory.HOSTILE, 2, 0);
            player.playSoundToPlayer(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 2, 0);
            player.playSoundToPlayer(SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.HOSTILE, 2, 0);
        }
        warn("10.4", "10.5", 100);
        terminals.power();
    }

    private void putSwitch(boolean value) {
        world.setBlockState(SWITCH, Blocks.LEVER.getDefaultState().with(LeverBlock.FACE, BlockFace.WALL)
                .with(LeverBlock.FACING, Direction.NORTH).with(LeverBlock.POWERED, value), Block.NOTIFY_ALL);
    }

    private void showGuide() {
        guideShown = true;
        guideText(new Vec3d(300.5, 94, 194.5), "14", true);
        guideText(new Vec3d(300.5, 94.1, 194.5), "14.0", false);
    }

    private void guideText(Vec3d at, String key, boolean large) {
        var display = Objects.requireNonNull(EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND));
        display.setPosition(at);
        ((DisplayText) display).zb$text(Text.translatable(TEXT + key));
        ((DisplayText) display).zb$background(0);
        var pose = (DisplayTransform) display;
        pose.zb$billboard(DisplayEntity.BillboardMode.VERTICAL);
        pose.zb$brightness(new Brightness(15, 15));
        if (large) pose.zb$transform(new AffineTransformation(new Vector3f(-0.2f, 0, 0), null, new Vector3f(20), null));
        guide.add(display);
        add(display);
    }

    private void tickBreach(GhastEntity ghast, ZombieEntity lord) {
        switch (++breachClock) {
            case 350, 400, 450, 500 -> impact();
            case 420 -> {
                chat("12.0");
                world.getPlayers().forEach(player -> player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1));
            }
            case 550 -> {
                impact();
                if (stage == Stage.POWERED || stage == Stage.RETURNING) {
                    for (int[] cell : FRACTURES) world.setBlockState(EscapeLayout.block(cell), Blocks.BARRIER.getDefaultState(), Block.NOTIFY_ALL);
                }
                chat("12");
                for (var player : world.getPlayers()) for (int repeat = 0; repeat < 3; repeat++) {
                    player.playSoundToPlayer(SoundEvents.ENTITY_GHAST_HURT, SoundCategory.HOSTILE, 2, 0);
                }
                if (ghast != null && ghast.isAlive()) {
                    PlParticles.otherLevels(world, ParticleTypes.FLAME, ghast.getPos().add(0, 2, 0), 2, mediumBreachParticles(2), 0.2);
                    ghast.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1);
                    if (lord != null && lord.isAlive()) lord.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(1);
                    chase.start(ghast, lord);
                }
            }
            default -> { }
        }
    }

    private void impact() {
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, new Vec3d(300.5, 93, 172.5), 1, mediumBreachParticles(1), 0);
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 2, 0);
            player.playSoundToPlayer(SoundEvents.ENTITY_IRON_GOLEM_DEATH, SoundCategory.HOSTILE, 2, 0);
            player.playSoundToPlayer(SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.HOSTILE, 2, 0);
            player.playSoundToPlayer(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, 2, 0);
        }
    }

    private static int mediumBreachParticles(int count) {
        // The old predicate is evaluated once per burst, not once per viewer.
        return ThreadLocalRandom.current().nextBoolean() ? count : -1;
    }

    private void completeReturn() {
        shutdownCombat.run();
        for (var player : world.getPlayers()) {
            if (participant.test(player) && !player.isSpectator()) returnParticipant.accept(player, EscapeReturnPortals.DESTINATION);
        }
        portals.playArrival();
        stage = Stage.COMPLETE;
    }

    private void warn(String subtitle, String message, int stay) {
        for (var player : world.getPlayers()) {
            MatchNotices.refreshTitle(player, Text.translatable("zb.zombie.fire"), 0, stay, 0);
            MatchNotices.replaceSubtitle(player, Text.translatable(TEXT + subtitle));
        }
        if (message != null) chat(message);
    }

    private void chat(String message) {
        var text = Text.translatable(TEXT + message);
        world.getPlayers().forEach(player -> player.sendMessage(text, false));
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        scene.add(entity);
        world.spawnEntity(entity);
    }
}
