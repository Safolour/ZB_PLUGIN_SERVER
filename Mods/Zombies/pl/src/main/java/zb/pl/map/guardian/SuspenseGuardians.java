package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.AbstractTeam.CollisionRule;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.settings.PlParticles;
import zb.pl.mob.MobHealthView;
import zb.pl.presentation.CombatFeedback;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.GunModule;

/** Flying adds in the crimson guardian's fight, including their gun targets and beam. */
final class SuspenseGuardians {
    static final String NAME_KEY = "zb.zombie.name.suspenseguardian";
    static final int HEALTH = 1200;
    private static final Text NAME = Text.translatable(NAME_KEY).withColor(0xffbe59);
    private static final String HOVER_TEAM = "zombie.suspenseguardian";
    private static final String PURSUIT_TEAM = "pl_suspense_pursuit";
    private static final DustParticleEffect RED = new DustParticleEffect(0xff0000, 1.5f);
    private static final DustColorTransitionParticleEffect WARM = new DustColorTransitionParticleEffect(0xff0000, 0x7f7f00, 1.5f);
    private final ServerWorld world;
    private final GunModule guns;
    private final PowerupModule powerups;
    private final IntSupplier gunPercent;
    private final ObjIntConsumer<ServerPlayerEntity> beamDamage;
    private final Consumer<UUID> kill;
    private final Consumer<Entity> spawn, remove;
    private final SuspenseFragments fragments;
    private final Map<Entity, HoveringGuardian> members = new LinkedHashMap<>();
    private boolean warned;

    SuspenseGuardians(ServerWorld world, GuardianTerrain terrain, GunModule guns, PowerupModule powerups,
                     IntSupplier gunPercent, ObjIntConsumer<ServerPlayerEntity> beamDamage,
                     Consumer<UUID> kill, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.guns = guns;
        this.powerups = powerups;
        this.gunPercent = gunPercent;
        this.beamDamage = beamDamage;
        this.kill = kill;
        this.spawn = spawn;
        this.remove = remove;
        this.fragments = new SuspenseFragments(world, terrain);
    }

    int alive() { return members.size(); }

    boolean canSummon(int phase) { return alive() < (phase == 0 ? 4 : 6); }

    void summon(GuardianEntity caster, int phase) {
        var at = caster.getPos();
        full(ParticleTypes.FLAME, at.add(0, 1, 0), 50, 0, 0.3);
        full(ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 50, 0, 0.3);
        sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 10, 1.4f);
        sound(SoundEvents.ENTITY_GUARDIAN_DEATH_LAND, at, 10, 0);
        int spread = phase == 0 ? 18 : 25;
        var random = world.getRandom();
        for (int i = 0; i < 3; i++) {
            var velocity = new Vec3d((float) (random.nextBetween(-spread, spread) * 0.1), 2,
                    (float) (random.nextBetween(-spread, spread) * 0.1));
            var member = new HoveringGuardian(at, velocity, phase);
            members.put(member.body, member);
            MobHealthView.sync(member.body, member.health, HEALTH);
            guns.track(member.body, (player, strike, hit) -> strike(member, player, strike, hit),
                    HEALTH, null, true, () -> member.health);
        }
        if (warned) return;
        warned = true;
        for (var player : world.getPlayers()) {
            player.sendMessage(Text.translatable("zb.zombie.guardian.suspense.tellraw.0"), false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void tick(List<ServerPlayerEntity> active) {
        var iterator = members.values().iterator();
        while (iterator.hasNext()) {
            var member = iterator.next();
            if (!member.body.isAlive() || !member.carrier.isAlive()) {
                iterator.remove();
                member.clear();
            } else member.tick(active);
        }
        fragments.tick();
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        var member = members.get(target);
        if (member == null) return false;
        strike(member, player, null, null);
        return true;
    }

    void clear() {
        members.values().forEach(HoveringGuardian::clear);
        members.clear();
        fragments.clear();
    }

    void reset() {
        clear();
        warned = false;
    }

    private void strike(HoveringGuardian member, ServerPlayerEntity attacker, CombatStrike strike, EntityHitResult contact) {
        if (member.health <= 0) return;
        boolean gun = strike != null && strike.isGun();
        boolean critical = gun && GunModule.criticalHit(contact);
        int raw = strike == null ? 60 : strike.healthDamage(gunPercent.getAsInt(), critical, 150);
        if (powerups.active(Powerup.INSTAKILL) && (strike == null || strike.allowsInstantKill())) raw = member.health;
        member.health = Math.max(0, member.health - raw);
        MobHealthView.sync(member.body, member.health, HEALTH);
        if (gun) guns.recordCombatHit(attacker, critical);
        var at = member.body.getPos();
        full(RED, at.add(0, 1, 0), 10, 0.5, 0);
        sound(SoundEvents.ENTITY_GUARDIAN_HURT, at, 1.5f, 1);
        CombatFeedback.hurt(world, member.body, attacker, strike);
        if (member.health > 0) return;

        if (attacker != null) kill.accept(attacker.getUuid());
        full(RED, at.add(0, 1, 0), 20, 0.5, 0);
        full(ParticleTypes.EXPLOSION, at.add(0, 0.5, 0), 1, 0, 0);
        full(ParticleTypes.GUST, at.add(0, 0.5, 0), 1, 0, 0);
        sound(SoundEvents.ENTITY_GUARDIAN_DEATH, at, 1.5f, 1);
        if (attacker != null) {
            attacker.heal(4);
            full(ParticleTypes.HEART, attacker.getPos().add(0, 1, 0), 5, 0.3, 0);
            attacker.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 2, 2);
        }
        fragments.scatter(at, member.phase);
        members.remove(member.body);
        member.clear();
    }

    private void fire(SkeletonEntity carrier, ServerPlayerEntity target, List<ServerPlayerEntity> active) {
        var at = carrier.getPos();
        var oldLook = carrier.getRotationVec(1);
        carrier.lookAt(EntityAnchor.FEET, target.getPos());
        carrier.setVelocity(carrier.getVelocity().multiply(1, 0, 1));
        carrier.setOnGround(true);
        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 1.5f, 2);
        sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT_LAND, at, 1.5f, 1);
        var flash = at.add(oldLook).add(0, 0.5, 0);
        full(ParticleTypes.FLAME, flash, 20, 0, 0.1);
        full(ParticleTypes.FLASH, flash, 1, 0, 0);
        full(ParticleTypes.END_ROD, flash, 20, 0, 0.1);
        var origin = at.add(0, 0.5, 0);
        var direction = target.getEyePos().subtract(origin).normalize();
        for (int step = 0; step <= 20; step++) {
            var visible = origin.add(direction.multiply(step * 0.5));
            PlParticles.otherLevels(world, ParticleTypes.WAX_OFF, visible, 1, 1, 0);
            full(ParticleTypes.WAX_OFF, visible.add(direction.multiply(0.25)), 1, 0, 0);
            var feet = visible.add(0, -2, 0);
            for (var player : active) {
                if (player.squaredDistanceTo(feet) > 0.64) continue;
                full(RED, player.getPos().add(0, 1, 0), 20, 0.5, 0);
                beamDamage.accept(player, 60);
            }
        }
    }

    private void full(ParticleEffect kind, Vec3d at, int number, double spread, double speed) {
        PlParticles.otherLevels(world, kind, at, number, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent kind, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, kind, SoundCategory.RECORDS, volume, pitch);
    }

    private void collisionTeam(Entity entity, String name, CollisionRule rule) {
        var board = world.getScoreboard();
        var team = board.getTeam(name);
        if (team == null) {
            team = board.addTeam(name);
            team.setCollisionRule(rule);
        }
        if (entity.getScoreboardTeam() != team) board.addScoreHolderToTeam(entity.getNameForScoreboard(), team);
    }

    private void discard(Entity entity) {
        var team = entity.getScoreboardTeam();
        if (team != null) world.getScoreboard().removeScoreHolderFromTeam(entity.getNameForScoreboard(), team);
        remove.accept(entity);
    }

    static int hoverFloor(int phase) {
        return switch (phase) {
            case 0 -> 94;
            case 2 -> 86;
            case 3 -> 90;
            default -> throw new IllegalArgumentException("Unsupported hovering guardian phase: " + phase);
        };
    }

    private final class HoveringGuardian {
        private final GuardianEntity body;
        private final SkeletonEntity carrier;
        private final int phase;
        private int health = HEALTH;
        private int recharge;

        HoveringGuardian(Vec3d at, Vec3d velocity, int phase) {
            this.phase = phase;
            carrier = Objects.requireNonNull(EntityType.SKELETON.create(world, SpawnReason.COMMAND));
            carrier.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
            carrier.setVelocity(velocity);
            carrier.setInvulnerable(true);
            carrier.setPersistent();
            carrier.setSilent(true);
            carrier.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, false, false));
            carrier.getAttributeInstance(EntityAttributes.GRAVITY).setBaseValue(0.01);
            carrier.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
            carrier.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
            spawn.accept(carrier);

            body = Objects.requireNonNull(EntityType.GUARDIAN.create(world, SpawnReason.COMMAND));
            body.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
            body.setAiDisabled(true);
            body.setNoGravity(true);
            body.setInvulnerable(true);
            body.setPersistent();
            body.setSilent(true);
            ActorVisibility.setCombatName(body, NAME);
            body.addCommandTag("zb.pl.debug_clear_mob");
            body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
            body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            GravityVortices.anchor(body, true);
            collisionTeam(body, HOVER_TEAM, CollisionRule.NEVER);
            spawn.accept(body);
        }

        void tick(List<ServerPlayerEntity> active) {
            // Vanilla keeps the original skeleton's navigation, gravity and effect integration.
            var at = carrier.getPos();
            body.refreshPositionAndAngles(at.x, at.y, at.z, carrier.getYaw(), carrier.getPitch());
            body.setHeadYaw(carrier.getHeadYaw());
            body.setBodyYaw(carrier.getBodyYaw());
            body.setVelocity(Vec3d.ZERO);
            full(WARM, at.add(0, 1, 0), 1, 0.5, 0);

            int height = MathHelper.floor(at.y);
            int floor = hoverFloor(phase);
            if (height <= floor) carrier.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 20, 0, false, false));
            if (height >= floor + 2) carrier.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 20, 0, false, false));
            if (recharge < 81) recharge++;
            if (!(carrier.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target)) return;
            double squared = target.squaredDistanceTo(at);
            if (squared > 64) {
                if (recharge <= 10) collisionTeam(carrier, HOVER_TEAM, CollisionRule.NEVER);
                else approach(target, at);
            } else if (recharge > 80) {
                recharge = 0;
                fire(carrier, target, active);
            }
        }

        private void approach(ServerPlayerEntity target, Vec3d at) {
            recharge = 0;
            // The old command turns the carrier first but samples movement from its incoming yaw and pitch.
            var sample = at.add(carrier.getRotationVec(1).multiply(10));
            int dx = MathHelper.floor(sample.x * 10) - MathHelper.floor(at.x * 10);
            int dz = MathHelper.floor(sample.z * 10) - MathHelper.floor(at.z * 10);
            carrier.lookAt(EntityAnchor.FEET, target.getPos());
            carrier.setVelocity((float) (dx * 0.003), 0, (float) (dz * 0.003));
            carrier.setOnGround(true);
            collisionTeam(carrier, PURSUIT_TEAM, CollisionRule.PUSH_OTHER_TEAMS);
            sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT, at, 1.5f, 1);
        }

        void clear() {
            guns.untrack(body);
            discard(body);
            discard(carrier);
        }
    }
}
