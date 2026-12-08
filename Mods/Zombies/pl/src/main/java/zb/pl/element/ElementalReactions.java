package zb.pl.element;

import zb.pl.settings.PlParticles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.PlayerMotion;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.ArenaSound;

/** Owns elemental marks and their effects. Source modules offer marks through combat events. */
public final class ElementalReactions {
    private static final int BURN_DURATION = 100;
    private static final int BURN_INTERVAL = 20;
    private static final int NEUTRAL_COLOR = 0xffffff;
    private static final SoundEvent WOLF_GROWL = SoundEvent.of(Identifier.ofVanilla("entity.wolf.growl"));
    private static final Text BURN_NAME = Text.translatable("zb.zombie.name.fire").withColor(0xffff55);
    private final ServerWorld world;
    private final SkillDamage.Sink damage;
    private final Predicate<ServerPlayerEntity> active;
    private final BooleanSupplier firelordRound;
    private final Map<UUID, PlayerState> playerMarks = new HashMap<>();
    private final Map<MobEntity, MobState> mobMarks = new HashMap<>();

    public ElementalReactions(ServerWorld world, SkillDamage.Sink damage, Predicate<ServerPlayerEntity> active,
                              BooleanSupplier firelordRound) {
        this.world = world;
        this.damage = damage;
        this.active = active;
        this.firelordRound = firelordRound;
    }

    public void attach(MobEntity mob, FireElement innate, boolean fireAspect, IntConsumer hurt) {
        mobMarks.put(mob, new MobState(innate, fireAspect, hurt));
    }

    public void remove(MobEntity mob) { mobMarks.remove(mob); }
    public boolean fireEnemy(LivingEntity mob) { return mobMarks.containsKey(mob); }

    public boolean noGold(MobEntity mob) {
        var state = mobMarks.get(mob);
        return state != null && state.noGold;
    }

    /** Lab weapons carry the player's first mark without consuming it. */
    public void shot(ServerPlayerEntity player, MobEntity mob) {
        var target = mobMarks.get(mob);
        var source = playerMarks.get(player.getUuid());
        if (target != null && source != null && source.charge.first() != null) {
            target.charge.add(source.charge.first().element(), FireCharge.Source.PLAYER);
        }
    }

    public void struckBy(ServerPlayerEntity player, Entity attacker) {
        var source = mobMarks.get(attacker);
        if (source == null || !active.test(player)) return;
        if (source.innate != null) applyToPlayer(player, source.innate, false);
        if (source.fireAspect) burn(playerState(player));
    }

    public void applyToPlayer(ServerPlayerEntity player, FireElement element, boolean fromPlayer) {
        if (!active.test(player)) return;
        playerState(player).charge.add(element, fromPlayer ? FireCharge.Source.PLAYER : FireCharge.Source.MOB);
    }

    /** Starts or refreshes the authored burn without needing a second elemental mark. */
    public void ignite(ServerPlayerEntity player, boolean firelordRound) {
        if (!active.test(player)) return;
        burn(playerState(player));
        var feet = player.getPos();
        PlParticles.otherLevels(world, ParticleTypes.FLAME, feet.add(0, 1, 0), 10, firelordRound ? 5 : -1, 0.1);
        ArenaSound.at(world, feet, SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.AMBIENT, 1, 1);
    }

    public void extinguish(ServerPlayerEntity player) {
        var state = playerMarks.get(player.getUuid());
        if (state != null) state.extinguish();
    }

    public void applyToMob(MobEntity mob, FireElement element, boolean fromPlayer) {
        var state = mobMarks.get(mob);
        if (state != null) state.charge.add(element, fromPlayer ? FireCharge.Source.PLAYER : FireCharge.Source.MOB);
    }

    public void markMobs(Vec3d center, double radius, FireElement element, MobEntity exclude) {
        markMobsMatching(center, radius, element, mob -> mob != exclude);
    }

    public void markMobsMatching(Vec3d center, double radius, FireElement element, Predicate<MobEntity> matches) {
        double squaredRadius = radius * radius;
        for (var mob : mobMarks.keySet()) if (mob.isAlive() && mob.squaredDistanceTo(center) <= squaredRadius && matches.test(mob)) {
            applyToMob(mob, element, false);
        }
    }

    public void tickMob(MobEntity mob) {
        var state = mobMarks.get(mob);
        if (state == null) return;
        var pair = state.charge.tick(state.innate, true);
        if (pair == null) return;
        var result = FireReaction.resolve(pair.first().element(), pair.second().element(), false, pair.fromPlayer());
        effects(mob, result, null, state);
        if (result.damage() > 0) state.hurt.accept(result.damage());
    }

    public void tickPlayers(List<ServerPlayerEntity> players) {
        for (var player : players) {
            var state = playerMarks.get(player.getUuid());
            if (state == null || !active.test(player)) continue;
            var pair = state.charge.tick(null, false);
            if (pair != null) {
                var result = FireReaction.resolve(pair.first().element(), pair.second().element(), true, pair.fromPlayer());
                effects(player, result, state, null);
                if (result.healing() > 0) player.heal(result.healing());
                if (result.damage() > 0) {
                    var element = result.particles();
                    int color = element == null ? NEUTRAL_COLOR : element.color();
                    if (element == FireElement.WARPED && result.bursts() == 1) color = FireElement.CRIMSON.color();
                    var cause = Text.translatable("zb.zombie.name.fire." + (element == null ? "neutral" : element.id())).withColor(color);
                    damage.hit(player, result.damage(), cause);
                }
            }
            tickBurn(player, state);
            if (state.charge.idle() && state.burnRemaining == 0) playerMarks.remove(player.getUuid());
        }
    }

    public void clear() {
        playerMarks.clear();
        mobMarks.clear();
    }

    public void clearPlayers() { playerMarks.clear(); }

    private PlayerState playerState(ServerPlayerEntity player) {
        return playerMarks.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
    }

    private void effects(LivingEntity target, FireReaction.Result result, PlayerState player, MobState mob) {
        var at = target.getPos();
        for (var effect : result.effects()) {
            switch (effect) {
                case BURN -> {
                    burn(player);
                    reactionParticle(ParticleTypes.FLAME, at.add(0, 1, 0), 10, 5, false, 0, 0.1);
                    sound(SoundEvents.BLOCK_LAVA_EXTINGUISH, at, 1);
                }
                case ROTATE -> rotate((ServerPlayerEntity) target);
                case PURIFY -> {
                    target.removeStatusEffect(StatusEffects.SLOWNESS);
                    target.removeStatusEffect(StatusEffects.WITHER);
                    if (player != null) player.extinguish();
                    sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, at, 2);
                    reactionParticle(ParticleTypes.WHITE_SMOKE, at.add(0, 1, 0), 10, 5, false, 0, 0.1);
                }
                case NO_GOLD -> mob.noGold = true;
                case HURT_CUE -> {
                    reactionParticle(ParticleTypes.DAMAGE_INDICATOR, at.add(0, 1, 0), 3, 1, true, 0.1, 0);
                    sound(SoundEvents.ENTITY_PLAYER_HURT, at, 1);
                }
                case STRENGTH_CUE -> {
                    sound(WOLF_GROWL, at, 1);
                    reactionParticle(ParticleTypes.ANGRY_VILLAGER, at.add(0, 1, 0), 3, 1, true, 0.1, 0);
                }
                case SPEED -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 60, 0));
                case HIDDEN_SPEED -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 60, 0, false, false));
                case ABSORPTION -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 60, 0));
                case WITHER -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 0));
                case WEAKNESS -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, 0));
                case STRENGTH -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 60, 0));
                case STRONG_STRENGTH -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 60, 1));
                case SLOW -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0));
                case STRONG_SLOW -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
                case FREEZE_SHORT -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255));
                case FREEZE_LONG -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 255));
            }
        }
        if (result.particles() != null) {
            var particle = switch (result.particles()) {
                case ASHES -> ParticleTypes.SMOKE;
                case CRIMSON -> ParticleTypes.FLAME;
                case SPIRIT -> ParticleTypes.SOUL;
                case WARPED -> ParticleTypes.SOUL_FIRE_FLAME;
            };
            for (int burst = 0; burst < result.bursts(); burst++) {
                reactionParticle(particle, at.add(0, 1, 0), 5, 2, true, 0, 0.1);
            }
        }
        if (result.healing() > 0) {
            reactionParticle(ParticleTypes.HEART, at.add(0, 1, 0), 3, 1, true, 0.1, 0);
        }
    }

    private void rotate(ServerPlayerEntity player) {
        float yaw = player.getYaw();
        float pitch = player.getPitch();
        switch (world.getRandom().nextInt(4)) {
            case 0 -> yaw += 8;
            case 1 -> yaw -= 8;
            case 2 -> pitch += 8;
            case 3 -> pitch -= 8;
            default -> throw new IllegalStateException("Unexpected rotation");
        }
        PlayerMotion.look(player, yaw, pitch);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0));
        var at = player.getPos();
        reactionParticle(ParticleTypes.SCULK_SOUL, at.add(0, 1, 0), 10, 5, false, 0.1, 0.1);
        reactionParticle(ParticleTypes.LARGE_SMOKE, at.add(0, 1.5, 0), 10, 5, false, 0.1, 0.1);
        sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 2);
    }

    private static void burn(PlayerState state) {
        if (state.burnRemaining == 0) state.burnDelay = BURN_INTERVAL;
        state.burnRemaining = BURN_DURATION;
    }

    private void tickBurn(ServerPlayerEntity player, PlayerState state) {
        if (state.burnRemaining <= 0 || --state.burnRemaining == 0) return;
        var at = player.getPos().add(0, 1, 0);
        if (firelordRound.getAsBoolean()) {
            int reduced = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
            PlParticles.otherNormalLevels(world, ParticleTypes.FLAME, at, 1, reduced, 0.1);
        } else {
            // The original ongoing burn is visible in all three particle settings outside R40.
            world.spawnParticles(ParticleTypes.FLAME, false, false, at.x, at.y, at.z, 1, 0, 0, 0, 0.1);
        }
        if (--state.burnDelay != 0) return;
        state.burnDelay = BURN_INTERVAL;
        damage.hit(player, 20, BURN_NAME);
        ArenaSound.personal(player, SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.MASTER, 1, 1);
    }

    private void reactionParticle(ParticleEffect effect, Vec3d at, int full, int reduced, boolean extraReduced,
                                  double spread, double speed) {
        boolean firelord = firelordRound.getAsBoolean();
        PlParticles.otherLevels(world, effect, at, full, firelord ? reduced : -1, spread, spread, spread, speed);
        if (firelord && extraReduced && ThreadLocalRandom.current().nextBoolean()) {
            PlParticles.otherLevels(world, effect, at, -1, 1, spread, spread, spread, speed);
        }
    }

    private void sound(SoundEvent sound, Vec3d at, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.AMBIENT, 1, pitch);
    }

    private static final class PlayerState {
        final FireCharge charge = new FireCharge(false);
        int burnRemaining, burnDelay;

        void extinguish() {
            burnRemaining = 0;
            burnDelay = 0;
        }
    }

    private static final class MobState {
        final FireCharge charge = new FireCharge(true);
        final FireElement innate;
        final boolean fireAspect;
        final IntConsumer hurt;
        boolean noGold;

        MobState(FireElement innate, boolean fireAspect, IntConsumer hurt) {
            this.innate = innate;
            this.fireAspect = fireAspect;
            this.hurt = hurt;
        }
    }
}
