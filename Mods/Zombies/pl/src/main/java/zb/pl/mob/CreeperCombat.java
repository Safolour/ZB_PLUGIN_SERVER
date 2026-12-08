package zb.pl.mob;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.GameMode;
import zb.pl.mixin.CreeperCharge;
import zb.pl.player.MapHazardDamage;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.ArenaSound;
import zb.pl.mob.NuclearCreeperBody;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Mobile creeper decoys and the Nuclear Creeper keep their original separate fuse rules. */
final class CreeperCombat {
    @FunctionalInterface
    interface Blast { void damage(MobEntity source, Vec3d position, boolean lightning); }
    private static final String TAG = "zb.pl.creeper_visual";
    private static final Text NUCLEAR = Text.translatable("zb.zombie.name.nuclearcreeper");
    static final Vec3d NUCLEAR_SPAWN = new Vec3d(300.5, 92, 132.5);
    private static final Vec3d NUCLEAR_GOAL = new Vec3d(300.5, 91, 168.5);
    private static final DustParticleEffect FLASH_RED = new DustParticleEffect(0xffff0000, 2);
    private final ServerWorld world;
    private final GunModule guns;
    private final MapHazardDamage.Router damage;
    private final PlayerMotion.Launches launches;
    private final Blast blast;
    private final Map<MobEntity, Mobile> mobile = new HashMap<>();
    private final Map<MobEntity, Nuclear> nuclear = new HashMap<>();
    private final Set<Entity> visuals = new HashSet<>();
    private final NuclearRadiation radiation;
    private Team shellTeam;

    CreeperCombat(ServerWorld world, GunModule guns, MapHazardDamage.Router damage, PlayerMotion.Launches launches, Blast blast) {
        this.world = world;
        this.guns = guns;
        this.damage = damage;
        this.launches = launches;
        this.blast = blast;
        radiation = new NuclearRadiation(world, damage.source(MapHazardDamage.Hazard.NUCLEAR_CREEPER));
    }

    void add(MobEntity entity, MobSpec spec) {
        if (spec.kind == MobSpec.Kind.CREEPER) {
            boolean lightning = spec.id.startsWith("creeper/lightningcreeper/");
            var name = Text.translatable(lightning ? "zb.zombie.name.lightningcreeper" : "zb.zombie.name.creeper")
                    .formatted(lightning ? Formatting.AQUA : Formatting.DARK_GREEN);
            ActorVisibility.setCombatName(entity, name);
            var visible = EntityType.CREEPER.create(world, SpawnReason.COMMAND);
            if (visible == null) throw new IllegalStateException("Cannot create PL creeper visual");
            visible.setPosition(entity.getPos());
            visible.setAiDisabled(true);
            visible.setNoGravity(true);
            visible.setInvulnerable(true);
            visible.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
            ActorVisibility.setCombatName(visible, name);
            charged(visible, lightning);
            addVisual(visible);
            if (shellTeam == null) {
                var scoreboard = world.getScoreboard();
                shellTeam = scoreboard.getTeam("pl_creeper_shell");
                if (shellTeam == null) shellTeam = scoreboard.addTeam("pl_creeper_shell");
                shellTeam.setCollisionRule(AbstractTeam.CollisionRule.NEVER);
            }
            world.getScoreboard().addScoreHolderToTeam(visible.getNameForScoreboard(), shellTeam);
            mobile.put(entity, new Mobile(entity, visible, lightning));
        } else if (spec.kind == MobSpec.Kind.NUCLEAR_CREEPER) {
            var boss = (CreeperEntity) entity;
            var presentation = new NuclearCreeperBody(world, boss, spec.health, NUCLEAR, PlParticles.AUDIENCE, TAG, this::addVisual);
            nuclear.put(boss, new Nuclear(boss, presentation));
            lightning(new Vec3d(300.5, 110, 120.5), 2);
            burst(NUCLEAR_SPAWN);
            world.getPlayers().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", NUCLEAR), false));
        }
    }

    int observerVisuals() {
        return (int) mobile.values().stream().filter(fighter -> fighter.visual.isAlive()).count();
    }

    boolean usesHealth(MobEntity entity) { return nuclear.containsKey(entity); }

    int health(MobEntity entity, int fallback) {
        var boss = nuclear.get(entity);
        return boss == null ? fallback : boss.presentation.health();
    }

    boolean hittable(MobEntity entity) {
        var boss = nuclear.get(entity);
        return boss == null || boss.fuse < 0 && !boss.presentation.depleted();
    }

    void hit(MobEntity entity, ServerPlayerEntity player, int amount, boolean gun) {
        var fighter = mobile.get(entity);
        if (fighter != null) fighter.hit();
        var boss = nuclear.get(entity);
        if (boss == null || boss.fuse >= 0 || boss.presentation.depleted()) return;
        boss.presentation.hit(player, amount, gun);
    }

    boolean blastDamage(MobEntity entity, int amount) {
        var boss = nuclear.get(entity);
        if (boss == null) return false;
        if (boss.fuse < 0) boss.presentation.loseHealth(amount);
        return true;
    }

    boolean depleted(MobEntity entity) {
        var boss = nuclear.get(entity);
        return boss != null && boss.presentation.depleted();
    }

    void tickFighter(MobEntity entity, List<ServerPlayerEntity> active) {
        var fighter = mobile.get(entity);
        if (fighter != null) fighter.tick(active);
        var boss = nuclear.get(entity);
        if (boss != null) boss.tick(active);
    }

    void tick(List<ServerPlayerEntity> active) {
        radiation.tick(active);
        visuals.removeIf(entity -> {
            if (!entity.isRemoved()) return false;
            leaveShellTeam(entity);
            return true;
        });
    }

    void announceNuclearKill(ServerPlayerEntity killer) {
        var message = Text.translatable("zb.zombie.killed", Text.literal(killer.getName().getString()), NUCLEAR);
        world.getPlayers().forEach(player -> player.sendMessage(message, false));
    }

    void death(MobEntity entity, List<ServerPlayerEntity> active) {
        var fighter = mobile.remove(entity);
        if (fighter != null) {
            fighter.visual.kill(world);
            sound(SoundEvents.ENTITY_CREEPER_DEATH, entity.getPos(), 1, 1);
        }
        var boss = nuclear.remove(entity);
        if (boss == null) return;
        remove(boss.presentation.label());
        if (boss.fuse >= 0) return;
        var at = entity.getPos();
        lightning(at, 3);
        burst(at);
        for (var player : active) if (adventure(player) && player.squaredDistanceTo(at) <= 100) launch(player, at);
    }

    void clear() {
        visuals.forEach(Entity::discard);
        visuals.clear();
        if (shellTeam != null) {
            world.getScoreboard().removeTeam(shellTeam);
            shellTeam = null;
        }
        mobile.clear();
        nuclear.clear();
        radiation.clear();
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !visuals.contains(entity)) entity.discard();
    }

    private final class Mobile {
        private final MobEntity carrier;
        private final CreeperEntity visual;
        private final boolean lightning;
        private int fuse = -1;
        private long lastHit = Long.MIN_VALUE;

        Mobile(MobEntity carrier, CreeperEntity visual, boolean lightning) {
            this.carrier = carrier;
            this.visual = visual;
            this.lightning = lightning;
        }

        void hit() {
            long now = world.getTime();
            if (now == lastHit) return;
            lastHit = now;
            sound(SoundEvents.ENTITY_CREEPER_HURT, carrier.getPos(), 1, 1);
            world.sendEntityDamage(visual, world.getDamageSources().generic());
            prime();
        }

        void prime() {
            if (fuse < 0) {
                fuse = 0;
                carrier.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, -1, 255, false, false));
                visual.ignite();
            }
            sound(SoundEvents.ENTITY_CREEPER_PRIMED, carrier.getPos(), 1, 1);
        }

        void tick(List<ServerPlayerEntity> active) {
            var at = carrier.getPos();
            visual.refreshPositionAndAngles(at.x, at.y, at.z, carrier.getYaw(), carrier.getPitch());
            visual.setHeadYaw(carrier.getHeadYaw());
            visual.setBodyYaw(carrier.getBodyYaw());
            int radius = lightning ? 5 : 3;
            if (fuse < 0 && active.stream().anyMatch(player -> adventure(player) && player.squaredDistanceTo(at) <= radius * radius)) prime();
            if (fuse < 0) return;
            full(ParticleTypes.SMOKE, at.add(0, 1.5, 0), 1, 0.05, 0.1);
            if (++fuse < 29) return;
            mobile.remove(carrier);
            visual.kill(world);
            carrier.discard();
            var center = at.add(0, 1, 0);
            full(ParticleTypes.FLAME, center, 20, 0, 0.2);
            full(ParticleTypes.LARGE_SMOKE, center, 20, 0, 0.2);
            full(ParticleTypes.WHITE_SMOKE, center, 20, 0, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 1, 1, 1);
            if (lightning) {
                lightning(at, 1);
                PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 3, 3, 3);
            }
            sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 1.5f, 1);
            for (var player : active) {
                if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > radius * radius) continue;
                int distance = Math.max(1, (int) Math.ceil(player.getPos().distanceTo(at)));
                int amount = lightning ? 450 - 50 * distance : 250 - 50 * distance;
                launch(player, at);
                damage.hit(lightning ? MapHazardDamage.Hazard.LIGHTNING_CREEPER : MapHazardDamage.Hazard.CREEPER, player, amount);
            }
            blast.damage(carrier, at, lightning);
        }
    }

    private final class Nuclear {
        private final CreeperEntity body;
        private final NuclearCreeperBody presentation;
        private int fuse = -1;

        Nuclear(CreeperEntity body, NuclearCreeperBody presentation) {
            this.body = body;
            this.presentation = presentation;
        }

        void tick(List<ServerPlayerEntity> active) {
            var at = body.getPos();
            if (fuse >= 0 && advanceFuse(at, active)) {
                presentation.pulse(at);
                return;
            }
            if (fuse < 0) body.setPosition(at.add(FunctionLaserEffects.forward(body.getYaw(), body.getPitch()).multiply(0.03)));
            if (presentation.tick(at, active) && fuse < 0 && body.squaredDistanceTo(NUCLEAR_GOAL) <= 9) warn();
        }

        private boolean advanceFuse(Vec3d at, List<ServerPlayerEntity> active) {
            ++fuse;
            var target = active.stream().filter(player -> player.isAlive() && !player.isSpectator())
                    .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
            if (target != null) {
                body.lookAt(EntityAnchor.FEET, target.getPos());
                body.setHeadYaw(body.getYaw());
                body.setBodyYaw(body.getYaw());
            }
            PlParticles.otherLevels(world, FLASH_RED, at.add(0, 5, 0), 20, -1, 0.1, 10, 0.1, 0);
            if (fuse % 6 == 0) sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), at, 10, 1.7f);
            if (fuse >= 60) sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), at, 10, 1.8f);
            if (fuse == 100) radiation.release(at);
            if (fuse >= 100) {
                int bolts = 1;
                for (int threshold : new int[]{104, 108, 112, 114, 116, 118}) if (fuse >= threshold) bolts++;
                lightning(at, bolts);
            }
            if (fuse < 120) return false;
            nuclear.remove(body);
            remove(presentation.label());
            body.discard();
            return true;
        }

        private void warn() {
            fuse = 0;
            guns.suspendTarget(body);
            sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), NUCLEAR_GOAL, 10, 1);
            for (var player : world.getPlayers()) {
                MatchNotices.nuclearWarning(player, Text.translatable("zb.zombie.nuclearcreeper.0"));
                player.sendMessage(Text.translatable("zb.zombie.nuclearcreeper.1", NUCLEAR), false);
            }
        }
    }

    private void addVisual(Entity entity) {
        entity.addCommandTag(TAG);
        visuals.add(entity);
        world.spawnEntity(entity);
    }

    private void remove(Entity entity) {
        leaveShellTeam(entity);
        visuals.remove(entity);
        entity.discard();
    }

    private void leaveShellTeam(Entity entity) {
        if (shellTeam != null && entity.getScoreboardTeam() == shellTeam) {
            world.getScoreboard().removeScoreHolderFromTeam(entity.getNameForScoreboard(), shellTeam);
        }
    }

    private void lightning(Vec3d at, int count) {
        for (int index = 0; index < count; index++) {
            var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (bolt == null) continue;
            bolt.setPosition(at);
            world.spawnEntity(bolt);
        }
    }

    private void burst(Vec3d at) {
        var center = at.add(0, 1, 0);
        full(ParticleTypes.FIREWORK, center, 40, 0, 0.2);
        full(ParticleTypes.FLASH, center, 1, 0, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 1, 1, 0);
    }

    private static void charged(CreeperEntity body, boolean charged) {
        body.getDataTracker().set(CreeperCharge.zb$charged(), charged);
    }

    private static boolean adventure(ServerPlayerEntity player) {
        return player.isAlive() && player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    private static Vec3i launchVector(Vec3d origin, Vec3d feet, int scale, int rise) {
        return new Vec3i(MathHelper.floor(feet.x * scale) - MathHelper.floor(origin.x * scale),
                MathHelper.floor(feet.y * scale) - MathHelper.floor(origin.y * scale) + rise,
                MathHelper.floor(feet.z * scale) - MathHelper.floor(origin.z * scale));
    }

    private void launch(ServerPlayerEntity player, Vec3d from) {
        launches.enqueue(player, launchVector(from, player.getPos(), 7_000, 4_000));
    }

    static Vec3d blastMobMotion(Vec3d origin, Vec3d feet) {
        var vector = launchVector(origin, feet, 8_000, 5_000);
        return new Vec3d(vector.getX() * 0.00008, vector.getY() * 0.00008, vector.getZ() * 0.00008);
    }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.RECORDS, volume, pitch);
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }
}
