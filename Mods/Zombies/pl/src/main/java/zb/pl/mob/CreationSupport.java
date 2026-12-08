package zb.pl.mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.player.PlayerAbsorption;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Later Creation and Fusion abilities, including the shared Resonance cast. */
final class CreationSupport {
    private static final String NAME = "zb.zombie.name.creation.";
    private static final DustColorTransitionParticleEffect VIRUS = new DustColorTransitionParticleEffect(0xff00ff00, 0xff003300, 1);
    private final ServerWorld world;
    private final CreationGear gear;
    private final Map<MobEntity, Unit> units = new HashMap<>();
    private final Map<ServerPlayerEntity, Integer> infection = new HashMap<>();
    private final Map<UUID, Boolean> fusionHealthGate = new HashMap<>();
    private final CreationResonance resonance;
    private final CreationElectrification electrification;
    private final CreationCradle cradle;
    private final CreationQuell quell;

    CreationSupport(ServerWorld world, CreationGear gear, GunModule guns, MapHazardDamage.Router immediate) {
        this.world = world;
        this.gear = gear;
        resonance = new CreationResonance(world, immediate.source(MapHazardDamage.Hazard.CREATION_RESONANCE));
        electrification = new CreationElectrification(world, guns, immediate.source(MapHazardDamage.Hazard.CREATION_ELECTRIFICATION));
        cradle = new CreationCradle(world, immediate.source(MapHazardDamage.Hazard.CREATION_CRADLE));
        quell = new CreationQuell(world, immediate.source(MapHazardDamage.Hazard.CREATION_QUELL));
    }

    void prepare(MobEntity body, MobSpec spec) {
        gear.equip(body, spec.id);
        if (spec == MobSpec.FUSION) {
            ActorVisibility.setCombatName(body, Text.translatable("zb.zombie.name.fusion").withColor(0xff5800));
            body.addCommandTag("cantslow");
            body.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, StatusEffectInstance.INFINITE, 0, false, false));
        } else ActorVisibility.setCombatName(body, Text.translatable(NAME + spec.id.split("/")[1]));
        units.put(body, new Unit(spec));
        if (spec == MobSpec.RESONANCE) resonance.add(body);
    }

    void tick(MobEntity body, List<ServerPlayerEntity> active) {
        var unit = units.get(body);
        if (unit == null) return;
        switch (unit.spec) {
            case VIRUS -> virus(body, unit, active);
            case FUSION -> fusion(body, active);
            case ELECTRIFICATION -> electrification.tickFighter(body, active);
            case CRADLE -> unit.clock = cradle.tick(body, unit.clock, active);
            case QUELL -> unit.clock = quell.tick(body, unit.clock, active);
            case RESONANCE -> resonance.tickFighter(body);
            default -> { }
        }
    }

    void beforeFighters(List<ServerPlayerEntity> active) { resonance.tick(active); }

    void afterWaveTick(List<ServerPlayerEntity> active) {
        electrification.tick(active);
        infection.forEach((player, count) -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, Math.min(3, (count - 1) / 2))));
        infection.clear();
        fusionHealthGate.clear();
    }

    void onHit(MobEntity body) {
        var unit = units.get(body);
        if (unit == null) return;
        if (unit.spec == MobSpec.FUSION) ArenaSound.at(world, body.getPos(), SoundEvents.ENTITY_CAT_HISS, SoundCategory.RECORDS, 0.5f, 0);
        else CreationCombat.ironHurt(world, body.getPos());
        if (unit.spec == MobSpec.RESONANCE) resonance.interrupt(body);
    }

    void remove(MobEntity body, boolean dead) {
        var unit = units.remove(body);
        if (unit == null) return;
        if (unit.spec == MobSpec.RESONANCE) resonance.remove(body);
        if (unit.spec == MobSpec.ELECTRIFICATION) electrification.remove(body);
        if (!dead) return;
        if (unit.spec == MobSpec.FUSION) {
            var at = body.getPos().add(0, 1.9, 0);
            full(ParticleTypes.GUST, at, 1, 0, 0);
            full(ParticleTypes.FLAME, at, 10, 0, 0.15);
            full(ParticleTypes.TRIAL_SPAWNER_DETECTION, at, 10, 0, 0.1);
            ArenaSound.at(world, body.getPos(), SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.RECORDS, 1.5f, 0);
        } else CreationCombat.ironDeath(world, body.getPos());
    }

    void clear() {
        resonance.clear();
        electrification.clear();
        units.clear();
        infection.clear();
        fusionHealthGate.clear();
    }

    private void virus(MobEntity body, Unit unit, List<ServerPlayerEntity> active) {
        if (++unit.clock <= 20) return;
        unit.clock = 0;
        var at = body.getPos();
        if (active.stream().noneMatch(player -> activePlayer(player) && player.squaredDistanceTo(at) <= 9)) return;
        ArenaSound.at(world, at, SoundEvents.ENTITY_ZOMBIE_INFECT, SoundCategory.RECORDS, 2, 1);
        full(TintedParticleEffect.create(ParticleTypes.ENTITY_EFFECT, 1963124807), at.add(0, 1, 0), 20, 0.1, 1);
        for (int step = 0; step <= 37; step++) {
            double angle = step * 2 * Math.PI / 37;
            double x = Math.round(-300 * Math.sin(angle)) / 100.0;
            double z = Math.round(-300 * Math.cos(angle)) / 100.0;
            full(VIRUS, at.add(x, 0, z), 1, 0, 0);
        }
        for (var player : active) if (activePlayer(player) && player.squaredDistanceTo(at) <= 16) infection.merge(player, 1, Integer::sum);
        body.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 0, false, false));
    }

    private void fusion(MobEntity body, List<ServerPlayerEntity> active) {
        var origin = body.getPos().add(FunctionLaserEffects.localOffset(body.getYaw(), body.getPitch(), 1.9, -0.2));
        full(ParticleTypes.FLAME, origin, 1, 0.05, 0.1);
        for (var player : active) {
            if (!activePlayer(player) || player.squaredDistanceTo(body) > 9) continue;
            // Multiple Fusion mobs see the same red-health gate for this entity tick.
            boolean redAllowed = fusionHealthGate.computeIfAbsent(player.getUuid(), id -> player.getHealth() >= 2);
            if (!PlayerAbsorption.spendGoldHundredths(player, 5)) {
                if (!redAllowed) continue;
                double before = (int) (player.getHealth() * 100_000.0) / 100_000.0;
                player.setHealth((float) Math.max(1, before - 0.05));
            }
            full(ParticleTypes.FLAME, player.getPos().add(0, 1.5, 0), 1, 0, 0.1);
        }
    }

    private static boolean activePlayer(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private static final class Unit {
        final MobSpec spec;
        int clock;
        Unit(MobSpec spec) { this.spec = spec; }
    }
}
