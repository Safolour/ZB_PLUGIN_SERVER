package zb.pl.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.PortalLabRuntime;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;

/** Keeps released Mega TNT active through the carrier's retreat or death. */
final class DropshipPayloads {
    private final ServerWorld world;
    private final NetherProjectiles models;
    private final Consumer<ServerPlayerEntity> damage;
    private final List<Bomb> bombs = new ArrayList<>();

    DropshipPayloads(ServerWorld world, NetherProjectiles models, Consumer<ServerPlayerEntity> damage) {
        this.world = world;
        this.models = models;
        this.damage = damage;
    }

    Bomb attach(MobEntity carrier) {
        var model = models.display(Blocks.TNT, carrier.getPos(), 2, 2, 2);
        var display = (DisplayTransform) model;
        display.zb$brightness(null);
        display.zb$transform(new AffineTransformation(new Vector3f(0.5f, 0, -2),
                new Quaternionf(new AxisAngle4f(45, 1, 0, 0)), new Vector3f(2),
                new Quaternionf(new AxisAngle4f(45, 0, 0, 1))));
        var bomb = new Bomb(carrier, model);
        bombs.add(bomb);
        return bomb;
    }

    void tick(List<ServerPlayerEntity> active) { bombs.removeIf(bomb -> bomb.tick(active)); }

    void clear() {
        for (var bomb : bombs) models.remove(bomb.model);
        bombs.clear();
    }

    static void lightning(ServerWorld world, Vec3d point, boolean effectOnly) {
        var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (bolt == null) return;
        bolt.setPosition(point);
        bolt.setCosmetic(effectOnly);
        world.spawnEntity(bolt);
    }

    private void explode(Vec3d at, List<ServerPlayerEntity> active) {
        lightning(world, at, true);
        lightning(world, at, true);
        particle(ParticleTypes.EXPLOSION_EMITTER, at, 200, 8, 3, 8, 0);
        particle(ParticleTypes.EXPLOSION, at, 10, 0, 0, 0, 10);
        particle(ParticleTypes.END_ROD, at, 100, 0, 0, 0, 0.5);
        particle(ParticleTypes.LAVA, at, 200, 8, 8, 8, 0);
        for (var effect : List.of(ParticleTypes.LARGE_SMOKE, ParticleTypes.FLAME, ParticleTypes.TRIAL_SPAWNER_DETECTION)) {
            particle(effect, at, 100, 0, 0, 0, 0.5);
        }
        for (int height = 4; height <= 10; height += 2) {
            particle(ParticleTypes.DRIPPING_LAVA, at.add(0, height, 0), 1000, 20, 0, 20, 0);
        }
        particle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 5000, 20, 1, 20, 0);
        for (int pitch = 2; pitch >= 0; pitch--) {
            ArenaSound.at(world, at, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.RECORDS, 2, pitch);
        }
        for (var effect : List.of(SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
                SoundEvents.BLOCK_BELL_RESONATE, SoundEvents.ENTITY_WARDEN_SONIC_BOOM)) {
            ArenaSound.at(world, at, effect, SoundCategory.RECORDS, 2, 0);
        }
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator() || player.isCreative() || player.squaredDistanceTo(at) > 10_000) continue;
            for (int i = 1; i <= 10; i++) player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20 * i, 10 - i));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
            if (PortalLabRuntime.particleDetail(player, false) == PlPreferences.Detail.ALL) {
                for (double z : new double[]{0.5, 1}) {
                    Vec3d flash = player.getPos().add(0, 1, z);
                    world.spawnParticles(player, ParticleTypes.FLASH, true, false, flash.x, flash.y, flash.z, 10, 0, 0, 0, 0);
                }
            }
            damage.accept(player);
        }
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, dx, dy, dz, speed);
    }

    final class Bomb {
        private final MobEntity carrier;
        private final BlockDisplayEntity model;
        private boolean released;
        private int falling;

        Bomb(MobEntity carrier, BlockDisplayEntity model) {
            this.carrier = carrier;
            this.model = model;
        }

        void release() {
            follow();
            released = true;
        }

        void cancelAttached() {
            if (!released) models.remove(model);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (model.isRemoved()) return true;
            if (!released) {
                if (!carrier.isAlive()) {
                    models.remove(model);
                    return true;
                }
                follow();
                return false;
            }
            var before = model.getPos();
            model.setPosition(before.add(0, -0.6, 0));
            if (++falling < 15) return false;
            explode(before, active);
            models.remove(model);
            return true;
        }

        private void follow() { model.setPosition(carrier.getPos().add(0, -2, 0)); }
    }
}
