package zb.pl.mob;

import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import zb.pl.element.ElementalReactions;
import zb.pl.player.MapHazardDamage;

/** Attack states used by the Ashes and Spirit enemies. Each mob gets an independent timer. */
final class LateNetherSkills {
    private final ServerWorld world;
    private final AshWizard wizard;
    private final NetherArrows arrows;
    private final SpiritGhast spiritGhast;
    private final AshMeteor meteor;
    private final NetherSpirits spirits;

    LateNetherSkills(ServerWorld world, NetherProjectiles projectiles, ElementalReactions elements,
                     MapHazardDamage.Router immediate, BiPredicate<Vec3d, Integer> shelter) {
        this.world = world;
        wizard = new AshWizard(world, projectiles, elements, immediate.source(MapHazardDamage.Hazard.ASH_WIZARD));
        arrows = new NetherArrows(world, elements, immediate, shelter);
        spiritGhast = new SpiritGhast(world, elements, immediate, shelter);
        meteor = new AshMeteor(world, projectiles, elements, immediate.source(MapHazardDamage.Hazard.ASH_METEOR));
        spirits = new NetherSpirits(world, elements, immediate);
    }

    State newState(NetherSpec spec, MobEntity mob) {
        if (spec.kind == NetherSpec.Kind.ASH_WIZARD) wizard.appear(mob.getPos());
        return new State(spec.kind == NetherSpec.Kind.SPIRIT_GHAST ? new SpiritGhast.State() : null,
                spec.kind == NetherSpec.Kind.METEOR ? meteor.create(mob) : null);
    }

    MobEntity navigator(State state, MobEntity fallback) {
        return state.meteor == null ? fallback : state.meteor.navigator;
    }

    void removeCaster(State state) {
        if (state.meteor != null) meteor.removeCaster(state.meteor);
    }

    void tick(NetherSpec spec, MobEntity mob, State state, List<ServerPlayerEntity> players) {
        switch (spec.kind) {
            case MELT -> { }
            case ASH_SKELETON, SPIRIT_ARCHER -> state.timer = arrows.tickCaster(mob, state.timer,
                    spec.kind == NetherSpec.Kind.SPIRIT_ARCHER, players);
            case ASH_WIZARD -> state.timer = wizard.tickCaster(mob, state.timer, players);
            case METEOR -> meteor.tickCaster(state.meteor, players);
            case ASHES, SOUL -> state.timer = spirits.tickBody(mob.getPos(), state.timer, spec.kind == NetherSpec.Kind.SOUL);
            case SPIRIT_GHAST -> spiritGhast.tickBody(mob, state.ghast, players);
            case FOLLOWER -> { }
            default -> { }
        }
    }

    void hurt(NetherSpec spec, MobEntity mob) {
        switch (spec.kind) {
            case ASHES, SOUL -> spirits.hurt(mob.getPos(), spec.kind == NetherSpec.Kind.SOUL);
            case FOLLOWER -> sound(SoundEvents.ENTITY_MAGMA_CUBE_HURT, mob.getPos(), 1.5f, 1);
            default -> { }
        }
    }

    void death(NetherSpec spec, MobEntity mob, List<ServerPlayerEntity> players) {
        Vec3d at = mob.getPos();
        switch (spec.kind) {
            case ASH_WIZARD -> wizard.death(at, players);
            case SPIRIT_GHAST -> spiritGhast.death(at);
            case ASHES, SOUL -> spirits.death(at, spec.kind == NetherSpec.Kind.SOUL, players);
            case ANNIHILATE -> spirits.annihilate(at, players);
            case FOLLOWER -> {
                sound(SoundEvents.ENTITY_MAGMA_CUBE_DEATH, at, 1.5f, 1);
            }
            default -> { }
        }
    }

    void tickHazards(List<ServerPlayerEntity> players, int round) {
        wizard.tick(players, round == 40);
        arrows.tick(players, round == 40);
        spiritGhast.tickFireballs(players, round == 40);
        meteor.tickComets(players, round == 40);
        spirits.tick(round == 40);
    }

    void clear() {
        wizard.clear();
        arrows.clear();
        spiritGhast.clear();
        spirits.clear();
        meteor.clear();
    }

    void onLoad(Entity entity) {
        meteor.onLoad(entity);
        spirits.onLoad(entity);
        if (entity.getCommandTags().contains("zb.pl.nether_hazard")) entity.discard();
    }

    private void sound(SoundEvent sound, Vec3d position, float volume, float pitch) {
        world.playSound(null, position.x, position.y, position.z, sound, SoundCategory.RECORDS, volume, pitch);
    }

    static final class State {
        int timer;
        final SpiritGhast.State ghast;
        final AshMeteor.Caster meteor;

        State(SpiritGhast.State ghast, AshMeteor.Caster meteor) {
            this.ghast = ghast;
            this.meteor = meteor;
        }
    }
}
