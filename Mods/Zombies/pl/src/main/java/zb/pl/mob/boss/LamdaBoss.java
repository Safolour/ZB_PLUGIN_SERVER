package zb.pl.mob.boss;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Supplier;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.AbstractTeam.CollisionRule;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.presentation.ActorVisibility;
import zb.pl.mob.MobHealthView;
import zb.pl.economy.MatchEconomy;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.CombatFeedback;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.FloatingHealth;
import zb.pl.presentation.animation.AnimationClips;
import zb.pl.presentation.animation.DisplayRig;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;
import zb.pl.weapon.WeaponBlocks;

/** Lamda is one animated fighter with a navigation body, a hitbox, and a timed skill cycle. */
public final class LamdaBoss {
    public static final String SPAWN = "machine/lamda/0portal";
    public static final String TAG = "zb.pl.lamda";
    private static final String HULL_TEAM = "pl_lamda_hull";
    private static final int HEALTH = 80_000;
    private static final Text NAME = Text.translatable("zb.zombie.name.lamda");
    private static final Vec3d PORTAL = new Vec3d(300.5, 100, 126.5);
    private static final Box PORTAL_LIP = new Box(296, 99, 131, 305, 104, 139);
    private static final AnimationClips CLIPS = AnimationClips.load("/zb_pl/lamda.json");

    private enum Action { ENTER, JUMP, WALK_START, WALK_LOOP, WALK_END, ATTACK, SHOOT, SPRINT, LASER, DEATH }
    private final ServerWorld world;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final Consumer<UUID> killCredit;
    private final Set<Entity> allParts;
    private final Set<Entity> parts = new HashSet<>();
    private final ZombieEntity navigator;
    private final SlimeEntity hitbox;
    private final DisplayRig rig;
    private final FloatingHealth bar;
    private final LamdaOrdnance ordnance;
    private final LamdaLaser laser;
    private final LamdaMelee melee;
    private final LamdaArm leftArm;
    private Action action = Action.ENTER;
    private Action nextSpecial = Action.SHOOT;
    private Action nextAction;
    private int age, cooldown, flash, health = HEALTH;
    private boolean finished;
    private boolean retired;

    public LamdaBoss(ServerWorld world, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                     Consumer<UUID> killCredit, Set<Entity> allParts, ObjIntConsumer<ServerPlayerEntity> skillDamage,
                     LamdaOrdnance ordnance, PlayerMotion.Launches launches, Supplier<List<LamdaBoss>> liveBosses) {
        this.world = world;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.killCredit = killCredit;
        this.allParts = allParts;
        this.ordnance = ordnance;
        var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (bolt != null) {
            bolt.setPosition(300.5, 110, 120.5);
            world.spawnEntity(bolt);
        }
        world.getPlayers().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", NAME), false));
        navigator = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        navigator.refreshPositionAndAngles(PORTAL.x, PORTAL.y, PORTAL.z, 0, 0);
        navigator.setPersistent();
        navigator.setSilent(true);
        ActorVisibility.hide(navigator);
        navigator.setInvulnerable(true);
        navigator.setCanPickUpLoot(false);
        navigator.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.23f);
        navigator.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(128);
        navigator.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
        navigator.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        navigator.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        navigator.addCommandTag("zb.pl.lamda_carrier");
        navigator.addCommandTag("zb.pl.round_mob");
        ActorVisibility.setCombatName(navigator, NAME);
        add(navigator);
        hitbox = Objects.requireNonNull(EntityType.SLIME.create(world, SpawnReason.COMMAND));
        hitbox.setAiDisabled(true);
        hitbox.setNoGravity(true);
        hitbox.setInvulnerable(true);
        hitbox.setSilent(true);
        ActorVisibility.hide(hitbox);
        hitbox.setSize(5, true);
        MobHealthView.sync(hitbox, health, HEALTH);
        hitbox.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
        hitbox.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        hitbox.addCommandTag("cantpuncher");
        hitbox.addCommandTag("cantinstakill");
        hitbox.addCommandTag("cantslow");
        // Map perk filters key off the tracked damage target, not the carrier or health label.
        hitbox.addCommandTag("bossbar");
        hitbox.addCommandTag("zb.pl.debug_clear_mob");
        hitbox.setPosition(PORTAL.add(0, 0.3, 0));
        add(hitbox);
        var board = world.getScoreboard();
        var team = board.getTeam(HULL_TEAM);
        if (team == null) {
            team = board.addTeam(HULL_TEAM);
            team.setCollisionRule(CollisionRule.NEVER);
            team.setShowFriendlyInvisibles(false);
        }
        board.addScoreHolderToTeam(hitbox.getNameForScoreboard(), team);
        GravityVortices.anchor(hitbox, true);
        guns.track(hitbox, this::hit, HEALTH, null, false, () -> health);
        rig = new DisplayRig(world, PORTAL, 0, ItemDisplayContext.HEAD, CLIPS.clip("new"), bone -> model(bone, false), entity -> {
            ((ItemDisplayEntity) entity).setTeleportDuration(1);
            add(entity);
        });
        bar = FloatingHealth.authoredThresholds(world, navigator, 30, HEALTH, 3, 5, 2, TAG, this::add);
        laser = new LamdaLaser(world, this::add, this::remove, skillDamage);
        leftArm = new LamdaArm(new LamdaPose(PORTAL, 0, 0));
        melee = new LamdaMelee(world, skillDamage, launches, () -> liveBosses.get().stream()
                .filter(LamdaBoss::countsForRound).map(boss -> boss.leftArm).toList());
    }

    public boolean alive() { return !finished; }
    public boolean countsForRound() { return alive() && !retired; }

    public void retire() {
        if (!alive() || retired) return;
        retired = true;
        if (health == 0) return;
        health = 0;
        startDeath();
    }

    public int observerBodies() {
        if (finished) return 0;
        return (navigator.isAlive() ? 1 : 0) + (!hitbox.isRemoved() && hitbox.isAlive() ? 1 : 0);
    }

    public boolean slash(ServerPlayerEntity player, Entity target) {
        if (target != hitbox || hitbox.isRemoved() || health == 0) return false;
        hit(player, null, null);
        return true;
    }

    public void tick(List<ServerPlayerEntity> active) {
        if (finished) return;
        if (navigator.isRemoved() || !navigator.isAlive()) {
            discard();
            return;
        }
        ++age;
        var position = navigator.getPos();
        if (!hitbox.isRemoved()) hitbox.setPosition(position.add(0, 0.3, 0));
        float modelYaw = action == Action.ENTER || action == Action.JUMP ? 0 : navigator.getYaw();
        rig.move(position, modelYaw);
        leftArm.move(new LamdaPose(position, modelYaw, 0));
        rig.tick();
        if (flash > 0 && --flash == 0) rig.showItems(bone -> model(bone, false));
        laser.tick(active);
        var target = active.stream().min(Comparator.comparingDouble(player -> player.squaredDistanceTo(navigator))).orElse(null);
        switch (action) {
            case ENTER -> enter(target);
            case JUMP -> jump();
            case WALK_START, WALK_LOOP, WALK_END -> walk(target);
            case ATTACK -> attack(active);
            case SHOOT -> shoot(active);
            case SPRINT -> sprint(active);
            case LASER -> laser();
            case DEATH -> defeat();
        }
        if (!finished) {
            leftArm.advance();
            bar.tick(displayedHealth());
        }
        if (cooldown > 0) --cooldown;
    }

    private void enter(ServerPlayerEntity target) {
        // Give the native navigator the participant the old low-damage aggro refresh selected.
        int refresh = age % 19;
        if (target != null && ((navigator.getTarget() == null && target.squaredDistanceTo(navigator) <= 4096)
                || refresh == 10 || age > 1 && refresh == 1)) navigator.setTarget(target);
        if (!PORTAL_LIP.intersects(navigator.getBoundingBox())) return;
        navigator.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, -1, 255, false, false));
        play(Action.JUMP, "jump");
    }

    private void jump() {
        Vec3d at = navigator.getPos();
        if (age == 11) {
            navigator.setVelocity(0, 0.5, 2);
            for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_SNOW_GOLEM_SHOOT, 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 2, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.CLOUD, at.add(0, 0.5, 0), 20, -1, 0.3, 0, 0.3, 0);
        }
        if (age == 31) {
            navigator.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(3);
            ordnance.ripple(at.subtract(0, 3, 0));
            sound(SoundEvents.ENTITY_PLAYER_BIG_FALL, 2, 1);
            sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at, 1, -1, 0);
        }
        if (age >= 11 && age <= 31) {
            PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.5, 0), 5, -1, 0.3, 0.1, 0.3, 0.3);
        }
        if (age == 61) {
            navigator.removeStatusEffect(StatusEffects.SLOWNESS);
            resumeWalk(80);
            age = 1; // The walk-start updater already runs on the exit tick of the jump.
        }
    }

    private void walk(ServerPlayerEntity target) {
        if (navigator.getTarget() == null && target != null) navigator.setTarget(target);
        if (action == Action.WALK_END) {
            if (age >= 5) beginSkill();
            return;
        }
        if (action == Action.WALK_START) {
            if (age < 5) return;
            sound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 2, 1);
        }
        if (action == Action.WALK_LOOP && age % 10 == 0) sound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 2, 1);
        if (action == Action.WALK_LOOP && age < 20) return;
        if (cooldown == 0 && target != null) nextAction = nextSpecial;
        else if (target != null && target.squaredDistanceTo(navigator) <= 16) nextAction = Action.ATTACK;
        else {
            play(Action.WALK_LOOP, "walk_loop");
            return;
        }
        play(Action.WALK_END, "walk_end");
    }

    private void beginSkill() {
        switch (nextAction) {
            case ATTACK -> {
                slowNavigator();
                play(Action.ATTACK, "attack");
                age = 1;
            }
            case SHOOT -> {
                slowNavigator();
                play(Action.SHOOT, "shoot");
                age = 1;
                sound(SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 2, 1.4f);
                PlParticles.otherLevels(world, ParticleTypes.ANGRY_VILLAGER, navigator.getPos().add(0, 1.2, 0),
                        20, -1, 0.3, 0.3, 0.3, 0);
            }
            case SPRINT -> {
                slowNavigator();
                play(Action.SPRINT, "sprint");
                age = 1;
                for (int repeat = 0; repeat < 2; repeat++) sound(SoundEvents.ENTITY_BREEZE_SHOOT, 2, 0);
            }
            case LASER -> {
                slowNavigator();
                navigator.setAiDisabled(true);
                play(Action.LASER, "laser");
                laser.warnPlayers();
                if (navigator.getTarget() instanceof ServerPlayerEntity target && target.isAlive()
                        && target.interactionManager.getGameMode() == GameMode.ADVENTURE) {
                    var at = new LamdaPose(navigator.getPos(), navigator.getYaw(), navigator.getPitch());
                    teleportNavigator(at.facing(target.getEyePos()).horizontal());
                }
                age = 1;
                laser();
            }
            default -> throw new IllegalStateException("Unexpected Lamda action " + nextAction);
        }
    }

    private void attack(List<ServerPlayerEntity> active) {
        melee.tick(age, navigator.getPos(), active);
        if (age >= 50) {
            navigator.removeStatusEffect(StatusEffects.SLOWNESS);
            resumeWalk(cooldown);
        }
    }

    private void shoot(List<ServerPlayerEntity> active) {
        if (age == 20) {
            for (double side : new double[]{-1.3, 1.3}) {
                PlParticles.otherLevels(world, ParticleTypes.GUST, local(side, 1.9, 1), 1, -1, 0);
            }
        }
        if (age == 10 || age == 30) sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 2, 1);
        if (age == 60) sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 2, 1);
        int hand = missileHand(age);
        if (hand != 0) ordnance.missile(local(hand * 1.3, 1.9, 1), navigator.getYaw(), navigator.getPitch(), active);
        if (age < 140) return;
        navigator.removeStatusEffect(StatusEffects.SLOWNESS);
        nextSpecial = Action.SPRINT;
        resumeWalk(60);
    }

    static int missileHand(int age) {
        if (age >= 30 && age <= 96 && age % 6 == 0) return -1;
        if (age >= 33 && age <= 63 && age % 6 == 3) return 1;
        if (age >= 70 && age <= 100 && age % 6 == 4) return 1;
        return 0;
    }

    private void sprint(List<ServerPlayerEntity> active) {
        var start = new LamdaPose(navigator.getPos(), navigator.getYaw(), navigator.getPitch());
        if (age == 2) navigator.setAiDisabled(true);
        if (age >= 2 && age <= 30 && navigator.getTarget() instanceof ServerPlayerEntity target && active.contains(target)) {
            teleportNavigator(start.facing(target.getPos()));
        }
        if (age >= 2 && age <= 40) ordnance.sprintWarning(start);
        if (age >= 41 && age < 100) {
            if (aheadBlocked(start) || active.stream().anyMatch(player -> adventurerWithin(player, start.at(), 3))) {
                age = 100;
            } else {
                teleportNavigator(new LamdaPose(start.forward(3), start.yaw(), 0));
            }
            ordnance.sprintStep(start);
            if (age == 41) ArenaSound.at(world, start.at(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.HOSTILE, 2, 1);
        }
        if (age < 100) return;
        ordnance.sprintStop(start.at());
        navigator.setAiDisabled(false);
        navigator.removeStatusEffect(StatusEffects.SLOWNESS);
        nextSpecial = Action.LASER;
        if (active.stream().anyMatch(player -> adventurerWithin(player, start.at(), 6))) {
            cooldown = 100;
            slowNavigator();
            play(Action.ATTACK, "attack");
        } else resumeWalk(100);
    }

    private boolean aheadBlocked(LamdaPose at) {
        for (int step = 1; step <= 6; step++) {
            BlockPos block = BlockPos.ofFloored(at.forward(step));
            if (!WeaponBlocks.penetrable(world.getBlockState(block))) return true;
        }
        return false;
    }

    private static boolean adventurerWithin(ServerPlayerEntity player, Vec3d at, int radius) {
        return player.interactionManager.getGameMode() == GameMode.ADVENTURE && player.squaredDistanceTo(at) <= radius * radius;
    }

    private void teleportNavigator(LamdaPose next) {
        navigator.refreshPositionAndAngles(next.at(), next.yaw(), next.pitch());
        navigator.setHeadYaw(next.yaw());
        navigator.setVelocity(navigator.getVelocity().multiply(1, 0, 1));
        navigator.setOnGround(true);
        navigator.getNavigation().stop();
    }

    private void slowNavigator() {
        navigator.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, -1, 255, false, false));
    }

    private void laser() {
        laser.cast(age, new LamdaPose(navigator.getPos(), navigator.getYaw(), navigator.getPitch()));
        if (age < 120) return;
        navigator.removeStatusEffect(StatusEffects.SLOWNESS);
        nextSpecial = Action.SHOOT;
        resumeWalk(40);
    }

    private void resumeWalk(int delay) {
        navigator.setAiDisabled(false);
        cooldown = delay;
        play(Action.WALK_START, "walk_start");
    }

    private void play(Action next, String clip) {
        action = next;
        age = 0;
        // The old walk-loop selector names the Chaos Golem rig, so the authored
        // Lamda model intentionally stays on the last published non-loop pose.
        if (next == Action.WALK_LOOP) return;
        rig.play(CLIPS.clip(clip));
        leftArm.play(clip);
    }

    private void hit(ServerPlayerEntity attacker, CombatStrike gun, EntityHitResult contact) {
        if (health == 0 || finished) return;
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        int amount = gun == null ? 60 : gun.healthDamage(100, critical, 150);
        int previous = health;
        health = Math.max(0, health - amount);
        MobHealthView.sync(hitbox, health, HEALTH);
        if (gun != null && gun.isGun()) guns.recordCombatHit(attacker, critical);
        int gold = gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold();
        CombatFeedback.reward(economy, attacker, powerups.gold(gold), critical, gun);
        boolean firstHit = flash == 0;
        if (firstHit) {
            rig.showItems(bone -> model(bone, true));
            flash = 11;
        }
        LamdaEffects.hurt(world, hitbox.getPos(), firstHit);
        if (health > 0) {
            if (health < previous) bar.damage(health);
            return;
        }
        if (attacker != null) {
            killCredit.accept(attacker.getUuid());
            var message = Text.translatable("zb.zombie.killed", attacker.getName(), NAME);
            world.getPlayers().forEach(player -> player.sendMessage(message, false));
        }
        startDeath();
    }

    private void startDeath() {
        laser.clear();
        retireHitbox();
        navigator.setAiDisabled(true);
        navigator.setVelocity(Vec3d.ZERO);
        action = Action.DEATH;
        age = 0;
    }

    private int displayedHealth() { return Math.max(1, health); }

    private void defeat() {
        if (age == 1) {
            rig.play(CLIPS.clip("death"));
            leftArm.play("death");
            bar.damage(displayedHealth());
            LamdaEffects.defeat(world, navigator.getPos());
        }
        if (age >= 42) discard();
    }

    private void retireHitbox() {
        if (!parts.contains(hitbox)) return;
        guns.untrack(hitbox);
        hitbox.setInvulnerable(true);
        hitbox.setVelocity(Vec3d.ZERO);
    }

    public void discard() {
        if (finished) return;
        finished = true;
        retireHitbox();
        var team = hitbox.getScoreboardTeam();
        if (team != null) world.getScoreboard().removeScoreHolderFromTeam(hitbox.getNameForScoreboard(), team);
        laser.clear();
        Set.copyOf(parts).forEach(this::remove);
    }

    private Vec3d heading() { return Vec3d.fromPolar(0, navigator.getYaw()); }

    private Vec3d local(double left, double y, double forward) {
        var direction = heading();
        return navigator.getPos().add(direction.z * left, y, -direction.x * left).add(direction.multiply(forward));
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        parts.add(entity);
        allParts.add(entity);
        world.spawnEntity(entity);
    }

    private void remove(Entity entity) {
        parts.remove(entity);
        allParts.remove(entity);
        entity.discard();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        ArenaSound.at(world, navigator.getPos(), sound, SoundCategory.HOSTILE, volume, pitch);
    }

    private static ItemStack model(String bone, boolean damaged) {
        var item = Items.DIAMOND.getDefaultStack();
        item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("animated_java", "blueprint/lamda" + (damaged ? "_damage/" : "/") + bone));
        if (!damaged) item.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(List.of(), List.of(), List.of("default"), List.of()));
        return item;
    }
}
