package zb.pl.mob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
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
import net.minecraft.world.GameMode;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.PortalLabRuntime;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Aircraft projectiles keep flying after the source is hit or crashes. */
final class AircraftMissiles {
    private static final String TAG = "zb.pl.aircraft_missile";
    private static final double[] CRYSTAL_TRAIL = {0.25, 0.125, 0.375, 0.5, 0.625};
    private final ServerWorld world;
    private final MapHazardDamage.Router damage;
    private final List<Crystal> crystals = new ArrayList<>();
    private final List<Dispersal> dispersals = new ArrayList<>();
    private final Set<Entity> displays = new HashSet<>();

    AircraftMissiles(ServerWorld world, MapHazardDamage.Router damage) {
        this.world = world;
        this.damage = damage;
    }

    void launch(ZombieEntity owner, ServerPlayerEntity target, boolean disperse) {
        var feet = owner.getPos();
        var cue = feet.add(0, 1, 0);
        if (disperse) {
            full(ParticleTypes.END_ROD, cue, 30, 0, 0.1);
            full(ParticleTypes.FLASH, cue, 1, 0, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, cue, 1, 1, 0);
            sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, feet, 1.5f, 1.4f);
            sound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, feet, 1.5f, 0);
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, feet, 1.5f, 2);
            sound(SoundEvents.ITEM_TOTEM_USE, feet, 1.5f, 0);
            if (!adventure(target)) return;
            owner.lookAt(EntityAnchor.FEET, target.getPos());
            dispersals.add(new Dispersal(feet.add(0, 1.5, 0), FunctionLaserEffects.forward(owner.getYaw(), owner.getPitch())));
            return;
        }
        full(ParticleTypes.END_ROD, cue, 3, 0, 0.08);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, cue, 1, 1, 0);
        sound(SoundEvents.ITEM_TRIDENT_THROW.value(), feet, 1.5f, 1);
        sound(SoundEvents.ENTITY_PUFFER_FISH_BLOW_OUT, feet, 1.5f, 1);
        var display = EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) return;
        ((DisplayBlock) display).zb$state(Blocks.PURPLE_STAINED_GLASS.getDefaultState());
        var transform = (DisplayTransform) display;
        transform.zb$brightness(new Brightness(15, 15));
        transform.zb$glow(15841791);
        transform.zb$transform(new AffineTransformation(new Vector3f(-0.15f), new Quaternionf(0.3f, 0.3f, 0.3f, 0.7f).normalize(),
                new Vector3f(0.3f), null));
        display.refreshPositionAndAngles(feet, owner.getYaw(), owner.getPitch());
        display.setGlowing(true);
        display.addCommandTag(TAG);
        displays.add(display);
        if (world.spawnEntity(display)) crystals.add(new Crystal(display));
        else discard(display);
    }

    void tick(List<ServerPlayerEntity> active) {
        crystals.removeIf(crystal -> crystal.tick(active));
        dispersals.removeIf(shot -> shot.tick(active));
    }

    void crash(Vec3d at, boolean disperse, List<ServerPlayerEntity> active) {
        var hazard = disperse ? MapHazardDamage.Hazard.DISPERSE : MapHazardDamage.Hazard.OBVIATE;
        for (var player : active) {
            if (eligible(player) && player.squaredDistanceTo(at) <= (disperse ? 25 : 4)) damage.hit(hazard, player, disperse ? 120 : 60);
        }
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 1.5f, 1);
        sound(SoundEvents.ENTITY_IRON_GOLEM_DEATH, at, 1.5f, 1.4f);
        if (disperse) {
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 1.5f, 1);
            sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 1.5f, 0);
        }
        full(ParticleTypes.FLASH, at, 1, 0, 0);
        full(ParticleTypes.EXPLOSION, at, disperse ? 5 : 2, 0, disperse ? 3 : 0);
        full(ParticleTypes.END_ROD, at, disperse ? 20 : 10, 0, disperse ? 0.3 : 0.1);
        burstRing(at, disperse ? 0.5 : 0.3);
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !displays.contains(entity)) entity.discard();
    }

    void clear() {
        displays.forEach(Entity::discard);
        displays.clear();
        crystals.clear();
        dispersals.clear();
    }

    boolean blocked(Vec3d at) { return !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at.add(0, -0.5, 0)))); }

    private void discard(Entity display) {
        displays.remove(display);
        display.discard();
    }

    void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    void full(ParticleEffect effect, Vec3d at, int count, double spread, double velocity) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, velocity);
    }

    private void burstRing(Vec3d at, double speed) {
        for (int step = 0; step <= 25; step++) {
            var point = ringPoint(step, 25, 0.8);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 0, 0, point.x, 0, point.z, speed);
        }
    }

    private static Vec3d ringPoint(int step, int steps, double radius) {
        double angle = step * 2 * Math.PI / steps;
        double x = Math.round(-radius * 100 * Math.sin(angle)) / 100.0;
        double z = Math.round(-radius * 100 * Math.cos(angle)) / 100.0;
        return new Vec3d(x, 0, z);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }
    private static boolean adventure(ServerPlayerEntity player) {
        return player.isAlive() && player.interactionManager.getGameMode() == GameMode.ADVENTURE;
    }

    private ServerPlayerEntity nearest(List<ServerPlayerEntity> active, Vec3d origin) {
        return active.stream().filter(AircraftMissiles::adventure)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(origin))).orElse(null);
    }

    private boolean participantNear(List<ServerPlayerEntity> active, Vec3d at, double radius) {
        var player = nearest(active, at);
        return player != null && player.squaredDistanceTo(at) <= radius * radius;
    }

    private final class Crystal {
        private final BlockDisplayEntity display;
        private Vec3d goal;
        private int age, route;

        Crystal(BlockDisplayEntity display) {
            this.display = display;
            wander(display.getPos());
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (!display.isAlive()) {
                discard(display);
                return true;
            }
            ++age;
            var at = display.getPos();
            var heading = FunctionLaserEffects.forward(display.getYaw(), display.getPitch());
            PlParticles.otherLevels(world, ParticleTypes.REVERSE_PORTAL, at, 2, 2, 0);
            for (double distance : CRYSTAL_TRAIL) full(ParticleTypes.REVERSE_PORTAL, at.subtract(heading.multiply(distance)), 2, 0, 0);
            full(ParticleTypes.REVERSE_PORTAL, at.subtract(heading.multiply(0.625)), 2, 0, 0.1);
            if (age <= 100) {
                Vec3d aim = goal;
                if (age < 100 && at.squaredDistanceTo(aim) <= 1 && !participantNear(active, aim, 3)) relocate(at, active);
                var tip = at.add(heading);
                var turn = tip.add(FunctionLaserEffects.face(tip, aim).multiply(0.25));
                display.setPosition(at.add(heading.multiply(0.5)));
                turnToward(turn);
            }
            if (age == 100) selectTarget(at, active);
            if (age >= 100) home(at, heading, active);
            if (participantNear(active, at, 2) || blocked(at)) {
                burst(at, active);
                discard(display);
                return true;
            }
            if (age <= 400) return false;
            discard(display);
            return true;
        }

        private void home(Vec3d at, Vec3d launchDirection, List<ServerPlayerEntity> active) {
            display.setPosition(at.add(launchDirection.multiply(0.5)));
            if (participantNear(active, at, 6)) return;
            var tip = at.add(FunctionLaserEffects.forward(display.getYaw(), display.getPitch()));
            var player = nearest(active, tip);
            if (player == null) return;
            var adjust = tip.add(FunctionLaserEffects.face(tip, player.getEyePos()).multiply(0.0075));
            display.setPosition(at.add(launchDirection.multiply(0.75)));
            turnToward(adjust);
        }

        private void turnToward(Vec3d point) {
            display.lookAt(EntityAnchor.FEET, point);
        }

        private void relocate(Vec3d at, List<ServerPlayerEntity> active) {
            if (route >= 7) age = 200;
            else if (world.getRandom().nextInt(3) == 0) selectTarget(at, active);
            else wander(at);
        }

        private void wander(Vec3d at) {
            ++route;
            var random = world.getRandom();
            goal = new Vec3d(MathHelper.floor(at.x) + random.nextBetween(-2, 2) + 0.5,
                    MathHelper.floor(at.y) + random.nextBetween(-1, 3), MathHelper.floor(at.z) + random.nextBetween(-2, 2) + 0.5);
        }

        private void selectTarget(Vec3d at, List<ServerPlayerEntity> active) {
            var candidates = active.stream().filter(AircraftMissiles::adventure).toList();
            if (candidates.isEmpty()) {
                wander(at);
                return;
            }
            route += 2;
            var random = world.getRandom();
            var feet = candidates.get(random.nextInt(candidates.size())).getPos();
            goal = new Vec3d(MathHelper.floor(feet.x) + random.nextBetween(-1, 1) + 0.5,
                    MathHelper.floor(feet.y) + random.nextBetween(0, 2), MathHelper.floor(feet.z) + random.nextBetween(-1, 1) + 0.5);
        }

        private void burst(Vec3d at, List<ServerPlayerEntity> active) {
            PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, 1, 0);
            full(ParticleTypes.END_ROD, at, 10, 0, 0.1);
            sound(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, at, 1.5f, 1);
            sound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), at, 1.5f, 0);
            sound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, at, 1.5f, 0);
            for (var player : active) {
                if (eligible(player) && player.squaredDistanceTo(at) <= 4) damage.hit(MapHazardDamage.Hazard.OBVIATE, player, 40);
            }
        }
    }

    private final class Dispersal {
        private Vec3d at;
        private final Vec3d direction;
        private int age;

        Dispersal(Vec3d at, Vec3d direction) {
            this.at = at;
            this.direction = direction;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            ++age;
            full(ParticleTypes.FIREWORK, at.subtract(direction.multiply(0.3)), 1, 0, 0.05);
            trail();
            if (participantNear(active, at, 2) || blocked(at)) {
                burst(active);
                return true;
            }
            at = at.add(direction.multiply(0.2));
            return age == 400;
        }

        private void trail() {
            int group = ((age - 1) % 27) / 3;
            int radiusIndex = group <= 4 ? group : 8 - group;
            int steps = 6 + 2 * radiusIndex;
            for (var viewer : world.getPlayers()) {
                if (PortalLabRuntime.particleDetail(viewer, false) != PlPreferences.Detail.ALL) continue;
                float yaw = viewer.getYaw();
                float pitch = viewer.getPitch() + 90;
                for (int step = 0; step <= steps; step++) {
                    var offset = ringPoint(step, steps, 0.3 + 0.1 * radiusIndex);
                    var position = at.add(FunctionLaserEffects.localOffset(yaw, pitch, offset.x, 0, offset.z));
                    world.spawnParticles(viewer, ParticleTypes.END_ROD, true, false, position.x, position.y, position.z, 1, 0, 0, 0, 10_000);
                }
            }
        }

        private void burst(List<ServerPlayerEntity> active) {
            full(ParticleTypes.GUST_EMITTER_LARGE, at, 1, 0, 0);
            full(ParticleTypes.FLASH, at, 5, 0, 0);
            full(ParticleTypes.END_ROD, at, 20, 0, 0.2);
            burstRing(at, 0.5);
            sound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), at, 2, 0);
            sound(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), at, 2, 0);
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
            for (var player : active) {
                if (!adventure(player) || player.squaredDistanceTo(at) > 9) continue;
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
                damage.hit(MapHazardDamage.Hazard.DISPERSE, player, 80);
            }
        }
    }
}
