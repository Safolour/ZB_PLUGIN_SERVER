package zb.pl.map.guardian;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.settings.PlParticles;

/** The two movement modes used by the R30 guardians between their skills. */
final class GuardianTravel {
    private static final List<Vec3d> CRIMSON_TARGETS = GuardianTerrain.buildSites(91, false).stream()
            .map(Vec3d::ofBottomCenter).toList();
    private static final List<Vec3d> WARPED_TARGETS = GuardianTerrain.buildSites(87, false).stream()
            .map(Vec3d::ofBottomCenter).toList();
    private final ServerWorld world;
    private final GuardianEntity guardian;
    private final GuardianTerrain terrain;
    private final GuardianPulseVisuals visuals;
    private final Consumer<Boolean> showHealth;
    private final boolean warped;
    private final int phase;
    private Vec3d destination;
    private float heading, lastHeading;
    private boolean swimming;
    private double strafe;

    GuardianTravel(ServerWorld world, GuardianEntity guardian, GuardianTerrain terrain, GuardianPulseVisuals visuals,
                   Consumer<Boolean> showHealth, boolean warped, int phase) {
        this.world = world;
        this.guardian = guardian;
        this.terrain = terrain;
        this.visuals = visuals;
        this.showHealth = showHealth;
        this.warped = warped;
        this.phase = phase;
    }

    void start() {
        var at = guardian.getPos();
        var choices = (warped ? WARPED_TARGETS : CRIMSON_TARGETS).stream()
                .filter(candidate -> candidate.squaredDistanceTo(at) >= 100).toList();
        var random = world.getRandom();
        double side = warped ? switch (random.nextInt(4)) {
            case 0 -> 0.3;
            case 1 -> -0.3;
            default -> 0;
        } : 0;
        start(choices.isEmpty() ? at : choices.get(random.nextInt(choices.size())),
                terrain.platformCount() >= (warped ? 60 : 80), side);
    }

    void start(Vec3d destination, boolean swimming, double strafe) {
        this.destination = destination;
        this.swimming = swimming;
        this.strafe = strafe;
        var at = guardian.getPos();
        lastHeading = guardian.getYaw();
        heading = swimming ? GuardianAim.toward(at, destination).yaw() : lastHeading;
        travelSounds(at);
        visuals.sound(SoundEvents.ENTITY_WARDEN_AGITATED, at, 10, 1);
        swimSound(at);
        visuals.ringOfFire(at);
        if (swimming) terrain.queuePlatformBreak(at, 3);
    }

    boolean tick(int age) {
        if (swimming) return swim();
        return floatTravel(age);
    }

    private boolean swim() {
        var at = guardian.getPos();
        wake(at);
        double range = at.squaredDistanceTo(destination);
        var next = at;
        if (warped && strafe != 0) {
            next = new Vec3d(at.x, travelHeight(phase), at.z);
            heading = GuardianAim.toward(next, destination).yaw();
        }
        var frame = new GuardianAim(heading, 0);
        double forward = !warped || strafe != 0 ? 0.2 : 0.25;
        next = next.add(frame.offset(strafe, 0, forward));
        if (warped && strafe == 0) next = new Vec3d(next.x, travelHeight(phase), next.z);
        if (range > 25) next = next.add(frame.offset(0, 0, 0.2));
        if (range > 3.5 * 3.5) next = next.add(frame.offset(0, 0, 0.1));
        move(next, heading);
        int goalOffset = switch (phase) {
            case 2 -> warped ? 4 : 8;
            case 3 -> warped ? 0 : 4;
            default -> 0;
        };
        boolean arrived = at.add(0, goalOffset, 0).squaredDistanceTo(destination) <= 4;
        if (arrived) {
            terrain.queuePlatformBreak(next, 3);
            finish(next);
        }
        terrain.queuePlatformBreak(at, 2);
        return arrived;
    }

    private boolean floatTravel(int age) {
        var at = guardian.getPos();
        var next = at.add(0, floatStep(age, warped), 0);
        if (age == 25) showHealth.accept(false);
        if (age == 40) next = new Vec3d(destination.x, travelHeight(phase) - 4.5, destination.z);
        boolean finished = age == (warped ? 76 : 75);
        if (finished) next = new Vec3d(next.x, travelHeight(phase), next.z);
        move(next, heading);
        if (age == 20 || age == 60) {
            visuals.ringOfFire(new Vec3d(at.x, travelHeight(phase), at.z));
            swimSound(next);
        }
        if (age == 60) showHealth.accept(true);
        if (age == 65) terrain.queuePlatformBreak(at, 2.5);
        if (finished) finish(next);
        return finished;
    }

    static double floatStep(int age, boolean warped) {
        if (age <= 5 || age >= 15 && age <= 18) return -0.1;
        if (age <= 10) return 0.2;
        if (age >= 19 && age <= 30) return -0.4;
        if (age >= 41 && age <= (warped ? 73 : 71)) return 0.15;
        if (age >= (warped ? 74 : 72) && age <= (warped ? 75 : 73)) return -0.15;
        return 0;
    }

    static double travelHeight(int phase) {
        return switch (phase) {
            case 0, 4 -> 91.5;
            case 2 -> 83.5;
            default -> 87.5;
        };
    }

    private void move(Vec3d at, float yaw) {
        guardian.setPosition(at);
        float visibleYaw = MathHelper.floor(yaw);
        guardian.setYaw(visibleYaw);
        guardian.setPitch(0);
        guardian.setHeadYaw(visibleYaw);
        guardian.setBodyYaw(visibleYaw);
        lastHeading = visibleYaw;
    }

    private void wake(Vec3d at) {
        var behind = new GuardianAim(lastHeading, 0).offset(0, 0, -2);
        for (var plume : List.of(at, at.add(behind))) {
            for (int side : new int[]{90, -90}) {
                var along = new GuardianAim(lastHeading + side, 0).offset(0, 0, 10);
                var x = MathHelper.floor(along.x * 100) * 0.01;
                var z = MathHelper.floor(along.z * 100) * 0.01;
                PlParticles.otherLevels(world, ParticleTypes.FLAME, plume.add(0, 0.7, 0), 0, -1, x, 0, z, 0.02);
            }
        }
    }

    private void finish(Vec3d at) {
        travelSounds(at);
        swimSound(at);
        visuals.ringOfFire(at);
    }

    private void travelSounds(Vec3d at) {
        visuals.sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT, at, 10, 1);
        visuals.sound(SoundEvents.ITEM_BUCKET_FILL_LAVA, at, 10, 1);
    }

    private void swimSound(Vec3d at) { visuals.sound(SoundEvents.ENTITY_FISH_SWIM, at, 2, 0); }
}
