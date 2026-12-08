package zb.pl.map.origin;

import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.weapon.FunctionLaserEffects;

/** Origin's pose and ranged hit check are separate from its five independently expiring beam layers. */
final class OriginLaser {
    private static final double RADIUS = 1.2;
    private static final int HALF_STEPS = 96;
    private static final float[][] WIDTHS = {
            {1.00f, 1.30f, 1.59f, 1.59f, 1.44f, 1.29f, 1.13f, 0.97f, 0.82f, 0.66f, 0.51f, 0.35f, 0.19f, 0.03f},
            {0.80f, 1.10f, 1.40f, 1.39f, 1.23f, 1.08f, 0.93f, 0.78f, 0.62f, 0.47f, 0.31f, 0.16f},
            {0.60f, 0.90f, 1.19f, 1.19f, 1.04f, 0.88f, 0.72f, 0.57f, 0.41f, 0.25f, 0.10f},
            {0.40f, 0.70f, 0.99f, 0.99f, 0.84f, 0.68f, 0.53f, 0.37f, 0.22f, 0.06f},
            {0.20f, 0.50f, 0.80f, 0.80f, 0.65f, 0.49f, 0.34f, 0.19f, 0.03f}
    };
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final List<Layer> layers = new ArrayList<>();
    private int age = -1;
    private Team previousTeam;
    private boolean previousAiDisabled, previousGlow;

    OriginLaser(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    boolean casting() { return age >= 0; }

    void start(OriginFighter fighter) {
        var body = fighter.body;
        previousAiDisabled = body.isAiDisabled();
        previousTeam = world.getScoreboard().getScoreHolderTeam(body.getNameForScoreboard());
        previousGlow = body.isGlowing();
        body.setAiDisabled(true);
        effects.glow(body, Formatting.DARK_RED);
        effects.sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, body.getPos(), 2, 1.5f);
        age = 0;
    }

    void tickCast(OriginFighter fighter, List<ServerPlayerEntity> active) {
        if (!casting()) return;
        var body = fighter.body;
        var origin = body.getPos();
        if (++age <= 3) {
            var target = OriginTargeting.nearest(active, origin, 80);
            if (target != null) {
                body.lookAt(EntityAnchor.FEET, target.getEyePos());
                body.setBodyYaw(body.getYaw());
            }
        }
        float yaw = body.getYaw();
        var forward = FunctionLaserEffects.forward(yaw, 0);
        var muzzle = origin.add(0, 1.2, 0).add(forward.multiply(0.8));
        if (age <= 22) FunctionLaserEffects.windup(PlParticles.AUDIENCE, world, muzzle, yaw, 0, age);
        if (age == 29) fire(fighter, active, muzzle, forward, yaw);
        if (age == 39) finish(fighter);
    }

    private void fire(OriginFighter fighter, List<ServerPlayerEntity> active, Vec3d muzzle, Vec3d forward, float yaw) {
        var origin = fighter.body.getPos();
        effects.sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, origin, 2, 1);
        effects.sound(SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, origin, 2, 1);
        effects.sound(SoundEvents.ENTITY_DOLPHIN_DEATH, origin, 2, 0);
        var modelAt = muzzle.subtract(0, 1.2, 0).subtract(forward.multiply(0.8));
        for (var widths : WIDTHS) {
            var visual = effects.authoredDisplay(modelAt, "laser", pose(widths[0]), MathHelper.wrapDegrees(yaw + 90), new Brightness(15, 0));
            layers.add(new Layer(visual, widths));
        }
        FunctionLaserEffects.flash(PlParticles.AUDIENCE, world, muzzle, 80);
        var trail = muzzle;
        for (int point = 0; point <= 30; point++) {
            FunctionLaserEffects.ray(PlParticles.AUDIENCE, world, trail, 80);
            trail = trail.add(forward);
        }
        var cause = Text.translatable("zb.zombie.name.using", fighter.name, Text.translatable("zb.zombie.laser"));
        var feet = muzzle.subtract(0, 1.2, 0);
        for (var player : active) {
            if (!player.isAlive() || player.interactionManager.getGameMode() != GameMode.ADVENTURE
                    || !touches(player.getPos(), feet, forward)) continue;
            damage.hit(player, 350, cause);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1, false, false, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0, false, false, true));
        }
    }

    static boolean touches(Vec3d target, Vec3d start, Vec3d forward) {
        for (int step = 0; step < HALF_STEPS; step++) {
            if (target.squaredDistanceTo(start.add(forward.multiply(step * 0.5))) <= RADIUS * RADIUS) return true;
        }
        return false;
    }

    void tickModels() { layers.removeIf(Layer::tick); }

    void clear(OriginFighter fighter) {
        if (casting()) finish(fighter);
        layers.forEach(layer -> effects.remove(layer.display));
        layers.clear();
    }

    private void finish(OriginFighter fighter) {
        var body = fighter.body;
        effects.glow(body, null);
        if (previousTeam != null && world.getScoreboard().getTeam(previousTeam.getName()) == previousTeam) {
            world.getScoreboard().addScoreHolderToTeam(body.getNameForScoreboard(), previousTeam);
        }
        body.setGlowing(previousGlow);
        body.setAiDisabled(previousAiDisabled);
        previousTeam = null;
        age = -1;
    }

    private static AffineTransformation pose(float width) {
        return new AffineTransformation(new Vector3f(6, 0, 0), null, new Vector3f(100, width, width), null);
    }

    private final class Layer {
        final ItemDisplayEntity display;
        final float[] widths;
        int age;

        Layer(ItemDisplayEntity display, float[] widths) {
            this.display = display;
            this.widths = widths;
        }

        boolean tick() {
            if (display.isRemoved() || ++age >= widths.length) {
                effects.remove(display);
                return true;
            }
            ((DisplayTransform) display).zb$transform(pose(widths[age]));
            return false;
        }
    }
}
