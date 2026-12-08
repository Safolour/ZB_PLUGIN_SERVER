package zb.pl.mob;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.mob.boss.UltimateChaos;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Original element presentation and reactions for the Remains bomber's charge. */
final class RemainsBombEffects {
    private static final List<Vec3d> RING = ImpactRing.directions(25, 2);
    private final ServerWorld world;
    private final ElementalReactions elements;
    private final MapHazardDamage.Router damage;

    RemainsBombEffects(ServerWorld world, ElementalReactions elements, MapHazardDamage.Router damage) {
        this.world = world;
        this.elements = elements;
        this.damage = damage;
    }

    void trail(Vec3d at, Variant style) {
        var center = at.add(0, 0.2, 0);
        full(style.particle, center, 1, 0.02);
        if (style == Variant.ASHES) full(ParticleTypes.WHITE_ASH, center, 3, 0.02);
    }

    void land(Vec3d at, Variant style) {
        ring(at.subtract(0, 0.6, 0), style);
        sound(SoundEvents.ENTITY_PLAYER_BIG_FALL, at, 1.5f, 1);
        sound(SoundEvents.ENTITY_TNT_PRIMED, at, 1.5f, 1);
        sound(SoundEvents.BLOCK_BELL_USE, at, 1, 2);
        sound(SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, at, 1.5f, 1);
    }

    void warn(Vec3d at, float yaw, int age, Variant style, Entity model) {
        switch (age) {
            case 2, 15, 24, 29 -> UltimateChaos.outline(world, model, style.alternateOutline);
            case 9, 20, 27 -> UltimateChaos.outline(world, model, style.outline);
            default -> { }
        }
        var center = at.add(0, 0.2, 0);
        var ahead = FunctionLaserEffects.forward(yaw, 0).multiply(4);
        var side = FunctionLaserEffects.localOffset(yaw, 0, 3, 0, 0);
        PlParticles.mapCue(world, style.ahead, center.add(ahead), 1, 0, 0, 0, 0);
        PlParticles.mapCue(world, style.behind, center.subtract(ahead), 1, 0, 0, 0, 0);
        full(style.ahead, center.add(side), 1, 0);
        full(style.behind, center.subtract(side), 1, 0);
    }

    void burst(Vec3d at, Variant style, List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > 16) continue;
            elements.applyToPlayer(player, style.element, false);
            damage.hit(style.hazard, player, 20);
        }
        sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 1);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1.5f, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, 1, 0);
        full(ParticleTypes.FLASH, at, 1, 0);
    }

    void disarm(Vec3d at, Variant style) {
        for (var player : world.getPlayers()) {
            if (player.isAlive() && !player.isSpectator() && player.squaredDistanceTo(at) <= 16) {
                elements.applyToPlayer(player, style.element, true);
            }
        }
        ring(at.add(0, 0.4, 0), style);
        var center = at.add(0, 0.5, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 1, 1, 0);
        full(ParticleTypes.FLASH, center, 1, 0);
        sound(SoundEvents.BLOCK_GRASS_BREAK, at, 1, 2);
        sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, at, 1.5f, 1);
        sound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, at, 1.5f, 2);
        sound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, at, 1.5f, 2);
    }

    private void ring(Vec3d at, Variant style) {
        full(style.particle, at, 10, 0.2);
        for (var direction : RING) {
            PlParticles.otherLevels(world, style.particle, at, 0, -1, direction.x, 0, direction.z, 0.2);
        }
    }

    private void full(ParticleEffect type, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, type, at, count, -1, speed);
    }

    private void sound(SoundEvent type, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, type, SoundCategory.RECORDS, volume, pitch);
    }

    enum Variant {
        CRIMSON(FireElement.CRIMSON, ParticleTypes.FLAME, Formatting.DARK_RED, Formatting.DARK_GRAY, 0xffdb143d, 0xffdb143d, MapHazardDamage.Hazard.REMAINS_CRIMSON_TNT),
        WARPED(FireElement.WARPED, ParticleTypes.SOUL_FIRE_FLAME, Formatting.DARK_AQUA, Formatting.DARK_RED, 0xff008989, 0xff008989, MapHazardDamage.Hazard.REMAINS_WARPED_TNT),
        ASHES(FireElement.ASHES, ParticleTypes.SMOKE, Formatting.DARK_GRAY, Formatting.GRAY, 0xff2d4c4c, 0xff2d4c4c, MapHazardDamage.Hazard.REMAINS_ASHES_TNT),
        SPIRIT(FireElement.SPIRIT, ParticleTypes.SOUL, Formatting.GRAY, Formatting.DARK_AQUA, 0xffd8fcff, 0xffd8e5ff, MapHazardDamage.Hazard.REMAINS_SPIRIT_TNT);

        final FireElement element;
        final ParticleEffect particle;
        final Formatting outline, alternateOutline;
        final DustParticleEffect ahead, behind;
        final MapHazardDamage.Hazard hazard;

        Variant(FireElement element, ParticleEffect particle, Formatting outline, Formatting alternateOutline,
                int ahead, int behind, MapHazardDamage.Hazard hazard) {
            this.element = element;
            this.particle = particle;
            this.outline = outline;
            this.alternateOutline = alternateOutline;
            this.ahead = new DustParticleEffect(ahead, 1);
            this.behind = new DustParticleEffect(behind, 1);
            this.hazard = hazard;
        }
    }
}
