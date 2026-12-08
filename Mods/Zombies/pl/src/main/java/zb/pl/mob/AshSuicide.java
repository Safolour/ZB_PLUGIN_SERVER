package zb.pl.mob;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.PortalLabRuntime;
import zb.pl.element.ElementalReactions;
import zb.pl.element.FireElement;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.settings.PlPreferences;

/** The ash husk remains on the field until its warning and detonation finish. */
final class AshSuicide {
    private static final String TAG = "zb.pl.ash_suicide_ring";
    private static final List<Vec3d> INK = circle(3, 75);
    private static final List<Vec3d> INNER_INK = circle(2.5, 62);
    private static final Text CAUSE = Text.translatable("zb.zombie.name.nether.ashes.suicidezombie").formatted(Formatting.WHITE);
    private final ServerWorld world;
    private final ElementalReactions elements;
    private final BiConsumer<ServerPlayerEntity, Text> eliminate;
    private final Set<Entity> rings = new HashSet<>();

    AshSuicide(ServerWorld world, ElementalReactions elements, BiConsumer<ServerPlayerEntity, Text> eliminate) {
        this.world = world;
        this.elements = elements;
        this.eliminate = eliminate;
    }

    Fuse newFuse() { return new Fuse(world.getRandom().nextBetween(200, 300)); }

    void arm(MobEntity mob, Fuse fuse, List<ServerPlayerEntity> active) {
        if (fuse.armed()) return;
        Vec3d at = mob.getPos();
        mob.getNavigation().stop();
        mob.setAiDisabled(true);
        mob.setInvulnerable(true);
        mob.setSilent(true);
        mob.setPitch(-70);
        mob.setVelocity(mob.getVelocity().multiply(1, 0, 1));
        mob.setOnGround(true);
        mob.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, -1, 0, false, false));
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 2, 0);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1.5f, 2);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, 2, 0);
        fuse.ring = ring(at);
        for (var player : active) {
            if (player.squaredDistanceTo(at) > 25) continue;
            player.networkHandler.sendPacket(new PlaySoundS2CPacket(SoundEvents.BLOCK_NOTE_BLOCK_PLING, SoundCategory.RECORDS,
                    at.x, at.y, at.z, 2, 1, world.getRandom().nextLong()));
            MatchNotices.resetTitle(player);
            MatchNotices.refreshTitle(player, Text.translatable("zb.zombie.ashes").withColor(0x2f4f4f), 0, 50, 0);
            player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("zb.zombie.suicidezombie.title")));
            player.sendMessage(Text.translatable("zb.zombie.suicidezombie.tellraw"), false);
        }
    }

    boolean tick(MobEntity mob, Fuse fuse, List<ServerPlayerEntity> active, boolean firelordRound) {
        if (!fuse.armed()) {
            if (--fuse.remaining <= 0) arm(mob, fuse, active);
            return false;
        }
        int beat = ++fuse.age;
        Vec3d at = mob.getPos();
        PlParticles.otherLevels(world, ParticleTypes.WHITE_ASH, at.add(0, 3, 0), 20, firelordRound ? 10 : -1, 1, 3, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 1, 0), 2, firelordRound ? 1 : -1, 0.1);
        for (var offset : INK) point(ParticleTypes.SQUID_INK, at.add(offset), 10_000, firelordRound);
        if (!firelordRound && beat % 10 == 5) innerInk(at);
        if (beat < 50) return false;
        detonate(mob, fuse, active, firelordRound);
        return true;
    }

    private void detonate(MobEntity mob, Fuse fuse, List<ServerPlayerEntity> active, boolean firelordRound) {
        clear(fuse);
        Vec3d at = mob.getPos();
        elements.markMobs(at, 3, FireElement.ASHES, mob);
        for (int strike = 0; strike < 2; strike++) {
            var lightning = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.COMMAND);
            if (lightning != null) {
                lightning.setPosition(at);
                world.spawnEntity(lightning);
            }
        }
        point(ParticleTypes.FLASH, at.add(0, 1, 0), 0, firelordRound);
        point(ParticleTypes.GUST_EMITTER_LARGE, at.add(0, 1, 0), 0, firelordRound);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_MULE_DEATH, SoundCategory.RECORDS, 2, 0);
        for (var player : active) {
            if (player.squaredDistanceTo(at) <= 9 && player.interactionManager.getGameMode() == GameMode.ADVENTURE) {
                eliminate.accept(player, CAUSE);
            }
        }
        mob.discard();
    }

    private void point(ParticleEffect particle, Vec3d at, double speed, boolean firelordRound) {
        int fewer = firelordRound && world.getRandom().nextBoolean() ? 1 : -1;
        PlParticles.otherLevels(world, particle, at, 1, fewer, speed);
    }

    private void innerInk(Vec3d at) {
        for (var viewer : world.getPlayers()) {
            if (PortalLabRuntime.particleDetail(viewer, false) == PlPreferences.Detail.ALL) continue;
            for (var point : INNER_INK) {
                var position = at.add(point);
                world.spawnParticles(viewer, ParticleTypes.SQUID_INK, true, false,
                        position.x, position.y, position.z, 0, 0, 0, 0, 100_000);
            }
        }
    }

    private ItemDisplayEntity ring(Vec3d at) {
        var display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
        var stack = new ItemStack(Items.DIAMOND);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "suicide"));
        ((DisplayItem) display).zb$item(stack);
        ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(0, 1.8f, 0),
                null, new Vector3f(5.3f, 3, 5.3f), null));
        display.setPosition(at);
        display.addCommandTag(TAG);
        rings.add(display);
        world.spawnEntity(display);
        return display;
    }

    void clear(Fuse fuse) {
        if (fuse == null || fuse.ring == null) return;
        rings.remove(fuse.ring);
        fuse.ring.discard();
        fuse.ring = null;
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !rings.contains(entity)) entity.discard();
    }

    private static List<Vec3d> circle(double radius, int divisions) {
        var points = new ArrayList<Vec3d>(divisions + 1);
        for (int step = 0; step <= divisions; step++) {
            double angle = 2 * Math.PI * step / divisions;
            double x = Math.round(-radius * Math.sin(angle) * 100) / 100.0;
            double z = Math.round(-radius * Math.cos(angle) * 100) / 100.0;
            points.add(new Vec3d(x, 0.1, z));
        }
        return List.copyOf(points);
    }

    static final class Fuse {
        private int remaining;
        private int age;
        private ItemDisplayEntity ring;

        private Fuse(int remaining) { this.remaining = remaining; }
        boolean armed() { return ring != null; }
    }
}
