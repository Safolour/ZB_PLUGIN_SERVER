package zb.pl.map.firelord;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** The Neutralization Ghast persists across the arena phases and takes over during the chase. */
final class NeutralizationGhast {
    static final Vec3d BOMB_SITE = new Vec3d(300.85, 104.72, 150.1);
    private static final Vec3d PORTAL = new Vec3d(300.5, 100.5, 126.5);
    private static final Text NAME = Text.translatable("zb.zombie.name.neutralization");
    private static final int PATROL_RESCALE_ABOVE = 190;
    private static final int PATROL_RESCALED_SPEED = 262;
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final GunModule guns;
    private final NeutralizationBolts bolts;
    private GhastEntity body;
    private Vec3d destination;
    private int goalAge;
    private int motionX, motionY, motionZ;
    private boolean bombing, arrivedForBomb, attacksStopped;
    private Runnable chaseHit = () -> {};

    NeutralizationGhast(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, GunModule guns,
                        SkillDamage.Sink damage, BiConsumer<Vec3d, Integer> damageMobs) {
        this.world = world;
        this.visuals = visuals;
        this.guns = guns;
        bolts = new NeutralizationBolts(world, visuals, shelter, damage, damageMobs);
    }

    void spawn() {
        if (present()) return;
        if (body != null) clear();
        body = Objects.requireNonNull(EntityType.GHAST.create(world, SpawnReason.COMMAND));
        body.setPosition(PORTAL);
        body.setAiDisabled(true);
        body.setNoGravity(true);
        body.setSilent(true);
        body.setPersistent();
        body.setInvulnerable(true);
        body.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(1024);
        body.setHealth(body.getMaxHealth());
        body.addCommandTag("zb.pl.neutralization_ghast");
        visuals.add(body);
        guns.track(body, (player, gun, hit) -> {
            world.sendEntityDamage(body, world.getDamageSources().playerAttack(player));
            chaseHit.run();
        });
        guns.hitFeedbackRoute(body, GunModule.HitFeedbackRoute.SPECIAL_DAMAGE);
        guns.gunResistance(body, 100);
        var initial = new Vec3d(300.5, 100, 150);
        destination = PORTAL.add(FirelordProjectiles.fireDirection(PORTAL, initial,
                world.getRandom().nextBetween(-30, 30), false).multiply(18));
        bolts.spawned();
        var effect = PORTAL.add(0, 2, 0);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, effect, 1, visuals.fewerChance(1), 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, effect, 1, visuals.fewerChance(1), 0);
        for (var player : world.getPlayers()) {
            if (FirelordArena.inArena(player)) {
                player.playSoundToPlayer(SoundEvents.ENTITY_GHAST_HURT, SoundCategory.HOSTILE, 2, 0);
            }
        }
        visuals.chat(Text.translatable("zb.zombie.spawn", NAME));
    }

    GhastEntity body() { return body; }
    void chaseHit(Runnable callback) { chaseHit = callback; }

    void stopAttacks() {
        if (attacksStopped) return;
        attacksStopped = true;
        bolts.clear();
    }

    boolean present() { return body != null && body.isAlive() && !body.isRemoved(); }
    Vec3d position() { return body.getPos(); }
    boolean atBombSite() { return present() && arrivedForBomb; }
    boolean slash(net.minecraft.entity.Entity entity) {
        if (body == null || body != entity) return false;
        chaseHit.run();
        return true;
    }

    void warnWaveLanding() {
        if (present()) visuals.sound(SoundEvents.ENTITY_GHAST_WARN, SoundCategory.HOSTILE, body.getPos(), 3, 1);
    }

    void beginBomb() {
        if (!present()) spawn();
        bombing = true;
        arrivedForBomb = false;
        destination = BOMB_SITE;
        body.setVelocity(Vec3d.ZERO);
        bolts.resetCharge();
    }

    void endBomb(boolean choosePatrolTarget) {
        bombing = arrivedForBomb = false;
        if (choosePatrolTarget) nextGoal();
        else goalAge = 300;
        bolts.clear();
    }

    void advanceBombFlight() {
        if (present() && bombing) move();
    }

    void tick(List<ServerPlayerEntity> active, boolean canShoot, int movementBeats) {
        if (present()) {
            if (canShoot && !bombing && !attacksStopped) bolts.tickCharge(body, active);
            for (int beat = 0; beat < movementBeats; beat++) move();
        }
        bolts.tickBolts(active);
    }

    private void move() {
        body.setHealth(body.getMaxHealth());
        if (bombing) {
            if (body.squaredDistanceTo(BOMB_SITE) <= 0.3 * 0.3) arrivedForBomb = true;
            if (!arrivedForBomb) steer(15, 16, false);
            return;
        }
        if (++goalAge >= 140) nextGoal();
        if (body.squaredDistanceTo(destination) <= 2.25) nextGoal();
        steer(7, 8, true);
    }

    void clear() {
        if (body != null) {
            guns.untrack(body);
            visuals.remove(body);
            body = null;
        }
        bolts.clear();
        bombing = arrivedForBomb = attacksStopped = false;
        goalAge = 0;
        motionX = motionY = motionZ = 0;
    }

    private void nextGoal() {
        var rng = world.getRandom();
        destination = new Vec3d(rng.nextBetween(29100, 31000) * 0.01, rng.nextBetween(9700, 10600) * 0.01,
                rng.nextBetween(13400, 16600) * 0.01);
        goalAge = 0;
    }

    private void steer(int inertia, int divisor, boolean patrol) {
        var from = body.getPos();
        motionX = velocity(from.x, destination.x, motionX, 160, inertia, divisor);
        motionY = velocity(from.y, destination.y, motionY, 80, inertia, divisor);
        motionZ = velocity(from.z, destination.z, motionZ, 160, inertia, divisor);
        int total = Math.abs(motionX) + Math.abs(motionY) + Math.abs(motionZ);
        if (patrol && total > PATROL_RESCALE_ABOVE) {
            motionX = Math.floorDiv(motionX * PATROL_RESCALED_SPEED, total);
            motionY = Math.floorDiv(motionY * PATROL_RESCALED_SPEED, total);
            motionZ = Math.floorDiv(motionZ * PATROL_RESCALED_SPEED, total);
        }
        int x = MathHelper.floor(from.x * 1000) + motionX;
        int y = MathHelper.floor(from.y * 1000) + motionY;
        int z = MathHelper.floor(from.z * 1000) + motionZ;
        if (patrol) {
            y = Math.clamp(y, 91_000, 112_000);
            if ((y == 91_000 && motionY < 0) || (y == 112_000 && motionY > 0)) motionY = 0;
        }
        var at = new Vec3d(x * 0.001, y * 0.001, z * 0.001);
        var aim = destination.subtract(at);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(aim.z, aim.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(aim.y, aim.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        body.refreshPositionAndAngles(at.x, at.y, at.z, yaw, pitch);
        body.setBodyYaw(yaw);
        body.setHeadYaw(yaw);
    }

    private static int velocity(double current, double target, int previous, int limit, int inertia, int divisor) {
        int distance = MathHelper.floor(target * 100) - MathHelper.floor(current * 100);
        int desired = Math.clamp(Math.floorDiv(distance * 10, 12), -limit, limit);
        return Math.floorDiv(previous * inertia + desired, divisor);
    }

}
