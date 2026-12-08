package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.presentation.ActorVisibility;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.MarkerArmorStand;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** The seven enemy rainbow rockets share movement and retain their own blast effects. */
final class RainbowRockets {
    private static final String PART = "zb.pl.rainbow_rocket";
    private static final List<Style> PALETTE = List.of(
            new Style(Items.RED_WOOL, 16711680, 16711680, 16771584, 170),
            new Style(Items.ORANGE_WOOL, 16745472, 16742144, 10092288, 150),
            new Style(Items.YELLOW_WOOL, 16771584, 16768256, 65318, 110),
            new Style(Items.GREEN_WOOL, 8453888, 6355456, 46079, 130),
            new Style(Items.CYAN_WOOL, 65454, 52479, 10027263, 130),
            new Style(Items.BLUE_WOOL, 33023, 17663, 16711680, 110),
            new Style(Items.PURPLE_WOOL, 12517631, 7536895, 16751872, 110));
    private final ServerWorld world;
    private final MapHazardDamage.Router damage;
    private final List<Rocket> rockets = new ArrayList<>();
    private final Set<Entity> parts = new HashSet<>();

    RainbowRockets(ServerWorld world, MapHazardDamage.Router damage) {
        this.world = world;
        this.damage = damage;
    }

    void launch(Vec3d feet, Vec3d targetFeet) {
        ArenaSound.at(world, feet, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.RECORDS, 4, 0);
        var carrier = EntityType.ARMOR_STAND.create(world, SpawnReason.COMMAND);
        var display = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
        if (carrier == null || display == null) return;
        var rocket = new Rocket(carrier, display, feet, targetFeet, world.getRandom().nextInt(PALETTE.size()));
        for (var part : List.of(carrier, display)) {
            part.addCommandTag(PART);
            parts.add(part);
        }
        if (display.startRiding(carrier, true) && world.spawnNewEntityAndPassengers(carrier)) rockets.add(rocket);
        else rocket.discard();
    }

    void tick(List<ServerPlayerEntity> active) { rockets.removeIf(rocket -> rocket.advance(active)); }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(PART) && !parts.contains(entity)) entity.discard();
    }

    void clear() {
        rockets.forEach(Rocket::discard);
        rockets.clear();
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private record Style(Item item, int glow, int from, int to, int damage) { }

    private final class Rocket {
        private final ArmorStandEntity carrier;
        private final ItemDisplayEntity display;
        private final Vec3d forward, up;
        private final int color;
        private final Style style;
        private final DustColorTransitionParticleEffect trail;
        private int age;

        Rocket(ArmorStandEntity carrier, ItemDisplayEntity display, Vec3d feet, Vec3d targetFeet, int color) {
            this.carrier = carrier;
            this.display = display;
            this.color = color;
            style = PALETTE.get(color);
            trail = new DustColorTransitionParticleEffect(style.from, style.to, 1);
            ((MarkerArmorStand) carrier).zb$setMarker(true);
            ActorVisibility.hide(carrier);
            carrier.setNoGravity(true);
            carrier.setPosition(feet);
            carrier.lookAt(EntityAnchor.FEET, targetFeet);
            forward = FunctionLaserEffects.forward(carrier.getYaw(), carrier.getPitch());
            up = FunctionLaserEffects.forward(carrier.getYaw(), carrier.getPitch() - 90);
            carrier.setPosition(feet.add(0, 1.7, 0));
            display.setPosition(carrier.getPos());
            display.setGlowing(true);
            ((DisplayItem) display).zb$item(style.item.getDefaultStack());
            ((DisplayTransform) display).zb$glow(style.glow);
            ((DisplayTransform) display).zb$transform(new AffineTransformation(null, null, new Vector3f(0.3f), null));
        }

        boolean advance(List<ServerPlayerEntity> active) {
            if (!carrier.isAlive() || !display.isAlive() || display.getVehicle() != carrier) {
                discard();
                return true;
            }
            Vec3d at = carrier.getPos();
            ++age;
            double step;
            double rise;
            if (age <= 3) {
                step = 0.1;
                rise = 0.1;
            } else if (age <= 6) {
                step = 0.2;
                rise = 0.05;
            } else if (age <= 9) {
                step = 0.4;
                rise = 0;
            } else {
                step = age < 20 ? 0.7 : 1;
                rise = -0.08;
            }
            carrier.setPosition(at.add(forward.multiply(step).add(up.multiply(rise))));
            carrier.updatePassengerPosition(display);
            PlParticles.otherLevels(world, trail, at, 1, -1, 0);
            var contact = at.subtract(0, 1, 0);
            if (!GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)))) burst(at, active);
            else if (active.stream().anyMatch(player -> eligible(player) && player.squaredDistanceTo(contact) <= 4)) burst(contact, active);
            else if (age >= 50) burst(at, active);
            else return false;
            discard();
            return true;
        }

        private void burst(Vec3d at, List<ServerPlayerEntity> active) {
            var back = at.subtract(forward);
            PlParticles.otherLevels(world, ParticleTypes.FLASH, back, 1, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, back, 1, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FIREWORK, back, 5, -1, 0.1);
            ArenaSound.at(world, at, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, SoundCategory.RECORDS, 3, 1);
            ArenaSound.at(world, at, SoundEvents.ENTITY_PLAYER_HURT_DROWN, SoundCategory.RECORDS, 3, 0);
            for (var player : active) {
                if (!eligible(player) || player.squaredDistanceTo(at) > 4) continue;
                switch (color) {
                    case 2 -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0));
                    case 4 -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100, 0));
                    case 5 -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0));
                    case 6 -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
                    default -> { }
                }
                if (color == 1) damage.hitFrom(MapHazardDamage.Hazard.RAINBOW_ROCKET_IMPACT, carrier, player, style.damage);
                else if (color == 3) damage.hit(MapHazardDamage.Hazard.RAINBOW_ROCKET_IMPACT, player, style.damage);
                else damage.hit(MapHazardDamage.Hazard.RAINBOW_ROCKET, player, style.damage);
            }
        }

        private void discard() {
            parts.remove(display);
            parts.remove(carrier);
            display.discard();
            carrier.discard();
        }
    }
}
