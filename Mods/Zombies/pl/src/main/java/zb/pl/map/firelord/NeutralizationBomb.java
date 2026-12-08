package zb.pl.map.firelord;

import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** A carried display descends without vanilla TNT physics after the ghast reaches its fixed drop point. */
final class NeutralizationBomb {
    enum Release { NEUTRALIZATION, LEGION }
    private static final int DAMAGE = 47_770;
    private static final Text CAUSE = Text.translatable("zb.zombie.name.using",
            Text.translatable("zb.zombie.name.neutralization"), Text.translatable("zb.zombie.name.neutralization.tnt"));
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final NeutralizationGhast ghast;
    private final FirelordShelter shelter;
    private final SkillDamage.Sink damage;
    private BlockDisplayEntity display;
    private Release release;
    private int age, countdown;
    private boolean falling;

    NeutralizationBomb(ServerWorld world, FirelordVisuals visuals, NeutralizationGhast ghast, FirelordShelter shelter,
                       SkillDamage.Sink damage) {
        this.world = world;
        this.visuals = visuals;
        this.ghast = ghast;
        this.shelter = shelter;
        this.damage = damage;
    }

    void start(Release release) {
        clear();
        this.release = release;
        ghast.beginBomb();
        var at = ghast.position().subtract(0, 3, 0);
        display = visuals.block(at, Blocks.TNT.getDefaultState(), new AffineTransformation(new Vector3f(0.5f, 0, -3),
                new Quaternionf(0.487174f, 0, 0, 0.873305f).normalize(), new Vector3f(4),
                new Quaternionf(0, 0, 0.487174f, 0.873305f).normalize()), false);
        visuals.warning(Text.translatable("zb.zombie.firelord.7"), Text.translatable("zb.zombie.firelord.7.0"), 100);
        visuals.warningChime();
    }

    boolean tick(List<ServerPlayerEntity> active) {
        if (display == null) return false;
        if (release == Release.LEGION) ghast.advanceBombFlight();
        if (!falling) {
            if (ghast.present()) display.setPosition(ghast.position().subtract(0, 3, 0));
            ++age;
            if (countdown >= 0) ++countdown;
            else if (ghast.atBombSite()) countdown = 0;
            falling = countdown >= 46 || countdown < 0 && age >= 300;
            if (!falling) return false;
        }
        var at = display.getPos().subtract(0, 1.2, 0);
        display.setPosition(at);
        if (world.getBlockState(BlockPos.ofFloored(at.subtract(0, 0.5, 0))).isIn(BlockTags.REPLACEABLE)) return false;
        explode(at, active);
        ghast.endBomb(release == Release.LEGION);
        clear();
        return true;
    }

    void clear() {
        if (display != null) visuals.remove(display);
        display = null;
        age = 0;
        countdown = -1;
        falling = false;
    }

    private void explode(Vec3d at, List<ServerPlayerEntity> active) {
        var particles = at.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, particles, 10, 5, 5, 0, 5, 0);
        PlParticles.otherLevels(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, particles, 1000, 500, 5, 1, 5, 0);
        var soundAt = at.subtract(0, 2.4, 0);
        for (int pitch = 2; pitch >= 0; pitch--) visuals.sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, soundAt, 2, pitch);
        visuals.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.HOSTILE, soundAt, 2, 0);
        visuals.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, soundAt, 2, 0);
        visuals.sound(SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.HOSTILE, soundAt, 2, 0);
        visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, soundAt, 2, 0);
        for (var player : active) {
            if (player.interactionManager.getGameMode() != GameMode.ADVENTURE || !FirelordArena.inArena(player)) continue;
            if (!shelter.protects(player.getPos())) damage.hit(player, DAMAGE, CAUSE);
        }
        shelter.hit(DAMAGE);
        if (release != Release.NEUTRALIZATION) return;
        for (var player : world.getPlayers()) if (FirelordArena.inArena(player)) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.HOSTILE, 2, 1);
        }
    }
}
