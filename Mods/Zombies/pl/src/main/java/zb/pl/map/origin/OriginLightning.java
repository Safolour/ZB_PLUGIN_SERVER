package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Normal and large thunderstrikes retain their separate windup and wave timing. */
final class OriginLightning {
    private static final Text LIGHTNING = Text.translatable("zb.zombie.name.creation.origin.lightning");
    private static final int DAMAGE = 210;
    private static final List<Integer> NORMAL_RADII = List.of(5);
    private static final List<Integer> LARGE_RADII = List.of(8, 13, 18);
    private static final DustColorTransitionParticleEffect NORMAL_EDGE = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 1.5f);
    private static final DustColorTransitionParticleEffect LARGE_EDGE = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 4);
    private static final DustColorTransitionParticleEffect NORMAL_INNER = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 1);
    private static final DustColorTransitionParticleEffect LARGE_INNER = new DustColorTransitionParticleEffect(0xffff0000, 0xffffffff, 3.5f);
    private static final Brightness RING_LIGHT = new Brightness(15, 15);
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink immediateDamage;
    private final List<Entity> circles = new ArrayList<>();
    private boolean large;
    private int age;

    OriginLightning(ServerWorld world, OriginEffects effects, SkillDamage.Sink immediateDamage) {
        this.world = world;
        this.effects = effects;
        this.immediateDamage = immediateDamage;
    }

    boolean active() { return age > 0; }
    boolean large() { return large && active(); }

    void start(OriginFighter boss, boolean large) {
        this.large = large;
        age = 1;
        var castFrom = boss.body.getPos();
        if (large) boss.move(OriginEncounter.CENTER, boss.body.getYaw());
        var at = boss.body.getPos();
        boss.body.setAiDisabled(true);
        boss.body.setVelocity(Vec3d.ZERO);
        effects.glow(boss.body, large ? Formatting.DARK_RED : Formatting.RED);
        effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 0);
        effects.sound(SoundEvents.BLOCK_BEACON_ACTIVATE, at, 2, 1);
        for (var viewer : effects.audience()) {
            if (viewer.squaredDistanceTo(at) <= 80 * 80) {
                ArenaSound.personal(viewer, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            }
        }
        for (float width : large ? new float[]{10, 25, 40} : new float[]{12}) {
            var pose = new AffineTransformation(new Vector3f(0, 1.6f, 0), null, new Vector3f(width, 3, width), null);
            circles.add(effects.authoredDisplay(at, "origin_circle", pose, 0, RING_LIGHT));
        }
        warn(castFrom, boss.name);
    }

    private void warn(Vec3d castFrom, Text bossName) {
        int id = large ? 7 : 1;
        var title = Text.translatable("zb.zombie.laser");
        var subtitle = Text.translatable("zb.zombie.origin.title." + id);
        var chat = Text.translatable("zb.zombie.origin.tellraw." + id, bossName, LIGHTNING);
        // Use the pre-teleport position for the large cast's title selector.
        for (var viewer : effects.audience()) {
            if (viewer.squaredDistanceTo(castFrom) > 80 * 80) continue;
            MatchNotices.titleCue(viewer, title, subtitle, 0, large ? 100 : 60, 10);
            viewer.sendMessage(chat, false);
        }
    }

    /** Returns true on the final tick, which is also when the 75% cast swaps the floor. */
    boolean tick(OriginFighter boss, List<ServerPlayerEntity> active) {
        if (age == 0) return false;
        ++age;
        var bodyPosition = boss.body.getPos();
        var at = large ? OriginEncounter.CENTER : bodyPosition;
        if (large && (bodyPosition.x != at.x || bodyPosition.z != at.z)) {
            boss.move(new Vec3d(at.x, bodyPosition.y, at.z), boss.body.getYaw());
        }
        if (age <= (large ? 101 : 51)) charge(at);
        if (age == (large ? 101 : 51)) clearCircles();
        if (!large && age == 61) boss.body.setAiDisabled(false);
        if (large ? age == 111 || age == 121 : age == 56 || age == 66) wave(boss, at, active);
        if (age < (large ? 131 : 70)) return false;
        boss.body.setAiDisabled(false);
        effects.glow(boss.body, null);
        clear();
        return true;
    }

    private void wave(OriginFighter boss, Vec3d at, List<ServerPlayerEntity> active) {
        effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, at, 2, 1);
        effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 1);
        Text cause = Text.translatable("zb.zombie.name.using", boss.name, LIGHTNING);
        for (var offset : OriginGeometry.lightning(large)) effects.light(at.add(offset[0], offset[1], offset[2]), 1, true);
        // The original selections overlap and resolve one after the other, inner first.
        for (int radius : large ? LARGE_RADII : NORMAL_RADII) {
            for (var player : active) {
                if (player.squaredDistanceTo(at) <= radius * radius) immediateDamage.hit(player, DAMAGE, cause);
            }
        }
    }

    private void charge(Vec3d at) {
        int frame = age - 2;
        float yaw = frame * 5f;
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var left = forward.crossProduct(FunctionLaserEffects.forward(yaw, -90)).negate();
        var edgeCenter = at.add(0, large ? 0.1375 : 0.2, 0);
        cross(large ? LARGE_EDGE : NORMAL_EDGE, edgeCenter, forward, left, large ? 20 : 6);
        if (large) {
            for (int offset = 5; offset <= 10; offset += 5) {
                var longitudinal = forward.multiply(offset);
                var lateral = left.multiply(offset);
                mote(LARGE_EDGE, edgeCenter, longitudinal.add(lateral));
                mote(LARGE_EDGE, edgeCenter, longitudinal.negate().add(lateral));
                mote(LARGE_EDGE, edgeCenter, longitudinal.subtract(lateral));
                mote(LARGE_EDGE, edgeCenter, longitudinal.negate().subtract(lateral));
            }
        }
        var innerCenter = at.add(0, 0.2, 0);
        double radius = large ? 20 - (frame % 10) * 0.5 : 5.25 - (frame % 10) * 0.25;
        for (int layer = 0; layer <= Math.min(frame / 10, large ? 3 : 1); layer++) {
            cross(large ? LARGE_INNER : NORMAL_INNER, innerCenter, forward, left, radius - layer * (large ? 5 : 2.5));
        }
    }

    private void cross(DustColorTransitionParticleEffect particle, Vec3d center, Vec3d forward, Vec3d left, double radius) {
        var longitudinal = forward.multiply(radius);
        var lateral = left.multiply(radius);
        mote(particle, center, longitudinal);
        mote(particle, center, longitudinal.negate());
        mote(particle, center, lateral);
        mote(particle, center, lateral.negate());
    }

    private void mote(DustColorTransitionParticleEffect particle, Vec3d center, Vec3d offset) {
        PlParticles.otherLevelsWithin(world, particle, center, center.add(offset), 80, 1, 1, 0, 0, 0, 0);
    }

    void clear() {
        clearCircles();
        age = 0;
        large = false;
    }

    private void clearCircles() {
        circles.forEach(effects::remove);
        circles.clear();
    }
}
