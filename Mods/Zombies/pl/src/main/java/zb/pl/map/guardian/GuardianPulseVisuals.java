package zb.pl.map.guardian;

import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.mixin.DisplayTransform;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;

/** Shared display geometry and windup for the two R30 ring attacks. */
final class GuardianPulseVisuals {
    private static final double[][] WINDUP = {
            {0.0, -2.5}, {-0.5, -2.45}, {-0.99, -2.3}, {-1.43, -2.05},
            {-1.81, -1.72}, {-2.12, -1.32}, {-2.34, -0.87}, {-2.47, -0.38},
            {-2.5, 0.13}, {-2.42, 0.63}, {-2.24, 1.1}, {-1.98, 1.53},
            {-1.63, 1.9}, {-1.21, 2.19}, {-0.75, 2.39}, {-0.25, 2.49},
            {0.25, 2.49}, {0.75, 2.39}, {1.21, 2.19}, {1.63, 1.9},
            {1.98, 1.53}, {2.24, 1.1}, {2.42, 0.63}, {2.5, 0.13},
            {2.47, -0.38}, {2.34, -0.87}, {2.12, -1.32}, {1.81, -1.72},
            {1.43, -2.05}, {0.99, -2.3}, {0.5, -2.45}, {0.0, -2.5}
    };

    private final ServerWorld world;
    private final Consumer<Entity> spawn;

    GuardianPulseVisuals(ServerWorld world, Consumer<Entity> spawn) {
        this.world = world;
        this.spawn = spawn;
    }

    static void glow(Entity guardian, String teamName, Formatting color) {
        var board = guardian.getWorld().getScoreboard();
        var team = board.getTeam(teamName);
        if (team == null) team = board.addTeam(teamName);
        team.setColor(color);
        board.addScoreHolderToTeam(guardian.getNameForScoreboard(), team);
        guardian.setGlowing(true);
    }

    void warn(GuardianEntity guardian, String teamName, Formatting color, String key) {
        glow(guardian, teamName, color);
        sound(SoundEvents.ENTITY_BLAZE_DEATH, guardian.getPos(), 10, 0);
        ringOfFire(guardian.getPos());
        for (var player : world.getPlayers()) {
            player.sendMessage(Text.translatable(key + "tellraw.0"), false);
            MatchNotices.title(player, Text.translatable("zb.zombie.guardian.title.fire"),
                    Text.translatable(key + "title.0"), 0, 30, 0);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void ringOfFire(Vec3d position) {
        var at = position.add(0, 0.7, 0);
        for (double speed : new double[]{0.2, 0.15}) {
            for (var point : WINDUP) PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 0, -1, point[0], 0, point[1], speed);
        }
    }

    void burst(Vec3d at, ParticleEffect flame) {
        particle(ParticleTypes.FLASH, at, 1, 0, 0);
        particle(ParticleTypes.EXPLOSION, at, 5, 0, 5);
        particle(ParticleTypes.END_ROD, at, 100, 0, 0.5);
        particle(ParticleTypes.LARGE_SMOKE, at, 100, 0, 0.5);
        particle(flame, at, 100, 0, 0.5);
        sound(SoundEvents.ITEM_TOTEM_USE, at, 3, 1.4f);
    }

    ItemDisplayEntity ring(Vec3d at, Identifier model) {
        var display = Objects.requireNonNull(EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND));
        display.setPosition(at);
        var stack = new ItemStack(Items.STONE);
        stack.set(DataComponentTypes.ITEM_MODEL, model);
        ((DisplayItem) display).zb$item(stack);
        ((DisplayTransform) display).zb$transform(new AffineTransformation(null, null, new Vector3f(), null));
        spawn.accept(display);
        return display;
    }

    static void scale(ItemDisplayEntity display, float radius) {
        ((DisplayTransform) display).zb$transform(new AffineTransformation(new Vector3f(-radius / 2, 3.3f, -radius / 2),
                null, new Vector3f(radius, 5, radius), null));
    }

    static void untrack(Entity guardian) {
        var team = guardian.getScoreboardTeam();
        if (team != null && (team.getName().equals("zombie.crimsonguardian") || team.getName().equals("zombie.warpedguardian"))) {
            guardian.getWorld().getScoreboard().removeScoreHolderFromTeam(guardian.getNameForScoreboard(), team);
        }
    }

    void particle(ParticleEffect kind, Vec3d at, int number, double spread, double speed) {
        PlParticles.otherLevels(world, kind, at, number, -1, spread, spread, spread, speed);
    }

    void sound(SoundEvent kind, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, kind, SoundCategory.RECORDS, volume, pitch);
    }
}
