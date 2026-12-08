package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** The Apostle's charge, stationary rune and half-block beam samples. */
final class AshApostleLaser {
    private static final int DAMAGE = 120;
    private static final int LAST_SAMPLE = 65;
    private static final DustColorTransitionParticleEffect RED_TO_BLACK = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 4);
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordShelter shelter;
    private final SkillDamage.Sink immediateDamage;
    private ItemDisplayEntity rune;
    private int runeFrame;
    private int postWaveBeat;

    AshApostleLaser(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, SkillDamage.Sink immediateDamage) {
        this.world = world;
        this.visuals = visuals;
        this.shelter = shelter;
        this.immediateDamage = immediateDamage;
    }

    void tick(WitherSkeletonEntity body, List<ServerPlayerEntity> active, int waveBeat) {
        if (rune != null) {
            if (++runeFrame == 16) removeRune();
            else updateRune();
        }
        if (body == null || !body.isAlive()) return;
        if (waveBeat > 0) {
            if (waveBeat >= 60 && waveBeat <= 510) action(body, active, waveBeat % 60 + 60);
            return;
        }
        action(body, active, ++postWaveBeat);
        if (postWaveBeat == 90) postWaveBeat = 30;
    }

    private void action(WitherSkeletonEntity body, List<ServerPlayerEntity> active, int beat) {
        if (beat == 60) {
            body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, body.getPos(), 1.5f, 1);
        } else if (beat == 80 || beat == 90) {
            Vec3d eye = body.getPos().add(0, 2, 0);
            var target = active.stream()
                    .filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE)
                    .filter(player -> player.squaredDistanceTo(eye) <= 80 * 80)
                    .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(eye))).orElse(null);
            if (target != null) {
                var aim = FirelordVisuals.aim(target.getEyePos().subtract(eye));
                Vec3d origin = eye.add(aim.forward());
                if (beat == 80) showRune(origin);
                else fire(origin, aim, active);
            }
            if (beat == 90) body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        }
    }

    private void showRune(Vec3d at) {
        removeRune();
        rune = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
        rune.setPosition(at);
        runeFrame = 0;
        updateRune();
        var transform = (DisplayTransform) rune;
        transform.zb$brightness(new Brightness(15, 15));
        transform.zb$billboard(DisplayEntity.BillboardMode.CENTER);
        transform.zb$transform(new AffineTransformation(null, null, new Vector3f(3, 3, 0.0001f), null));
        visuals.add(rune);
    }

    private void updateRune() {
        var stack = new ItemStack(Items.DIAMOND);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "particle/nightmare/" + runeFrame));
        ((DisplayItem) rune).zb$item(stack);
    }

    private void fire(Vec3d origin, FirelordVisuals.Aim aim, List<ServerPlayerEntity> active) {
        PlParticles.otherLevels(world, ParticleTypes.FLAME, origin, 20, 10, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, origin, 20, 10, 0.1);
        point(ParticleTypes.FLASH, origin);
        point(ParticleTypes.EXPLOSION, origin);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, origin, 5, 2, 0);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, origin, -1, visuals.fewerChance(1), 0);
        visuals.sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, origin, 1.5f, 1);

        Vec3d up = aim.up().multiply(0.2);
        var candidates = new ArrayList<>(active.stream()
                .filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList());
        var hit = new ArrayList<ServerPlayerEntity>();
        boolean blocked = false;
        for (int step = 0; step <= LAST_SAMPLE; step++) {
            Vec3d sample = origin.add(up.add(aim.forward().multiply(step * 0.5)));
            point(RED_TO_BLACK, sample);
            point(ParticleTypes.LAVA, sample);
            PlParticles.otherLevels(world, ParticleTypes.DRIPPING_LAVA, sample, 4, 2, 0.05, 0.05, 0.05, 0);
            Vec3d feet = sample.subtract(0, 1.3, 0);
            if (shelter.protects(feet)) blocked = true;
            for (var candidate = candidates.iterator(); candidate.hasNext();) {
                var player = candidate.next();
                if (player.squaredDistanceTo(feet) > 0.8 * 0.8) continue;
                hit.add(player);
                candidate.remove();
            }
        }
        if (blocked) shelter.hit(DAMAGE);
        for (var player : hit) {
            if (shelter.protects(player.getPos())) continue;
            immediateDamage.hit(player, DAMAGE, null);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 2, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2, false, false));
        }
    }

    private void point(ParticleEffect effect, Vec3d at) {
        PlParticles.otherLevels(world, effect, at, 1, visuals.fewerChance(1), 0);
    }

    void removeRune() {
        if (rune != null) visuals.remove(rune);
        rune = null;
    }

    void clear() {
        removeRune();
        postWaveBeat = 0;
    }
}
