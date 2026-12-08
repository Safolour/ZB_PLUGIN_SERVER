package zb.pl.map.firelord.escape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.DispenserBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.presentation.ActorVisibility;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.map.firelord.FirelordVisuals;
import zb.pl.map.temperature.HeatModel;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** Dispenser lanes and destructible ray emitters have independent timers and projectiles. */
final class EscapeShooters {
    private static final TagKey<Block> PROJECTILE_PASS = TagKey.of(RegistryKeys.BLOCK, Identifier.of("zb_pl", "p5_projectile_pass"));
    private static final int EMITTER_HEALTH_TENTHS = 500;
    private static final float[] EMITTER_START_SCALES = {1, 1, 1.12917f, 1.06635f};
    private static final DustColorTransitionParticleEffect RAY = new DustColorTransitionParticleEffect(16_712_194, 0, 1);
    private static final DustColorTransitionParticleEffect RAY_HIT = new DustColorTransitionParticleEffect(0xff0000, 0x640000, 1);
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final HeatModel heat;
    private final SkillDamage.Sink damage;
    private final List<Dispenser> dispensers = new ArrayList<>();
    private final Map<Entity, Emitter> emitters = new HashMap<>();
    private final Map<UUID, PositionSample> movement = new HashMap<>();
    private final List<Shot> rays = new ArrayList<>();
    private final List<Shot> arrows = new ArrayList<>();
    private int animation;

    EscapeShooters(ServerWorld world, FirelordVisuals visuals, GunModule guns, MatchEconomy economy,
                   PowerupModule powerups, HeatModel heat, SkillDamage.Sink damage) {
        this.world = world;
        this.visuals = visuals;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.heat = heat;
        this.damage = damage;
    }

    void start() {
        for (var row : EscapeLayout.PL.hazards().shooters()) {
            var at = EscapeLayout.vector(row.position());
            var floor = BlockPos.ofFloored(at);
            Direction facing = Direction.valueOf(row.facing().toUpperCase(java.util.Locale.ROOT));
            if (dispenser(floor, facing) && (!row.tall() || dispenser(floor.up(), facing))) {
                dispensers.add(new Dispenser(at, row.yaw()));
            }
        }
        for (var row : EscapeLayout.PL.hazards().rays()) {
            var turret = new Emitter(EscapeLayout.vector(row));
            emitters.put(turret.target, turret);
        }
    }

    private boolean dispenser(BlockPos position, Direction facing) {
        var state = world.getBlockState(position);
        return state.isOf(Blocks.DISPENSER) && state.get(DispenserBlock.FACING) == facing;
    }

    void tick(List<ServerPlayerEntity> active) {
        for (var player : active) {
            UUID id = player.getUuid();
            Vec3d position = player.getPos();
            movement.put(id, PositionSample.at(position, movement.get(id)));
        }
        emitters.values().forEach(emitter -> emitter.fireWhenReady(active));
        dispensers.forEach(dispenser -> dispenser.tick(active));
        rays.removeIf(shot -> shot.tick(active));
        arrows.removeIf(shot -> shot.tick(active));
        var poses = EscapeLayout.PL.hazards().rayPoses();
        animation = (animation + 1) % poses.length;
        emitters.values().forEach(emitter -> emitter.animate(poses[animation]));
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        var emitter = emitters.get(target);
        if (emitter == null) return false;
        emitter.hit(player, null, null);
        return true;
    }

    void clear() {
        for (var turret : emitters.values()) turret.clear();
        emitters.clear();
        dispensers.clear();
        movement.clear();
        rays.clear();
        arrows.clear();
    }

    private boolean passable(Vec3d at) {
        return world.getBlockState(BlockPos.ofFloored(at)).isIn(PROJECTILE_PASS);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.mapCue(world, effect, at, count, spread, spread, spread, speed);
    }

    private final class Dispenser {
        private final Vec3d position;
        private final int yaw;
        private int cooldown;

        Dispenser(Vec3d position, int yaw) {
            this.position = position;
            this.yaw = yaw;
        }

        void tick(List<ServerPlayerEntity> active) {
            if (cooldown > 0 && --cooldown != 0) return;
            var forward = Vec3d.fromPolar(0, yaw);
            for (int distance = 1; distance <= 6; distance++) {
                var at = position.add(forward.multiply(distance));
                if (!passable(at.add(0, 0.5, 0)) || !passable(at.add(0, 1.5, 0))) return;
                var lane = new Box(at.x - 0.5, at.y, at.z - 0.5, at.x + 0.5, at.y + 2, at.z + 0.5);
                if (active.stream().anyMatch(player -> lane.intersects(player.getBoundingBox()))) {
                    fire(forward);
                    return;
                }
            }
        }

        private void fire(Vec3d forward) {
            cooldown = 100;
            visuals.sound(SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.HOSTILE, position, 1, 1);
            visuals.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, position, 1, 2);
            var front = position.add(forward.multiply(0.6));
            addArrow(front.add(0, 0.5, 0), Vec3d.fromPolar(-6, yaw - 1));
            addArrow(front.add(0, 1.5, 0), Vec3d.fromPolar(6, yaw + 8));
        }

        private void addArrow(Vec3d origin, Vec3d aim) {
            particle(ParticleTypes.LARGE_SMOKE, origin, 3, 0, 0.05);
            particle(ParticleTypes.CRIT, origin, 3, 0, 0.1);
            arrows.add(new Shot(origin, aim, false));
        }
    }

    private final class Emitter {
        private final Vec3d position;
        private final SkeletonEntity target;
        private final List<ItemDisplayEntity> model = new ArrayList<>(4);
        private int health = EMITTER_HEALTH_TENTHS, cooldown;

        Emitter(Vec3d position) {
            this.position = position;
            target = Objects.requireNonNull(EntityType.SKELETON.create(world, SpawnReason.COMMAND));
            target.setPosition(position.subtract(0, 0.5, 0));
            target.setAiDisabled(true);
            target.setNoGravity(true);
            target.setSilent(true);
            target.setPersistent();
            ActorVisibility.hide(target);
            target.setInvulnerable(true);
            target.setCanPickUpLoot(false);
            target.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(0.5);
            target.addCommandTag("zb.pl.escape_ray_target");
            target.addCommandTag("zb.pl.debug_clear_mob");
            visuals.add(target);
            guns.track(target, this::hit, health, null, false, () -> health);
            for (int index = 0; index < EMITTER_START_SCALES.length; index++) {
                var scale = new Vector3f(EMITTER_START_SCALES[index]);
                var display = visuals.model(position, Items.WHITE_DYE, Identifier.of("animated_java", "blueprint/geometry/" + index),
                        ItemDisplayContext.HEAD, scale, true);
                var transform = (DisplayTransform) display;
                transform.zb$transform(new AffineTransformation(new Vector3f(0, 0.125f, 0), null, scale, null));
                transform.zb$interpolateFor(1);
                model.add(display);
            }
        }

        void animate(float[][] poses) {
            if (!target.isAlive()) return;
            for (int index = 0; index < model.size(); index++) {
                float[] pose = poses[index];
                var transform = (DisplayTransform) model.get(index);
                transform.zb$transform(new AffineTransformation(new Vector3f(0, 0.125f, 0),
                        new Quaternionf(pose[0], pose[1], pose[2], pose[3]), new Vector3f(pose[4], pose[5], pose[6]), null));
                transform.zb$interpolateFrom(0);
            }
        }

        void fireWhenReady(List<ServerPlayerEntity> active) {
            if (!target.isAlive() || cooldown > 0 && --cooldown != 0) return;
            var player = nearest(active, position, 32);
            if (player == null) return;
            cooldown = world.getRandom().nextBetween(180, 250);
            var listeners = active.stream().map(ServerPlayerEntity::getPos).toList();
            int lead = leadTicks(position, listeners);
            var at = movement.get(player.getUuid()).aim(player.getPos(), lead);
            rays.add(new Shot(position, at.subtract(position).normalize(), true));
            particle(ParticleTypes.FLASH, position, 1, 0, 0);
            particle(ParticleTypes.EXPLOSION, position, 1, 0, 0);
            visuals.sound(SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.HOSTILE, position.subtract(0, 0.5, 0), 1.5f, 2);
        }

        void hit(ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
            if (!target.isAlive()) return;
            boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
            health -= gun == null ? 60 : gun.healthDamage(heat.gunPercent(), critical, 100);
            int gold = gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold();
            CombatFeedback.reward(economy, player, powerups.gold(gold), critical, gun);
            visuals.sound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.HOSTILE, position.subtract(0, 0.5, 0), 2, 2);
            debris(5, 3);
            if (health > 0) return;
            visuals.sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, target.getPos(), 2, 1);
            debris(20, 20);
            particle(ParticleTypes.FLASH, position, 1, 0, 0);
            particle(ParticleTypes.EXPLOSION, position, 1, 0, 0);
            emitters.remove(target);
            clear();
        }

        private void debris(int dust, int chips) {
            particle(RAY_HIT, position, dust, 0.5, 0);
            particle(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.RED_CONCRETE.getDefaultState()), position, chips, 0, 0);
            particle(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.BLACK_CONCRETE.getDefaultState()), position, chips, 0, 0);
        }

        void clear() {
            guns.untrack(target);
            visuals.remove(target);
            model.forEach(visuals::remove);
        }
    }

    private final class Shot {
        private Vec3d position;
        private final Vec3d change;
        private final boolean ray;
        private int age;

        Shot(Vec3d from, Vec3d aim, boolean ray) {
            this.position = from;
            this.change = aim.multiply(ray ? 0.5 : 0.2);
            this.ray = ray;
        }

        boolean tick(List<ServerPlayerEntity> active) {
            if (++age >= (ray ? 80 : 30)) return true;
            for (int step = 0; step < (ray ? 1 : 4); step++) {
                if (!ray) position = position.add(change);
                if (ray) {
                    particle(RAY, position, 1, 0, 0);
                    particle(ParticleTypes.WAX_ON, position, 1, 0, 0);
                } else particle(ParticleTypes.SMOKE, position, 2, 0.05, 0.02);
                var hit = nearest(active, position.subtract(0, 0.9, 0), ray ? 1.1 : 0.8);
                if (hit != null) damage.hit(hit, 60, null);
                if (hit != null || !passable(position)) {
                    impact();
                    return true;
                }
                if (ray) position = position.add(change);
            }
            return false;
        }

        private void impact() {
            // The old player test shifted the selector down 0.9; its hit function moved the cue back.
            if (ray) {
                var effect = position.add(0, 0.5, 0);
                particle(ParticleTypes.FLASH, effect, 1, 0, 0);
                particle(ParticleTypes.EXPLOSION, effect, 1, 0, 0);
                visuals.sound(SoundEvents.ENTITY_SHULKER_BULLET_HURT, SoundCategory.HOSTILE, position, 1.5f, 0);
            } else {
                particle(ParticleTypes.CRIT, position, 5, 0, 0.1);
                visuals.sound(SoundEvents.BLOCK_TRIPWIRE_DETACH, SoundCategory.HOSTILE, position, 1, 1);
            }
        }
    }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> active, Vec3d position, double radius) {
        return active.stream().filter(player -> player.squaredDistanceTo(position) <= radius * radius)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(position))).orElse(null);
    }

    static int leadTicks(Vec3d source, List<Vec3d> players) {
        // Each authored distance band checked for ANY live player; the last occupied one won.
        double farthest = 0;
        for (var at : players) {
            double squared = source.squaredDistanceTo(at);
            if (squared <= 32 * 32) farthest = Math.max(farthest, squared);
        }
        return Math.min(5, (int) (Math.sqrt(farthest) / 5)) * 10 + 5;
    }

    record PositionSample(int x, int z, int dx, int dz) {
        static PositionSample at(Vec3d position, PositionSample previous) {
            int x = MathHelper.floor(position.x * 1000), z = MathHelper.floor(position.z * 1000);
            return previous == null ? new PositionSample(x, z, 0, 0)
                    : new PositionSample(x, z, Math.clamp(x - previous.x, -600, 600), Math.clamp(z - previous.z, -600, 600));
        }

        Vec3d aim(Vec3d feet, int lead) { return feet.add(dx * lead / 1000.0, 1.2, dz * lead / 1000.0); }
    }
}
