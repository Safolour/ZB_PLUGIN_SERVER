package zb.pl.map;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;

/** Copies the authored floor layers at their original ticks and applies the active hazard. */
public final class LabFloor {
    private final ServerWorld world;
    private final ArenaTerrain terrain;
    private final Map<UUID, Integer> hazardTicks = new HashMap<>();
    private final Map<UUID, Integer> mobHazardTicks = new HashMap<>();
    private static final Vec3d AMBIENT_ORIGIN = new Vec3d(300, 92, 150);
    // The source includes the closing sample: 32 directions at 2*pi/31, beginning toward north.
    private static final List<Vec3d> RING = IntStream.rangeClosed(0, 31).mapToObj(index -> {
        double angle = Math.PI * 2 * index / 31;
        return new Vec3d(Math.round(-Math.sin(angle) * 100) / 100.0, 0,
                Math.round(-Math.cos(angle) * 100) / 100.0);
    }).toList();
    private static final Box ARMOR_PLANKS_LOWER = new Box(289, 93, 131, 290, 94, 133);
    private static final Box ARMOR_PLANKS_UPPER = new Box(289, 94, 130, 290, 95, 131);
    private static final double[] MAGMA_CORNERS = {-0.299, 0.299};
    private Phase phase = Phase.IDLE;
    private int timer;
    private long ashesTransitionAt = -1;
    private int ashesFrame;
    private boolean explained;

    public enum Phase {
        IDLE(120, null, 0, 0, 0, 0, 0), CRIMSON(125, ParticleTypes.CRIMSON_SPORE, 30, 0, 4, 5, 5),
        WARPED(140, ParticleTypes.WARPED_SPORE, 30, 1, 6, 7, 2), ASHES(155, ParticleTypes.ASH, 60, 2, 4, 5, 3),
        SPIRIT(170, ParticleTypes.WHITE_ASH, 30, 3, 6, 7, 4);

        final int base;
        final ParticleEffect particle;
        final int ambientCount, caption, before, after, damage;

        Phase(int base, ParticleEffect particle, int ambientCount, int caption, int before, int after, int damage) {
            this.base = base;
            this.particle = particle;
            this.ambientCount = ambientCount;
            this.caption = caption;
            this.before = before;
            this.after = after;
            this.damage = damage;
        }

        Contact contact() { return new Contact(this, damage, this == SPIRIT ? 5 : 0); }
    }

    public record Contact(Phase phase, int damage, int rotation) { }

    public LabFloor(ServerWorld world, ArenaTerrain terrain) {
        this.world = world;
        this.terrain = terrain;
    }

    public void suspend() {
        phase = Phase.IDLE;
        ashesTransitionAt = -1;
        hazardTicks.clear();
        mobHazardTicks.clear();
    }

    public void reset() {
        phase = Phase.IDLE;
        timer = 0;
        ashesTransitionAt = -1;
        explained = false;
        hazardTicks.clear();
        mobHazardTicks.clear();
        terrain.floor(120);
    }

    /** A nonconsecutive entry may not have the previous region's terrain underneath it. */
    public void prepareJump(int number) {
        if (phase == phaseForRound(number) && phase != Phase.IDLE) return;
        if (number == 30) layer(140);
        else if (number <= 20) layer(120);
    }

    private static Phase phaseForRound(int number) {
        return switch (number) {
            case 21, 22, 23, 24, 25 -> Phase.CRIMSON;
            case 26, 27, 28, 29 -> Phase.WARPED;
            case 31, 32, 33, 34, 35 -> Phase.ASHES;
            case 36, 37, 38, 39 -> Phase.SPIRIT;
            default -> Phase.IDLE;
        };
    }

    public void round(int number) {
        var next = phaseForRound(number);
        if (next == phase) return;
        phase = next;
        timer = next == Phase.IDLE || timer >= (next == Phase.ASHES ? 400 : 800) ? 0 : timer;
        explained = false;
        ashesTransitionAt = -1;
        if (number == 31) {
            ashesTransitionAt = world.getTime();
            ashesFrame = 0;
            terrain.authoredFloorFromAdjacentArena(120);
        } else if (next != Phase.IDLE || number <= 20) layer(next.base);
    }

    public void tick(List<ServerPlayerEntity> active, List<LivingEntity> enemies, BiConsumer<ServerPlayerEntity, Contact> contact) {
        if (ashesTransitionAt >= 0) {
            int frame = (int) Math.min(4, (world.getTime() - ashesTransitionAt) / 20);
            if (frame > ashesFrame) {
                ashesFrame = frame;
                if (frame == 4) {
                    layer(155);
                    ashesTransitionAt = -1;
                } else {
                    terrain.authoredFloorFromAdjacentArena(120 + frame * 4);
                }
            }
        }
        if (phase == Phase.IDLE) return;
        timer++;
        if (timer < 790) {
            int jitter = world.getRandom().nextInt(10);
            if (jitter == 0) timer += 2;
            if (jitter == 1) timer -= 2;
        }
        switch (timer) {
            case 800 -> warn();
            case 840 -> ignite();
            case 880 -> {
                layer(phase.base);
                timer = 0;
            }
            default -> { }
        }
        // Soul terrain is dangerous to players even before ignition; its mob buff starts at warning.
        if (phase == Phase.SPIRIT || timer >= 840) tickPlayerContacts(active, contact);
        if (timer >= (phase == Phase.SPIRIT ? 800 : 840)) tickMobContacts(enemies);
        PlParticles.otherLevels(world, phase.particle, AMBIENT_ORIGIN, phase.ambientCount, -1, 15, 5, 20, 0.02);
        if (phase == Phase.SPIRIT) PlParticles.otherLevels(world, ParticleTypes.SOUL, AMBIENT_ORIGIN, 3, -1, 15, 5, 20, 0.02);
    }

    private void tickPlayerContacts(List<ServerPlayerEntity> active, BiConsumer<ServerPlayerEntity, Contact> contact) {
        for (var player : active) {
            if (player.interactionManager.getGameMode() != GameMode.ADVENTURE) continue;
            UUID id = player.getUuid();
            if (hazardTicks.merge(id, 1, Integer::sum) < 10) continue;
            hazardTicks.put(id, 0);
            var feet = player.getBlockPos();
            if (hazard(feet, phase)) contact.accept(player, phase.contact());
            else if (phase == Phase.SPIRIT) {
                // The fallback in the old script has four independent checks, not a return on the first.
                for (int depth = 1; depth <= 2; depth++) {
                    if (world.getBlockState(feet.down(depth)).isOf(Blocks.MAGMA_BLOCK)) contact.accept(player, Phase.CRIMSON.contact());
                }
                for (int depth = 0; depth <= 1; depth++) {
                    if (world.getBlockState(feet.down(depth)).isOf(Blocks.FIRE)) contact.accept(player, Phase.CRIMSON.contact());
                }
            }
        }
    }

    private void tickMobContacts(List<LivingEntity> enemies) {
        mobHazardTicks.keySet().retainAll(enemies.stream().map(LivingEntity::getUuid).collect(Collectors.toSet()));
        for (var enemy : enemies) {
            var id = enemy.getUuid();
            if (mobHazardTicks.merge(id, 1, Integer::sum) < 20) continue;
            mobHazardTicks.put(id, 0);
            var feet = enemy.getBlockPos();
            affectEnemyAt(enemy, feet, phase);
            if (phase == Phase.SPIRIT) affectEnemyAt(enemy, feet, Phase.CRIMSON);
        }
    }

    private void affectEnemyAt(LivingEntity enemy, BlockPos feet, Phase hit) {
        if (world.getBlockState(feet.down()).isOf(fiery(hit) ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SOIL)) affectEnemy(enemy, hit);
        if (world.getBlockState(feet).isOf(fiery(hit) ? Blocks.FIRE : Blocks.SOUL_FIRE)) affectEnemy(enemy, hit);
    }

    public void tickFirelord(List<ServerPlayerEntity> active, boolean coreOpened, boolean escape,
                             BiConsumer<ServerPlayerEntity, Contact> contact) {
        PlParticles.otherLevels(world, ParticleTypes.WHITE_ASH, AMBIENT_ORIGIN, 30, 15, 15, 5, 20, 0.02);
        PlParticles.otherLevels(world, ParticleTypes.SOUL, AMBIENT_ORIGIN, 3, 1, 15, 5, 20, 0.02);
        if (world.getRandom().nextBoolean()) {
            PlParticles.otherLevels(world, ParticleTypes.SOUL, AMBIENT_ORIGIN, -1, 1, 15, 5, 20, 0.02);
        }
        for (var player : active) {
            if (player.interactionManager.getGameMode() != GameMode.ADVENTURE) continue;
            UUID id = player.getUuid();
            int remaining = hazardTicks.getOrDefault(id, 0);
            if (remaining > 1) {
                hazardTicks.put(id, remaining - 1);
                continue;
            }
            hazardTicks.remove(id);
            var feet = player.getBlockPos();
            if (hazard(feet, Phase.SPIRIT)) {
                hazardTicks.put(id, 10);
                contact.accept(player, Phase.SPIRIT.contact());
            } else if (magmaContact(player) || armorShopPlanks(player)) {
                hazardTicks.put(id, 10);
                contact.accept(player, new Contact(Phase.CRIMSON, coreOpened ? 5 : escape ? 20 : 12, 0));
            }
        }
    }

    private boolean magmaContact(ServerPlayerEntity player) {
        for (double x : MAGMA_CORNERS) for (double z : MAGMA_CORNERS) {
            var feet = BlockPos.ofFloored(player.getX() + x, player.getY(), player.getZ() + z);
            for (int height = 0; height <= 2; height++) {
                if (world.getBlockState(feet.down(height)).isOf(Blocks.MAGMA_BLOCK)) return true;
            }
        }
        return false;
    }

    private boolean armorShopPlanks(ServerPlayerEntity player) {
        var box = player.getBoundingBox();
        return (ARMOR_PLANKS_LOWER.intersects(box) || ARMOR_PLANKS_UPPER.intersects(box))
                && world.getBlockState(player.getBlockPos().down()).isOf(Blocks.SPRUCE_PLANKS);
    }

    /** The baseline uses count=0 and a delta vector, not a point on the perimeter. */
    public void contactEffects(LivingEntity actor, Phase hit, boolean finalFloor) {
        var effect = fiery(hit) ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME;
        var at = actor.getPos().add(0, 0.1, 0);
        PlParticles.otherLevels(world, effect, at, 10, finalFloor ? 5 : -1, 0.1);
        for (var direction : RING) {
            PlParticles.otherLevels(world, effect, at, 0, finalFloor && world.getRandom().nextBoolean() ? 0 : -1,
                    direction.x, 0, direction.z, 0.1);
        }
        ArenaSound.at(world, actor.getPos(), SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.AMBIENT, 1, 0);
    }

    private void affectEnemy(LivingEntity enemy, Phase hit) {
        contactEffects(enemy, hit, false);
        enemy.addStatusEffect(new StatusEffectInstance(fiery(hit) ? StatusEffects.STRENGTH : StatusEffects.SPEED,
                100, hit == Phase.ASHES || hit == Phase.SPIRIT ? 1 : 0, false, true));
    }

    public void laser(int pattern) { terrain.authoredFloor(222 + 5 * Math.clamp(pattern, 0, 4)); }
    public void origin() { layer(277); }

    private static boolean fiery(Phase phase) { return phase == Phase.CRIMSON || phase == Phase.ASHES; }

    private boolean feetOnHazard(BlockPos pos, Phase phase) {
        return world.getBlockState(pos.down()).isOf(fiery(phase) ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SOIL)
                || world.getBlockState(pos).isOf(fiery(phase) ? Blocks.FIRE : Blocks.SOUL_FIRE);
    }

    private boolean hazard(BlockPos pos, Phase phase) {
        return feetOnHazard(pos, phase)
                || world.getBlockState(pos.down(2)).isOf(fiery(phase) ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SOIL)
                || world.getBlockState(pos.down()).isOf(fiery(phase) ? Blocks.FIRE : Blocks.SOUL_FIRE);
    }

    private void warn() {
        layer(phase.base + 5);
        world.getPlayers().forEach(player -> player.playSoundToPlayer(SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.AMBIENT, 2, 0));
        if (explained) return;
        explained = true;
        Text message = Text.translatable("zb.area.floor.tellraw.0", blockName(phase.caption), blockName(phase.before), blockName(phase.after));
        for (var player : world.getPlayers()) {
            player.sendMessage(message, false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.AMBIENT, 2, 1);
        }
    }

    private void ignite() {
        layer(phase.base + 10);
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.AMBIENT, 2, 0);
            player.playSoundToPlayer(SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.AMBIENT, 2, 0);
        }
    }

    private static Text blockName(int number) { return Text.translatable("zb.area.floor.tellraw.block." + number); }

    private void layer(int y) { terrain.authoredFloor(y); }
}
