package zb.pl.weapon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.perk.GoldThrower;

/** Piercing curved rounds and their per-projectile hit history. */
final class ParadoxProjectiles {
    private static final int SUBSTEPS = 3, RANGE = 320;
    private static final double STEP = 0.8, FOCUS = 24, TURN = Math.toRadians(10.0 / 3), CONVERGENCE_THRESHOLD = 0.9983;
    private static final DustColorTransitionParticleEffect TRAIL = new DustColorTransitionParticleEffect(0x7b00ff, 0x0004ff, 1);
    private final GunModule guns;
    private final ParadoxDreams dreams;
    private final ArrayList<Round> flying = new ArrayList<>();

    ParadoxProjectiles(GunModule guns, ParadoxDreams dreams) {
        this.guns = guns;
        this.dreams = dreams;
    }

    void fire(ServerPlayerEntity owner, boolean dream) {
        var random = owner.getRandom();
        int yaw, pitch;
        do {
            yaw = random.nextBetween(-600, 600);
            pitch = random.nextBetween(-600, 600);
        } while (yaw * yaw + pitch * pitch > 360_000);
        var direction = Vec3d.fromPolar(Math.clamp(owner.getPitch() + pitch * 0.01f, -90, 90), owner.getYaw() + yaw * 0.01f);
        var round = new Round(owner, owner.getEyePos().add(owner.getRotationVec(1)), direction, dream ? 1000 : 100);
        if (round.advance()) flying.add(round);
    }

    void tick() { flying.removeIf(round -> !round.advance()); }
    void clear() { flying.forEach(Round::finish); flying.clear(); }

    static Vec3d turnToward(Vec3d current, Vec3d desired) {
        if (desired.lengthSquared() < 1e-9) return current;
        double dot = Math.clamp(current.dotProduct(desired), -1, 1);
        if (dot >= CONVERGENCE_THRESHOLD) return current;
        var tangent = desired.subtract(current.multiply(dot)).normalize();
        return current.multiply(Math.cos(TURN)).add(tangent.multiply(Math.sin(TURN))).normalize();
    }

    private final class Round {
        private final ServerPlayerEntity owner;
        private final ServerWorld world;
        private final Set<LivingEntity> struck = new HashSet<>();
        private final CombatStrike strike;
        private final GoldThrower.Shot fee;
        private Vec3d at, direction;
        private int travel;
        private boolean counted;

        Round(ServerPlayerEntity owner, Vec3d at, Vec3d direction, int damage) {
            this.owner = owner;
            world = owner.getWorld();
            strike = new CombatStrike.ModifiedGun(Gun.PARADOX, damage);
            fee = guns.beginShot(owner, strike);
            this.at = at;
            this.direction = direction;
        }

        boolean advance() {
            if (owner.isRemoved() || owner.getWorld() != world) return finish();
            guns.oneShot(owner, !counted, fee, () -> {
                for (int index = 0; index < SUBSTEPS && travel < RANGE; index++, travel++) {
                    if (!world.isChunkLoaded(BlockPos.ofFloored(at))) { travel = RANGE + 1; break; }
                    var candidates = guns.targets(world, at, 10);
                    particles(at);
                    particles(at.subtract(direction.multiply(0.35)));
                    if (hit(candidates, at)) break;
                    var focus = owner.getEyePos().add(owner.getRotationVec(1).multiply(FOCUS));
                    // Once the round crosses the aim point, it continues past the crossing.
                    var toward = focus.subtract(at);
                    if (toward.dotProduct(direction) > 0) direction = turnToward(direction, toward.normalize());
                    if (guns.magnetized(owner)) {
                        var eligible = candidates.stream().filter(target -> !struck.contains(target)).toList();
                        var magnetic = guns.magneticTarget(eligible, at);
                        if (magnetic != null) direction = GunModule.magneticAim(at, magnetic).forward();
                    }
                    if (hit(candidates, at.add(direction.multiply(STEP / 2)))) break;
                    at = at.add(direction.multiply(STEP));
                    if (hit(candidates, at)) break;
                }
                return counted;
            });
            if (travel < RANGE) return true;
            return finish();
        }

        private boolean finish() {
            guns.finishShot(owner, fee, null);
            return false;
        }

        private boolean hit(Iterable<LivingEntity> candidates, Vec3d sample) {
            if (guns.interceptBarrierAt(owner, strike, sample, sample)) {
                travel = RANGE;
                return true;
            }
            for (var enemy : candidates) {
                if (!guns.hittable(enemy) || !dreams.mayHit(owner, enemy) || !guns.touchesProjectileSample(enemy, sample)
                        || !struck.add(enemy)) continue;
                int before = guns.remainingHealth(enemy);
                if (guns.touchContactTarget(owner, enemy, strike, sample)) continue;
                guns.hitAt(owner, enemy, strike, sample, direction);
                if (guns.remainingHealth(enemy) < before) {
                    counted = true;
                    dreams.mark(owner, enemy);
                }
            }
            return false;
        }

        private void particles(Vec3d point) {
            guns.particles().weaponFixed(world, ParticleTypes.DRAGON_BREATH, true, true, point, 1, 0, 0);
            guns.particles().weaponFixed(world, TRAIL, true, true, point, 1, 0, 0);
        }
    }
}
