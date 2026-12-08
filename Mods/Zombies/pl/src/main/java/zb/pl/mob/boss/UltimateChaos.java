package zb.pl.mob.boss;

import zb.pl.settings.PlParticles;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zb.pl.mob.CombatArmor;
import zb.pl.presentation.FloatingHealth;

/** R20 boss combat state. The carrier moves with vanilla navigation, while the match owns damage and skills. */
public final class UltimateChaos {
    public static final String ID = "chaos/ultimate_chaos_zombie/0spawn";
    public static final String BAR_TAG = "zb.pl.ultimate_chaos_bar";
    public static final int LIFE = 30000;
    private final ServerWorld world;
    private final ZombieEntity mob;
    private static final String OUTLINE_PREFIX = "pl_r20_";
    // In the old tick, the planner consumes the first of these ten ticks on the cast's last beat.
    private static final int RECOVERY = 9;
    private final FloatingHealth bar;
    public interface Charges {
        void scatter(LivingEntity boss);
        void throwAimed(LivingEntity boss, ServerPlayerEntity target);
    }

    private final Charges chargeLauncher;
    private final UltimateChaosTnt tnt;
    private final UltimateChaosElectric electric;
    private final UltimateChaosTeleport teleport;
    private final UltimateChaosLaser laser;
    private final ObjIntConsumer<ServerPlayerEntity> nativeMelee;
    private final UltimateChaosStorm.Cast storm;
    private int health = LIFE;
    private int cooldown = 100;
    private int timer;
    private int staticCounter = 1;
    private int chargeCounter = 1;
    private int charges;
    private boolean thresholdLaser = true;
    private boolean thresholdLightning = true;
    private Skill skill;

    private enum Skill { TELEPORT, ELECTRIC, ELECTRIC_BEAM, THROW_TNT, TNT_RING, LASER, LIGHTNING }

    public UltimateChaos(ServerWorld world, ZombieEntity mob, Consumer<Entity> spawn,
                         Charges charges, CombatArmor armor, UltimateChaosElectric electric, UltimateChaosStorm storm,
                         ObjIntConsumer<ServerPlayerEntity> nativeMelee, ObjIntConsumer<ServerPlayerEntity> genericDamage) {
        this.world = world;
        this.mob = mob;
        this.chargeLauncher = charges;
        tnt = new UltimateChaosTnt(world, mob, charges);
        this.nativeMelee = nativeMelee;
        this.electric = electric;
        teleport = new UltimateChaosTeleport(world, mob, genericDamage);
        laser = new UltimateChaosLaser(world, mob, nativeMelee);
        this.storm = storm.create(mob, armor);
        bar = new FloatingHealth(world, mob, 15, LIFE, 2, 5, 5, BAR_TAG, spawn);
        lightning(new Vec3d(300.5, 110, 120.5));
        Text name = Text.translatable("zb.zombie.name.ultimatechaoszombie");
        world.getPlayers().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", name).formatted(Formatting.RED), false));
    }

    public boolean owns(net.minecraft.entity.Entity entity) { return entity == bar.entity(); }

    public void damage(int tenths) {
        storm.hit(tenths);
        health = Math.max(0, health - tenths);
        bar.damage();
    }

    public int health() { return health; }

    public boolean dead() { return health == 0; }

    public void tick(List<ServerPlayerEntity> participants) {
        if (dead()) return;
        bar.tick(health);
        boolean idle = skill == null;
        boolean scatter = skill == Skill.TNT_RING;
        if (!idle && !scatter) tickCast(participants);
        tickPassives(participants);
        if (scatter) tickCast(participants);
        if (idle) {
            if (cooldown > 0) cooldown--;
            if (cooldown == 0 && !participants.isEmpty()) plan(participants);
        }
        laser.tickEffects(participants);
    }

    private void tickCast(List<ServerPlayerEntity> participants) {
        ++timer;
        switch (skill) {
            case TELEPORT -> {
                if (teleport.tick(timer, participants)) finish(19);
            }
            case ELECTRIC, ELECTRIC_BEAM -> {
                if (electric.tickCast(mob, timer, skill == Skill.ELECTRIC_BEAM)) finish(RECOVERY);
            }
            case THROW_TNT, TNT_RING -> {
                if (tnt.tick(timer, participants, skill == Skill.THROW_TNT)) finish(RECOVERY);
            }
            case LASER -> {
                if (laser.tickCast(timer)) finish(19);
            }
            case LIGHTNING -> {
                if (storm.tick(timer, participants)) finish(RECOVERY);
            }
        }
    }

    private void plan(List<ServerPlayerEntity> players) {
        int healthPercent = health * 100 / LIFE;
        if (thresholdLaser && healthPercent <= 75) {
            thresholdLaser = false;
            begin(Skill.LASER, players);
        } else if (thresholdLightning && healthPercent <= 50) {
            thresholdLightning = false;
            begin(Skill.LIGHTNING, players);
        } else if (healthPercent >= 50) {
            switch (world.getRandom().nextInt(3)) {
                case 0 -> begin(Skill.TELEPORT, players);
                case 1 -> begin(Skill.THROW_TNT, players);
                default -> chooseElectric(players);
            }
        } else {
            switch (world.getRandom().nextInt(7)) {
                case 0, 1 -> begin(Skill.TELEPORT, players);
                case 2, 3 -> chooseElectric(players);
                case 4, 5 -> begin(Skill.TNT_RING, players);
                default -> begin(Skill.LASER, players);
            }
        }
    }

    private void chooseElectric(List<ServerPlayerEntity> players) {
        begin(players.stream().anyMatch(p -> !p.isSpectator() && p.squaredDistanceTo(mob) <= 9) ? Skill.ELECTRIC : Skill.ELECTRIC_BEAM, players);
    }

    private void begin(Skill next, List<ServerPlayerEntity> players) {
        skill = next;
        timer = 0;
        if (next == Skill.ELECTRIC || next == Skill.ELECTRIC_BEAM) {
            electric.start(mob, next == Skill.ELECTRIC_BEAM);
            return;
        }
        if (next == Skill.THROW_TNT || next == Skill.TNT_RING) return;
        if (next == Skill.TELEPORT) {
            if (!teleport.start(players)) finish(19);
            return;
        }
        if (next == Skill.LASER) {
            laser.start();
            return;
        }
        storm.start();
    }

    private void tickPassives(List<ServerPlayerEntity> players) {
        if (++staticCounter >= 60) {
            staticCounter = 1;
            electric.staticPulse(mob.getPos(), players);
        }
        if (charges < 6 && ++chargeCounter >= 200) {
            chargeCounter = 1;
            charges++;
            var speed = mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            int hundredths = (int) Math.round(speed.getBaseValue() * 100);
            speed.setBaseValue((hundredths + hundredths / 10) / 100.0);
            var attack = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            double base = attack.getBaseValue();
            attack.setBaseValue((Math.floor(base * 1000) + Math.floor(base * 100)) / 1000);
            Vec3d at = mob.getPos().add(0, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.ANGRY_VILLAGER, at, 20, -1, 0.3, 0.3, 0.3, 0);
            sound(SoundEvent.of(Identifier.ofVanilla("entity.wolf.growl")), at, 2, 1);
        }
    }

    public void finishDeath(List<ServerPlayerEntity> active) {
        var feet = mob.getPos();
        for (int index = 0; index < 3; index++) lightning(feet);
        var at = feet.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 10, -1, 10);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
        for (var particle : List.of(ParticleTypes.FIREWORK, ParticleTypes.SMOKE, ParticleTypes.LARGE_SMOKE)) {
            PlParticles.otherLevels(world, particle, at, 100, -1, 1);
        }
        for (int pitch = 2; pitch >= 0; pitch--) sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, feet, 2, pitch);
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(feet) > 64) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1, false, true, true));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            nativeMelee.accept(player, 80);
        }
        for (int index = 0; index < 15; index++) chargeLauncher.scatter(mob);
        clearBody();
    }

    public void finishRemoval(List<ServerPlayerEntity> active) {
        if (dead()) laser.tickEffects(active);
        clear();
    }

    public void clear() {
        laser.clear();
        clearBody();
    }

    private void clearBody() {
        teleport.clear();
        clearOutline(world, mob);
        storm.clear();
        bar.clear();
    }

    public static void outline(ServerWorld world, Entity entity, Formatting color) {
        var board = world.getScoreboard();
        String name = OUTLINE_PREFIX + color.getName();
        var team = board.getTeam(name);
        if (team == null) {
            team = board.addTeam(name);
            team.setColor(color);
        }
        board.addScoreHolderToTeam(entity.getNameForScoreboard(), team);
    }

    public static void clearOutline(ServerWorld world, Entity entity) {
        var board = world.getScoreboard();
        var holder = entity.getNameForScoreboard();
        var team = board.getScoreHolderTeam(holder);
        if (team != null && team.getName().startsWith(OUTLINE_PREFIX)) board.removeScoreHolderFromTeam(holder, team);
    }

    private void finish(int delay) {
        cooldown = delay;
        mob.setAiDisabled(false);
        mob.setGlowing(false);
        skill = null;
    }

    private void lightning(Vec3d at) {
        var flash = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (flash == null) return;
        flash.setPosition(at);
        flash.setCosmetic(true);
        world.spawnEntity(flash);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }
}
