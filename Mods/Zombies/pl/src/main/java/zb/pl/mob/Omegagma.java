package zb.pl.mob;

import java.util.Comparator;
import java.util.List;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** Omegagma owns the growth clock, gaze test and distinct death and critical explosions. */
final class Omegagma {
    static final Vec3d SPAWN = new Vec3d(300.5, 92, 150.5);
    private static final double GAZE_TOLERANCE_SQUARED = 0.601412 * 0.601412;
    private static final Text LOOK_AWAY = Text.translatableWithFallback("zb.zombie.omegagma.warning.turn", "§c即将爆炸！§e远离岩浆怪并转开视线！§r");
    private static final Text SPAWN_WARNING = Text.translatableWithFallback("zb.zombie.omegagma.warning.spawn", "§c巨型岩浆怪开始膨胀！持续攻击可以减缓它的膨胀。§r");
    static final Text NAME = Text.translatable("zb.zombie.name.remains.magmaslimeboss").formatted(Formatting.DARK_RED);
    private final ServerWorld world;
    private final SlimeEntity body;
    private final Runnable stopWeaponHits;
    private final MapHazardDamage.Router damage;
    private int age;
    private int timer;
    private int size;
    private int pendingDamage;
    private int damageCounter;
    private boolean critical;

    Omegagma(ServerWorld world, SlimeEntity body, Runnable stopWeaponHits, MapHazardDamage.Router damage) {
        this.world = world;
        this.body = body;
        this.stopWeaponHits = stopWeaponHits;
        this.damage = damage;
        lightning(new Vec3d(300.5, 110, 120.5), 1);
        broadcast(Text.translatable("zb.zombie.spawn", Text.translatable("zb.zombie.name.remains.magmaslimeboss")).formatted(Formatting.DARK_RED));
    }

    boolean acceptsWeapons() { return !critical; }

    void takeDamage(int tenths) { pendingDamage += tenths; }

    void tick(List<ServerPlayerEntity> active) {
        if (++age == 20) warnSpawn();
        damageCounter += pendingDamage;
        pendingDamage = 0;
        if (damageCounter > 5000) {
            if (size >= 3) --size;
            damageCounter = 0;
        }
        active.stream().filter(Omegagma::eligible).min(Comparator.comparingDouble(body::squaredDistanceTo))
                .ifPresent(player -> body.lookAt(EntityAnchor.FEET, player.getPos()));
        for (var player : active) {
            if (eligible(player) && player.squaredDistanceTo(body) <= 10_000 && seesCube(player)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1));
            }
        }
        if (++timer < 4) return;
        timer = 0;
        if (size >= 50) {
            explode(active);
            return;
        }
        NetherAppearance.resizeMagma(body, size + 1);
        var at = body.getPos();
        sound(SoundEvents.ENTITY_MAGMA_CUBE_SQUISH, at, 3, 1);
        sound(SoundEvents.ENTITY_MAGMA_CUBE_SQUISH, at, 3, 0);
        if (++size == 45) warnCritical();
        if (size >= 45) ArenaSound.at(world, at, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 3, 2, 1);
        if (size == 50) for (var player : world.getPlayers()) MatchNotices.magmaFlash(player);
    }

    private boolean seesCube(ServerPlayerEntity player) {
        var feet = player.getPos();
        var cell = new Box(feet.add(-0.5, 0, -0.5), feet.add(0.5, 1, 0.5));
        if (cell.intersects(body.getBoundingBox())) return true;
        var aimed = FunctionLaserEffects.face(player.getEyePos(), body.getEyePos());
        return FunctionLaserEffects.forward(player.getYaw(), player.getPitch()).squaredDistanceTo(aimed) <= GAZE_TOLERANCE_SQUARED;
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private void warnSpawn() {
        for (var player : world.getPlayers()) {
            ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
            player.sendMessage(SPAWN_WARNING, false);
            MatchNotices.titleThenSubtitle(player, Text.translatable("zb.area.temperature.title.0"),
                    Text.translatable("zb.zombie.omegagma.title.0"), 40, 0);
        }
    }

    private void warnCritical() {
        critical = true;
        stopWeaponHits.run();
        for (var player : world.getPlayers()) {
            player.sendMessage(LOOK_AWAY, false);
            MatchNotices.titleThenSubtitle(player, Text.translatable("zb.zombie.omegagma.title.1"), LOOK_AWAY, 24, 0);
        }
    }

    private void explode(List<ServerPlayerEntity> active) {
        var at = body.getPos();
        for (var player : active) {
            if (eligible(player) && player.squaredDistanceTo(at) <= 10_000) {
                damage.hit(MapHazardDamage.Hazard.OMEGAGMA, player, seesCube(player) ? 10_000 : 120);
            }
        }
        lightning(at, 3);
        particle(ParticleTypes.GUST_EMITTER_LARGE, at, 100, 10, 0);
        particle(ParticleTypes.DRIPPING_LAVA, at, 5000, 10, 0);
        particle(ParticleTypes.END_ROD, at, 5000, 10, 0);
        for (int pitch = 2; pitch >= 0; pitch--) sound(SoundEvents.ENTITY_WITHER_DEATH, at, 10, pitch);
        for (int index = 0; index < 2; index++) sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 10, 0);
        body.discard();
    }

    void death(ServerPlayerEntity killer) {
        var at = body.getPos();
        lightning(at, 2);
        particle(ParticleTypes.FLASH, at.add(0, 1, 0), 1, 0, 0);
        particle(ParticleTypes.EXPLOSION, at.add(0, 1, 0), 3, 0, 3);
        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
        particle(ParticleTypes.DRIPPING_LAVA, at, Math.clamp(size * size * size, 1, 5000), size / 4, 0);
        if (killer != null) broadcast(Text.translatable("zb.zombie.killed", Text.literal(killer.getName().getString()), NAME));
    }

    private void broadcast(Text text) { for (var player : world.getPlayers()) player.sendMessage(text, false); }

    private void lightning(Vec3d at, int count) {
        for (int index = 0; index < count; index++) DropshipPayloads.lightning(world, at, false);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, effect, SoundCategory.RECORDS, volume, pitch);
    }
}
