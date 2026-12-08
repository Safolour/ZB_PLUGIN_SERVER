package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.PlayerAbsorption;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.settings.PlParticles;

/** Red and blue rings owned by an adventurer, the Firelord, or a fixed floor point. */
final class FirelordCircles {
    private static final String TEXT = "zb.zombie.firelord.2";
    private static final Vec3d LEFT = new Vec3d(294.5, 92, 145.5);
    private static final Vec3d RIGHT = new Vec3d(306.5, 92, 145.5);
    private static final int INTERVAL = 1200, LIFETIME = 400;
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final PowerupModule powerups;
    private final SkillDamage.Sink damage;
    private final IntConsumer heat;
    private final List<Ring> rings = new ArrayList<>();
    private int clock, age;

    FirelordCircles(ServerWorld world, FirelordVisuals visuals, PowerupModule powerups, SkillDamage.Sink damage, IntConsumer heat) {
        this.world = world;
        this.visuals = visuals;
        this.powerups = powerups;
        this.damage = damage;
        this.heat = heat;
    }

    boolean active() { return !rings.isEmpty(); }

    void advanceClock() { ++clock; }

    boolean tick(ZombieEntity body, boolean canStart, List<ServerPlayerEntity> active) {
        advanceClock();
        boolean started = rings.isEmpty();
        if (started && (!canStart || clock < INTERVAL)) return false;
        var adventurers = active.stream().filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
        if (started) {
            var candidates = adventurers.stream().filter(player -> player.squaredDistanceTo(body) <= 64 * 64).toList();
            if (candidates.isEmpty()) return false;
            start(body, candidates);
        }
        ++age;
        rings.forEach(ring -> ring.releaseMissingHolder(adventurers));
        rings.forEach(ring -> ring.follow(body, adventurers));
        rings.forEach(Ring::trail);
        for (var red : List.copyOf(rings)) {
            if (!red.crimson) continue;
            var blue = rings.stream().filter(ring -> !ring.crimson && inPairRange(red.position(), ring.position()))
                    .min(Comparator.comparingDouble(ring -> red.position().squaredDistanceTo(ring.position()))).orElse(null);
            if (blue != null) pair(red, blue, adventurers);
        }
        if (age >= LIFETIME && !rings.isEmpty()) fail(body, adventurers);
        return started;
    }

    void clear() {
        rings.forEach(ring -> visuals.remove(ring.display));
        rings.clear();
        clock = 0;
        age = 0;
    }

    private void start(ZombieEntity body, List<ServerPlayerEntity> players) {
        age = 0;
        clock = 0;
        visuals.chat(Text.translatable(TEXT));
        var first = players.get(world.getRandom().nextInt(players.size()));
        if (players.size() == 1) {
            var crimson = world.getRandom().nextBoolean();
            rings.add(new Ring(body.getPos(), crimson, null, Anchor.BOSS));
            rings.add(new Ring(LEFT, !crimson, null, Anchor.FLOOR));
            rings.add(new Ring(RIGHT, !crimson, null, Anchor.FLOOR));
            rings.add(new Ring(first.getPos(), crimson, first.getUuid(), Anchor.PLAYER));
        } else {
            var others = players.stream().filter(player -> player != first).toList();
            var second = others.get(world.getRandom().nextInt(others.size()));
            rings.add(new Ring(first.getPos(), true, first.getUuid(), Anchor.PLAYER));
            rings.add(new Ring(second.getPos(), false, second.getUuid(), Anchor.PLAYER));
        }
        for (boolean crimson : new boolean[]{true, false}) {
            rings.stream().filter(ring -> ring.crimson == crimson && ring.anchor != Anchor.FLOOR)
                    .sorted(Comparator.comparingInt(ring -> ring.anchor == Anchor.PLAYER ? 0 : 1)).forEach(Ring::burst);
        }
        rings.stream().filter(ring -> ring.anchor == Anchor.PLAYER).forEach(Ring::cue);
        rings.stream().filter(ring -> ring.anchor == Anchor.BOSS).forEach(Ring::cue);
        for (var ring : rings) {
            var owner = ring.holder(players);
            if (owner != null) owner.sendMessage(Text.translatable(TEXT + (ring.crimson ? ".0" : ".1"), "20"), false);
        }
    }

    private void pair(Ring red, Ring blue, List<ServerPlayerEntity> active) {
        red.reward(active);
        blue.reward(active);
        red.splash(0.25);
        blue.splash(0.25);
        powerups.drop(Powerup.PURIFICATION, midpoint(red.position(), blue.position()), false);
        visuals.sound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, red.position(), 1, 1);
        remove(red);
        remove(blue);
    }

    static Vec3d midpoint(Vec3d a, Vec3d b) {
        return new Vec3d(midpoint(a.x, b.x), midpoint(a.y, b.y), midpoint(a.z, b.z));
    }

    private static double midpoint(double a, double b) {
        long sum = (long) Math.floor(a * 1000) + (long) Math.floor(b * 1000);
        return Math.floorDiv(sum, 2) * 0.001;
    }

    private static boolean inPairRange(Vec3d center, Vec3d target) {
        return center.squaredDistanceTo(target) <= 9 && target.x > center.x - 3
                && target.y > center.y - 3 && target.z > center.z - 3;
    }

    private void fail(ZombieEntity body, List<ServerPlayerEntity> active) {
        int unresolved = (int) rings.stream().filter(ring -> ring.crimson).count();
        active.forEach(player -> player.sendMessage(Text.translatable(TEXT + ".2"), false));
        if (rings.stream().anyMatch(ring -> ring.anchor == Anchor.BOSS)) {
            visuals.sound(SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, body.getPos(), 1.5f, 0);
        }
        for (var ring : rings) {
            ring.splash(0.05);
            var at = ring.position().add(0, 0.05, 0);
            PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at, 20, 10, 0.3);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, visuals.fewerChance(1), 0);
        }
        for (var player : active) {
            var at = player.getPos();
            visuals.sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, at, 1.5f, 2);
            visuals.sound(SoundEvents.ITEM_TOTEM_USE, SoundCategory.HOSTILE, at, 1.5f, 2);
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, at.add(0, 1, 0), 20, 10, 0.2);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 1, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 100, 2, false, false));
            damage.hit(player, 120 * unresolved, null);
        }
        heat.accept(3 * unresolved);
        rings.forEach(ring -> visuals.remove(ring.display));
        rings.clear();
    }

    private void remove(Ring ring) {
        rings.remove(ring);
        visuals.remove(ring.display);
    }

    private enum Anchor { PLAYER, BOSS, FLOOR }

    private final class Ring {
        private final boolean crimson;
        private final Anchor anchor;
        private final ItemDisplayEntity display;
        private UUID owner;

        Ring(Vec3d at, boolean crimson, UUID owner, Anchor anchor) {
            this.crimson = crimson;
            this.owner = owner;
            this.anchor = anchor;
            display = visuals.model(at.add(0, 0.12, 0), Items.DIAMOND, Identifier.of("custom", "firelord/" + (crimson ? "crimson" : "warped")),
                    ItemDisplayContext.NONE, new Vector3f(8, 0.1f, 8), false);
            var transform = (DisplayTransform) display;
            transform.zb$viewRange(48);
            transform.zb$width(0);
            transform.zb$height(0);
        }

        Vec3d position() { return display.getPos(); }
        ParticleEffect flame() { return crimson ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME; }

        ServerPlayerEntity holder(List<ServerPlayerEntity> active) {
            if (owner == null) return null;
            return active.stream().filter(player -> player.getUuid().equals(owner)).findFirst().orElse(null);
        }

        void releaseMissingHolder(List<ServerPlayerEntity> active) {
            if (anchor == Anchor.PLAYER && holder(active) == null) owner = null;
        }

        void follow(ZombieEntity body, List<ServerPlayerEntity> active) {
            if (anchor == Anchor.BOSS) display.setPosition(body.getPos().add(0, 0.12, 0));
            if (anchor == Anchor.PLAYER) {
                var holder = holder(active);
                if (holder == null) {
                    var open = active.stream().filter(player -> player.squaredDistanceTo(body) <= 64 * 64)
                            .filter(player -> rings.stream().noneMatch(ring -> player.getUuid().equals(ring.owner))).toList();
                    if (!open.isEmpty()) {
                        holder = open.get(world.getRandom().nextInt(open.size()));
                        owner = holder.getUuid();
                    }
                }
                if (holder != null) display.setPosition(holder.getPos().add(0, 0.12, 0));
            }
            display.setYaw((display.getYaw() + (crimson ? -4 : 4)) % 360);
        }

        void burst() {
            var source = position().subtract(0, 0.12, 0);
            PlParticles.otherLevels(world, flame(), source.add(0, 0.1, 0), 20, 10, 0.3);
            for (var point : FirelordVisuals.CLIPS.circleBurst()) {
                var at = source.add(point[0], 0.2, point[1]);
                PlParticles.otherLevels(world, flame(), at, 0, visuals.fewerChance(0), 0, 1, 0, 0.4);
            }
        }

        void cue() {
            visuals.sound(SoundEvents.ITEM_TRIDENT_RETURN, SoundCategory.HOSTILE, position().subtract(0, 0.12, 0), 1.5f, 1);
        }

        void trail() { PlParticles.otherLevels(world, flame(), position().add(0, 0.25, 0), 1, visuals.fewerChance(1), 0.1); }

        void splash(double height) { PlParticles.otherLevels(world, flame(), position().add(0, height, 0), 20, 10, 0.3); }

        void reward(List<ServerPlayerEntity> active) {
            var player = holder(active);
            if (player == null) return;
            PlayerAbsorption.add(player, 20);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 1, false, false));
        }
    }
}
