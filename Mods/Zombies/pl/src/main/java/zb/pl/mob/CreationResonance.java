package zb.pl.mob;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GravityVortices;

/** Shared clock and effects for the room's Resonator group. */
final class CreationResonance {
    private static final int START = 260;
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Set<MobEntity> bodies = new LinkedHashSet<>();
    private final Map<MobEntity, Team> channeling = new HashMap<>();
    private int clock, deadline;
    private boolean advance;
    private Team team;

    CreationResonance(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    void add(MobEntity body) { bodies.add(body); }

    /** Each living fighter requests the next shared tick after the current shared tick has run. */
    void tickFighter(MobEntity body) {
        advance = true;
        if (channeling.containsKey(body)) full(ParticleTypes.OMINOUS_SPAWNING, body.getPos().add(0, 1, 0), 2, 2);
    }

    void tick(List<ServerPlayerEntity> active) {
        if (!advance) return;
        advance = false;
        ++clock;
        if (clock == START) {
            var capable = living();
            if (!capable.isEmpty()) {
                for (var body : capable) prime(body);
                deadline = 300 + 20 * capable.size();
                personal(SoundEvents.BLOCK_BELL_RESONATE, 0);
                announce(0);
            }
        } else if (deadline != 0 && clock >= deadline) {
            discharge(living(), active);
        } else if (deadline != 0 && channeling.keySet().stream().noneMatch(MobEntity::isAlive)) {
            cancel(living(), active);
        }
        if (bodies.stream().noneMatch(MobEntity::isAlive)) clock = 0;
    }

    void interrupt(MobEntity body) {
        if (channeling.containsKey(body)) release(body);
    }

    void remove(MobEntity body) {
        bodies.remove(body);
        if (channeling.containsKey(body)) resetBody(body);
    }

    void clear() {
        for (var body : List.copyOf(channeling.keySet())) resetBody(body);
        if (team != null) world.getScoreboard().removeTeam(team);
        team = null;
        bodies.clear();
        advance = false;
        clock = deadline = 0;
    }

    private List<MobEntity> living() { return bodies.stream().filter(MobEntity::isAlive).toList(); }

    private void prime(MobEntity body) {
        var scoreboard = world.getScoreboard();
        if (team == null) {
            team = scoreboard.getTeam("pl_resonance");
            if (team == null) team = scoreboard.addTeam("pl_resonance");
            team.setColor(Formatting.BLUE);
        }
        var name = body.getNameForScoreboard();
        channeling.put(body, scoreboard.getScoreHolderTeam(name));
        scoreboard.addScoreHolderToTeam(name, team);
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, StatusEffectInstance.INFINITE, 0, false, false));
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 255, false, false));
        body.setAiDisabled(true);
        GravityVortices.anchor(body, true);
        var at = body.getPos().add(0, 1, 0);
        ring(at, 3, 37, 0.1);
        full(ParticleTypes.EXPLOSION, at, 1, 0);
        sound(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, body.getPos(), 2, 0);
        sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), body.getPos(), 2, 0);
        sound(SoundEvents.BLOCK_BELL_RESONATE, body.getPos(), 2, 1);
    }

    private void resetBody(MobEntity body) {
        var prior = channeling.remove(body);
        var scoreboard = world.getScoreboard();
        var name = body.getNameForScoreboard();
        if (team != null && scoreboard.getScoreHolderTeam(name) == team) {
            scoreboard.removeScoreHolderFromTeam(name, team);
            if (prior != null && scoreboard.getTeam(prior.getName()) == prior) scoreboard.addScoreHolderToTeam(name, prior);
        }
        body.removeStatusEffect(StatusEffects.GLOWING);
        body.removeStatusEffect(StatusEffects.SLOWNESS);
        body.setAiDisabled(false);
        GravityVortices.anchor(body, false);
    }

    private void release(MobEntity body) {
        resetBody(body);
        var at = body.getPos().add(0, 1, 0);
        full(ParticleTypes.FLASH, at, 1, 0);
        full(ParticleTypes.FIREWORK, at, 20, 0.2);
        sound(SoundEvents.BLOCK_BELL_USE, body.getPos(), 2, 0.9f);
        sound(SoundEvents.ENTITY_ALLAY_DEATH, body.getPos(), 2, 1);
        sound(SoundEvents.BLOCK_BELL_RESONATE, body.getPos(), 2, 1);
        for (int level = 0; level <= 3; level++) {
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, (4 - level) * 20, level, false, false));
        }
        ring(at, 3, 37, 0.1);
    }

    private void discharge(List<MobEntity> capable, List<ServerPlayerEntity> active) {
        capable.forEach(this::release);
        clock = deadline = 0;
        personal(SoundEvents.BLOCK_END_PORTAL_SPAWN, 2);
        personal(SoundEvents.BLOCK_END_PORTAL_SPAWN, 2);
        for (var body : capable) ring(body.getPos().add(0, 1, 0), 5, 62, 0.2);
        var targets = active.stream().filter(CreationResonance::eligible).toList();
        for (var player : targets) {
            for (int level = 4; level >= 0; level--) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, (5 - level) * 20, level));
            }
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 120, 0));
            var at = player.getPos().add(0, 1, 0);
            full(ParticleTypes.FIREWORK, at, 20, 0.2);
            full(ParticleTypes.FLASH, at, 1, 0);
            full(ParticleTypes.EXPLOSION, at, 1, 0);
            ring(at, 3, 37, 0.1);
            MatchNotices.resonanceFlash(player);
        }
        announce(1);
        // The color overlay must own the title before native damage can down a player.
        for (var player : targets) damage.accept(player, capable.size() * 30);
    }

    private void cancel(List<MobEntity> capable, List<ServerPlayerEntity> active) {
        capable.forEach(this::release);
        clock = deadline = 0;
        for (var player : active) {
            if (eligible(player)) player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 2));
        }
        for (var body : capable) ring(body.getPos().add(0, 1, 0), 3, 37, 0.1);
        for (var body : capable) sound(SoundEvents.ENTITY_PLAYER_LEVELUP, body.getPos(), 2, 0);
        announce(2);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void announce(int outcome) {
        var message = Text.translatable("zb.zombie.resonance." + outcome);
        for (var player : world.getPlayers()) player.sendMessage(message, false);
        personal(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1);
    }

    private void personal(SoundEvent sound, float pitch) {
        for (var player : world.getPlayers()) ArenaSound.personal(player, sound, SoundCategory.RECORDS, 10, pitch);
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private void full(ParticleEffect particle, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, particle, at, count, -1, speed);
    }

    private void ring(Vec3d at, int radius, int segments, double speed) {
        for (int step = 0; step <= segments; step++) {
            double angle = step * 2 * Math.PI / segments;
            double x = Math.round(-100 * radius * Math.sin(angle)) / 100.0;
            double z = Math.round(-100 * radius * Math.cos(angle)) / 100.0;
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 0, -1, x, 0, z, speed);
        }
    }
}
