package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Each of Origin's five shovels runs its own fixed-axis movement and contact checks. */
final class OriginShovels {
    private static final DustColorTransitionParticleEffect TRAIL =
            new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 0.9f);
    private static final ItemStackParticleEffect SHARDS =
            new ItemStackParticleEffect(ParticleTypes.ITEM, Items.DIAMOND_SHOVEL.getDefaultStack());
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final List<Shovel> shovels = new ArrayList<>();

    OriginShovels(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    void launch(OriginFighter fighter, List<ServerPlayerEntity> active) {
        var random = world.getRandom();
        float x = (float) (random.nextBetween(-10, 10) * 0.1);
        float z = (float) (random.nextBetween(-10, 10) * 0.1);
        float y = (float) (random.nextBetween(43, 57) * 0.1);
        var at = fighter.body.getPos().add(x, y, z);
        spawn(at, fighter.body.getYaw(), fighter.body.getPitch(), fighter.name, active);
    }

    void spawn(Vec3d at, float yaw, float pitch, Text source, List<ServerPlayerEntity> active) {
        var target = OriginTargeting.nearest(active, at, 80);
        if (target != null) {
            var rotation = OriginTargeting.Rotation.facing(at, target.getPos());
            yaw = rotation.yaw();
            pitch = rotation.pitch();
        }
        shovels.add(new Shovel(at, yaw, pitch, source));
    }

    void tick(List<ServerPlayerEntity> active) { shovels.removeIf(shovel -> shovel.tick(active)); }

    void clear() {
        shovels.forEach(shovel -> effects.remove(shovel.display));
        shovels.clear();
    }

    private void particles(ParticleEffect effect, Vec3d at, int count, double speed) {
        PlParticles.otherLevelsWithin(world, effect, at, 80, count, count, 0, 0, 0, speed);
    }

    private final class Shovel {
        private final ItemDisplayEntity display;
        private final Vec3d forward;
        private final Text cause;
        private Vec3d at;
        private int age;

        Shovel(Vec3d at, float yaw, float pitch, Text source) {
            this.at = at;
            forward = FunctionLaserEffects.forward(yaw, pitch);
            cause = Text.translatable("zb.zombie.name.using", source, Text.translatable("zb.zombie.name.diamondshovel"));
            display = effects.itemDisplay(at, Items.DIAMOND_SHOVEL.getDefaultStack(), null);
            display.setYaw((float) (MathHelper.floor(yaw * 100.0) * 0.01));
            display.setPitch((float) ((MathHelper.floor(pitch * 100.0) + 4500) * 0.01));
            ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(0, 0, -0.25f), null,
                    new Vector3f(1), new Quaternionf(0, 0.7068252f, 0, 0.7073883f)));
            effects.add(display);
            effects.sound(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, at, 2, 0);
            particles(ParticleTypes.GUST, at, 1, 0);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (++age >= 60 || display.isRemoved()) return remove();
            at = at.add(forward.multiply(stride(age)));
            if (age == 15) effects.sound(SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, at, 1.5f, 1);
            if (age >= 4) trail();
            if (age >= 12) {
                var target = OriginTargeting.nearest(active, at.subtract(0, 0.8, 0), 1.2);
                if (target != null) damage.hit(target, 200, cause);
                if (target != null || !world.getBlockState(BlockPos.ofFloored(at)).isAir()) {
                    effects.sound(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, at, 1.5f, 0.7f);
                    var impact = at.add(0, 0.2, 0);
                    particles(ParticleTypes.EXPLOSION, impact, 1, 0);
                    particles(SHARDS, impact, 20, 0.1);
                    return remove();
                }
            }
            display.setPosition(at);
            return false;
        }

        private void trail() {
            var start = at.subtract(forward.multiply(2.35));
            int points = age >= 10 ? 4 : 1;
            for (int point = 0; point < points; point++) {
                var sample = start.add(forward.multiply(point * 0.25));
                particles(TRAIL, sample, 1, 0);
            }
        }

        private boolean remove() {
            effects.remove(display);
            return true;
        }
    }

    private static double stride(int tick) {
        if (tick <= 4) return -0.5;
        if (tick <= 6) return 0;
        if (tick <= 11) return 0.35;
        return 1;
    }
}
