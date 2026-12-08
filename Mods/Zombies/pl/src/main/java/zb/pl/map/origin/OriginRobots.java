package zb.pl.map.origin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntFunction;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import zb.pl.mob.CreationGear;
import zb.pl.presentation.MatchNotices;
import zb.pl.economy.MatchEconomy;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobHealthView;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.CombatFeedback;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;

/** The two stationary support robots share spawn cadence and differ only in their support pulse. */
final class OriginRobots {
    private static final int WAVE_DELAY = 1500, HEALTH = 5000;
    private enum Role {
        RESTORE("restore", Formatting.GREEN), FALSIFY("falsify", Formatting.BLUE);

        final String id;
        final Text name;
        final Formatting color;

        Role(String id, Formatting color) {
            this.id = id;
            this.color = color;
            name = Text.translatable("zb.zombie.name.creation." + id);
        }
    }

    private final ServerWorld world;
    private final OriginEffects effects;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final CreationGear gear;
    private final ToIntFunction<Vec3d> livingMembers;
    private final Map<Entity, Robot> robots = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private int remaining;
    // P3's wait uses the time since P1's wave, or the start of P1 if no wave appeared.
    private int firstAppearanceAge;
    private boolean returning, spawnedFirst, spawnedFinal;

    OriginRobots(ServerWorld world, OriginEffects effects, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                 ToIntFunction<Vec3d> livingMembers) {
        this.world = world;
        this.effects = effects;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.livingMembers = livingMembers;
        gear = new CreationGear(world);
    }

    void start(boolean returning) {
        this.returning = returning;
        remaining = returning ? returnDelay(firstAppearanceAge) : WAVE_DELAY;
    }

    static int returnDelay(int elapsed) { return (int) Math.max(1, WAVE_DELAY - elapsed * 55L / 100); }
    int alive() { return robots.size(); }
    int kills(UUID id) { return kills.getOrDefault(id, 0); }

    void tick(OriginFighter boss) {
        if (!returning) ++firstAppearanceAge;
        for (Iterator<Robot> it = robots.values().iterator(); it.hasNext();) {
            var robot = it.next();
            if (!robot.body.isAlive()) {
                untrack(robot);
                it.remove();
                continue;
            }
            if (++robot.age % 20 != 0) continue;
            if (robot.role == Role.RESTORE) {
                if (boss.health > 0) boss.heal(boss.maxHealth * 15 / 10_000);
            } else {
                boss.armor.repair(4);
            }
        }
        if (returning ? spawnedFinal : spawnedFirst) return;
        if (remaining > 0 && --remaining > 0) return;
        int members = livingMembers.applyAsInt(boss.body.getPos());
        if (members <= 0) return;
        if (returning) spawnedFinal = true;
        else {
            spawnedFirst = true;
            firstAppearanceAge = 0;
        }
        for (var role : Role.values()) {
            for (int index = 0; index < Math.min(5, members + 2); index++) spawn(role);
        }
        warn(boss);
    }

    private void warn(OriginFighter boss) {
        var title = Text.translatable("zb.zombie.laser");
        var subtitle = Text.translatable("zb.zombie.origin.title.6");
        var chat = Text.translatable("zb.zombie.origin.tellraw.6", Role.RESTORE.name, Role.FALSIFY.name, boss.name);
        for (var viewer : effects.audience()) {
            if (viewer.squaredDistanceTo(boss.body.getPos()) > 80 * 80) continue;
            MatchNotices.refreshTitle(viewer, title, 0, 60, 0);
            MatchNotices.replaceSubtitle(viewer, subtitle);
            viewer.sendMessage(chat, false);
            ArenaSound.personal(viewer, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
    }

    private void spawn(Role role) {
        var points = OriginGeometry.robotPoints()[role.ordinal()];
        var point = points[world.getRandom().nextInt(points.length)];
        var at = new Vec3d(point[0], point[1], point[2]);
        var body = Objects.requireNonNull(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND));
        body.setPosition(at);
        body.setPersistent();
        body.setNoGravity(true);
        body.setAiDisabled(true);
        body.setSilent(true);
        body.setInvulnerable(true);
        body.setCanPickUpLoot(false);
        body.getAttributeInstance(EntityAttributes.BURNING_TIME).setBaseValue(0);
        body.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(0);
        body.addCommandTag("zb.pl.origin_robot");
        body.addCommandTag("zb.pl.debug_clear_mob");
        ActorVisibility.setCombatName(body, role.name);
        gear.equip(body, "origin_robot/" + role.id);
        effects.glow(body, role.color);
        var robot = new Robot(role, body);
        MobHealthView.sync(body, robot.health, HEALTH);
        robots.put(body, robot);
        effects.add(body);
        guns.track(body, (player, gun, hit) -> damage(robot, player, gun, hit),
                robot.health, robot.armor, false, () -> robot.health);
        guns.gunResistance(body, 100);
        effects.sound(SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, at, 1.5f, 2);
    }

    boolean slash(ServerPlayerEntity player, Entity entity) {
        var robot = robots.get(entity);
        if (robot == null) return false;
        damage(robot, player, null, null);
        return true;
    }

    private void damage(Robot robot, ServerPlayerEntity player, CombatStrike gun, EntityHitResult contact) {
        boolean critical = gun != null && gun.isGun() && GunModule.criticalHit(contact);
        boolean instant = powerups.active(Powerup.INSTAKILL) && (gun == null || gun.allowsInstantKill());
        int damage = gun == null ? robot.armor.reduce(60) : gun.healthDamage(robot.armor, 100, critical, 100);
        robot.health -= instant ? robot.health : damage;
        MobHealthView.sync(robot.body, robot.health, HEALTH);
        CombatFeedback.hurt(world, robot.body, player, gun);
        if (gun != null && gun.isGun()) guns.recordCombatHit(player, critical);
        int gold = instant ? 50 : gun == null ? 10 : critical ? gun.criticalGold() : gun.hitGold();
        CombatFeedback.reward(economy, player, powerups.gold(gold), critical, gun);
        if (robot.health <= 0) {
            untrack(robot);
            robots.remove(robot.body);
            if (player != null) kills.merge(player.getUuid(), 1, Integer::sum);
        }
    }

    private void untrack(Robot robot) {
        guns.untrack(robot.body);
        effects.remove(robot.body);
    }

    void pause() {
        robots.values().forEach(this::untrack);
        robots.clear();
    }

    void reset() {
        pause();
        kills.clear();
        remaining = firstAppearanceAge = 0;
        returning = spawnedFirst = spawnedFinal = false;
    }

    private static final class Robot {
        final Role role;
        final ZombieEntity body;
        final CombatArmor armor = new CombatArmor(40);
        int health = HEALTH, age;

        Robot(Role role, ZombieEntity body) {
            this.role = role;
            this.body = body;
        }
    }
}
