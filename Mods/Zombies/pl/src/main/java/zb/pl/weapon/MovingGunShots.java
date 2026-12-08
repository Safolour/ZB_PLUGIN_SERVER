package zb.pl.weapon;

import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunRayAim;
import zb.pl.weapon.RainbowBurst;
import zb.pl.weapon.WeaponSlows;

import zb.pl.perk.GoldThrower;
import zb.pl.presentation.ParticleAudience;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;

/** Server-tick projectile movement, hit ledgers and snowball rebounds. */
final class MovingGunShots {
    private static final String TAG = "zb.pl.moving_gun_shot";
    private static final DustParticleEffect WHITE_SNOW = new DustParticleEffect(0xffffffff, 1);
    private static final DustParticleEffect CYAN_SNOW = new DustParticleEffect(0xff00ffff, 1);
    private static final int[] COLORS = {0xff0000, 0xff7f00, 0xffff00, 0x00ff00, 0x00ffff, 0x0000ff, 0x7f00ff};
    private final GunModule guns;
    private final ParticleAudience particles;
    private static final DustColorTransitionParticleEffect RESONANCE_TRAIL = new DustColorTransitionParticleEffect(0x0000ff, 0x00ffff, 1);
    private final RainbowBurst rainbowBursts;
    private final Predicate<LivingEntity> fireEnemy;
    private final List<Projectile> shots = new ArrayList<>();
    private final List<Projectile> added = new ArrayList<>();
    private final Set<Entity> displays = new HashSet<>();
    private final Map<UUID, Vec3d> previous = new HashMap<>();
    private final Map<UUID, Integer> motion = new HashMap<>();
    private int palette;

    MovingGunShots(GunModule guns, Predicate<LivingEntity> fireEnemy) {
        this.guns = guns;
        this.particles = guns.particles();
        rainbowBursts = new RainbowBurst(particles);
        this.fireEnemy = fireEnemy;
    }

    static boolean hasProjectile(Gun family) {
        return switch (family) {
            case SNOWBALL_CANNON, ROCKET_LAUNCHER, RAINBOW_ROCKET_LAUNCHER, ASHES_FLAMETHROWER, AURORA, RESONANCE -> true;
            default -> false;
        };
    }

    private static boolean rocketFamily(Gun family) {
        return family == Gun.ROCKET_LAUNCHER || family == Gun.RAINBOW_ROCKET_LAUNCHER;
    }

    void fire(ServerPlayerEntity player, Gun gun, Consumer<LivingEntity> impact) {
        var eye = player.getEyePos();
        float yaw = player.getYaw();
        float pitch = player.getPitch();
        var look = GunRayAim.localForward(yaw, pitch);
        var muzzle = eye.add(look);
        var random = player.getRandom();
        switch (gun.family()) {
            case ASHES_FLAMETHROWER -> {
                var facing = GunRayAim.facing(muzzle, look);
                int baseYaw = MathHelper.floor(facing.yaw() * 100.0);
                int basePitch = MathHelper.floor(facing.pitch() * 100.0);
                for (int index = 0, count = random.nextBetween(1, 3); index < count; index++) {
                    float tiltedYaw = (baseYaw + random.nextBetween(-750, 750)) * 0.01f;
                    float tiltedPitch = Math.clamp(basePitch + random.nextBetween(-750, 750), -9000, 9000) * 0.01f;
                    spawnLinear(player, gun, muzzle, new GunRayAim.Rotation(tiltedYaw, tiltedPitch), impact);
                }
            }
            case RESONANCE -> {
                for (double offset : new double[]{0, 0.1, -0.1, 0.2, -0.2}) {
                    var aim = GunRayAim.spread(muzzle, yaw, pitch, offset, 0);
                    spawnLinear(player, gun, muzzle, GunRayAim.facing(muzzle, aim.first()), impact);
                }
            }
            case AURORA, ROCKET_LAUNCHER, RAINBOW_ROCKET_LAUNCHER -> {
                var aim = GunRayAim.straight(eye, yaw, pitch);
                spawnLinear(player, gun, eye.add(aim.first()), GunRayAim.facing(eye, aim.first()), impact);
                if (gun.family() == Gun.AURORA) {
                    particle(player.getWorld(), ParticleTypes.FIREWORK, eye.add(look.multiply(1.5)), 4, 0, 0.1);
                }
            }
            case SNOWBALL_CANNON -> spawn(player, gun, muzzle, look, null, false, impact,
                    guns.beginShot(player, gun), guns.magnetized(player));
            default -> throw new IllegalArgumentException("Gun has no projectile: " + gun);
        }
    }

    private static int motionBetween(Vec3d prior, Vec3d current) {
        long dx = motionAxis(prior.x, current.x), dy = motionAxis(prior.y, current.y), dz = motionAxis(prior.z, current.z);
        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static long motionAxis(double prior, double current) {
        long delta = (long) Math.floor(current * 1000) - (long) Math.floor(prior * 1000);
        return Math.abs(delta) > 10_000 ? 0 : delta;
    }

    void tick(List<ServerPlayerEntity> players) {
        rainbowBursts.tick();
        var playerIds = new HashSet<UUID>();
        for (var player : players) {
            UUID id = player.getUuid();
            playerIds.add(id);
            var at = player.getPos();
            var prior = previous.put(id, at);
            motion.put(id, prior == null ? 0 : motionBetween(prior, at));
        }
        previous.keySet().retainAll(playerIds);
        motion.keySet().retainAll(playerIds);
        shots.addAll(added);
        added.clear();
        shots.removeIf(Projectile::tickWithShot);
    }

    private void spawnLinear(ServerPlayerEntity player, Gun gun, Vec3d at, GunRayAim.Rotation rotation,
                             Consumer<LivingEntity> impact) {
        spawn(player, gun, at, rotation.forward(), rotation, false, impact, guns.beginShot(player, gun), guns.magnetized(player));
    }

    private void spawn(ServerPlayerEntity player, Gun gun, Vec3d at, Vec3d vector, GunRayAim.Rotation rotation, boolean split,
                       Consumer<LivingEntity> impact, GoldThrower.Shot fee, boolean magnetic) {
        var family = gun.family();
        Item item = switch (family) {
            case ROCKET_LAUNCHER, RAINBOW_ROCKET_LAUNCHER -> Items.FIRE_CHARGE;
            case SNOWBALL_CANNON -> split ? Items.SNOWBALL : Items.SNOW_BLOCK;
            default -> null;
        };
        Entity display = null;
        if (family == Gun.SNOWBALL_CANNON) display = snowItem(player.getWorld(), at, vector, item, split);
        else if (item != null) display = model(player.getWorld(), at, item);
        int color = family == Gun.RAINBOW_ROCKET_LAUNCHER ? (palette = (palette + 1) % COLORS.length) : 0;
        var shot = new Projectile(player, gun, at, vector, rotation, split, impact, color, display, fee, magnetic);
        if (family == Gun.SNOWBALL_CANNON || !shot.tickWithShot()) added.add(shot);
    }

    private void particle(ServerWorld world, ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        particles.weapon(world, effect, true, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    private ItemEntity snowItem(ServerWorld world, Vec3d at, Vec3d velocity, Item item, boolean split) {
        var shot = new ItemEntity(world, at.x, at.y, at.z, item.getDefaultStack(), velocity.x, velocity.y, velocity.z);
        shot.setPickupDelayInfinite();
        shot.setNeverDespawn();
        if (!split) shot.setOwner(new UUID(0, 0));
        shot.setInvulnerable(true);
        add(world, shot);
        return shot;
    }

    private ItemDisplayEntity model(ServerWorld world, Vec3d at, Item item) {
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) return null;
        display.setPosition(at);
        ((DisplayItem) display).zb$item(item.getDefaultStack());
        ((DisplayTransform) display).zb$billboard(DisplayEntity.BillboardMode.CENTER);
        add(world, display);
        return display;
    }

    private void add(ServerWorld world, Entity display) {
        displays.add(display);
        display.addCommandTag(TAG);
        world.spawnEntity(display);
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !displays.contains(entity)) entity.discard();
    }

    void clear() {
        displays.forEach(Entity::discard);
        displays.clear();
        shots.clear();
        added.clear();
        previous.clear();
        motion.clear();
        palette = 0;
        rainbowBursts.clear();
    }

    private final class Projectile {
        final ServerPlayerEntity shooter;
        final ServerWorld world;
        final Gun gun, family;
        final Consumer<LivingEntity> impact;
        final Entity display;
        final GoldThrower.Shot fee;
        final boolean split, magnetic;
        final int color, speedMillis;
        final Set<Entity> hit = new HashSet<>();
        final Map<LivingEntity, Integer> auroraHits = new HashMap<>();
        final Map<GunModule.Barrier, Integer> barrierHits = new HashMap<>();
        Vec3d at, direction, previousProbe;
        Vec3d bounceVelocity = Vec3d.ZERO;
        GunRayAim.Rotation rotation;
        int age, bounces, remainingPierce, halfSteps, remainder;

        Projectile(ServerPlayerEntity shooter, Gun gun, Vec3d at, Vec3d direction, GunRayAim.Rotation rotation, boolean split,
                   Consumer<LivingEntity> impact, int color, Entity display, GoldThrower.Shot fee, boolean magnetic) {
            this.shooter = shooter;
            world = shooter.getWorld();
            this.gun = gun;
            family = gun.family();
            this.at = at;
            this.direction = direction;
            previousProbe = shooter.getEyePos();
            this.rotation = rotation;
            this.split = split;
            this.impact = impact;
            this.display = display;
            this.fee = fee;
            remainingPierce = gun.pierce();
            this.magnetic = magnetic;
            this.color = color;
            halfSteps = family == Gun.ASHES_FLAMETHROWER ? 0 : 2;
            speedMillis = switch (family) {
                case ROCKET_LAUNCHER, RAINBOW_ROCKET_LAUNCHER -> 2000;
                case RESONANCE -> 1000;
                case ASHES_FLAMETHROWER -> gun.authored().speed() * 500;
                case AURORA -> 2000 + motion.getOrDefault(shooter.getUuid(), 0);
                default -> 0;
            };
        }

        boolean tickWithShot() { return guns.oneShot(shooter, !split, fee, this::tick); }

        private boolean tick() {
            if (shooter.isRemoved() || shooter.getWorld() != world) return remove();
            if (family != Gun.SNOWBALL_CANNON) return trace();
            return snow((ItemEntity) display);
        }

        private boolean trace() {
            remainder += speedMillis;
            int steps = remainder / 500;
            remainder %= 500;
            int limit = gun.authored().halfBlockSteps();
            var candidates = guns.targets(world, at, 32 + steps * 0.5).stream().filter(target -> guns.mayHit(shooter, target)).toList();
            for (int index = 0; index < steps && halfSteps < limit; index++) {
                var cell = BlockPos.ofFloored(at);
                if (!world.isChunkLoaded(cell)) return expire();
                if (WeaponBlocks.obstructs(world, previousProbe, at)) {
                    if (rocketFamily(family)) rocket(null, null);
                    return expire();
                }
                trail(index);
                var incoming = direction;
                if (magnetic) {
                    rotation = guns.steerMagnetic(candidates, at, rotation);
                    direction = rotation.forward();
                }
                if (hitBarriers()) return expire();
                for (var target : candidates) {
                    if (!guns.hittable(target) || guns.shieldBody(target) || !mayHit(target)
                            || !guns.touchesProjectileSample(target, at)) continue;
                    if (guns.touchContactTarget(shooter, target, gun, at)) continue;
                    if (rocketFamily(family)) {
                        rocket(target, incoming);
                        return expire();
                    }
                    if (family == Gun.AURORA) auroraHits.put(target, halfSteps);
                    hitEnemy(target, at, damage(target), incoming);
                    if (--remainingPierce < 0) return expire();
                }
                previousProbe = at;
                at = at.add(direction.multiply(0.5));
                halfSteps++;
            }
            if (halfSteps >= limit) return expire();
            if (display != null) display.setPosition(at);
            return false;
        }

        private boolean hitBarriers() {
            for (var barrier : guns.barriersAt(at)) {
                var previous = barrierHits.get(barrier);
                if (previous != null && (family != Gun.AURORA || halfSteps - previous < 4)) continue;
                barrierHits.put(barrier, halfSteps);
                if (rocketFamily(family)) {
                    splash(barrier.center().get(), 5, Integer.MAX_VALUE, null);
                    guns.strikeBarrier(shooter, gun, barrier, at);
                    rocketEffects(true);
                    return true;
                }
                var strike = family == Gun.AURORA ? new CombatStrike.ModifiedGun(gun, auroraDamage()) : gun;
                guns.strikeBarrier(shooter, strike, barrier, at);
                if (--remainingPierce < 0) return true;
            }
            return false;
        }

        private boolean mayHit(LivingEntity target) {
            if (family != Gun.AURORA) return !hit.contains(target);
            Integer previous = auroraHits.get(target);
            return previous == null || halfSteps - previous >= 4;
        }

        private boolean snow(ItemEntity item) {
            if (item.isRemoved()) return expire();
            at = item.getPos();
            snowTrail();
            var velocity = item.getVelocity();
            if (stopped(velocity.x, bounceVelocity.x) || stopped(velocity.y, bounceVelocity.y)
                    || stopped(velocity.z, bounceVelocity.z)) bounces++;
            boolean resting = item.isOnGround() && Math.abs(velocity.x) <= 0.25 && Math.abs(velocity.y) <= 0.25
                    && Math.abs(velocity.z) <= 0.25 && Math.abs(bounceVelocity.y) <= 0.5;
            var rebound = new Vec3d(rebound(velocity.x, bounceVelocity.x), rebound(velocity.y, bounceVelocity.y),
                    rebound(velocity.z, bounceVelocity.z));
            // The rebound records this tick's motion before the homing pull replaces it.
            bounceVelocity = new Vec3d(quantizeVelocity(rebound.x), quantizeVelocity(rebound.y), quantizeVelocity(rebound.z));
            LivingEntity magneticTarget = magnetic ? guns.magneticTarget(guns.targets(world, at, 3).stream().filter(target -> guns.mayHit(shooter, target)).toList(), at) : null;
            var motion = magneticTarget == null ? rebound : GunModule.magneticAim(at, magneticTarget).forward().multiply(0.6);
            item.setVelocity(motion);
            if (motion.lengthSquared() > 1e-5) direction = motion.normalize();
            if (snowContact(magneticTarget != null)) return true;
            int life = split ? gun.authored().splitLife() : gun.authored().halfBlockSteps();
            int rebounds = split ? gun.authored().splitBounces() : gun.authored().bounces();
            if (++age >= life || rebounds > 0 && bounces >= rebounds || resting
                    || !GunModule.penetrable(world.getBlockState(item.getBlockPos()))) return explode();
            return false;
        }

        private boolean snowContact(boolean homing) {
            var candidates = guns.targets(world, at, 5).stream().filter(target -> guns.mayHit(shooter, target)).toList();
            for (int half = homing ? 0 : 1; half <= 2; half++) {
                var probe = at.add(direction.multiply(half * 0.5));
                if (WeaponBlocks.obstructs(world, at, probe)) break;
                var barrier = guns.barrierAt(probe);
                if (barrier != null) return snowImpact(null, barrier);
                for (var target : candidates) {
                    if (guns.shieldBody(target) || !guns.touchesProjectileSample(target, probe)) continue;
                    if (guns.touchContactTarget(shooter, target, gun, at)) return false;
                    return snowImpact(target, null);
                }
            }
            return false;
        }

        private boolean snowImpact(LivingEntity enemy, GunModule.Barrier barrier) {
            // Snow contact follows its motion. The follow-up head probe stays level at the item.
            var headProbe = new Vec3d(direction.x, 0, direction.z).normalize();
            if (split) {
                var strike = new CombatStrike.ModifiedGun(gun.authored().splitDamage(), gun.hitGold() / 2, gun.criticalGold() / 2, true, null);
                if (barrier == null) hitEnemy(enemy, at, strike, 100, headProbe);
                else guns.strikeBarrier(shooter, strike, barrier, at);
                particles.weaponFixed(world, ParticleTypes.SNOWFLAKE, true, true, at.add(0, 1, 0), 5, 0.2, 0.02);
                world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_SNOW_HIT, SoundCategory.AMBIENT, 1, 1);
            } else {
                splitSnow();
                splash(barrier == null ? enemy.getPos() : barrier.center().get(), 3, 5, enemy);
                particles.weaponFixed(world, ParticleTypes.EXPLOSION, true, true, at, 0, 0, 0);
                if (barrier == null) {
                    hitEnemy(enemy, at, gun.damageTenths(), headProbe);
                } else {
                    guns.strikeBarrier(shooter, gun, barrier, at);
                    snowHitSound(at);
                }
            }
            return expire();
        }

        private void snowHitSound(Vec3d at) {
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_BIG_FALL, SoundCategory.AMBIENT, 1, 0);
        }

        private void snowTrail() {
            if (split) {
                particles.weaponFixed(world, WHITE_SNOW, true, true, at, 8, 0.125, 0);
            } else {
                particles.weaponFixed(world, ParticleTypes.SNOWFLAKE, true, true, at, 0, 0, 0.025);
                particles.weaponFixed(world, WHITE_SNOW, true, false, at, 4, 0.125, 0);
                particles.weaponFixed(world, CYAN_SNOW, true, false, at, 4, 0.125, 0);
            }
        }

        private static double rebound(double now, double before) { return now == 0 ? -before : now; }
        private static boolean stopped(double now, double before) { return now == 0 && Math.abs(before) > 0.05; }

        private static double quantizeVelocity(double speed) { return MathHelper.floor(speed * 1_000_000) * 0.000001; }

        private int damage(LivingEntity target) {
            return switch (family) {
                case ASHES_FLAMETHROWER -> fireEnemy.test(target) ? gun.damageTenths() / 2 : gun.damageTenths();
                case AURORA -> auroraDamage() * (guns.floating(target) ? gun == Gun.ULTIMATE_AURORA ? 3 : 2 : 1);
                default -> gun.damageTenths();
            };
        }

        private int auroraDamage() {
            int bonus = 216 + motion.getOrDefault(shooter.getUuid(), 0);
            return gun.damageTenths() * bonus / 216;
        }

        private void hitEnemy(LivingEntity target, Vec3d at, int amount, Vec3d headProbeDirection) {
            var strike = amount == gun.damageTenths() ? gun : new CombatStrike.ModifiedGun(gun, amount);
            hitEnemy(target, at, strike, gun.punch(), headProbeDirection);
        }

        private void hitEnemy(LivingEntity target, Vec3d at, CombatStrike strike, int punch, Vec3d headProbeDirection) {
            hit.add(target);
            if (family == Gun.SNOWBALL_CANNON) {
                guns.slow(target, !split && gun == Gun.ULTIMATE_SNOWBALL_CANNON ? WeaponSlows.Kind.ULTIMATE_SNOWBALL : WeaponSlows.Kind.SNOWBALL);
            }
            if (guns.hitAt(shooter, target, strike, at, headProbeDirection, punch, true)) {
                impact.accept(target);
                if (family == Gun.SNOWBALL_CANNON && !split) snowHitSound(at);
            }
        }

        private void trail(int step) {
            switch (family) {
                case ASHES_FLAMETHROWER -> particle(world, ParticleTypes.ASH, at, 3, 0.05, 0.1);
                case RESONANCE -> particle(world, RESONANCE_TRAIL, at, 1, 0, 0);
                case AURORA -> {
                    for (int dot = 0; dot < 4; dot++) particle(world, ParticleTypes.END_ROD, at.add(direction.multiply(dot * 0.125)), 0, 0, 0);
                    particle(world, ParticleTypes.GLOW, at, 1, 0.3, 1);
                }
                case RAINBOW_ROCKET_LAUNCHER -> {
                    if (step == 0 || step == 2) {
                        var dust = new DustParticleEffect(0xff000000 | COLORS[(color + step / 2) % COLORS.length], 1.5f);
                        particle(world, dust, at, 0, 0, 0);
                    }
                }
                default -> { }
            }
        }

        private void rocket(LivingEntity direct, Vec3d incoming) {
            var center = direct == null ? at : direct.getPos();
            splash(center, direct == null ? 4 : 5, Integer.MAX_VALUE, direct);
            if (direct != null) hitEnemy(direct, at, gun.damageTenths(), incoming);
            rocketEffects(direct != null);
        }

        private void rocketEffects(boolean direct) {
            if (family == Gun.RAINBOW_ROCKET_LAUNCHER) rainbowBursts.start(world, at, color);
            else particle(world, ParticleTypes.EXPLOSION, direct ? at : at.subtract(direction), 0, 0, 0);
        }

        private void splash(Vec3d center, double radius, int limit, LivingEntity direct) {
            for (var near : guns.targets(world, center, radius).stream().filter(e -> e != direct && !guns.shieldBody(e) && !hit.contains(e)).limit(limit).toList()) {
                if (!guns.touchContactTarget(shooter, near, gun, near.getPos())) {
                    hitEnemy(near, near.getPos(), gun.damageTenths(), null);
                }
            }
        }

        private boolean explode() {
            if (!split) {
                splash(at, 3, 5, null);
                particles.weaponFixed(world, ParticleTypes.EXPLOSION, true, true, at, 0, 0, 0);
                splitSnow();
            } else {
                particles.weapon(world, ParticleTypes.SNOWFLAKE, false, false, at.x, at.y, at.z, 5, 0.1, 0.1, 0.1, 0.02);
            }
            return expire();
        }

        private void splitSnow() {
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.RECORDS, 1, 1);
            var random = world.getRandom();
            int parts = gun.authored().split();
            if (fee != null) fee.reserve(parts);
            for (int part = 0; part < parts; part++) {
                Vec3d velocity = new Vec3d(random.nextBetween(-35, 35), random.nextBetween(25, 45), random.nextBetween(-35, 35)).multiply(0.01);
                spawn(shooter, gun, at.add(0, 0.5, 0), velocity, null, true, impact, fee, magnetic);
            }
        }

        private boolean expire() {
            guns.finishShot(shooter, fee, null);
            return remove();
        }

        private boolean remove() {
            if (display != null) {
                displays.remove(display);
                display.discard();
            }
            return true;
        }
    }
}
