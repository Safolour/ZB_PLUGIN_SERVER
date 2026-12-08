package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** One-way sword throw shared by the diamond and mutant giants. */
final class GiantSwords {
    private static final String PART = "zb.pl.creation_skill";
    private final ServerWorld world;
    private final MapHazardDamage.Router damage;
    private final List<Flight> flights = new ArrayList<>();
    private final Set<ItemDisplayEntity> displays = new HashSet<>();

    GiantSwords(ServerWorld world, MapHazardDamage.Router damage) {
        this.world = world;
        this.damage = damage;
    }

    boolean cast(MobEntity giant, List<ServerPlayerEntity> active, boolean mutant) {
        if (!(giant.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)
                || target.squaredDistanceTo(giant) > 625) return false;
        var from = giant.getEyePos().add(FunctionLaserEffects.localOffset(giant.getYaw(), giant.getPitch(), -3, -2, 5));
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (display == null) return false;
        ((DisplayItem) display).zb$item(Items.DIAMOND_SWORD.getDefaultStack());
        ((DisplayTransform) display).zb$transform(new AffineTransformation(null,
                new Quaternionf(new AxisAngle4f(90, 0, 0, 1.3f)).normalize(), new Vector3f(4), null));
        display.setPosition(from);
        display.lookAt(EntityAnchor.FEET, target.getPos());
        display.addCommandTag(PART);
        displays.add(display);
        if (!world.spawnEntity(display)) {
            displays.remove(display);
            return false;
        }
        flights.add(new Flight(display, from.add(0, 1.5, 0), mutant));
        giant.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        for (int cue = 0; cue < 3; cue++) sound(SoundEvents.ENTITY_SNOWBALL_THROW, giant.getPos(), 2, 0);
        return true;
    }

    void tick(List<ServerPlayerEntity> active) { flights.removeIf(flight -> flight.advance(active)); }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !displays.contains(entity)) entity.discard();
    }

    void clear() {
        displays.forEach(Entity::discard);
        displays.clear();
        flights.clear();
    }

    private void sound(SoundEvent sound, Vec3d at, float volume, float pitch) {
        ArenaSound.at(world, at, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private final class Flight {
        private final ItemDisplayEntity display;
        private final Vec3d forward;
        private final float yaw;
        private final MapHazardDamage.Hazard hazard;
        private Vec3d at;
        private int age;

        Flight(ItemDisplayEntity display, Vec3d at, boolean mutant) {
            this.display = display;
            this.at = at;
            forward = FunctionLaserEffects.forward(display.getYaw(), display.getPitch());
            yaw = MathHelper.wrapDegrees(display.getYaw() + 90);
            hazard = mutant ? MapHazardDamage.Hazard.MUTATE_SWORD : MapHazardDamage.Hazard.GIANT_DIAMOND_SWORD;
        }

        boolean advance(List<ServerPlayerEntity> active) {
            display.refreshPositionAndAngles(at, yaw, 0);
            if (++age < 20 && GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) {
                at = at.add(forward);
                return false;
            }
            display.discard();
            displays.remove(display);
            sound(SoundEvents.BLOCK_ANVIL_LAND, at, 2, 0);
            sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION_EMITTER, at, 1, -1, 0);
            for (int index = 0; index < 2; index++) {
                var bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
                if (bolt == null) continue;
                bolt.setPosition(at);
                world.spawnEntity(bolt);
            }
            for (var player : active) {
                if (eligible(player) && player.squaredDistanceTo(at) <= 25) damage.hit(hazard, player, 300);
            }
            return true;
        }
    }
}
