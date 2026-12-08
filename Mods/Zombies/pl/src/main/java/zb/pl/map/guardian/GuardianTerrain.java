package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import zb.pl.map.ArenaTerrain;
import zb.pl.player.PlayerMotion;
import zb.pl.settings.PlParticles;

/** R30 arena sections, sea levels and safe platforms. */
final class GuardianTerrain {
    private static final BlockPos LAKE = new BlockPos(283, 80, 128);
    private static final Vec3i LAKE_SIZE = new Vec3i(35, 10, 48);
    private static final BlockPos PORTAL_OBSERVER = new BlockPos(310, 92, 129);
    private static final List<BlockPos> PLATFORM_SITES = buildSites(91, false);

    private final ServerWorld world;
    private final ArenaTerrain map;
    private final Set<BlockPos> platformBlocks = new LinkedHashSet<>();
    private final Set<BlockPos> temporaryBlocks = new LinkedHashSet<>();
    private final Set<BlockPos> pendingBreaks = new LinkedHashSet<>();
    private List<BlockPos> platforms = List.of();

    GuardianTerrain(ServerWorld world, ArenaTerrain map) {
        this.world = world;
        this.map = map;
    }

    void restoreLake() {
        map.copy(LAKE.withY(185), LAKE_SIZE, LAKE);
    }

    void prepare() {
        restoreLake();
        map.floor(140);
        var observer = world.getBlockState(PORTAL_OBSERVER);
        if (observer.isOf(Blocks.OBSERVER)) {
            // A floor clone replaces the observer over a temporary barrier, so its placement can reset its power.
            observer.onBlockAdded(world, PORTAL_OBSERVER, Blocks.BARRIER.getDefaultState(), false);
        }
    }

    void reveal() {
        map.copy(LAKE.withY(202), LAKE_SIZE, LAKE);
        map.floor(217);
    }

    BlockPos openingPlatforms() {
        var sites = sampleSites(5);
        platforms = List.copyOf(sites.subList(1, sites.size()));
        drawPlatforms();
        return sites.getFirst();
    }

    void outlineOpeningPlatforms() {
        for (var platform : platforms) {
            var center = Vec3d.ofBottomCenter(platform).add(0, 0.1, 0);
            for (double edge : new double[]{2.5, -2.5}) {
                for (int point = 0; point < 17; point++) openingParticle(center.add((25 - point * 3) / 10.0, 0, edge));
            }
            for (double edge : new double[]{2.5, -2.5}) {
                for (int point = 0; point < 17; point++) openingParticle(center.add(edge, 0, (25 - point * 3) / 10.0));
            }
        }
    }

    private void openingParticle(Vec3d at) {
        PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 0, -1, 0, 1, 0, 1);
    }

    void flood() {
        map.floor(212);
        drawPlatforms();
    }

    BlockPos randomSite() { return PLATFORM_SITES.get(world.getRandom().nextInt(PLATFORM_SITES.size())); }

    List<BlockPos> sampleSites(int count) {
        var available = new ArrayList<>(PLATFORM_SITES);
        var selected = new ArrayList<BlockPos>(count);
        for (int index = 0; index < count; index++) {
            selected.add(available.remove(world.getRandom().nextInt(available.size())));
        }
        return selected;
    }

    List<BlockPos> buildFallingPlatforms(int height, boolean shifted, int playerLimit, boolean distinctExtra,
                                         List<ServerPlayerEntity> active) {
        var random = world.getRandom();
        var players = new ArrayList<>(active);
        var tagged = new LinkedHashSet<BlockPos>();
        for (int i = 0; i < playerLimit && !players.isEmpty(); i++) {
            var at = players.remove(random.nextInt(players.size())).getPos();
            platformBlocks.stream().filter(block -> {
                var point = Vec3d.ofBottomCenter(block);
                return point.squaredDistanceTo(at) <= 16 && point.x > at.x - 4 && point.y > at.y - 4 && point.z > at.z - 4;
            }).max(Comparator.comparingDouble(block -> Vec3d.ofBottomCenter(block).squaredDistanceTo(at))).ifPresent(tagged::add);
        }
        var candidates = new ArrayList<>(buildSites(height, shifted));
        var chosen = new LinkedHashSet<BlockPos>();
        for (var pad : tagged) chosen.add(nearestSite(candidates, Vec3d.ofBottomCenter(pad)));
        if (distinctExtra) candidates.removeAll(chosen);
        chosen.add(candidates.get(random.nextInt(candidates.size())));
        chosen.forEach(this::drawPlatform);
        return List.copyOf(chosen);
    }

    Vec3d randomPlatformBlock() {
        if (platformBlocks.isEmpty()) return null;
        return platformBlocks.stream().skip(world.getRandom().nextInt(platformBlocks.size()))
                .map(Vec3d::ofBottomCenter).findFirst().orElseThrow();
    }

    int platformCount() { return platformBlocks.size(); }

    List<BlockPos> platformSnapshot() { return List.copyOf(platformBlocks); }

    List<BlockPos> selectRisingPlatforms(int height, boolean shifted, int draws, List<ServerPlayerEntity> active) {
        var feet = active.stream().filter(player -> player.getWorld() == world).map(ServerPlayerEntity::getPos).toList();
        return chooseSites(buildSites(height, shifted), feet, draws, world.getRandom()::nextInt);
    }

    static List<BlockPos> chooseSites(List<BlockPos> sites, List<Vec3d> feet, int draws, IntUnaryOperator random) {
        var available = new ArrayList<>(sites);
        for (int i = 0; i < Math.min(4, feet.size()); i++) available.remove(nearestSite(available, feet.get(i)));
        var selected = new LinkedHashSet<BlockPos>();
        // Each player draw can tag the same candidate. Only remove those candidates before the extra random site.
        if (!feet.isEmpty()) {
            for (int i = 0; i < draws; i++) selected.add(nearestSite(available, feet.get(random.applyAsInt(feet.size()))));
        }
        available.removeAll(selected);
        selected.add(available.get(random.applyAsInt(available.size())));
        return List.copyOf(selected);
    }

    private static BlockPos nearestSite(List<BlockPos> candidates, Vec3d feet) {
        return candidates.stream().min(Comparator.comparingDouble(site -> Vec3d.ofBottomCenter(site).squaredDistanceTo(feet)))
                .orElseThrow();
    }

    void buildRisingLayer(List<BlockPos> sites, int offset) {
        sites.forEach(site -> drawPlatform(site.up(offset)));
    }

    void liftRisingRiders(List<BlockPos> sites, int offset, List<ServerPlayerEntity> active) {
        for (var player : active) {
            if (player.getWorld() == world && nearRisingLayer(player.getBlockPos().down(offset), sites, offset)) {
                PlayerMotion.stepUp(player);
            }
        }
    }

    static boolean nearRisingLayer(BlockPos alignedFeet, List<BlockPos> sites, int topOffset) {
        for (BlockPos site : sites) {
            int x = alignedFeet.getX();
            int y = alignedFeet.getY();
            int z = alignedFeet.getZ();
            int dx = Math.clamp(x, site.getX() - 2, site.getX() + 2) - x;
            int dy = Math.clamp(y, site.getY(), site.getY() + topOffset) - y;
            int dz = Math.clamp(z, site.getZ() - 2, site.getZ() + 2) - z;
            // The old point marker selector excluded the lower faces of its search box, even at distance exactly one.
            if (dx >= 0 && dy >= 0 && dz >= 0 && dx + dy + dz <= 1) return true;
        }
        return false;
    }

    void finishRise(List<BlockPos> previous, List<BlockPos> sites) {
        previous.forEach(this::submergePlatformBlock);
        for (var site : sites) {
            BlockPos.iterate(site.add(-2, 0, -2), site.add(2, 1, 2)).forEach(this::submergePlatformBlock);
        }
        platforms(sites.stream().map(site -> site.up(2)).toList());
    }

    private void submergePlatformBlock(BlockPos pos) {
        if (!platformBlocks.remove(pos)) return;
        temporaryBlocks.remove(pos);
        world.setBlockState(pos, Blocks.LAVA.getDefaultState(), Block.NOTIFY_ALL);
    }

    private void platformAppears(BlockPos feet) {
        var origin = Vec3d.ofBottomCenter(feet);
        PlParticles.otherLevels(world, ParticleTypes.FLASH, origin, 1, -1, 0);
        world.playSound(null, origin.x, origin.y, origin.z, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.RECORDS, 2, 1);
        world.playSound(null, origin.x, origin.y, origin.z, SoundEvents.BLOCK_BELL_USE, SoundCategory.RECORDS, 2, 1);
        for (int point = 0; point <= 20; point++) {
            double angle = Math.PI * point / 10;
            double dx = Math.round(-100 * Math.sin(angle)) / 100.0;
            double dz = Math.round(-100 * Math.cos(angle)) / 100.0;
            PlParticles.otherLevels(world, ParticleTypes.END_ROD, origin.add(0, 0.1, 0), 0, -1, dx, 0, dz, 0.15);
        }
    }

    void createSuspensePlatform(BlockPos feet) {
        platformAppears(feet);
        var cross = crossAt(feet.down());
        var placed = replaceCross(cross, Blocks.PRISMARINE, Blocks.NETHERRACK);
        for (var pos : cross) {
            var nearest = platformBlocks.stream().filter(block -> block.getSquaredDistance(pos) <= 1)
                    .min(Comparator.comparingDouble(block -> block.getSquaredDistance(pos))).orElse(null);
            if (nearest != null) breakPlatformBlock(nearest, 1.5f);
        }
        platformBlocks.addAll(placed);
        temporaryBlocks.addAll(placed);
    }

    void createEclipsePlatform(BlockPos feet) {
        platformAppears(feet);
        var cross = crossAt(feet.down());
        var placed = replaceCross(cross, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.AMETHYST_BLOCK);
        cross.forEach(pos -> breakNearest(pos, 1.5f));
        platformBlocks.addAll(placed);
        temporaryBlocks.addAll(placed);
    }

    void eclipseTrail(BlockPos rear, BlockPos front) {
        var placed = replaceCross(crossAt(rear.down()), Blocks.OBSIDIAN, Blocks.OBSIDIAN);
        platformBlocks.addAll(placed);
        temporaryBlocks.addAll(placed);
        crossAt(front.down()).forEach(pos -> breakNearest(pos, 0.5f));
    }

    private List<BlockPos> replaceCross(List<BlockPos> cross, Block center, Block arm) {
        var placed = new ArrayList<BlockPos>(cross.size());
        for (int index = 0; index < cross.size(); index++) {
            var pos = cross.get(index);
            if (!world.getBlockState(pos).isOf(Blocks.LAVA)) continue;
            world.setBlockState(pos, (index == 0 ? center : arm).getDefaultState(), Block.NOTIFY_ALL);
            placed.add(pos);
        }
        return placed;
    }

    private static List<BlockPos> crossAt(BlockPos center) {
        return List.of(center, center.east(), center.west(), center.south(), center.north());
    }

    private void breakNearest(BlockPos pos, float volume) {
        var nearest = platformBlocks.stream().filter(block -> block.getX() >= pos.getX() && block.getY() >= pos.getY()
                && block.getZ() >= pos.getZ() && block.getSquaredDistance(pos) <= 1)
                .min(Comparator.comparingDouble(block -> block.getSquaredDistance(pos))).orElse(null);
        if (nearest != null) breakPlatformBlock(nearest, volume);
    }

    void retireTemporaryPlatforms() {
        for (var pos : temporaryBlocks) {
            var state = world.getBlockState(pos);
            if (state.isOf(Blocks.PRISMARINE) || state.isOf(Blocks.NETHERRACK)
                    || state.isOf(Blocks.STRIPPED_PALE_OAK_LOG) || state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.OBSIDIAN)) {
                world.setBlockState(pos, Blocks.LAVA.getDefaultState(), Block.NOTIFY_ALL);
            }
            platformBlocks.remove(pos);
        }
        temporaryBlocks.clear();
    }

    void queuePlatformBreak(Vec3d at, double radius) {
        double radiusSquared = radius * radius;
        for (var pos : platformBlocks) {
            var marker = Vec3d.ofBottomCenter(pos);
            if (marker.squaredDistanceTo(at) <= radiusSquared && marker.x > at.x - radius
                    && marker.y > at.y - radius && marker.z > at.z - radius) pendingBreaks.add(pos);
        }
    }

    void settlePlatformBreaks() {
        for (var pos : pendingBreaks) if (platformBlocks.contains(pos)) breakPlatformBlock(pos, 1.5f);
        pendingBreaks.clear();
    }

    boolean hasPlatform(BlockPos pos) { return platformBlocks.contains(pos); }

    void meltPlatform(BlockPos pos) { breakPlatformBlock(pos, 1.5f, Blocks.AIR); }

    private void breakPlatformBlock(BlockPos pos, float volume) { breakPlatformBlock(pos, volume, Blocks.LAVA); }

    private void breakPlatformBlock(BlockPos pos, float volume, Block replacement) {
        var at = Vec3d.ofCenter(pos);
        world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 0, 0, 0, 0, 1);
        var debris = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
        PlParticles.otherLevels(world, debris, at, 64, -1, 0.5, 0.5, 0.5, 0);
        world.playSound(null, at.x, pos.getY(), at.z, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR,
                SoundCategory.RECORDS, volume, 1);
        world.setBlockState(pos, replacement.getDefaultState(), Block.NOTIFY_ALL);
        platformBlocks.remove(pos);
        temporaryBlocks.remove(pos);
    }

    void replaceLavaSlice(int minX, int maxX, int height, int level, boolean replaceAir) {
        var replacement = level < 0 ? Blocks.AIR.getDefaultState() : Blocks.LAVA.getDefaultState().with(FluidBlock.LEVEL, level);
        for (BlockPos pos : BlockPos.iterate(minX, height, 130, maxX, height, 172)) {
            var state = world.getBlockState(pos);
            if (replaceAir ? state.isAir() : state.isOf(Blocks.LAVA)) {
                world.setBlockState(pos, replacement, Block.NOTIFY_LISTENERS);
            }
        }
    }

    List<BlockPos> platforms() { return platforms; }
    void platforms(List<BlockPos> value) { platforms = List.copyOf(value); }


    void stop() {
        retireTemporaryPlatforms();
        platformBlocks.clear();
        pendingBreaks.clear();
        platforms = List.of();
    }

    private void drawPlatforms() { platforms.forEach(this::drawPlatform); }

    private void drawPlatform(BlockPos center) {
        for (int offsetX = -2; offsetX <= 2; offsetX++) {
            for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                Block block;
                int edge = Math.max(Math.abs(offsetX), Math.abs(offsetZ));
                if (edge == 0) block = Blocks.PEARLESCENT_FROGLIGHT;
                else if (edge == 1) block = Blocks.POLISHED_TUFF;
                else if (offsetX == 0 || offsetZ == 0) block = Blocks.TUFF_BRICKS;
                else block = Blocks.TUFF;
                var position = center.add(offsetX, 0, offsetZ);
                world.setBlockState(position, block.getDefaultState(), Block.NOTIFY_ALL);
                platformBlocks.add(position);
            }
        }
    }

    static List<BlockPos> buildSites(int height, boolean shifted) {
        var sites = new ArrayList<BlockPos>(25);
        int row = 0;
        for (int z : new int[]{166, 162, 159, 155, 152, 148, 145, 141, 138, 134}) {
            boolean wide = (row++ % 2 == 0) != shifted;
            for (int x = wide ? 292 : 296; x <= (wide ? 308 : 304); x += 8) sites.add(new BlockPos(x, height, z));
        }
        return List.copyOf(sites);
    }
}
