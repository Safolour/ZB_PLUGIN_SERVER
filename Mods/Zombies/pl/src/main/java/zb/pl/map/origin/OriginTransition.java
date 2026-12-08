package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.presentation.MatchNotices;

/** The shared blackout and line net, plus each arena change's distinct effects. */
final class OriginTransition {
    private static final String[] LINES = {"line", "line0", "line1", "line2"};
    private static final Vec3d SOURCE_FALLBACK = new Vec3d(308.5, 92, 166.5);
    private static final Vec3d TARGET_FALLBACK = new Vec3d(292.5, 92, 150.5);
    private static final DustColorTransitionParticleEffect BURST = new DustColorTransitionParticleEffect(0xff0000, 0, 2);
    private static final List<Vec3d> BURST_PATH = burstPath();

    private enum Passage { TO_TITAN, TO_ORIGIN }

    private final ServerWorld world;
    private final OriginEffects effects;
    private final List<Line> lines = new ArrayList<>();
    private Passage passage;
    private Vec3d from, to, burstCenter;
    private int age;

    OriginTransition(ServerWorld world, OriginEffects effects) {
        this.world = world;
        this.effects = effects;
    }

    void startToTitan(Vec3d outgoing, Vec3d parking, Vec3d entry) {
        clear();
        passage = Passage.TO_TITAN;
        from = parking;
        to = entry;
        burstCenter = new Vec3d(outgoing.x, 92, outgoing.z);
        effects.fullParticle(ParticleTypes.FLAME, outgoing, 100, 0, 0, 0, 0.5);
        effects.fullParticle(ParticleTypes.ENCHANTED_HIT, outgoing, 2, 1, 3, 1, 0.5);
        prepareViewers();
        effects.sound(SoundEvents.ENTITY_WITHER_SPAWN, outgoing, 2, 0);
        effects.sound(SoundEvents.ENTITY_WITHER_SHOOT, outgoing, 2, 0);
    }

    void startToOrigin() {
        clear();
        passage = Passage.TO_ORIGIN;
        prepareViewers();
    }

    void tick(List<ServerPlayerEntity> active) {
        lines.removeIf(Line::tick);
        if (passage == null) return;
        ++age;
        if (passage == Passage.TO_TITAN && age <= 4) drawBurst();
        if (age <= 22) drawLines();
        if (age <= 19 && age % 3 == 1) lineSound();
        if (age == 1) effects.soundAtPlayers(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), 2, 0);
        if (age == 10) effects.soundAtPlayers(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 2, 0);
        if (age == 20) {
            effects.soundAtPlayers(SoundEvents.ITEM_TRIDENT_THUNDER.value(), 2, 0);
            for (var player : effects.audience()) player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, -1, 0, false, false));
        }
        if (age == 45) blackout();
        if (passage == Passage.TO_TITAN) outboundEffects(); else returnEffects(active);
        if (age == 60) beforeShift();
    }

    int age() { return age; }
    Vec3d returnSource() { return from; }
    Vec3d returnTarget() { return to; }

    /** The second thunder/impact pair is listener-relative, after the west-to-east teleport. */
    void reachedTitanArena() {
        effects.sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, new Vec3d(300.5, 99, 124.5), 10, 0);
        clearEffect(StatusEffects.NIGHT_VISION);
        effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2, 1);
        effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 2, 1);
    }

    void finish() {
        if (passage != null) {
            clearEffect(StatusEffects.DARKNESS);
            clearEffect(StatusEffects.NIGHT_VISION);
        }
        passage = null;
        from = to = burstCenter = null;
        age = 0;
    }

    void clear() {
        lines.forEach(line -> effects.remove(line.part));
        lines.clear();
        finish();
    }

    private void outboundEffects() {
        if (age >= 60 && age <= 65) effects.debrisBatch(from, true);
        if (age >= 66 && age <= 73) {
            effects.debrisBatch(to, true);
            magmaCue(to);
        }
        switch (age) {
            case 61 -> effects.concreteMotes(from.add(0, 5, 0), Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE);
            case 63 -> effects.concreteMotes(from.add(0, 5, 0), Blocks.RED_CONCRETE);
            case 64 -> effects.concreteMotes(from.add(0, 5, 0), Blocks.WHITE_CONCRETE);
            case 65 -> effects.fullParticle(ParticleTypes.SQUID_INK, from.add(0, 1, 0), 50, 0, 0, 0, 0.2);
            case 66 -> effects.concreteMotes(to.add(0, 5, 0), Blocks.BLACK_CONCRETE, Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE);
            case 67, 69 -> effects.concreteMotes(to.add(0, 5, 0), Blocks.RED_CONCRETE);
            case 68, 73 -> effects.concreteMotes(to.add(0, 5, 0), Blocks.WHITE_CONCRETE);
            case 70 -> effects.concreteMotes(to.add(0, 5, 0), Blocks.BLACK_CONCRETE, Blocks.WHITE_CONCRETE);
            case 71 -> effects.concreteMotes(to.add(0, 5, 0), Blocks.BLACK_CONCRETE, Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE);
            default -> { }
        }
    }

    private void returnEffects(List<ServerPlayerEntity> active) {
        if (age == 54) from = OriginGeometry.destination(world, active, false).orElse(SOURCE_FALLBACK);
        if (age >= 54 && age <= 59) effects.debrisBatch(from, false);
        if (age == 66) to = OriginGeometry.destination(world, active, false).orElse(TARGET_FALLBACK);
        if (age >= 66 && age <= 73) {
            effects.debrisBatch(to, false);
            magmaCue(to);
        }
    }

    private void magmaCue(Vec3d at) { effects.sound(SoundEvents.ENTITY_MAGMA_CUBE_HURT, at, 1.5f, 1); }

    private void prepareViewers() {
        for (var player : effects.audience()) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 160, 0, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, true));
        }
    }

    private void beforeShift() {
        clearEffect(StatusEffects.DARKNESS);
        boolean returning = passage == Passage.TO_ORIGIN;
        if (returning) clearEffect(StatusEffects.NIGHT_VISION);
        effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2, 1);
        if (returning) effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2, 0);
        effects.soundAtPlayers(SoundEvents.BLOCK_END_PORTAL_SPAWN, 2, 0);
        if (!returning) effects.soundAtPlayers(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2, 0);
    }

    private void clearEffect(RegistryEntry<StatusEffect> effect) {
        for (var player : effects.audience()) player.removeStatusEffect(effect);
    }

    private void blackout() {
        for (var player : effects.audience()) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 2, false, false));
            MatchNotices.title(player, Text.literal("\uF000"), Text.empty(), 15, 1, 60);
        }
    }

    private void lineSound() {
        effects.soundAtPlayers(SoundEvents.BLOCK_GRAVEL_BREAK, 2, 1);
        effects.soundAtPlayers(SoundEvents.BLOCK_VINE_BREAK, 2, 0);
        effects.soundAtPlayers(SoundEvents.BLOCK_HONEY_BLOCK_FALL, 2, 0);
        effects.soundAtPlayers(SoundEvents.BLOCK_GLASS_BREAK, 2, 2);
        effects.soundAtPlayers(SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.5f, 1);
        effects.soundAtPlayers(SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.5f, 1.7f);
        effects.soundAtPlayers(SoundEvents.BLOCK_PISTON_EXTEND, 1.5f, 1.7f);
    }

    private void drawBurst() {
        for (int yaw = 0; yaw <= 360; yaw += 15) {
            for (int point = (age - 1) * 5; point < age * 5; point++) {
                var at = burstCenter.add(BURST_PATH.get(point).rotateY((float) Math.toRadians(-yaw)));
                effects.fullParticle(BURST, at, 5, 0.3, 0.3, 0.3, 0);
            }
        }
    }

    private static List<Vec3d> burstPath() {
        var points = new ArrayList<Vec3d>(20);
        var distance = Vec3d.ZERO;
        for (int turn = 0; turn < 20; turn++) {
            double radians = Math.toRadians(turn);
            distance = distance.add(-Math.sin(radians) * 0.5, 0, Math.cos(radians) * 0.5);
            points.add(new Vec3d(Math.round(distance.x * 1e6) / 1e6, 0, Math.round(distance.z * 1e6) / 1e6));
        }
        return List.copyOf(points);
    }

    private void drawLines() {
        var random = world.getRandom();
        for (int index = 0; index < 25; index++) {
            int x = passage == Passage.TO_ORIGIN ? random.nextBetween(292, 359) : random.nextBetween(290, 311);
            var at = new Vec3d(x, random.nextBetween(92, 113), random.nextBetween(131, 171));
            var transform = new AffineTransformation(new Vector3f(0, -15, 0),
                    new Quaternionf(0, 0, 0.9589243f, -0.2836621f), new Vector3f(1000, 1, 1), null);
            int yaw = random.nextBetween(-179, 180);
            lines.add(new Line(effects.authoredDisplay(at, LINES[random.nextInt(LINES.length)], transform, yaw)));
        }
    }

    private final class Line {
        final ItemDisplayEntity part;
        int age;

        Line(ItemDisplayEntity part) { this.part = part; }

        boolean tick() {
            if (++age < 60) return false;
            effects.remove(part);
            return true;
        }
    }
}
