package zb.pl.mob.boss;

import zb.pl.presentation.ActorVisibility;
import zb.pl.settings.PlParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.economy.MatchEconomy;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.CombatFeedback;
import zb.pl.presentation.FloatingHealth;
import zb.pl.presentation.animation.AnimationClips;
import zb.pl.presentation.animation.DisplayRig;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** PL's round-ten boss. Each state owns the timing of one original animation and action. */
public final class ChaosGolem {
    public static final String SPAWN_ID = "chaos/chaos_golem/0portal";
    public static final String TAG = "zb.pl.chaos_golem";
    private static final int LIFE = 3200;
    private static final int BAR_SIZE = 30;
    private static final BlockStateParticleEffect COPPER = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COPPER_BLOCK.getDefaultState());
    private static final AnimationClips CLIPS = AnimationClips.load("/zb_pl/chaos_golem.json");

    private enum Action {
        ENTER, JUMP, WALK_START, WALK_LOOP, WALK_END, ATTACK, HIT_GROUND, SHOOT, DEATH
    }

    private final ServerWorld world;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final Consumer<UUID> killCredit;
    private final Consumer<GolemGroundWave> groundWaves;
    private final Supplier<List<Vec3d>> meleeCenters;
    private final Set<Entity> allParts;
    private final Set<Entity> parts = new HashSet<>();
    private final CombatArmor armor = new CombatArmor(90);
    private final List<GolemMissile> missiles = new ArrayList<>();
    private final ZombieEntity nav;
    private final SlimeEntity hull;
    private final DisplayRig rig;
    private final FloatingHealth healthBar;
    private Action action = Action.ENTER;
    private Action nextAttack = Action.HIT_GROUND;
    private Action afterWalk;
    private int tick;
    private int skillCooldown;
    private int health = LIFE;
    private int flash;
    private boolean hurtPending;
    private Vec3d meleeCenter;
    private boolean alive = true;
    private boolean retired;

    public ChaosGolem(ServerWorld world, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                      Consumer<UUID> killCredit, Set<Entity> allParts, Consumer<GolemGroundWave> groundWaves,
                      Supplier<List<Vec3d>> meleeCenters) {
        this.allParts = allParts;
        this.world = world;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.killCredit = killCredit;
        this.groundWaves = groundWaves;
        this.meleeCenters = meleeCenters;
        var lightning = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (lightning != null) {
            lightning.refreshPositionAndAngles(300.5, 110, 120.5, 0, 0);
            lightning.setCosmetic(true);
            world.spawnEntity(lightning);
        }
        world.getPlayers().forEach(player -> player.sendMessage(Text.translatable("zb.zombie.spawn", bossName()).withColor(0xff8a00), false));
        Vec3d spawn = new Vec3d(300.5, 100, 126.5);
        meleeCenter = swingPoint(spawn, 0);
        nav = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
        hull = EntityType.SLIME.create(world, SpawnReason.COMMAND);
        if (nav == null || hull == null) throw new IllegalStateException("Cannot create PL golem");
        nav.refreshPositionAndAngles(spawn.x, spawn.y, spawn.z, 0, 0);
        ActorVisibility.setCombatName(nav, bossName());
        nav.setPersistent();
        nav.setSilent(true);
        ActorVisibility.hide(nav);
        nav.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
        nav.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.20);
        nav.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        nav.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        nav.setInvulnerable(true);
        nav.addCommandTag("zb.pl.boss_carrier");
        nav.addCommandTag("zb.pl.round_mob");
        spawn(nav);
        hull.setSize(5, true);
        MobHealthView.sync(hull, health, LIFE);
        hull.setAiDisabled(true);
        ActorVisibility.hide(hull);
        hull.setInvulnerable(true);
        hull.setSilent(true);
        hull.setNoGravity(true);
        hull.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
        hull.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        hull.setPosition(spawn);
        spawn(hull);
        hull.addCommandTag("cantpuncher");
        hull.addCommandTag("cantslow");
        GravityVortices.anchor(hull, true);
        hull.addCommandTag("bossbar");
        hull.addCommandTag("zb.pl.debug_clear_mob");
        guns.track(hull, this::hit, LIFE, armor, false, () -> health);
        rig = new DisplayRig(world, spawn, 0, ItemDisplayContext.HEAD, CLIPS.clip("walk_start"),
                bone -> boneItem(bone, false), this::spawn);
        healthBar = FloatingHealth.authoredThresholds(world, nav, BAR_SIZE, LIFE, 3, 5, 2, TAG, this::spawn);
    }

    public boolean alive() { return alive; }
    // Natural deaths count until the authored 42-tick removal. A jump releases the old wave immediately.
    public boolean countsForRound() { return alive && !retired; }

    public void retire() {
        if (!alive || retired) return;
        retired = true;
        missiles.forEach(GolemMissile::discard);
        missiles.clear();
        nav.setAiDisabled(true);
        if (health == 0) return;
        health = 0;
        guns.untrack(hull);
        begin(Action.DEATH);
    }

    public Vec3d meleeCenter() { return meleeCenter; }

    public void tick(List<ServerPlayerEntity> active) {
        if (!alive) return;
        if (nav.isRemoved() || !nav.isAlive()) {
            discard();
            return;
        }
        rig.tick();
        float modelYaw = action == Action.ENTER || action == Action.JUMP ? 0 : nav.getYaw();
        rig.move(nav.getPos(), modelYaw);
        meleeCenter = swingPoint(nav.getPos(), modelYaw);
        hull.setPosition(nav.getPos().add(0, 0.3, 0));
        // Publish new red/gray segments before any later beat can age that damage.
        int displayedHealth = Math.max(1, health);
        if (hurtPending || (action == Action.DEATH && tick == 0)) {
            healthBar.damage(displayedHealth);
        } else {
            healthBar.tick(displayedHealth);
        }
        updateHurt();
        missiles.removeIf(missile -> !missile.tick(nav, active));
        advanceAction(active);
        if (skillCooldown > 0) skillCooldown--;
    }

    private void advanceAction(List<ServerPlayerEntity> active) {
        Action entered;
        do {
            entered = action;
            tick++;
            switch (entered) {
                case ENTER -> enterPortal();
                case JUMP -> jump();
                case WALK_START, WALK_LOOP -> walk(active);
                case WALK_END -> {
                    walkToward(closest(active));
                    if (tick == 10) begin(afterWalk);
                }
                case ATTACK -> swing(active);
                case HIT_GROUND -> strikeGround();
                case SHOOT -> shoot(active);
                case DEATH -> {
                    if (tick == 1) playDeath();
                    if (tick >= 42) discard();
                }
            }
            // The source evaluates the remaining animation states after each transition in this order.
        } while (action.ordinal() > entered.ordinal() && action != Action.JUMP);
    }

    private void enterPortal() {
        nav.setYaw(0);
        nav.getNavigation().startMovingTo(300, 100, 133, 1);
        if (nav.getZ() >= 131 || tick >= 80) begin(Action.JUMP);
    }

    private void jump() {
        var at = nav.getPos();
        if (tick == 11) {
            nav.setVelocity(0, 0.5, 1.5);
            for (int i = 0; i < 2; i++) sound(SoundEvents.ENTITY_SNOW_GOLEM_SHOOT, at, 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 2, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.CLOUD, at.add(0, 0.5, 0), 20, -1, 0.3, 0, 0.3, 0);
        }
        if (tick == 31) {
            nav.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(3);
            groundWaves.accept(GolemGroundWave.landing(world, nav, at));
        }
        if (tick >= 11 && tick <= 31) {
            PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.5, 0), 5, -1, 0.3, 0.1, 0.3, 0.3);
        }
        if (tick >= 61) {
            skillCooldown = 80;
            begin(Action.WALK_START);
        }
    }

    private ServerPlayerEntity closest(List<ServerPlayerEntity> active) {
        return active.stream().filter(ServerPlayerEntity::isAlive)
                .min(Comparator.comparingDouble(nav::squaredDistanceTo)).orElse(null);
    }

    private void walkToward(ServerPlayerEntity target) {
        if (target != null && (nav.age % 10 == 0 || nav.getNavigation().isIdle())) nav.getNavigation().startMovingTo(target, 1);
    }

    private void walk(List<ServerPlayerEntity> active) {
        var target = closest(active);
        walkToward(target);
        if (action == Action.WALK_START && tick < 10) return;
        if (action == Action.WALK_LOOP && (tick == 20 || tick == 40) || action == Action.WALK_START) {
            sound(SoundEvents.ENTITY_IRON_GOLEM_STEP, nav.getPos(), 2, 1);
        }
        if (action == Action.WALK_LOOP && tick < 40) return;
        if (skillCooldown == 0 || target != null && target.squaredDistanceTo(nav) <= 16) {
            afterWalk = skillCooldown == 0 ? nextAttack : Action.ATTACK;
            begin(Action.WALK_END);
        } else begin(Action.WALK_LOOP);
    }

    private void swing(List<ServerPlayerEntity> active) {
        if (tick == 17) sound(SoundEvents.ITEM_TRIDENT_THROW.value(), nav.getPos(), 2, 0);
        if (tick == 20 || tick == 25) {
            for (var center : meleeCenters.get()) {
                for (var player : active) {
                    if (player.interactionManager.getGameMode() == GameMode.ADVENTURE && player.squaredDistanceTo(center) <= 9) {
                        hitSwing(player);
                    }
                }
            }
        }
        if (tick >= 40) begin(Action.WALK_START);
    }

    static Vec3d swingPoint(Vec3d origin, float yaw) {
        // The source rig keeps the left-hand locator at (-1.3125, 0.8125, 0) during this clip.
        var side = Vec3d.fromPolar(0, yaw - 90);
        return origin.add(side.multiply(-1.3125)).add(0, 0.8125, 0).add(Vec3d.fromPolar(0, yaw));
    }

    private void hitSwing(ServerPlayerEntity player) {
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, true));
        var at = player.getPos();
        sound(SoundEvents.ENTITY_PLAYER_HURT, at, 2, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at.add(0, 1, 0), 2, 2, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 10, -1, 0.2);
        damage(player, 14);
    }

    private void strikeGround() {
        if (tick == 2) nav.setAiDisabled(true);
        if (tick <= 30) GolemGroundWave.warn(world, nav.getPos(), nav.getYaw());
        if (tick == 30) groundWaves.accept(GolemGroundWave.strike(world, nav, nav.getPos(), nav.getYaw()));
        if (tick >= 60) {
            nextAttack = Action.SHOOT;
            skillCooldown = 80;
            begin(Action.WALK_START);
        }
    }

    private void shoot(List<ServerPlayerEntity> active) {
        if (tick == 10 || tick == 30) sound(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, nav.getPos(), 2, 1);
        if (tick == 20 || tick == 40) {
            PlParticles.otherLevels(world, ParticleTypes.SONIC_BOOM, handPosition(tick == 20 ? -1.3 : 1.3), 1, -1, 0);
        }
        if (tick == 60) sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, nav.getPos(), 2, 1);
        if (!active.isEmpty() && (tick == 30 || tick == 35 || tick == 40 || tick == 50 || tick == 55 || tick == 60)) {
            var random = world.getRandom();
            Vec3d from = handPosition(tick <= 40 ? -1.3 : 1.3);
            var target = active.get(random.nextInt(active.size()));
            boolean distant = target.squaredDistanceTo(from) >= 64;
            int delta = distant ? 2 : 1;
            Vec3d aim = target.getBlockPos().toBottomCenterPos().add(random.nextBetween(-delta, delta),
                    random.nextBetween(distant ? -1 : 0, distant ? 3 : 2), random.nextBetween(-delta, delta));
            missiles.add(new GolemMissile(world, from, nav.getYaw(), nav.getPitch(), aim, this::spawn, this::remove));
        }
        if (tick >= 100) {
            nextAttack = Action.HIT_GROUND;
            skillCooldown = 80;
            begin(Action.WALK_START);
        }
    }

    private void damage(ServerPlayerEntity target, float damage) {
        target.damage(world, world.getDamageSources().mobAttack(nav), damage);
    }

    private void hit(ServerPlayerEntity shooter, CombatStrike gun, EntityHitResult contact) {
        if (!alive || health == 0 || !hull.isAlive()) return;
        boolean critical = gun.isGun() && GunModule.criticalHit(contact, nav.getY() + 2.2);
        int previous = health;
        health = Math.max(0, health - gun.healthDamage(armor, 100, critical, 150));
        MobHealthView.sync(hull, health, LIFE);
        if (gun.isGun()) guns.recordCombatHit(shooter, critical);
        CombatFeedback.reward(economy, shooter, powerups.gold(critical ? gun.criticalGold() : gun.hitGold()), critical, gun);
        hurtPending |= health > 0 && health < previous;
        if (health == 0) {
            if (shooter != null) killCredit.accept(shooter.getUuid());
            guns.untrack(hull);
            begin(Action.DEATH);
        }
    }

    private void begin(Action state) {
        if (state == Action.WALK_START) nav.removeStatusEffect(StatusEffects.SLOWNESS);
        action = state;
        tick = 0;
        if (state == Action.DEATH) return;
        nav.setAiDisabled(false);
        if (state == Action.JUMP || state == Action.ATTACK || state == Action.HIT_GROUND || state == Action.SHOOT) stopWalking();
        if (state == Action.HIT_GROUND) {
            for (int i = 0; i < 2; ++i) sound(SoundEvents.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, nav.getPos(), 2, 1.4f);
        }
        if (state == Action.SHOOT) {
            sound(SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, nav.getPos(), 2, 1.4f);
            PlParticles.otherLevels(world, ParticleTypes.ANGRY_VILLAGER, nav.getPos().add(0, 1.2, 0), 20, -1, 0.3, 0.3, 0.3, 0);
        }
        rig.play(CLIPS.clip(state.name().toLowerCase(java.util.Locale.ROOT)));
    }

    public void discard() {
        if (!alive) return;
        alive = false;
        guns.untrack(hull);
        rig.discard(this::remove);
        missiles.forEach(GolemMissile::discard);
        missiles.clear();
        List.copyOf(parts).forEach(this::remove);
    }

    private void stopWalking() {
        nav.getNavigation().stop();
        nav.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 255, false, false, false));
    }

    private void updateHurt() {
        if (flash > 0 && --flash == 0) rig.showItems(bone -> boneItem(bone, false));
        if (!hurtPending) return;
        hurtPending = false;
        if (health == 0) return;
        var at = nav.getPos();
        var effects = at.add(0, 1.2, 0);
        if (flash == 0) {
            flash = 11;
            rig.showItems(bone -> boneItem(bone, true));
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effects, 1, -1, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, effects, 3, -1, 0.2, 0.2, 0.2, 0);
            sound(SoundEvents.ENTITY_IRON_GOLEM_HURT, at, 2, 0.8f);
            sound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, at, 2, 1);
        }
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, effects, 10, -1, 0.3);
        PlParticles.otherLevels(world, COPPER, effects, 30, 30, 0.5, 0.5, 0.5, 0.5);
        sound(SoundEvents.ENTITY_PLAYER_HURT, at, 2, 1);
    }

    private void playDeath() {
        stopWalking();
        rig.play(CLIPS.clip("death"));
        var at = nav.getPos();
        var effects = at.add(0, 1.2, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effects, 10, -1, 3);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, effects, 1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, effects, 20, -1, 0.3);
        PlParticles.otherLevels(world, ParticleTypes.BUBBLE_POP, effects, 50, -1, 1, 1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, effects, 30, -1, 0.5, 0.5, 0.5, 0.5);
        PlParticles.otherLevels(world, ParticleTypes.CLOUD, effects, 20, -1, 0.3, 0.3, 0.3, 0.2);
        PlParticles.otherLevels(world, ParticleTypes.FLAME, effects, 20, -1, 0.2, 0.2, 0.2, 0.3);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, effects, 20, 20, 0.2, 0.2, 0.2, 0);
        sound(SoundEvents.ENTITY_WITHER_DEATH, at, 2, 1.4f);
        sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 1);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 1);
    }

    private Vec3d forward() { return Vec3d.fromPolar(0, nav.getYaw()); }
    private Vec3d left() { return Vec3d.fromPolar(0, nav.getYaw() - 90); }
    private Vec3d handPosition(double lateral) { return nav.getPos().add(forward()).add(left().multiply(lateral)).add(0, 1.9, 0); }

    private void spawn(Entity entity) {
        parts.add(entity);
        allParts.add(entity);
        entity.addCommandTag(TAG);
        world.spawnEntity(entity);
    }

    private void remove(Entity entity) {
        parts.remove(entity);
        allParts.remove(entity);
        entity.discard();
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }

    private static Text bossName() { return Text.translatable("zb.zombie.name.chaosgolem").withColor(0xff8a00); }

    private static ItemStack boneItem(String bone, boolean damaged) {
        var item = new ItemStack(Items.DIAMOND);
        String model = damaged ? "chaos_golem_damage" : "chaos_golem";
        item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("animated_java", "blueprint/" + model + "/" + bone));
        return item;
    }
}
