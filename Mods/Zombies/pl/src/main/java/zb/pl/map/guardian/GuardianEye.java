package zb.pl.map.guardian;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import net.minecraft.util.math.Vec3d;
import zb.pl.perk.PlayerPerks;
import zb.pl.settings.PlParticles;
import zb.pl.presentation.NameMarker;
import zb.pl.weapon.GunRayAim;

/** The R30 Insight discourages camping by casting its authored beam at eligible high ground. */
final class GuardianEye {
    static final Vec3d ORIGIN = new Vec3d(300.5, 102, 150.5);
    static final int BEAM_SAMPLES = 51;
    private static final Vec3d CENTER = ORIGIN.add(0, 1.8, 0);
    private static final String SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZmFhZDllMjYxZWVhMTkxZGMxNmYwZTIxZGFhYjE0Zjg3ZDExMTU3ZDc5OWRjMTY4YzQxMzY0OTU5ZDFiYSJ9fX0=";
    private static final String NOTICE = "zb.zombie.guardian.eye.tellraw.";

    private final ServerWorld world;
    private final Predicate<ServerPlayerEntity> recentlyScorched;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Consumer<Entity> spawnPart, removePart;
    private final Consumer<Vec3d> lightning;
    private final String entityTag;
    private ArmorStandEntity model;
    private int age;

    GuardianEye(ServerWorld world, Predicate<ServerPlayerEntity> recentlyScorched, ObjIntConsumer<ServerPlayerEntity> damage,
                Consumer<Entity> spawnPart, Consumer<Entity> removePart, Consumer<Vec3d> lightning, String entityTag) {
        this.world = world;
        this.recentlyScorched = recentlyScorched;
        this.damage = damage;
        this.spawnPart = spawnPart;
        this.removePart = removePart;
        this.lightning = lightning;
        this.entityTag = entityTag;
    }

    void start() {
        if (model != null) removePart.accept(model);
        model = NameMarker.create(world, ORIGIN, entityTag, null, false);
        var properties = new PropertyMap();
        properties.put("textures", new Property("textures", SKIN));
        var head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
        model.equipStack(EquipmentSlot.HEAD, head);
        spawnPart.accept(model);
        age = 0;

        full(ParticleTypes.EXPLOSION, CENTER, 10, 8);
        full(ParticleTypes.FLASH, CENTER, 1, 0);
        full(ParticleTypes.FLAME, CENTER, 100, 0.3);
        full(ParticleTypes.END_ROD, CENTER, 50, 0.2);
        full(ParticleTypes.FIREWORK, CENTER, 50, 0.2);
        sound(SoundEvents.ENTITY_WITHER_SPAWN, CENTER, 10, 1);
        lightning.accept(GuardianEncounter.BACKGROUND_BOLT);
        var spawn = Text.translatable("zb.zombie.spawn", Text.translatable("zb.zombie.name.guardianeye")).withColor(0x8a4250);
        for (var player : world.getPlayers()) {
            player.sendMessage(spawn, false);
            player.sendMessage(Text.translatable(NOTICE + '0'), false);
        }
    }

    void tick(List<ServerPlayerEntity> active) {
        if (model == null) return;
        // The animation rotates the head before using the incoming command position and rotation for particles.
        float yaw = age * 5 % 360;
        model.setYaw((yaw + 5) % 360);
        model.setHeadYaw(model.getYaw());
        orbit(ParticleTypes.FLAME, yaw, 0.02);
        orbit(ParticleTypes.SOUL_FIRE_FLAME, yaw - 90, 0.02);
        orbit(ParticleTypes.LARGE_SMOKE, yaw + 90, 0.02);
        orbit(ParticleTypes.SCULK_SOUL, yaw + 180, 0);
        if (++age % 21 != 0) return;

        var targets = new ArrayList<ServerPlayerEntity>();
        for (var player : active) {
            if (player.getY() >= 93 && !recentlyScorched.test(player)) targets.add(player);
        }
        if (targets.isEmpty()) return;
        full(ParticleTypes.FLASH, CENTER, 1, 0);
        full(ParticleTypes.EXPLOSION, CENTER, 1, 0);
        full(ParticleTypes.FLAME, CENTER, 50, 0.2);
        full(ParticleTypes.LAVA, CENTER, 10, 0);
        sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), CENTER, 10, 1);
        while (!targets.isEmpty()) {
            var aimed = nearest(targets, ORIGIN, Double.POSITIVE_INFINITY);
            trace(Beam.toward(aimed.getPos()), targets);
            targets.remove(aimed);
        }
    }

    private void trace(Beam ray, List<ServerPlayerEntity> targets) {
        for (int i = 0; i < BEAM_SAMPLES; i++) {
            var at = ray.sample(i);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 1, 1, 0);
            full(ParticleTypes.FLAME, at.add(ray.direction().multiply(0.25)), 1, 0);
            var hit = nearest(targets, at, 4);
            if (hit != null) {
                strike(hit, at);
                return;
            }
        }
    }

    private void strike(ServerPlayerEntity player, Vec3d at) {
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 60, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false));
        full(ParticleTypes.FLASH, at, 1, 0);
        full(ParticleTypes.EXPLOSION, at, 1, 0);
        full(ParticleTypes.LAVA, at, 5, 0);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1, 0);
        sound(SoundEvents.ENTITY_PLAYER_HURT, at, 1, 0);
        player.sendMessage(Text.translatable(NOTICE + '1'), false);
        damage.accept(player, PlayerPerks.carries(player, "ashes_bullet") ? 1200 : 400);
    }

    void clear() {
        if (model == null) return;
        full(ParticleTypes.EXPLOSION_EMITTER, CENTER, 1, 0);
        full(ParticleTypes.EXPLOSION, CENTER, 10, 8);
        full(ParticleTypes.FLASH, CENTER, 1, 0);
        sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, CENTER, 10, 0);
        lightning.accept(CENTER);
        lightning.accept(CENTER);
        removePart.accept(model);
        model = null;
    }

    private void orbit(ParticleEffect effect, float yaw, double speed) {
        PlParticles.otherLevels(world, effect, CENTER.add(Vec3d.fromPolar(0, yaw)), 1, -1, 0, 0.2, 0, speed);
    }

    private void full(ParticleEffect type, Vec3d at, int count, double speed) {
        PlParticles.otherLevels(world, type, at, count, -1, speed);
    }

    private void sound(SoundEvent type, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, type, SoundCategory.RECORDS, volume, pitch);
    }

    private static ServerPlayerEntity nearest(List<ServerPlayerEntity> players, Vec3d at, double radiusSquared) {
        return players.stream().filter(player -> player.squaredDistanceTo(at) <= radiusSquared)
                .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
    }

    record Beam(Vec3d direction) {
        static Beam toward(Vec3d feet) { return new Beam(GunRayAim.lookAt(ORIGIN, feet).forward()); }
        Vec3d sample(int index) { return ORIGIN.add(0, 1.5, 0).add(direction.multiply(index * 0.5)); }
    }
}
