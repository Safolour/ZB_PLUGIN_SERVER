package zb.pl.map.guardian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.GuardianEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zb.pl.map.PortalStage;
import zb.pl.settings.PlParticles;

/** The old receding-lava guardians target high players or dissolve the outgoing platforms. */
final class RecedingGuardians {
    private static final String TEAM = "zombie.suspenseguardian";
    private static final Text SUSPENSE = Text.translatable("zb.zombie.name.suspenseguardian").withColor(0xffbe59);
    private static final Text MELTDOWN = Text.translatable("zb.zombie.name.meltdownguardian").formatted(Formatting.GOLD);
    private static final DustColorTransitionParticleEffect HOVER_TRAIL = new DustColorTransitionParticleEffect(0xff0000, 0x7f7f00, 1.5f);
    private static final DustColorTransitionParticleEffect MELTDOWN_TRAIL = new DustColorTransitionParticleEffect(0xff0000, 0xffff00, 1.5f);
    private static final DustParticleEffect PLAYER_HIT = new DustParticleEffect(0xff0000, 1.5f);
    private static final DustParticleEffect MELT_HIT = new DustParticleEffect(0xff7f00, 1.5f);
    private static final List<Vec3d> SPAWN_POINTS = PortalStage.magmaPoints();
    private final ServerWorld world;
    private final GuardianTerrain terrain;
    private final GuardianPulseVisuals visuals;
    private final ObjIntConsumer<ServerPlayerEntity> damage;
    private final Consumer<Entity> spawn, remove;
    private final List<Agent> hovering = new ArrayList<>(), melting = new ArrayList<>();
    private int hoverHeight;

    RecedingGuardians(ServerWorld world, GuardianTerrain terrain, GuardianPulseVisuals visuals,
                      ObjIntConsumer<ServerPlayerEntity> damage, Consumer<Entity> spawn, Consumer<Entity> remove) {
        this.world = world;
        this.terrain = terrain;
        this.visuals = visuals;
        this.damage = damage;
        this.spawn = spawn;
        this.remove = remove;
    }

    void summonHovering(int stage) {
        hoverHeight = stage == 0 ? 93 : 89;
        for (int offset : stage == 0 ? new int[]{3, 4, 5, 6, 7, 8, 9} : new int[]{-2, -1, 1, 2, 3, 4, 5}) {
            summon(offset, false);
        }
    }

    void summonMeltdown(int stage) {
        for (int offset : stage == 0 ? new int[]{2, 3, 4} : new int[]{-2, -1, 0}) summon(offset, true);
        for (var player : world.getPlayers()) {
            player.sendMessage(Text.translatable("zb.zombie.guardian.meltdown.tellraw.0"), false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 10, 1);
        }
    }

    void hoverHeight(int height) { hoverHeight = height; }

    int alive() { return hovering.size() + melting.size(); }

    private void summon(int height, boolean meltdown) {
        var random = world.getRandom();
        spawn(SPAWN_POINTS.get(random.nextInt(SPAWN_POINTS.size())).add(0, height, 0), meltdown, random.nextBoolean() ? 0.05 : -0.05);
    }

    void spawn(Vec3d at, boolean meltdown, double side) {
        var type = meltdown ? EntityType.ELDER_GUARDIAN : EntityType.GUARDIAN;
        var body = Objects.requireNonNull(type.create(world, SpawnReason.COMMAND));
        body.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        body.setAiDisabled(true);
        body.setInvulnerable(true);
        body.setSilent(true);
        body.setNoGravity(true);
        body.setPersistent();
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        body.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        ActorVisibility.setCombatName(body, meltdown ? MELTDOWN : SUSPENSE);
        var board = world.getScoreboard();
        var team = board.getTeam(TEAM);
        if (team == null) team = board.addTeam(TEAM);
        board.addScoreHolderToTeam(body.getNameForScoreboard(), team);
        if (meltdown) {
            body.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(0.5);
            visuals.sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT, at, 1, 1);
        } else {
            var above = at.add(0, 1, 0);
            visuals.particle(ParticleTypes.FLASH, above, 1, 0, 0);
            visuals.particle(ParticleTypes.EXPLOSION, above, 1, 0, 0);
            visuals.particle(ParticleTypes.END_ROD, above, 10, 0, 0.1);
            visuals.sound(SoundEvents.ENTITY_GUARDIAN_AMBIENT_LAND, at, 1, 1);
        }
        spawn.accept(body);
        (meltdown ? melting : hovering).add(new Agent(body, at, side));
    }

    void tick(List<ServerPlayerEntity> active, List<BlockPos> outgoing) {
        var high = active.stream().filter(player -> MathHelper.floor(player.getY()) >= hoverHeight).toList();
        for (var guard : hovering) {
            var target = high.stream().min(Comparator.comparingDouble(player -> player.squaredDistanceTo(guard.position))).orElse(null);
            guard.tick(target == null ? null : target.getPos(), false, active, outgoing);
        }
        for (var guard : melting) {
            var target = outgoing.stream().filter(terrain::hasPlatform).map(Vec3d::ofBottomCenter)
                    .min(Comparator.comparingDouble(guard.position::squaredDistanceTo)).orElse(null);
            guard.tick(target, true, active, outgoing);
        }
    }

    void finishMeltdown() { clear(melting, true); }

    void clear(boolean effects) {
        clear(melting, effects);
        clear(hovering, effects);
    }

    private void clear(List<Agent> group, boolean effects) {
        for (var agent : group) {
            var at = agent.body.getPos();
            if (effects) {
                visuals.particle(ParticleTypes.FLASH, at.add(0, 1, 0), 1, 0, 0);
                visuals.particle(ParticleTypes.END_ROD, at.add(0, 1, 0), 10, 0, 0.1);
                visuals.sound(SoundEvents.ITEM_TRIDENT_RETURN, at, 1, 1);
            }
            var team = agent.body.getScoreboardTeam();
            if (team != null) world.getScoreboard().removeScoreHolderFromTeam(agent.body.getNameForScoreboard(), team);
            remove.accept(agent.body);
        }
        group.clear();
    }

    private final class Agent {
        private final GuardianEntity body;
        private final double side;
        private Vec3d position;
        private GuardianAim aim = new GuardianAim(0, 0);
        private int charge;

        Agent(GuardianEntity body, Vec3d position, double side) {
            this.body = body;
            this.position = position;
            this.side = side;
        }

        void tick(Vec3d target, boolean meltdown, List<ServerPlayerEntity> active, List<BlockPos> outgoing) {
            var at = position;
            var facing = aim;
            visuals.particle(meltdown ? MELTDOWN_TRAIL : HOVER_TRAIL, at.add(facing.offset(0, 0.3, meltdown ? -1 : -0.5)), 1, 0.5, 0);
            if (++charge % 10 == 0) visuals.sound(meltdown ? SoundEvents.ENTITY_ELDER_GUARDIAN_AMBIENT
                    : SoundEvents.BLOCK_AMETHYST_BLOCK_STEP, at, 1, meltdown ? 2 : 1);
            if (target == null) {
                if (charge >= 10) charge = 0;
                return;
            }
            double range = at.squaredDistanceTo(target);
            if (charge % 3 == 0 && range > 144) {
                position = at.add(new GuardianAim(facing.yaw(), 0).offset(side, 0, 0.2));
                aim = GuardianAim.toward(position, target);
            }
            if (charge > 10 && range > 225) {
                charge = 0;
                aim = GuardianAim.toward(at, target);
                position = at.add(new GuardianAim(facing.yaw(), 0).offset(0, 0, 0.3));
                orientBody();
            } else if (charge > (meltdown ? 50 : 40)) {
                charge = 0;
                aim = GuardianAim.toward(at, target);
                orientBody();
                beam(at, facing, target, meltdown, active, outgoing);
            }
            body.setPosition(position);
        }

        private void orientBody() {
            float yaw = MathHelper.floor(aim.yaw());
            body.setYaw(yaw);
            body.setHeadYaw(yaw);
            body.setBodyYaw(yaw);
            body.setPitch(MathHelper.floor(aim.pitch()));
        }
    }

    private void beam(Vec3d at, GuardianAim before, Vec3d target, boolean meltdown, List<ServerPlayerEntity> active, List<BlockPos> outgoing) {
        var muzzle = at.add(before.offset(0, 0.3, 1));
        visuals.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 1.5f, 2);
        visuals.particle(ParticleTypes.FLASH, muzzle, 1, 0, 0);
        visuals.particle(ParticleTypes.EXPLOSION, muzzle, 1, 0, 0);
        visuals.particle(ParticleTypes.FLAME, muzzle, 5, 0, 0.1);
        visuals.particle(ParticleTypes.END_ROD, muzzle, 5, 0, 0.1);
        var aim = GuardianAim.toward(at.add(0, -1, 0), target);
        var trail = meltdown ? ParticleTypes.WAX_ON : ParticleTypes.WAX_OFF;
        var quarter = aim.offset(0, 0, 0.25);
        var step = aim.offset(0, 0, 0.5);
        var point = at.add(0, 0.5, 0);
        for (int i = 0; i <= 30; i++, point = point.add(step)) {
            PlParticles.otherLevels(world, trail, point, 1, 1, 0);
            visuals.particle(trail, point.add(quarter), 1, 0, 0);
            if (meltdown) melt(point, outgoing);
            else if (strike(point, active)) break;
        }
    }

    private void melt(Vec3d point, List<BlockPos> outgoing) {
        for (var platform : outgoing) {
            if (!terrain.hasPlatform(platform)) continue;
            var at = Vec3d.ofBottomCenter(platform);
            if (!withinTwo(point, at)) continue;
            hitEffects(at, true);
            terrain.meltPlatform(platform);
        }
    }

    private boolean strike(Vec3d point, List<ServerPlayerEntity> active) {
        boolean hit = false;
        for (var player : active) {
            if (player.squaredDistanceTo(point) > 4) continue;
            hitEffects(player.getPos(), false);
            damage.accept(player, 100);
            hit = true;
        }
        return hit;
    }

    private static boolean withinTwo(Vec3d point, Vec3d position) {
        return point.squaredDistanceTo(position) <= 4 && position.x > point.x - 2 && position.y > point.y - 2 && position.z > point.z - 2;
    }

    private void hitEffects(Vec3d at, boolean melting) {
        var above = at.add(0, 1, 0);
        for (int i = 0; i < 2; i++) visuals.sound(SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, at, 1, 0);
        visuals.particle(ParticleTypes.FLAME, above, 10, 0, 0.1);
        visuals.particle(ParticleTypes.EXPLOSION, above, 1, 0, 0);
        visuals.particle(ParticleTypes.FLASH, above, 1, 0, 0);
        visuals.particle(melting ? MELT_HIT : PLAYER_HIT, above, melting ? 10 : 20, 0.5, 0);
    }
}
