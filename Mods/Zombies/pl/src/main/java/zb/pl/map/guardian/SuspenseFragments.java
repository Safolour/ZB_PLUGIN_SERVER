package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** Small-armor-stand ballistics shared by the R30 stepping-stone fragments. */
final class SuspenseFragments {
    private final ServerWorld world;
    private final GuardianTerrain terrain;
    private final List<Fragment> flying = new ArrayList<>();

    SuspenseFragments(ServerWorld world, GuardianTerrain terrain) {
        this.world = world;
        this.terrain = terrain;
    }

    void scatter(Vec3d at, int phase) {
        int number = switch (phase) {
            case 0 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> throw new IllegalArgumentException("Unsupported fragment phase: " + phase);
        };
        scatter(at, number, SuspenseGuardians.hoverFloor(phase) - 2, false);
    }

    void scatterWarped(Vec3d at, int count, int phase) { scatter(at, count, phase == 2 ? 84 : 88, true); }

    private void scatter(Vec3d at, int number, int height, boolean eclipse) {
        var random = world.getRandom();
        for (int i = 0; i < number; i++) {
            flying.add(new Fragment(at, new Vec3d((float) (random.nextBetween(-20, 20) * 0.05), 0.2,
                    (float) (random.nextBetween(-20, 20) * 0.05)), height, eclipse));
        }
    }

    void tick() { tick(true); }

    void tick(boolean landingAllowed) { flying.removeIf(fragment -> fragment.tick(landingAllowed)); }

    void clear() { flying.clear(); }

    private final class Fragment {
        private Vec3d position, velocity;
        private final int landingHeight;
        private final boolean eclipse;
        private int age;

        Fragment(Vec3d position, Vec3d velocity, int landingHeight, boolean eclipse) {
            this.position = position;
            this.velocity = velocity;
            this.landingHeight = landingHeight;
            this.eclipse = eclipse;
        }

        boolean tick(boolean landingAllowed) {
            double halfWidth = 0.0125;
            var bounds = new Box(position.x - halfWidth, position.y, position.z - halfWidth,
                    position.x + halfWidth, position.y + 0.09875, position.z + halfWidth);
            var allowed = Entity.adjustMovementForCollisions(null, velocity, bounds, world, List.of());
            position = position.add(allowed);
            boolean onGround = allowed.y != velocity.y && velocity.y < 0;
            float drag = onGround ? world.getBlockState(BlockPos.ofFloored(position.add(0, -0.1, 0))).getBlock().getSlipperiness() * 0.91f : 0.91f;
            velocity = new Vec3d(allowed.x == velocity.x ? velocity.x * drag : 0,
                    ((allowed.y == velocity.y ? velocity.y : 0) - 0.08) * 0.98f,
                    allowed.z == velocity.z ? velocity.z * drag : 0);
            if (eclipse) PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, position, 2, 2, 0.01);
            else {
                PlParticles.otherLevels(world, ParticleTypes.FLAME, position, 1, 1, 0);
                PlParticles.otherLevels(world, ParticleTypes.SOUL_FIRE_FLAME, position, 1, -1, 0);
            }
            if (landingAllowed && MathHelper.floor(position.y) == landingHeight) {
                var feet = BlockPos.ofFloored(position);
                if (eclipse) terrain.createEclipsePlatform(feet);
                else terrain.createSuspensePlatform(feet);
                return true;
            }
            return ++age >= 50;
        }
    }
}
