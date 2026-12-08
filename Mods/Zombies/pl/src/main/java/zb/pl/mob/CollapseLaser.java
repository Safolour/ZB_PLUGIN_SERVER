package zb.pl.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Collapse's warning and one delayed Deadeye beam per living caster. */
final class CollapseLaser {
    private static final DustParticleEffect WARNING = new DustParticleEffect(0xffff0000, 1);
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final List<Beam> beams = new ArrayList<>();

    CollapseLaser(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.damage = damage;
    }

    void start(MobEntity caster, List<ServerPlayerEntity> active) {
        var targets = active.stream().filter(CollapseLaser::eligible).toList();
        if (targets.isEmpty()) return;
        var eyes = targets.get(world.getRandom().nextInt(targets.size())).getEyePos();
        var feet = caster.getPos();
        caster.lookAt(EntityAnchor.FEET, eyes);
        var from = feet.add(0, 1.7, 0);
        var delta = eyes.subtract(from);
        float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
        float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
        var beam = new Beam(caster, from, FunctionLaserEffects.forward(yaw, pitch));
        beam.trace(active, false);
        beams.add(beam);
        ArenaSound.at(world, feet, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.RECORDS, 2, 1.4f);
    }

    void tick(List<ServerPlayerEntity> active) { beams.removeIf(beam -> beam.advance(active)); }

    void clear() { beams.clear(); }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private final class Beam {
        private final MobEntity caster;
        private final Vec3d from;
        private final Vec3d direction;
        private int age;

        Beam(MobEntity caster, Vec3d from, Vec3d direction) {
            this.caster = caster;
            this.from = from;
            this.direction = direction;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (!caster.isAlive() || caster.isRemoved()) return true;
            if (++age < 20) return false;
            trace(active, true);
            ArenaSound.at(world, from, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.RECORDS, 10, 2);
            return true;
        }

        void trace(List<ServerPlayerEntity> active, boolean armed) {
            var sample = from;
            var halfStep = direction.multiply(0.5);
            for (int step = 0; step <= 100; step++) {
                var middle = sample.add(halfStep);
                if (armed) {
                    PlParticles.otherLevels(world, ParticleTypes.END_ROD, middle, 1, 1, 0);
                    PlParticles.otherLevels(world, ParticleTypes.END_ROD, sample, 1, -1, 0);
                    var probe = sample.subtract(0, 1.5, 0);
                    for (var player : active) {
                        if (!eligible(player) || player.squaredDistanceTo(probe) > 1) continue;
                        PlParticles.otherLevels(world, ParticleTypes.LAVA, probe.add(0, 1, 0), 1, -1, 0);
                        damage.accept(player, 100);
                    }
                } else {
                    PlParticles.otherLevels(world, WARNING, sample, 1, 1, 0);
                    PlParticles.otherLevels(world, WARNING, middle, 1, -1, 0);
                }
                if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(sample)))) return;
                sample = sample.add(direction);
            }
        }
    }
}
