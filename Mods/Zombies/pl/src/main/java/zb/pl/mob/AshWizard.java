package zb.pl.mob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ObjIntConsumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Ash wizard's three-shot cycle, the arcane missiles and the death blast. */
final class AshWizard {
    private static final int WHITE = 0xffffffff;
    private static final int PURPLE = 0xff7f00ff;
    private static final ParticleEffect SHADOW_TRAIL = new DustColorTransitionParticleEffect(0xff000000, WHITE, 1);
    private static final ParticleEffect PURPLE_TRAIL = new DustColorTransitionParticleEffect(PURPLE, WHITE, 1);
    private static final ParticleEffect PALE_TRAIL = new DustColorTransitionParticleEffect(WHITE, PURPLE, 1);
    private final ServerWorld world;
    private final NetherProjectiles projectiles;
    private final ElementalReactions elements;
    private final ObjIntConsumer<ServerPlayerEntity> meleeDamage;
    private final List<Missile> missiles = new ArrayList<>();
    private boolean firelord;

    AshWizard(ServerWorld world, NetherProjectiles projectiles, ElementalReactions elements,
              ObjIntConsumer<ServerPlayerEntity> meleeDamage) {
        this.world = world;
        this.projectiles = projectiles;
        this.elements = elements;
        this.meleeDamage = meleeDamage;
    }

    void appear(Vec3d at) {
        particle(ParticleTypes.LARGE_SMOKE, at.add(0, 1.5, 0), 30, 15, 0, 0.2);
        sound(SoundEvents.ENTITY_WITHER_AMBIENT, at, 1.5f, 2);
    }

    int tickCaster(MobEntity body, int age, List<ServerPlayerEntity> players) {
        ++age;
        if (age <= 50 && world.getRandom().nextInt(6) == 0) age += 3;
        if (age == 100 || age == 110 || age == 120) launch(body, players);
        var at = body.getPos().add(0, 1.5, 0);
        particle(ParticleTypes.ASH, at, 3, 1, 1, 0.1);
        if (firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, ParticleTypes.ASH, at, -1, 1, 1, 1, 1, 0.1);
        return age == 200 ? 0 : age;
    }

    void launch(MobEntity body, List<ServerPlayerEntity> players) {
        var at = body.getPos();
        var target = nearest(players, at);
        if (target == null) return;
        lighter(ParticleTypes.FLASH, at.add(0, 1.5, 0), -1);
        particle(ParticleTypes.LARGE_SMOKE, at.add(0, 1.5, 0), 30, 15, 0, 0.2);
        sound(SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, at, 2, 1);
        sound(SoundEvents.ENTITY_ZOMBIE_HORSE_HURT, at, 2, 0);
        var display = projectiles.display(Blocks.BLACK_STAINED_GLASS, at.add(0, 1.8, 0), 0.3f, 0.3f, 0.3f);
        ((DisplayTransform) display).zb$brightness(new Brightness(15, 15));
        ((DisplayTransform) display).zb$glow(16101887);
        ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(-0.15f),
                new Quaternionf(0.3f, 0.3f, 0.3f, 0.7f).normalize(), new Vector3f(0.3f), null));
        display.setGlowing(true);
        display.setYaw(body.getYaw());
        display.setPitch(body.getPitch());
        var missile = new Missile(display);
        missile.retarget(at, target);
        missiles.add(missile);
    }

    void tick(List<ServerPlayerEntity> players, boolean firelordRound) {
        firelord = firelordRound;
        missiles.removeIf(missile -> missile.tick(players));
    }

    void death(Vec3d feet, List<ServerPlayerEntity> players) {
        var at = feet.add(0, 1.5, 0);
        lighter(ParticleTypes.FLASH, at, -1);
        lighter(ParticleTypes.GUST, at, -1);
        particle(ParticleTypes.LARGE_SMOKE, at, 30, 15, 0, 0.2);
        for (int index = 0; index < 2; index++) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, feet, 1.5f, 1);
        for (int index = 0; index < 2; index++) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, feet, 1.5f, 1);
        particle(ParticleTypes.ASH, at, 100, 50, 1.5, 0.2);
        particle(ParticleTypes.WHITE_ASH, at, 100, 50, 1.5, 0.2);
        hurt(feet, players, 4, true);
    }

    void clear() {
        missiles.forEach(missile -> projectiles.remove(missile.display));
        missiles.clear();
    }

    private void explode(Vec3d at, List<ServerPlayerEntity> players) {
        lighter(ParticleTypes.FLASH, at, -1);
        lighter(ParticleTypes.EXPLOSION, at, 1);
        lighter(ParticleTypes.GUST, at, -1);
        sound(SoundEvents.ENTITY_WARDEN_ATTACK_IMPACT, at, 1.5f, 1);
        sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 0);
        hurt(at, players, 2, false);
    }

    private void hurt(Vec3d at, List<ServerPlayerEntity> players, double radius, boolean killed) {
        for (var player : players) {
            if (!eligible(player) || player.squaredDistanceTo(at) > radius * radius) continue;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, killed ? 80 : 40, killed ? 1 : 0, false, true, true));
            elements.applyToPlayer(player, FireElement.ASHES, false);
            meleeDamage.accept(player, killed ? 100 : 80);
        }
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> players, Vec3d at) {
        return players.stream().filter(AshWizard::eligible).min(Comparator.comparingDouble(p -> p.squaredDistanceTo(at))).orElse(null);
    }

    private void lighter(ParticleEffect effect, Vec3d at, int ordinaryFewer) {
        int fewer = firelord ? (world.getRandom().nextBoolean() ? 1 : -1) : ordinaryFewer;
        PlParticles.otherLevels(world, effect, at, 1, fewer, 0);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, int duringFirelord, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, firelord ? duringFirelord : -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent cue, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, cue, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Missile {
        final BlockDisplayEntity display;
        Vec3d goal;
        int legs;
        int age;

        Missile(BlockDisplayEntity display) { this.display = display; }

        void retarget(Vec3d at, ServerPlayerEntity target) {
            if (legs < 0) return;
            var random = world.getRandom();
            if (legs >= 10) {
                var nearTarget = BlockPos.ofFloored(target.getPos()).add(random.nextBetween(-2, 2), random.nextBetween(-1, 2),
                        random.nextBetween(-2, 2));
                goal = Vec3d.ofBottomCenter(nearTarget);
                legs = -1;
                return;
            }
            var view = Rotation.face(at, target.getEyePos());
            var projected = view.offset(at, ++legs % 2 == 0 ? 2 : -2, 4);
            var tile = BlockPos.ofFloored(projected).add(random.nextBetween(-1, 1), random.nextBetween(0, 2), random.nextBetween(-1, 1));
            goal = Vec3d.ofBottomCenter(tile);
        }

        boolean tick(List<ServerPlayerEntity> players) {
            if (display.isRemoved()) return true;
            ++age;
            var at = display.getPos();
            var forward = new Rotation(display.getYaw(), display.getPitch()).forward();
            draw(at, forward);
            var aim = goal;
            var nearby = nearest(players, aim);
            if (nearby != null && at.squaredDistanceTo(aim) <= 1 && nearby.squaredDistanceTo(aim) > 9) retarget(aim, nearby);
            var shifted = at.add(forward);
            var toward = shifted.add(Rotation.face(shifted, aim).forward().multiply(0.25));
            var position = at.add(forward.multiply(0.5));
            var view = Rotation.face(position, toward);
            display.refreshPositionAndAngles(position.x, position.y, position.z, view.yaw, view.pitch);
            boolean contact = players.stream().anyMatch(p -> eligible(p) && p.squaredDistanceTo(at) <= 4);
            boolean blocked = !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at.subtract(0, 0.5, 0))));
            if (contact) explode(at, players);
            if (blocked) explode(at, players);
            if (!contact && !blocked && age <= 400) return false;
            projectiles.remove(display);
            return true;
        }

        private void draw(Vec3d at, Vec3d ahead) {
            var behind = at.subtract(ahead.multiply(0.25));
            if (firelord) PlParticles.otherLevels(world, SHADOW_TRAIL, at, 2, 1, 0);
            else PlParticles.mapCue(world, SHADOW_TRAIL, at, 2, 0, 0, 0, 0);
            particle(SHADOW_TRAIL, behind, 2, 1, 0, 0);
            particle(PURPLE_TRAIL, at, 2, 1, 0, 0);
            particle(PALE_TRAIL, behind, 2, 1, 0, 0);
            particle(ParticleTypes.PORTAL, at, 3, 1, 0, 0);
            if (firelord && world.getRandom().nextBoolean()) PlParticles.otherLevels(world, ParticleTypes.PORTAL, at, -1, 1, 0);
        }
    }

    private record Rotation(float yaw, float pitch) {
        Vec3d forward() { return FunctionLaserEffects.forward(yaw, pitch); }

        Vec3d offset(Vec3d at, double sideways, double depth) {
            var forward = forward();
            var up = FunctionLaserEffects.forward(yaw, pitch - 90);
            var left = forward.crossProduct(up).negate();
            return at.add(forward.multiply(depth).add(left.multiply(sideways)));
        }

        static Rotation face(Vec3d from, Vec3d to) {
            var delta = to.subtract(from);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            return new Rotation(yaw, pitch);
        }
    }
}
