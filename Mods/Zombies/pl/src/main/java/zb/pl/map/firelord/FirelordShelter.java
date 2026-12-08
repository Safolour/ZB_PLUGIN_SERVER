package zb.pl.map.firelord;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.FloatingHealth;
import zb.pl.presentation.NameMarker;
import zb.pl.settings.PlParticles;

/** The Ash Apostle's shelter protects players, takes damage and repels nearby enemies. */
final class FirelordShelter {
    private static final int MAX_HEALTH = 200_000;
    private static final double CONTACT_RANGE = 5.4;
    private static final String NAME = "zb.zombie.name.ashesindex.shield";
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final Map<MobEntity, Integer> contactBeats = new HashMap<>();
    private Entity label;
    private FloatingHealth bar;
    private Vec3d center;
    private int health;
    private int phase;

    FirelordShelter(ServerWorld world, FirelordVisuals visuals) {
        this.world = world;
        this.visuals = visuals;
    }

    void start(Vec3d at) {
        clear();
        center = at;
        health = MAX_HEALTH;
        label = NameMarker.create(world, at.add(0, 4, 0), FirelordVisuals.TAG, Text.translatable(NAME), false);
        visuals.add(label);
        bar = FloatingHealth.authoredThresholds(world, label, 100, MAX_HEALTH, -0.45375, 20, 2, FirelordVisuals.TAG, visuals::add);
    }

    boolean protects(Vec3d position) { return near(position, 5); }
    boolean near(Vec3d position, double radius) { return center != null && center.squaredDistanceTo(position) <= radius * radius; }

    boolean intercept(Vec3d position, int tenths) {
        if (!protects(position)) return false;
        hit(tenths);
        return true;
    }

    void hit(int amount) {
        if (center == null || amount <= 0) return;
        health -= amount;
        visuals.sound(SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.HOSTILE, center, 1.5f, 2);
        if (health <= 0) clear();
        else bar.damage(health);
    }

    void tick() {
        if (center == null) return;
        drawPhase();
        tickContact();
        if (bar != null) bar.tick(health);
    }

    private void drawPhase() {
        var timeline = FirelordVisuals.CLIPS.shelter();
        phase = (phase + 1) % timeline.length;
        for (double[] point : timeline[phase]) {
            var at = center.add(FirelordVisuals.vector(point));
            if (point[3] == 1) PlParticles.mapCue(world, ParticleTypes.END_ROD, at, 0, 0, 1, 0, 0.02);
            else PlParticles.otherLevels(world, ParticleTypes.END_ROD, at, 1, visuals.fewerChance(1), 0);
        }
    }

    private void tickContact() {
        double diameter = 2 * CONTACT_RANGE;
        var touching = world.getEntitiesByClass(MobEntity.class, Box.of(center, diameter, diameter, diameter).expand(1e-6),
                mob -> mob.isAlive() && mob.getCommandTags().contains("zb.pl.round_mob") && near(mob.getPos(), CONTACT_RANGE));
        contactBeats.keySet().retainAll(touching);
        for (var mob : touching) {
            Vec3d from = mob.getPos();
            if (contactBeats.merge(mob, 1, Integer::sum) == 20) {
                contactBeats.remove(mob);
                var attribute = EntityAttributes.ATTACK_DAMAGE;
                int attack = mob.getAttributes().hasAttribute(attribute) ? (int) (mob.getAttributeValue(attribute) * 10) : 0;
                hit(attack > 0 ? attack : 10);
                if (center == null) return;
                repel(mob, from, 1);
            }
            // Both displacements use the original position for this mob's contact beat.
            if (near(from, 5.15)) repel(mob, from, 0.3);
        }
    }

    private void repel(MobEntity mob, Vec3d at, double distance) {
        Vec3d toward = center.subtract(at).multiply(1, 0, 1);
        Vec3d offset = FirelordVisuals.aim(toward).forward().multiply(-distance);
        if (!mob.teleport(world, at.x + offset.x, at.y, at.z + offset.z,
                PositionFlag.DELTA, mob.getYaw(), mob.getPitch(), true)) return;
        if (!mob.isGliding()) {
            mob.setVelocity(mob.getVelocity().multiply(1, 0, 1));
            mob.setOnGround(true);
        }
        if (mob instanceof PathAwareEntity pathAware) pathAware.getNavigation().stop();
    }

    void clear() {
        if (label == null) return;
        visuals.remove(label);
        visuals.remove(bar.entity());
        label = null;
        bar = null;
        center = null;
        contactBeats.clear();
        phase = 0;
    }
}
