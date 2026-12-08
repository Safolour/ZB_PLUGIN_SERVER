package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustColorTransitionParticleEffect;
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
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** The Warped Guardian's rotating Eclipse orb, separate from the Firelord and Titan attacks. */
final class WarpedEclipse {
    private static final Text NAME = Text.translatable("zb.zombie.name.eclipse").formatted(Formatting.BLUE);
    private static final Text TITLE = Text.translatable("zb.zombie.guardian.title.fire");
    private static final ParticleEffect HIT_DUST = new DustColorTransitionParticleEffect(0xff0000, 0x7f7f00, 1.5f);
    private static final int HEALTH = 3_000;
    private static final int[] YAW_PER_TICK = {2, 3, 4, 5}, PITCH_PER_TICK = {2, -3, 5, -6};
    private final ServerWorld world;
    private final GuardianTerrain terrain;
    private final GunModule guns;
    private final IntSupplier gunPercent;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Consumer<UUID> kill;
    private final Consumer<Entity> spawn, remove;
    private final EclipseFlames flames;
    private final SuspenseFragments fragments;
    private Orb orb;

    WarpedEclipse(ServerWorld world, GuardianTerrain terrain, GunModule guns, IntSupplier gunPercent,
                  ObjIntConsumer<ServerPlayerEntity> damage, Consumer<UUID> kill, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.terrain = terrain;
        this.guns = guns;
        this.gunPercent = gunPercent;
        this.damage = damage;
        this.kill = kill;
        this.spawn = spawn;
        this.remove = remove;
        this.flames = new EclipseFlames(world, damage, spawn, remove);
        this.fragments = new SuspenseFragments(world, terrain);
    }

    void start(GuardianEntity guardian, int phase) {
        GuardianPulseVisuals.glow(guardian, "zombie.warpedguardian", Formatting.DARK_AQUA);
        String subtitle = phase == 3 ? "shockwave_eclipse.title.0" : "eclipse.title.0";
        for (var listener : world.getPlayers()) {
            listener.sendMessage(Text.translatable("zb.zombie.guardian.eclipse.tellraw.0"), false);
            MatchNotices.title(listener, TITLE, Text.translatable("zb.zombie.guardian." + subtitle), 0, 30, 0);
            listener.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void cast(GuardianEntity guardian, int phase, int age, ServerPlayerEntity target) {
        if (age <= 40 && age % 10 == 0) {
            // The old carrier faced the target in 3D, then copied only its floored yaw to the guardian.
            float yaw = MathHelper.floor(GuardianAim.toward(guardian.getPos(), target.getPos()).yaw());
            guardian.setYaw(yaw);
            guardian.setHeadYaw(yaw);
            guardian.setBodyYaw(yaw);
            guardian.setPitch(0);
        }
        if (age == 50) {
            guardian.setGlowing(false);
            launch(guardian.getPos(), new GuardianAim(guardian.getYaw(), guardian.getPitch()), phase);
        }
    }

    void launch(Vec3d source, GuardianAim aim, int phase) {
        var origin = source.add(aim.offset(0, 2, 2));
        sound(SoundEvents.ENTITY_WITHER_SPAWN, source, 10, 2);
        sound(SoundEvents.ITEM_TOTEM_USE, source, 10, 0);
        sound(SoundEvents.ENTITY_ALLAY_HURT, source, 10, 0);
        full(ParticleTypes.SOUL_FIRE_FLAME, origin, 20, 0, 0.2);
        full(ParticleTypes.EXPLOSION, origin, 5, 0, 3);
        full(ParticleTypes.FLASH, origin, 1, 0, 0);
        full(ParticleTypes.CAMPFIRE_COSY_SMOKE, origin, 10, 0, 0.2);
        cancelOrb();
        orb = new Orb(source, origin, aim, phase);
    }

    void tick(List<ServerPlayerEntity> active, boolean inBattle) {
        flames.tick(active);
        fragments.tick(inBattle);
        if (orb != null && orb.tick(active)) cancelOrb();
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        if (orb == null || !orb.coreAlive() || orb.core != target) return false;
        orb.hit(player, null, null);
        return true;
    }

    void cancelOrb() {
        if (orb == null) return;
        orb.clear();
        orb = null;
    }

    void clear() {
        cancelOrb();
        fragments.clear();
        flames.clear();
    }

    private void full(ParticleEffect type, Vec3d at, int count, double offset, double speed) {
        PlParticles.otherLevels(world, type, at, count, -1, offset, offset, offset, speed);
    }

    private void sound(SoundEvent event, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, event, SoundCategory.RECORDS, volume, pitch);
    }

    private final class Orb {
        private final SlimeEntity core;
        private final WarpedSkillCore target;
        private final List<ItemDisplayEntity> shells = new ArrayList<>(4);
        private final Vec3d forward;
        private final int phase;
        private Vec3d position;
        private int health = HEALTH;
        private int age;
        private boolean coreRemoved;

        Orb(Vec3d source, Vec3d origin, GuardianAim aim, int phase) {
            this.position = origin;
            this.forward = aim.offset(0, 0, 1);
            this.phase = phase;
            for (int index = 0; index < 4; index++) {
                var display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
                display.setPosition(source);
                ((DisplayItem) display).zb$item(new ItemStack(index < 2 ? Items.PEARLESCENT_FROGLIGHT : Items.LIGHT_BLUE_STAINED_GLASS));
                scale(display, index < 2 ? 0 : 2.5f);
                if (index < 2) {
                    ((DisplayTransform) display).zb$glow(index == 0 ? 3706623 : 9486591);
                    display.setGlowing(true);
                }
                spawn.accept(display);
                shells.add(display);
            }
            target = new WarpedSkillCore(world, guns, source, 1, NAME, HEALTH, 2, () -> health,
                    this::hit, spawn, remove);
            core = target.body();
        }

        boolean tick(List<ServerPlayerEntity> active) {
            var at = position;
            if (age >= 15) leaveTrail(at, active);
            if (age > 0 && age <= 30) full(ParticleTypes.SNOWFLAKE, at, 6, 0.3, 0);
            if (age >= 30) full(ParticleTypes.SNOWFLAKE, at, 10, 1, 0);
            if (coreAlive() && age >= 10 && age <= 40 && age % 10 == 0) core.setSize(age / 10 + 1, true);
            ++age;
            if (age % 10 == 0) sound(SoundEvents.ENTITY_ELDER_GUARDIAN_AMBIENT, at, 2, 0);
            position = at.add(forward.multiply(0.2)).add(0, age <= 40 ? 0.03 : 0, 0);
            for (int i = 0; i < shells.size(); i++) {
                var shell = shells.get(i);
                shell.setPosition(at);
                shell.setYaw(MathHelper.wrapDegrees(shell.getYaw() + YAW_PER_TICK[i]));
                float pitch = Math.clamp(shell.getPitch() + PITCH_PER_TICK[i], -90, 90);
                shell.setPitch(Math.abs(pitch) == 90 ? -pitch : pitch);
                // After tick 30 the old scale update cannot run without its first size argument.
                if (age <= 30) scale(shell, (float) (age * (i < 2 ? 0.1 : 0.12)));
            }
            if (coreAlive()) {
                core.setPosition(at.add(forward));
                target.tick(health);
            }
            for (var player : active) {
                if (player.squaredDistanceTo(at) > 4.5 * 4.5) continue;
                full(ParticleTypes.SNOWFLAKE, player.getPos().add(0, 1, 0), 2, 0, 0.1);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
                damage.accept(player, 120);
            }
            boolean blocked = !GunModule.penetrable(world.getBlockState(BlockPos.ofFloored(at)));
            // Wall contact clears the core before the same frame checks for a missing core.
            if (blocked) burst(at.subtract(forward));
            if (blocked || !coreAlive()) burst(at);
            return blocked || !coreAlive() || age >= 150;
        }

        private void leaveTrail(Vec3d at, List<ServerPlayerEntity> active) {
            active.stream().filter(player -> player.squaredDistanceTo(at) <= 100)
                    .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at)))
                    .ifPresent(target -> flames.launch(at, target.getPos()));
            int landing = phase == 2 ? 84 : 88;
            terrain.eclipseTrail(BlockPos.ofFloored(at.subtract(forward.multiply(1.5))).withY(landing),
                    BlockPos.ofFloored(at.add(forward.multiply(1.5))).withY(landing));
        }

        private void hit(ServerPlayerEntity player, CombatStrike strike, EntityHitResult contact) {
            if (!coreAlive()) return;
            health -= target.damage(player, strike, contact, gunPercent.getAsInt());
            target.syncHealth(health);
            sound(SoundEvents.ENTITY_WITHER_HURT, core.getPos(), 3, 2);
            full(HIT_DUST, core.getPos(), 30, 1.5, 0);
            if (health > 0) return;
            if (player != null) {
                var notice = Text.translatable("zb.zombie.killed", player.getDisplayName(), NAME);
                for (var viewer : world.getPlayers()) viewer.sendMessage(notice, false);
                kill.accept(player.getUuid());
            }
            removeCore();
        }

        private boolean coreAlive() { return health > 0 && target.alive(); }

        private void burst(Vec3d at) {
            full(ParticleTypes.FLASH, at, 1, 0, 0);
            full(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
            full(ParticleTypes.SOUL_FIRE_FLAME, at, 100, 0, 0.2);
            full(ParticleTypes.END_ROD, at, 100, 0, 0.2);
            sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 10, 0);
            sound(SoundEvents.ITEM_TOTEM_USE, at, 10, 0);
            fragments.scatterWarped(at, 10, phase);
        }

        private void removeCore() {
            if (coreRemoved) return;
            coreRemoved = true;
            target.discard();
        }

        private void clear() {
            removeCore();
            shells.forEach(remove);
        }
    }

    private static void scale(ItemDisplayEntity display, float width) {
        ((DisplayTransform) display).zb$transform(new AffineTransformation(null, null, new Vector3f(width), null));
    }

}
