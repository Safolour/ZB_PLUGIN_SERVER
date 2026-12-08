package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.GunModule;

/** The Firelord's aimed, delayed columns and their response to the Ash Apostle's shelter. */
final class FirelordBeams {
    private static final int TARGET_DELAY = 10, DAMAGE = 160;
    private static final ParticleEffect GLOW = new DustColorTransitionParticleEffect(0xff0000, 0xffea8c, 2.5f);
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final FirelordShelter shelter;
    private final GunModule guns;
    private final Supplier<ZombieEntity> firelord;
    private final SkillDamage.Sink damage;
    private final List<Warning> warnings = new ArrayList<>();
    private final List<Column> columns = new ArrayList<>();
    private final List<ImpactPoint> impacts = new ArrayList<>();
    private long elapsed;

    FirelordBeams(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, GunModule guns,
                  Supplier<ZombieEntity> firelord, SkillDamage.Sink damage) {
        this.world = world;
        this.visuals = visuals;
        this.shelter = shelter;
        this.guns = guns;
        this.firelord = firelord;
        this.damage = damage;
    }

    void schedule(Vec3d source, int targets) { warnings.add(new Warning(source, targets, elapsed + TARGET_DELAY)); }

    void tick(List<ServerPlayerEntity> snapshot) {
        ++elapsed;
        if (warnings.isEmpty() && columns.isEmpty()) return;
        var active = snapshot.stream().filter(player -> player.interactionManager.getGameMode() == GameMode.ADVENTURE).toList();
        columns.removeIf(column -> column.tick(active));
        warnings.removeIf(warning -> {
            if (elapsed < warning.due()) return false;
            active.stream().filter(player -> player.squaredDistanceTo(warning.origin()) <= 60 * 60)
                    .sorted(Comparator.comparingDouble(player -> player.squaredDistanceTo(warning.origin())))
                    .limit(warning.targets())
                    .forEach(player -> place(new Vec3d(player.getX(), 92, player.getZ())));
            return true;
        });
    }

    void place(Vec3d at) {
        var impact = at;
        if (shelter.protects(at)) {
            impact = at.add(0, 5, 0);
            while (impact.y > at.y && !shelter.protects(impact)) {
                impact = new Vec3d(at.x, Math.max(at.y, impact.y - 0.05), at.z);
            }
        }
        impacts.add(new ImpactPoint(impact));
        columns.add(new Column(at));
    }

    void clear() {
        columns.forEach(Column::clear);
        columns.clear();
        warnings.clear();
        impacts.clear();
        elapsed = 0;
    }

    private record Warning(Vec3d origin, int targets, long due) { }
    private record ImpactPoint(Vec3d position) { }

    private final class Column {
        private final Vec3d base;
        private List<ItemDisplayEntity> models = List.of();
        private int age;

        Column(Vec3d base) { this.base = base; }

        boolean tick(List<ServerPlayerEntity> active) {
            if (age == 0) {
                var at = base.add(0, 0.12, 0);
                flash(at);
                visuals.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, base, 1.5f, 1.5f);
                models = List.of(model(at, 0), model(at, 1));
            }
            var pose = FirelordVisuals.CLIPS.beam()[age];
            for (int index = 0; index < models.size(); index++) {
                var frame = pose[index];
                var transform = (DisplayTransform) models.get(index);
                transform.zb$transform(new AffineTransformation(null, new Quaternionf(frame[3], frame[4], frame[5], frame[6]).normalize(),
                        new Vector3f(frame[0], frame[1], frame[2]), null));
                transform.zb$interpolateFrom(0);
            }
            if (++age < FirelordVisuals.CLIPS.beam().length) return false;
            impact(active);
            clear();
            return true;
        }

        private ItemDisplayEntity model(Vec3d at, int index) {
            var model = visuals.model(at, Items.WHITE_DYE, Identifier.of("animated_java", "blueprint/nova/" + index),
                    ItemDisplayContext.HEAD, new Vector3f(), true);
            var transform = (DisplayTransform) model;
            transform.zb$interpolateFor(1);
            transform.zb$viewRange(48);
            transform.zb$width(0);
            transform.zb$height(0);
            return model;
        }

        private void impact(List<ServerPlayerEntity> active) {
            columnParticles(base);
            var point = impacts.stream().filter(candidate -> candidate.position().squaredDistanceTo(base) <= 36)
                    .min(Comparator.comparingDouble(candidate -> candidate.position().squaredDistanceTo(base))).orElse(null);
            impactVisual(point == null ? base : point.position(), active);
            var nearby = playersNear(active, base);
            nearby.forEach(player -> flash(player.getPos().add(0, 1, 0)));
            nearby.forEach(player -> pulse(ParticleTypes.END_ROD, player.getPos().add(0, 1, 0), 20, 10, 0.2));
            nearby.forEach(player -> pulse(ParticleTypes.CLOUD, player.getPos().add(0, 1, 0), 20, 10, 0.2));
            var victims = nearby.stream().filter(player -> !shelter.protects(player.getPos())).toList();
            if (shelter.near(base, 8)) shelter.hit(DAMAGE);
            victims.forEach(player -> damage.hit(player, DAMAGE, null));
            enemiesNear(base).forEach(enemy -> pulse(ParticleTypes.FLAME, enemy.getPos().add(0, 1, 0), 20, 10, 0.2));
            nearby.forEach(player -> pulse(ParticleTypes.FLAME, player.getPos().add(0, 1, 0), 20, 10, 0.2));
            if (point != null) impacts.remove(point);
        }

        void clear() { models.forEach(visuals::remove); }
    }

    private List<ServerPlayerEntity> playersNear(List<ServerPlayerEntity> active, Vec3d point) {
        return active.stream().filter(player -> player.squaredDistanceTo(point) <= 9).toList();
    }

    private List<net.minecraft.entity.LivingEntity> enemiesNear(Vec3d at) { return guns.targets(world, at, 3); }

    private void columnParticles(Vec3d base) {
        for (var sample : FirelordVisuals.CLIPS.beamColumn()) {
            var at = base.add(sample[1], sample[2], sample[3]);
            if (shelter.protects(at)) continue;
            int count = (int) sample[8];
            var particle = sample[0] == 0 ? ParticleTypes.FLAME : GLOW;
            PlParticles.otherLevels(world, particle, at, count, count == 2 ? 1 : visuals.fewerChance(count),
                    sample[4], sample[5], sample[6], sample[7]);
        }
    }

    private void impactVisual(Vec3d at, List<ServerPlayerEntity> active) {
        var particleCenter = at.add(0, 0.2, 0);
        if (playersNear(active, at).isEmpty()) {
            pulse(ParticleTypes.END_ROD, particleCenter, 20, 10, 0.2);
            pulse(ParticleTypes.CLOUD, particleCenter, 20, 10, 0.2);
        }
        for (var point : FirelordVisuals.CLIPS.beamImpact()) {
            PlParticles.otherLevels(world, ParticleTypes.FLAME, particleCenter, 0, visuals.fewerChance(0), point[0], 0, point[1], 0.2);
        }
        if (!shelter.protects(particleCenter)) pulse(ParticleTypes.FLAME, particleCenter, 50, 25, 0.2);
        pulse(ParticleTypes.EXPLOSION, particleCenter, 10, 5, 5);
        pulse(ParticleTypes.LAVA, particleCenter, 10, 5, 0);
        pulse(ParticleTypes.LARGE_SMOKE, particleCenter, 50, 25, 0.3);
        flash(particleCenter);
        var boss = firelord.get();
        if (boss != null && boss.isAlive() && boss.squaredDistanceTo(at) <= 9) {
            var above = boss.getPos().add(0, 1, 0);
            flash(above);
            pulse(ParticleTypes.EXPLOSION, above, 1, visuals.fewerChance(1), 0);
            pulse(ParticleTypes.FLAME, above, 20, 10, 0.2);
            pulse(ParticleTypes.LARGE_SMOKE, above, 20, 10, 0.2);
        }
        var enemies = enemiesNear(at);
        enemies.forEach(enemy -> pulse(ParticleTypes.END_ROD, enemy.getPos().add(0, 1, 0), 20, 10, 0.2));
        enemies.forEach(enemy -> pulse(ParticleTypes.CLOUD, enemy.getPos().add(0, 1, 0), 20, 10, 0.2));
        enemies.stream().filter(enemy -> enemy != boss).forEach(enemy -> flash(enemy.getPos().add(0, 1, 0)));
        for (float pitch : new float[]{2, 1, 0}) visuals.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, at, 1.5f, pitch);
        visuals.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, at, 1.5f, 0);
        visuals.sound(SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundCategory.HOSTILE, at, 1.5f, 1);
    }

    private void flash(Vec3d at) { pulse(ParticleTypes.FLASH, at, 1, visuals.fewerChance(1), 0); }

    private void pulse(ParticleEffect particle, Vec3d at, int all, int fewer, double speed) {
        PlParticles.otherLevels(world, particle, at, all, fewer, speed);
    }
}
