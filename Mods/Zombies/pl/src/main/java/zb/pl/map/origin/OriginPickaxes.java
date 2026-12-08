package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The two tracking pickaxes keep independent velocity, contact cooldowns and display poses. */
final class OriginPickaxes {
    private static final int LIMIT = 2;
    private static final double CONTACT_RADIUS_SQUARED = 1.1 * 1.1;
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage;
    private final List<Pickaxe> pickaxes = new ArrayList<>();

    OriginPickaxes(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
    }

    boolean canLaunch() { return pickaxes.size() < LIMIT; }

    boolean launch(OriginFighter fighter, List<ServerPlayerEntity> active) {
        if (!canLaunch()) return false;
        var at = fighter.body.getPos();
        effects.sound(SoundEvents.ENTITY_SNOWBALL_THROW, at, 1, 1);
        spawn(at.add(0, 1.5, 0), fighter.body.getYaw(), fighter.body.getPitch(), fighter.name, active);
        return true;
    }

    void spawn(Vec3d at, float yaw, float pitch, Text source, List<ServerPlayerEntity> active) {
        var target = OriginTargeting.nearest(active, at, 80);
        if (target != null) {
            var rotation = OriginTargeting.Rotation.facing(at, target.getEyePos());
            yaw = rotation.yaw();
            pitch = rotation.pitch();
        }
        var velocity = Velocity.initial(FunctionLaserEffects.forward(yaw, pitch));
        pickaxes.add(new Pickaxe(at, velocity, source));
    }

    void tick(List<ServerPlayerEntity> active) { pickaxes.removeIf(pickaxe -> pickaxe.tick(active)); }

    void clear() {
        pickaxes.forEach(pickaxe -> effects.remove(pickaxe.display));
        pickaxes.clear();
    }

    private final class Pickaxe {
        final ItemDisplayEntity display;
        final Text cause;
        final Map<UUID, Contact> contacts = new HashMap<>();
        Vec3d at;
        Velocity velocity;
        int age;

        Pickaxe(Vec3d at, Velocity velocity, Text source) {
            this.at = at;
            this.velocity = velocity;
            cause = Text.translatable("zb.zombie.name.using", source, Text.translatable("zb.zombie.name.diamondpickaxe"));
            display = effects.itemDisplay(at, Items.DIAMOND_PICKAXE.getDefaultStack(), null);
            display.setPitch(-90);
            effects.add(display);
        }

        boolean tick(List<ServerPlayerEntity> active) {
            ++age;
            contacts.values().removeIf(this::expire);
            if (display.isRemoved() || OriginTargeting.nearest(active, at, 25) == null) return remove();
            var feet = at.subtract(0, 1.2, 0);
            for (var player : active) {
                if (player.squaredDistanceTo(feet) <= CONTACT_RADIUS_SQUARED && !contacts.containsKey(player.getUuid())) {
                    var contact = player.getPos();
                    contacts.put(player.getUuid(), new Contact(contact, age));
                    effects.sound(SoundEvents.ENTITY_PLAYER_HURT, contact, 1.5f, 0);
                    damage.hit(player, 90, cause);
                }
            }
            PlParticles.otherLevelsWithin(world, ParticleTypes.CRIT, at.add(0, 0.4, 0), 80, 1, 1, 0, 0, 0, 0);
            for (var player : active) {
                if (player.squaredDistanceTo(at) <= 100 * 100) velocity = velocity.add(Velocity.pull(at, player.getEyePos()));
            }
            at = at.add(velocity.blocksPerTick());
            if (OriginTargeting.nearest(active, at, 25) == null) return remove();
            display.setPosition(at);
            display.setYaw((age * 30f) % 360f);
            return false;
        }

        private boolean expire(Contact contact) {
            int duration = age - contact.tick();
            if (duration == 4) {
                var hit = contact.position();
                world.playSound(null, hit.x, hit.y, hit.z, SoundEvents.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.5f, 1);
            }
            return duration >= 5;
        }

        private boolean remove() {
            effects.remove(display);
            return true;
        }
    }

    private record Contact(Vec3d position, int tick) {}

    /** Motion is kept in millionths of a block per tick. The authored force uses centimeter deltas. */
    record Velocity(int x, int y, int z) {
        static Velocity initial(Vec3d direction) {
            return new Velocity(MathHelper.floor(direction.x * 750_000), MathHelper.floor(direction.y * 750_000),
                    MathHelper.floor(direction.z * 750_000));
        }

        static Velocity pull(Vec3d at, Vec3d eyes) {
            int dx = centimeters(eyes.x) - centimeters(at.x);
            int dy = centimeters(eyes.y) - centimeters(at.y);
            int dz = centimeters(eyes.z) - centimeters(at.z);
            int squared = Math.max(10_000, dx * dx + dy * dy + dz * dz);
            int radius = (int) Math.sqrt(squared);
            int strength = 1_000_000_000 / squared;
            return new Velocity(axis(dx, radius, strength), axis(dy, radius, strength), axis(dz, radius, strength));
        }

        private static int centimeters(double amount) { return MathHelper.floor(amount * 100); }

        private static int axis(int delta, int radius, int strength) {
            return Math.floorDiv(Math.floorDiv(delta * 10_000, radius) * strength, 1000);
        }

        Velocity add(Velocity other) { return new Velocity(x + other.x, y + other.y, z + other.z); }

        Vec3d blocksPerTick() { return new Vec3d(x * 0.000001, y * 0.000001, z * 0.000001); }
    }
}
