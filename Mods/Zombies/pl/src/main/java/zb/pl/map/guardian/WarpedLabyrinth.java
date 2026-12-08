package zb.pl.map.guardian;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.map.PortalStage;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** Falling Labyrinth cores, their linked movement when struck, and their terrain impact. */
final class WarpedLabyrinth {
    private static final int HEALTH = 2_500;
    private static final Text NAME = Text.translatable("zb.zombie.name.labyrinth").formatted(Formatting.DARK_PURPLE);
    private static final ParticleEffect HIT = new DustParticleEffect(0xffffff, 1);
    private static final ParticleEffect IMPACT = new DustColorTransitionParticleEffect(0x7fffff, 0x0000ff, 2);
    private static final String SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzE5NTY4NjQ5NzA0Nzg3NDVlYzNjYTQ4NDExZGZlYzgwYzQ0NjcwZjA4NmVjZDA3ZGQ3MmFiMWQzYjk5Nzc4In19fQ==";
    private final ServerWorld world;
    private final GuardianTerrain terrain;
    private final GunModule guns;
    private final IntSupplier gunPercent;
    private final Consumer<UUID> kill;
    private final Consumer<Entity> spawn, remove;
    private final SuspenseFragments fragments;
    private final List<Seed> seeds = new ArrayList<>();
    private final List<Core> cores = new ArrayList<>();
    private final List<ImpactRay> rays = new ArrayList<>();
    private int tutorialIn;

    WarpedLabyrinth(ServerWorld world, GuardianTerrain terrain, GunModule guns, IntSupplier gunPercent,
                    Consumer<UUID> kill, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.terrain = terrain;
        this.guns = guns;
        this.gunPercent = gunPercent;
        this.kill = kill;
        this.spawn = spawn;
        this.remove = remove;
        this.fragments = new SuspenseFragments(world, terrain);
    }

    void start(int phase, List<ServerPlayerEntity> active) {
        warn(0);
        if (phase == 1) curse(active);
    }

    void cast(GuardianEntity guardian, int phase, int age) {
        if (age != 10) return;
        var candidates = new ArrayList<>(PortalStage.magmaPoints());
        var destinations = new ArrayList<Vec3d>(3);
        for (int offset : new int[]{5, 7, 9}) {
            destinations.add(candidates.remove(world.getRandom().nextInt(candidates.size())).add(0.5, offset, 0.5));
        }
        launch(guardian.getPos().add(0, 1, 0), phase, destinations);
    }

    void launch(Vec3d at, int phase, List<Vec3d> destinations) {
        clearFlight();
        for (int index = 2; index >= 0; index--) seeds.add(new Seed(at, destinations.get(index), index == 0, phase));
        full(ParticleTypes.END_ROD, at.add(0, 1, 0), 30, 0, 0.2);
        full(ParticleTypes.FLASH, at.add(0, 1, 0), 1, 0, 0);
        sound(SoundEvents.ENTITY_GHAST_WARN, at, 10, 0);
        tutorialIn = 40;
    }

    void tick(boolean landingAllowed) {
        if (tutorialIn > 0 && --tutorialIn == 0) warn(1);
        fragments.tick(landingAllowed);
        rays.removeIf(ImpactRay::tick);
        cores.removeIf(Core::tick);
        seeds.removeIf(Seed::tick);
    }

    boolean slash(ServerPlayerEntity player, Entity body) {
        for (var core : cores) {
            if (core.target.body() != body || !core.target.alive()) continue;
            core.hit(player, null, null);
            return true;
        }
        return false;
    }

    void clearFlight() {
        seeds.clear();
        cores.forEach(Core::discard);
        cores.clear();
        rays.clear();
        tutorialIn = 0;
    }

    void clear() {
        clearFlight();
        fragments.clear();
    }

    private void warn(int index) {
        for (var listener : world.getPlayers()) {
            listener.sendMessage(Text.translatable("zb.zombie.guardian.labyrinth.tellraw." + index), false);
            listener.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void curse(List<ServerPlayerEntity> active) {
        for (var player : active) {
            var at = player.getPos();
            player.playSoundToPlayer(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.RECORDS, 10, 1);
            world.spawnParticles(player, ParticleTypes.ELDER_GUARDIAN, true, false, at.x, at.y, at.z, 1, at.x, at.y, at.z, 0);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 0));
        }
    }

    private void materialize(Vec3d at, int phase) {
        full(ParticleTypes.FLASH, at, 1, 0, 0);
        full(ParticleTypes.EXPLOSION, at, 1, 0, 0);
        full(ParticleTypes.END_ROD, at, 10, 0, 0.1);
        sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 2, 2);
        sound(SoundEvents.ENTITY_ENDER_EYE_DEATH, at, 2, 0);
        cores.add(new Core(at, phase));
    }

    private void full(ParticleEffect type, Vec3d at, int count, double spread, double speed) {
        PlParticles.otherLevels(world, type, at, count, -1, spread, spread, spread, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }

    private void burstSound(Vec3d at) {
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 3, 1);
        sound(SoundEvents.BLOCK_END_GATEWAY_SPAWN, at, 3, 1);
        sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 3, 0);
    }

    private final class Seed {
        private final Vec3d destination;
        private final boolean negative;
        private final int phase;
        private GuardianAim aim = new GuardianAim(0, 0);
        private Vec3d position;
        private int age;

        Seed(Vec3d at, Vec3d destination, boolean negative, int phase) {
            this.position = at;
            this.destination = destination;
            this.negative = negative;
            this.phase = phase;
        }

        boolean tick() {
            var from = position;
            var frame = aim;
            position = from.add(aim.offset(negative ? -0.3 : 0.3, 0.015, 0.15));
            aim = GuardianAim.toward(position, destination);
            boolean reached = from.squaredDistanceTo(destination) <= 4;
            if (reached) materialize(from, phase);
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, from, 1, 1, 0);
            full(ParticleTypes.END_ROD, from.add(frame.offset(negative ? 0.1 : -0.1, 0.005, -0.05)), 1, 0, 0);
            full(ParticleTypes.END_ROD, from.add(frame.offset(negative ? 0.2 : -0.2, negative ? 0.01 : 0.001, -0.1)), 1, 0, 0);
            return reached || ++age >= 300;
        }
    }

    private final class Core {
        private final WarpedSkillCore target;
        private final ArmorStandEntity shell;
        private final int phase;
        private int health = HEALTH;

        Core(Vec3d at, int phase) {
            this.phase = phase;
            target = new WarpedSkillCore(world, guns, at.add(0, -0.5, 0), 2, NAME, HEALTH, 1, () -> health,
                    this::hit, spawn, remove);
            var shellPosition = at.add(0, -1.7, 0);
            shell = NameMarker.create(world, shellPosition, GuardianEncounter.TAG, null, false);
            shell.refreshPositionAndAngles(shellPosition.x, shellPosition.y, shellPosition.z, 0, 0);
            shell.setHeadYaw(0);
            var properties = new PropertyMap();
            properties.put("textures", new Property("textures", SKIN));
            var head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
            shell.equipStack(EquipmentSlot.HEAD, head);
            GuardianPulseVisuals.glow(shell, "zombie.warpedguardian", Formatting.DARK_AQUA);
            spawn.accept(shell);
        }

        boolean tick() {
            if (!target.alive()) return true;
            var body = target.body();
            var at = body.getPos();
            move(-0.02);
            float yaw = MathHelper.wrapDegrees(shell.getYaw() + 10);
            shell.setYaw(yaw);
            shell.setHeadYaw(yaw);
            full(ParticleTypes.OMINOUS_SPAWNING, at, 1, 0, 1);
            PlParticles.otherLevels(world, ParticleTypes.OMINOUS_SPAWNING, at, 20, -1, 0, 10, 0, 0);
            var block = world.getBlockState(BlockPos.ofFloored(at));
            boolean solid = !GunModule.penetrable(block);
            boolean lava = block.isOf(Blocks.LAVA);
            if (!solid && !lava) return false;
            discard();
            var burst = at.add(0, 0.5, 0);
            // The authored block and lava checks are independent even after the core is removed.
            if (solid) impact(burst);
            if (lava) impact(burst);
            return true;
        }

        void move(double amount) {
            var body = target.body();
            body.setPosition(body.getPos().add(0, amount, 0));
            shell.setPosition(shell.getPos().add(0, amount, 0));
            target.tick(health);
        }

        void hit(ServerPlayerEntity player, CombatStrike strike, EntityHitResult contact) {
            if (!target.alive()) return;
            var at = target.body().getPos();
            health -= target.damage(player, strike, contact, gunPercent.getAsInt());
            target.syncHealth(health);
            for (var core : cores) if (core.target.alive()) core.move(core == this ? 0.3 : -0.2);
            full(HIT, at, 10, 0.3, 0);
            full(ParticleTypes.EXPLOSION, at, 1, 0, 0);
            sound(SoundEvents.ENTITY_WITHER_HURT, at, 2, 2);
            if (health > 0) return;
            var fallen = target.body().getPos();
            burstSound(fallen);
            fragments.scatterWarped(fallen, phase == 1 ? 3 : phase == 2 ? 6 : 7, phase);
            full(ParticleTypes.FLASH, fallen, 1, 0, 0);
            full(ParticleTypes.EXPLOSION, fallen, 1, 0, 0);
            full(ParticleTypes.GUST, fallen, 1, 0, 0);
            full(ParticleTypes.END_ROD, fallen, 10, 0, 0.2);
            if (player != null) {
                var notice = Text.translatable("zb.zombie.killed", player.getDisplayName(), NAME);
                for (var viewer : world.getPlayers()) viewer.sendMessage(notice, false);
                kill.accept(player.getUuid());
            }
            discard();
        }

        void impact(Vec3d at) {
            sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 10, 0);
            burstSound(at);
            full(ParticleTypes.FLASH, at, 1, 0, 0);
            full(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            full(ParticleTypes.GUST, at, 1, 0, 0);
            full(ParticleTypes.END_ROD, at, 50, 0, 0.3);
            var lightning = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (lightning != null) {
                lightning.setPosition(at);
                world.spawnEntity(lightning);
            }
            var origin = new Vec3d(at.x, phase == 2 ? 84.2 : 88.2, at.z);
            for (int yaw = 0; yaw < 360; yaw += 10) rays.add(new ImpactRay(origin, yaw));
        }

        void discard() {
            if (!target.body().isRemoved()) target.discard();
            GuardianPulseVisuals.untrack(shell);
            remove.accept(shell);
        }
    }

    private final class ImpactRay {
        private Vec3d position;
        private int yaw, age;

        ImpactRay(Vec3d origin, int yaw) {
            this.position = origin;
            this.yaw = yaw;
        }

        boolean tick() {
            var sample = position;
            for (int step = 0; step < 7; step++) {
                position = position.add(new GuardianAim(yaw, 0).offset(0, 0, 0.12));
                yaw += 2;
                full(IMPACT, sample, 1, 0, 0);
            }
            terrain.queuePlatformBreak(sample, 2);
            return ++age >= 10;
        }
    }
}
