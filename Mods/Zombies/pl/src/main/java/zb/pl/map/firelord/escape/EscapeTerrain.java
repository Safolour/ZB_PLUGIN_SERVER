package zb.pl.map.firelord.escape;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import zb.pl.map.firelord.FirelordVisuals;
import zb.pl.player.SkillDamage;
import zb.pl.settings.PlParticles;

/** Terrain obstacles in the core: collapsing floors, slime, lava columns and fans. */
final class EscapeTerrain {
    private static final List<BlockPos> SLIME = List.of(new BlockPos(341, 82, 195), new BlockPos(319, 85, 236), new BlockPos(338, 86, 255));
    static final List<Fan> FANS = List.of(new Fan(329, 88, 191), new Fan(300, 92, 229),
            new Fan(364, 102, 241), new Fan(350, 114, 289));
    private static final DustColorTransitionParticleEffect GREEN = new DustColorTransitionParticleEffect(65297, 818461, 1);
    private static final Text LAVA = Text.translatable("zb.zombie.name.lava");
    private final ServerWorld world;
    private final BlockStateParticleEffect slimeSpark = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.SLIME_BLOCK.getDefaultState());
    private final BlockStateParticleEffect brokenStone = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
    private final FirelordVisuals visuals;
    private final SkillDamage.Sink damage;
    private final Predicate<ServerPlayerEntity> activeParticipant;
    private final List<Floor> floors = new ArrayList<>();
    private final List<Entity> columns = new ArrayList<>();
    private final Set<UUID> lifted = new HashSet<>();
    private int fanFrame, slimeFrame;

    EscapeTerrain(ServerWorld world, FirelordVisuals visuals, SkillDamage.Sink damage,
                  Predicate<ServerPlayerEntity> activeParticipant) {
        this.world = world;
        this.visuals = visuals;
        this.damage = damage;
        this.activeParticipant = activeParticipant;
    }

    void start() {
        for (var raw : EscapeLayout.PL.hazards().floors()) {
            var at = EscapeLayout.block(raw);
            if (world.getBlockState(at).isOf(Blocks.CRACKED_STONE_BRICKS)
                    && world.getBlockState(at.add(1, 0, 1)).isOf(Blocks.CRACKED_STONE_BRICKS)) floors.add(new Floor(at));
        }
        for (var column : EscapeLayout.PL.hazards().lava()) {
            for (var model : List.of("lava", "lava1")) {
                var pose = new AffineTransformation(new Vector3f(0, column.offset(), 0), null, new Vector3f(1, column.height(), 1), null);
                var entity = visuals.model(EscapeLayout.vector(column.model()), Items.DIAMOND,
                        Identifier.of("custom", "firelord/" + model), ItemDisplayContext.NONE, pose.getScale(), false);
                ((zb.pl.mixin.DisplayTransform) entity).zb$transform(pose);
                columns.add(entity);
            }
        }
    }

    void tick(List<ServerPlayerEntity> active) {
        fanFrame = (fanFrame + 1) % 24;
        slimeFrame = (slimeFrame + 1) % 36;
        floors.forEach(floor -> floor.tick(active));
        for (var player : active) {
            if (isActiveAdventurer(player) && player.isOnGround()
                    && world.getBlockState(BlockPos.ofFloored(player.getPos().subtract(0, 0.05, 0))).isOf(Blocks.SLIME_BLOCK)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 20, 7, false, false));
            }
        }
        for (var player : active) {
            if (isActiveAdventurer(player)) tickLavaContact(player);
        }
        // Contact can down a player while the round's active snapshot still contains them.
        for (var player : active) {
            if (isActiveAdventurer(player)) tickLavaLift(player);
        }
        if (!lifted.isEmpty()) {
            for (var player : world.getPlayers()) {
                if (!isActiveAdventurer(player)) releaseLavaLift(player);
            }
        }
        for (var player : active) {
            if (!isActiveAdventurer(player)) continue;
            for (var fan : FANS) {
                if (fan.lifts(player.getY(), player.getBoundingBox())) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 20, 7));
                }
            }
        }
        paintFans();
        for (var at : SLIME) if (world.getBlockState(at).isOf(Blocks.SLIME_BLOCK)) {
            var center = Vec3d.ofBottomCenter(at).add(0, 1.1, 0);
            surfaceParticle(slimeSpark, center, 1, 0.5, 0, 0.5, 0);
            double angle = slimeFrame * (Math.PI / 18);
            var wing = new Vec3d(Math.round(150_000 * Math.cos(angle)) / 100_000.0, 0,
                    Math.round(150_000 * Math.sin(angle)) / 100_000.0);
            surfaceParticle(GREEN, center.add(wing), 1, 0, 0, 0, 0);
            surfaceParticle(GREEN, center.subtract(wing), 1, 0, 0, 0, 0);
        }
    }

    void restoreFloors() {
        for (var position : EscapeLayout.PL.hazards().floors()) restoreFloorBlocks(EscapeLayout.block(position));
    }

    private void restoreFloorBlocks(BlockPos position) {
        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
        for (var cell : BlockPos.iterate(position, position.add(1, 0, 1))) {
            world.setBlockState(cell, Blocks.CRACKED_STONE_BRICKS.getDefaultState(), flags);
        }
        var slab = Blocks.COBBLESTONE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP);
        var wall = Blocks.COBBLESTONE_WALL.getDefaultState();
        world.setBlockState(position.down(), slab, flags);
        world.setBlockState(position.add(1, -1, 1), slab, flags);
        world.setBlockState(position.add(0, -1, 1), wall, flags);
        world.setBlockState(position.add(1, -1, 0), wall, flags);
    }

    void clear() {
        floors.forEach(floor -> { if (floor.age >= 16) restoreFloorBlocks(floor.position); });
        floors.clear();
        columns.forEach(visuals::remove);
        columns.clear();
        for (var player : world.getPlayers()) if (lifted.contains(player.getUuid())) unlift(player);
        lifted.clear();
        fanFrame = slimeFrame = 0;
    }

    private boolean isActiveAdventurer(ServerPlayerEntity player) {
        return player.interactionManager.getGameMode() == GameMode.ADVENTURE && activeParticipant.test(player);
    }

    private void tickLavaContact(ServerPlayerEntity player) {
        var hitbox = player.getBoundingBox();
        for (var column : EscapeLayout.PL.hazards().lava()) {
            if (hitbox.intersects(column.volume())) {
                damage.hit(player, 2, LAVA);
                return;
            }
        }
    }

    private void tickLavaLift(ServerPlayerEntity player) {
        int feetY = MathHelper.floor(player.getY() * 100);
        var hitbox = player.getBoundingBox();
        for (var column : EscapeLayout.PL.hazards().lava()) {
            if (feetY < column.lift()[0] || feetY > column.lift()[1] || !hitbox.intersects(column.volume())) continue;
            lifted.add(player.getUuid());
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 20, 5, false, false));
            player.removeStatusEffect(StatusEffects.SLOW_FALLING);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 20, 5, false, false));
            return;
        }
        releaseLavaLift(player);
    }

    private void releaseLavaLift(ServerPlayerEntity player) {
        if (lifted.contains(player.getUuid()) && unlift(player)) lifted.remove(player.getUuid());
    }

    private static boolean unlift(ServerPlayerEntity player) {
        player.removeStatusEffect(StatusEffects.SLOW_FALLING);
        var levitation = player.getStatusEffect(StatusEffects.LEVITATION);
        if (levitation == null) return true;
        if (levitation.getAmplifier() >= 6) return false;
        player.removeStatusEffect(StatusEffects.LEVITATION);
        return true;
    }

    private void paintFans() {
        var points = EscapeLayout.PL.hazards().fans()[fanFrame];
        for (var fan : FANS) {
            for (int index = 0; index < 4; index++) {
                var at = fan.source().add(EscapeLayout.vector(points[index]));
                surfaceParticle(index < 2 ? ParticleTypes.CLOUD : ParticleTypes.POOF, at, 0, 0, 4, 0, 0.1);
            }
            surfaceParticle(ParticleTypes.END_ROD, fan.source().add(EscapeLayout.vector(points[4])), 1, 0, 0, 0, 0);
        }
    }

    private void surfaceParticle(ParticleEffect effect, Vec3d at, int count, double x, double y, double z, double speed) {
        PlParticles.mapCue(world, effect, at, count, x, y, z, speed);
    }

    record Fan(Vec3d source, Box volume, int minFeetY, int maxFeetY) {
        Fan(int x, int y, int z) {
            this(new Vec3d(x, y, z), new Box(x - 1, y - 1, z - 1, x + 1, y + 2, z + 1), y * 1000 - 50, y * 1000 + 750);
        }

        boolean lifts(double feetY, Box body) {
            int milli = MathHelper.floor(feetY * 1000);
            return milli >= minFeetY && milli <= maxFeetY && volume.intersects(body);
        }
    }

    static Box collapseTrigger(BlockPos position) {
        // The original marker is summoned at the center of the block in X and Z.
        Vec3d start = Vec3d.ofBottomCenter(position.up());
        return new Box(start, start.add(2, 1, 2));
    }

    private final class Floor {
        private final BlockPos position;
        private final Box above;
        private final Vec3d cue;
        private int age;

        Floor(BlockPos position) {
            this.position = position;
            above = collapseTrigger(position);
            cue = Vec3d.ofBottomCenter(position.add(1, 1, 1));
        }

        void tick(List<ServerPlayerEntity> players) {
            if (age > 0) {
                ++age;
                if (age == 16) collapse();
                if (age == 76) restore();
            }
            if (age == 0 && players.stream().anyMatch(player -> isActiveAdventurer(player)
                    && above.intersects(player.getBoundingBox()))) age = 1;
        }

        private void collapse() {
            if (!world.getBlockState(position).isOf(Blocks.CRACKED_STONE_BRICKS)) {
                age = 0;
                return;
            }
            for (var cell : BlockPos.iterate(position.down(), position.add(1, 0, 1))) {
                world.setBlockState(cell, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            }
            surfaceParticle(brokenStone, cue, 100, 0.4, 0.4, 0.4, 0);
            surfaceParticle(ParticleTypes.EXPLOSION, cue, 1, 0, 0, 0, 0);
            visuals.sound(SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, SoundCategory.HOSTILE, cue, 1.5f, 1);
        }

        void restore() {
            restoreFloorBlocks(position);
            surfaceParticle(ParticleTypes.END_ROD, cue, 5, 0, 0, 0, 0.3);
            surfaceParticle(ParticleTypes.FLASH, cue, 1, 0, 0, 0, 0);
            visuals.sound(SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.HOSTILE, cue, 1.5f, 0);
            age = 0;
        }
    }
}
