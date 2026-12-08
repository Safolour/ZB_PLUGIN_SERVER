package zb.pl.mob.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.ObjIntConsumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mob.CombatArmor;
import zb.pl.player.PlayerMotion;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The R20 charged lightning field and the players caught in its discharge. */
public final class UltimateChaosStorm {
    private static final String RANGE_TAG = "zb.pl.ultimate_chaos_storm_range";
    private static final Text WARNING = Text.translatable("zb.zombie.chaos.boss.3");
    private static final int[] RING_BEATS = {10, 31, 46, 60, 73, 85, 96, 106, 115, 123, 130, 136, 141, 145, 148, 150};
    private static final int[] LATERAL_STEPS = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] VERTICAL_STEPS = {0, 0, 1, -1, 1, -1, 1, -1};
    private final ServerWorld world;
    private final ObjIntConsumer<ServerPlayerEntity> meleeDamage;
    private final List<Shock> shocks = new ArrayList<>();
    private final Set<ItemDisplayEntity> displays = new HashSet<>();

    public UltimateChaosStorm(ServerWorld world, ObjIntConsumer<ServerPlayerEntity> meleeDamage) {
        this.world = world;
        this.meleeDamage = meleeDamage;
    }

    Cast create(ZombieEntity body, CombatArmor armor) { return new Cast(body, armor); }

    public void tick(List<ServerPlayerEntity> active) { shocks.removeIf(shock -> shock.tick(active)); }

    public void clear() {
        shocks.clear();
        displays.forEach(Entity::discard);
        displays.clear();
    }

    public void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(RANGE_TAG) && !displays.contains(entity)) entity.discard();
    }

    final class Cast {
        private final ZombieEntity body;
        private final CombatArmor armor;
        private final Set<Shock> caught = new HashSet<>();
        private ItemDisplayEntity display;
        private int range;
        private boolean armoring;

        Cast(ZombieEntity body, CombatArmor armor) {
            this.body = body;
            this.armor = armor;
        }

        void start() {
            range = 1;
            full(ParticleTypes.FLASH, body.getPos(), 2, 0, 0);
        }

        boolean tick(int age, List<ServerPlayerEntity> active) {
            var at = body.getPos();
            if (age == 1 || (age <= 150 && age % 5 == 0)) {
                sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, at, 2, age == 1 ? 0.5f : (50 + age) / 100.0f);
            }
            if (age == 1 || (age <= 140 && age % 10 == 0)) {
                sound(SoundEvents.BLOCK_BEACON_AMBIENT, at, 2, age == 1 ? 0.5f : (50 + age) / 100.0f);
            }
            updateBody(age);
            if (range > 0) ++range;
            if (age <= 150) {
                var center = new Basis(body.getYaw(), body.getPitch()).offset(at, 0, 0, 1).add(0, 1, 0);
                gather(center);
                for (int i = 0; i < RING_BEATS.length; i++) {
                    if (age == RING_BEATS[i]) burstRing(at.add(0, 1, 0), (i + 2) / 20.0f);
                }
            }
            if (age == 151) discharge(at, active);
            if (age == 200) {
                clear();
                return true;
            }
            notices(age, at);
            if (age <= 150) {
                rangeParticles(at, range);
                if (age < 150) showRange(at);
                else removeDisplay();
            }
            if (age >= 151 && age <= 190) {
                for (var shock : shocks) {
                    if (!caught.contains(shock)) continue;
                    var player = active.stream().filter(p -> p.getUuid().equals(shock.player) && eligible(p)).findFirst().orElse(null);
                    if (player != null) {
                        trace(at.add(0, 2, 0), player.getPos());
                        trace(at.add(0, 2, 0), player.getPos());
                    }
                }
            }
            return false;
        }

        void hit(int damage) {
            if (range <= 0 || range > 150 || damage <= 0) return;
            int change = range - damage / 2;
            if (change > 30) range = change;
            var at = body.getPos();
            full(ParticleTypes.ENCHANTED_HIT, at.add(0, 1, 0), 100, 0.3, 0.3);
            full(ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 100, 0.3, 0.3);
            sound(SoundEvents.ENTITY_BEE_HURT, at, 2, 1);
            sound(SoundEvents.ITEM_FLINTANDSTEEL_USE, at, 2, 0);
        }

        private void updateBody(int age) {
            switch (age) {
                case 1, 30, 60, 90 -> {
                    body.removeStatusEffect(StatusEffects.SLOWNESS);
                    if (age != 90) body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, -1,
                            age == 1 ? 2 : age == 30 ? 1 : 0, false, false, false));
                }
                case 120 -> {
                    body.removeStatusEffect(StatusEffects.SPEED);
                    body.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, -1, 0, false, false, false));
                }
                case 150 -> body.removeStatusEffect(StatusEffects.SPEED);
                case 151 -> UltimateChaos.clearOutline(world, body);
                case 160 -> restoreArmor();
                default -> { }
            }
            switch (age) {
                case 17, 39, 59, 77, 93, 107, 119, 129, 137, 143, 147, 149 -> body.setGlowing(true);
                case 28, 49, 68, 85, 100, 113, 124, 133, 140, 145, 148, 150 -> body.setGlowing(false);
                default -> { }
            }
            if (age == 1) {
                UltimateChaos.outline(world, body, Formatting.RED);
                full(ParticleTypes.END_ROD, body.getPos().add(0, 1, 0), 50, 0, 0.3);
                sound(SoundEvents.ENTITY_PLAYER_LEVELUP, body.getPos(), 2, 0);
                armor.setPoints(99);
                armoring = true;
            }
        }

        private void notices(int age, Vec3d at) {
            if (age == 1) {
                for (var viewer : world.getPlayers()) {
                    MatchNotices.titleThenSubtitle(viewer, WARNING, Text.translatable("zb.zombie.chaos.boss.2"), 60, 0);
                }
            } else if (age == 20) {
                for (var viewer : world.getPlayers()) viewer.sendMessage(Text.translatable("zb.zombie.chaos.boss.1"), false);
                sound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), at, 2, 1);
            } else if (age == 90 || age == 110 || age == 130) {
                String time = Integer.toString(3 - (age - 90) / 20);
                var chat = Text.translatable(age == 130 ? "zb.zombie.chaos.boss.5" : "zb.zombie.chaos.boss.4",
                        Text.literal(time).formatted(Formatting.YELLOW));
                var subtitle = Text.translatable(age == 130 ? "zb.zombie.chaos.boss.7" : "zb.zombie.chaos.boss.6",
                        Text.literal(time).formatted(Formatting.RED));
                for (var viewer : world.getPlayers()) viewer.sendMessage(chat, false);
                sound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), at, 2, 1);
                for (var viewer : world.getPlayers()) MatchNotices.titleThenSubtitle(viewer, WARNING, subtitle, 20, 0);
            }
        }

        private void discharge(Vec3d at, List<ServerPlayerEntity> active) {
            for (int index = 0; index < 3; index++) bolt(at);
            int radius = range / 10;
            range = 0;
            for (var player : active) {
                if (!eligible(player) || player.squaredDistanceTo(at) > radius * radius) continue;
                var shock = new Shock(player.getUuid());
                caught.add(shock);
                shocks.add(shock);
                var feet = player.getPos();
                MatchNotices.title(player, Text.translatable("zb.zombie.chaos.boss.0"), null, 0, 30, 10);
                ArenaSound.personal(player, SoundEvents.BLOCK_BELL_USE, SoundCategory.RECORDS, 2, 0);
                full(ParticleTypes.FLASH, feet, 0, 0, 0);
                full(ParticleTypes.END_ROD, feet, 30, 0, 0.3);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3, false, true, true));
                meleeDamage.accept(player, 100);
            }
            full(ParticleTypes.FLASH, at, 2, 0, 0);
            full(ParticleTypes.EXPLOSION, at, 10, 0, 10);
            full(ParticleTypes.EXPLOSION_EMITTER, at, 0, 0, 0);
            for (int pitch = 2; pitch >= 0; pitch--) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, at, 2, pitch);
            for (int pitch = 2; pitch >= 0; pitch--) sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, pitch);
            sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 2, 0);
            sound(SoundEvents.ENTITY_WITHER_DEATH, at, 2, 2);
        }

        private void showRange(Vec3d at) {
            boolean created = display == null;
            if (created) {
                display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
                ItemStack item = new ItemStack(Items.DIAMOND);
                item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "lightning_circle"));
                ((DisplayItem) display).zb$item(item);
                display.addCommandTag(RANGE_TAG);
            }
            float scale = (float) (range * 0.19);
            float offset = (float) (range * -0.095);
            var transform = new AffineTransformation(new Vector3f(offset, 200, offset), null, new Vector3f(scale, 400, scale), null);
            display.setPosition(at);
            ((DisplayTransform) display).zb$transform(transform);
            if (created) {
                displays.add(display);
                world.spawnEntity(display);
            }
        }

        private void removeDisplay() {
            if (display == null) return;
            displays.remove(display);
            display.discard();
            display = null;
        }

        private void restoreArmor() {
            if (!armoring) return;
            armor.setPoints(30);
            armoring = false;
        }

        void clear() {
            if (range > 0 || armoring) {
                body.removeStatusEffect(StatusEffects.SLOWNESS);
                body.removeStatusEffect(StatusEffects.SPEED);
                body.setGlowing(false);
                UltimateChaos.clearOutline(world, body);
            }
            restoreArmor();
            removeDisplay();
            range = 0;
            caught.clear();
        }
    }

    private final class Shock {
        final UUID player;
        final long born = world.getTime();
        int age;

        Shock(UUID player) { this.player = player; }

        boolean tick(List<ServerPlayerEntity> active) {
            if (world.getTime() == born) return false;
            var target = active.stream().filter(p -> p.getUuid().equals(player) && eligible(p)).findFirst().orElse(null);
            // The legacy sequence advances two authored steps on each map tick.
            for (int step = 0; step < 2; step++) {
                ++age;
                if (target == null || !eligible(target)) continue;
                if (age <= 31 && age % 3 == 1) shake(target);
                if (age == 40) {
                    shake(target);
                    var at = target.getPos();
                    bolt(at);
                    bolt(at);
                    meleeDamage.accept(target, 400);
                    full(ParticleTypes.EXPLOSION, at, 3, 0, 1);
                }
            }
            return age >= 40;
        }

        private void shake(ServerPlayerEntity target) {
            var at = target.getPos();
            full(ParticleTypes.BUBBLE_POP, at.add(0, 1, 0), 30, 0.3, 0);
            sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 2, 1);
            switch (age) {
                case 1 -> PlayerMotion.moveAndTurn(target, 1, 0, 17);
                case 4 -> PlayerMotion.moveAndTurn(target, 0, -20, -17);
                case 7 -> PlayerMotion.moveAndTurn(target, 0, 20, 0);
                case 10 -> PlayerMotion.moveAndTurn(target, 0, -10, 17);
                case 13 -> PlayerMotion.moveAndTurn(target, 0, 30, 17);
                case 16 -> PlayerMotion.moveAndTurn(target, 0, -20, 17);
                case 19 -> PlayerMotion.moveAndTurn(target, 0, 10, -17);
                case 22 -> PlayerMotion.moveAndTurn(target, 0, -10, 20);
                case 25 -> PlayerMotion.moveAndTurn(target, 0, 20, -17);
                case 31 -> PlayerMotion.moveAndTurn(target, 0, 30, 17);
                default -> { }
            }
        }
    }

    private void rangeParticles(Vec3d at, int range) {
        int spread = range / 20;
        PlParticles.otherLevels(world, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.1, 0), range / 2, -1, spread, 0, spread, 0.2);
        for (int yaw = -360; yaw < 0; yaw += 2) {
            full(ParticleTypes.END_ROD, at.add(FunctionLaserEffects.forward(yaw, 0).multiply(range / 10.0)), 1, 0, 10_000);
        }
    }

    private void gather(Vec3d at) {
        var random = world.getRandom();
        var offset = new Vec3d(random.nextBetween(-50, 50) / 10.0, random.nextBetween(0, 50) / 10.0,
                random.nextBetween(-50, 50) / 10.0);
        var toward = new Vec3d(-Math.floor(offset.x), -Math.floor(offset.y), -Math.floor(offset.z));
        var point = at.add(offset);
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, point, 0, -1, toward.x, toward.y, toward.z, 0.1);
    }

    private void burstRing(Vec3d at, float speed) {
        var random = world.getRandom();
        var rotation = new Basis(random.nextBetween(-180, 180), random.nextBetween(-90, 90));
        for (int angle = 10; angle < 360; angle += 10) {
            var plane = FunctionLaserEffects.forward(angle, 0);
            var drift = rotation.offset(Vec3d.ZERO, quantize(plane.x), quantize(plane.y), quantize(plane.z));
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, at, 0, -1,
                    quantize(drift.x), quantize(drift.y), quantize(drift.z), speed);
        }
    }

    private void trace(Vec3d from, Vec3d target) {
        var random = world.getRandom();
        var at = from;
        var orientation = new Basis(0, 0);
        for (int step = 0; step < 100; step++) {
            int turn = random.nextInt(LATERAL_STEPS.length);
            for (int point = 0; point < 5; point++) {
                double distance = point / 5.0;
                var particleAt = orientation.offset(at, LATERAL_STEPS[turn] * distance, VERTICAL_STEPS[turn] * distance, distance);
                full(ParticleTypes.END_ROD, particleAt, 1, 0, 10_000);
            }
            at = orientation.offset(at, LATERAL_STEPS[turn], VERTICAL_STEPS[turn], 1);
            if (at.squaredDistanceTo(target) <= 4) return;
            orientation = Basis.face(at, target);
        }
    }

    private void bolt(Vec3d at) {
        var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
        if (bolt == null) return;
        bolt.setPosition(at);
        bolt.setCosmetic(true);
        world.spawnEntity(bolt);
    }

    private void full(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, effect, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, event, SoundCategory.RECORDS, volume, pitch);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private static double quantize(double coefficient) { return Math.floor(coefficient * 10_000) / 10_000; }

    private record Basis(float yaw, float pitch) {
        Vec3d offset(Vec3d anchor, double x, double y, double z) {
            var forward = FunctionLaserEffects.forward(yaw, pitch);
            var up = FunctionLaserEffects.forward(yaw, pitch - 90);
            var left = forward.crossProduct(up).negate();
            return anchor.add(forward.multiply(z).add(up.multiply(y)).add(left.multiply(x)));
        }

        static Basis face(Vec3d from, Vec3d target) {
            var delta = target.subtract(from);
            float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(delta.z, delta.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
            float pitch = MathHelper.wrapDegrees((float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
            return new Basis(yaw, pitch);
        }
    }
}
