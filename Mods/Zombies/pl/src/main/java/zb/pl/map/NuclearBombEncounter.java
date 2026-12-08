package zb.pl.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.PortalLabRuntime;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.PlayerRecovery;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;
import zb.pl.weapon.WeaponBlocks;

/** The announced missile hazard and its farthest safe zone. It can outlast a spawn batch. */
public final class NuclearBombEncounter {
    public static final String SPAWN = "creeper/nuclearbomb/init";
    private static final String TAG = "zb.pl.nuclear_bomb";
    private static final String TEXT = "zb.zombie.nuclearbomb.";
    private static final Text CAUSE = Text.translatable("zb.zombie.name.nuclearmissile").formatted(Formatting.RED);
    private static final DustParticleEffect RED = new DustParticleEffect(0xffff0000, 1);
    private static final List<Vec3d> SAFE_CENTERS = List.of(new Vec3d(294.5, 91, 139.5), new Vec3d(306.5, 91, 139.5),
            new Vec3d(294.5, 91, 161.5), new Vec3d(306.5, 91, 161.5));
    private static final int SHELTER_OPENS = 60;
    private static final int SHELTER_LIFETIME = 252;
    private static final int IMPACT_STARTS = 290;
    private static final int REPORT_TICK = 310;
    private final ServerWorld world;
    private final WorldBorderWarningLease borderWarning;
    private final Function<ServerPlayerEntity, PlayerRecovery.State> participantState;
    private final BiConsumer<ServerPlayerEntity, Text> eliminate;
    private final Map<UUID, Exposure> exposure = new HashMap<>();
    private final List<Impact> waves = new ArrayList<>();
    private DisplayEntity.BlockDisplayEntity beacon;
    private DisplayEntity.ItemDisplayEntity zone;
    private Vec3d impactSite, safeSite;
    private long startedAt;
    private int age, safeTicks, victims;

    public NuclearBombEncounter(ServerWorld world, Function<ServerPlayerEntity, PlayerRecovery.State> participantState,
                                BiConsumer<ServerPlayerEntity, Text> eliminate) {
        this.world = world;
        var worldBorder = world.getWorldBorder();
        borderWarning = new WorldBorderWarningLease(worldBorder::getWarningBlocks, worldBorder::setWarningBlocks);
        this.participantState = participantState;
        this.eliminate = eliminate;
    }

    public void start() {
        stop();
        var positions = PortalStage.magmaPoints();
        impactSite = positions.get(world.getRandom().nextInt(positions.size()));
        startedAt = world.getTime();
        var visual = EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND);
        if (visual == null) throw new IllegalStateException("Cannot create PL nuclear bomb");
        visual.setPosition(impactSite.subtract(0.5, 0, 0.5));
        ((DisplayBlock) visual).zb$state(Blocks.BEACON.getDefaultState());
        ((DisplayTransform) visual).zb$glow(0xff0000);
        visual.setGlowing(true);
        beacon = visual;
        spawn(visual);
        burst();
        for (var player : world.getPlayers()) {
            MatchNotices.nuclearWarning(player, Text.translatable(TEXT + "title.0"));
            exposure.put(player.getUuid(), Exposure.OUTSIDE);
        }
        chat("tellraw.2");
        chat("tellraw.0");
        chatAt("tellraw.4", impactSite);
        chat("tellraw.5");
        chat("tellraw.1");
        borderWarning.acquire(1_000_000_000);
    }

    /** Advances the hazard and reports new casualties to the round scheduler. */
    public boolean tick() {
        // The old wave spawns its beacon after that beat's skill update.
        if (beacon != null && world.getTime() == startedAt) return false;
        int previousVictims = victims;
        if (beacon != null) {
            ++age;
            dustColumn(impactSite);
            if (age <= 300) {
                for (int branch = 0; branch < 3; ++branch) trace(commandForward(MathHelper.wrapDegrees((age - 1) * 2 + branch * 120)));
            }
            if (age % 7 == 0) alarm(1.7f);
            if (age >= 119) alarm(1.8f);
            if (age == SHELTER_OPENS) showSafeZone();
            if (age >= 280) lightning((age - 280) / 2 + 1);
            if (age == REPORT_TICK) end();
        }
        if (zone != null && age > SHELTER_OPENS) tickSafeZone();
        waves.removeIf(Impact::tick);
        if (beacon != null && age == IMPACT_STARTS) {
            for (int yaw = 0; yaw < 360; yaw += 10) waves.add(new Impact(impactSite, commandForward(yaw)));
        }
        return victims != previousVictims;
    }

    private void burst() {
        var center = impactSite.add(0, 0.2, 0);
        for (int index = 0; index <= 37; ++index) {
            double radians = Math.TAU * index / 37;
            double x = Math.round(-300 * Math.sin(radians)) / 100.0;
            double z = Math.round(-300 * Math.cos(radians)) / 100.0;
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, center, 0, -1, x, 0, z, 0.5);
        }
    }

    private void alarm(float pitch) {
        world.playSound(null, impactSite.x, impactSite.y, impactSite.z, RegistryEntry.of(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value()),
                SoundCategory.RECORDS, 10, pitch);
    }

    private void dustColumn(Vec3d center) {
        PlParticles.otherLevels(world, RED, center.add(0, 5, 0), 20, -1, 0.1, 10, 0.1, 0);
    }

    private void trace(Vec3d direction) {
        var at = impactSite;
        var halfStep = direction.multiply(0.5);
        for (int step = 0; step <= 100; ++step) {
            // The local script keeps its origin for these two samples and the obstruction check.
            PlParticles.otherLevels(world, RED, at.add(0, 0.1, 0), 1, -1, 0);
            PlParticles.otherLevels(world, RED, at.add(halfStep).add(0, 0.1, 0), 1, -1, 0);
            if (!passable(at)) return;
            at = at.add(direction);
        }
    }

    private static Vec3d commandForward(float yaw) {
        float bearing = (yaw + 90) * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(bearing), 0, MathHelper.sin(bearing));
    }

    private boolean passable(Vec3d position) {
        return WeaponBlocks.penetrable(world.getBlockState(BlockPos.ofFloored(position)));
    }

    private void tickSafeZone() {
        ++safeTicks;
        var above = safeSite.add(0, 5, 0);
        for (var player : world.getPlayers()) {
            var id = player.getUuid();
            var status = exposure.get(id);
            if (status == Exposure.OUTSIDE && PortalLabRuntime.particleDetail(player, false) == PlPreferences.Detail.ALL) {
                world.spawnParticles(player, RED, true, false, above.x, above.y, above.z, 20, 0.1, 10, 0.1, 0);
            }
            if (status == null || participantState.apply(player) != PlayerRecovery.State.ACTIVE) continue;
            var next = status.atShelterDistance(player.squaredDistanceTo(safeSite));
            if (next != status) exposure.put(id, next);
        }
        if (safeTicks == SHELTER_LIFETIME) removeSafeZone();
    }

    private void showSafeZone() {
        safeSite = SAFE_CENTERS.stream().max(Comparator.comparingDouble(impactSite::squaredDistanceTo)).orElseThrow();
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) throw new IllegalStateException("Cannot create PL nuclear safe-zone display");
        var item = Items.DIAMOND.getDefaultStack();
        item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "safezone"));
        ((DisplayItem) display).zb$item(item);
        display.setPosition(safeSite);
        ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(-22, 200, -22), null,
                new Vector3f(44, 400, 44), null));
        zone = display;
        spawn(display);
        chatAt("tellraw.3", safeSite);
    }

    private void end() {
        chat("tellraw.0");
        chatAt("tellraw.4", impactSite);
        chat("tellraw.6", Text.literal(Integer.toString(victims)).formatted(Formatting.GREEN));
        chat("tellraw.1");
        exposure.clear();
        removeBeacon();
        restoreBorder();
    }

    public void stop() {
        removeBeacon();
        removeSafeZone();
        restoreBorder();
        impactSite = null;
        age = safeTicks = victims = 0;
        waves.clear();
        exposure.clear();
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && entity != beacon && entity != zone) entity.discard();
    }

    private void restoreBorder() { borderWarning.restore(); }

    private void removeBeacon() {
        if (beacon != null) beacon.discard();
        beacon = null;
    }

    private void removeSafeZone() {
        if (zone != null) zone.discard();
        zone = null;
        safeSite = null;
    }

    private void spawn(Entity entity) {
        entity.addCommandTag(TAG);
        world.spawnEntity(entity);
    }

    private void lightning(int count) {
        for (int index = 0; index < count; index++) {
            var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (bolt == null) continue;
            bolt.setPosition(impactSite);
            world.spawnEntity(bolt);
        }
    }

    private void chatAt(String key, Vec3d at) {
        chat(key, value(at.x), value(at.y), value(at.z));
    }

    private Text value(double number) { return Text.literal(Integer.toString((int) number)).formatted(Formatting.GREEN); }

    private void chat(String key, Object... arguments) {
        var text = Text.translatable(TEXT + key, arguments);
        world.getPlayers().forEach(player -> player.sendMessage(text, false));
    }

    private final class Impact {
        private final Vec3d heading;
        private Vec3d at;
        private int age;

        Impact(Vec3d origin, Vec3d heading) {
            this.at = origin;
            this.heading = heading;
        }

        boolean tick() {
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at.add(0, 1, 0), 1, 1, 0);
            for (var player : world.getPlayers()) {
                if (player.squaredDistanceTo(at) <= 25 && MatchNotices.nuclearFlash(player)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 1));
                }
            }
            for (var player : world.getPlayers()) {
                if (player.squaredDistanceTo(at) > 25 || exposure.get(player.getUuid()) != Exposure.OUTSIDE) continue;
                var state = participantState.apply(player);
                if (state != PlayerRecovery.State.ACTIVE && state != PlayerRecovery.State.DOWNED) continue;
                exposure.put(player.getUuid(), Exposure.STRUCK);
                ++victims;
                if (player.interactionManager.getGameMode() == GameMode.ADVENTURE) eliminate.accept(player, CAUSE);
            }
            if (++age >= 20 || !passable(at)) return true;
            at = at.add(heading.multiply(2.5));
            return false;
        }
    }

    enum Exposure {
        OUTSIDE, SAFE, STRUCK;

        Exposure atShelterDistance(double squaredDistance) {
            if (this == STRUCK) return this;
            if (squaredDistance <= 9) return SAFE;
            if (squaredDistance >= 16) return OUTSIDE;
            return this;
        }
    }
}
