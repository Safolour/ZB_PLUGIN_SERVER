package zb.pl.mob;

import zb.pl.mob.WaveMobNavigation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.ObjIntConsumer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import zb.pl.map.PortalStage;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.element.ElementalReactions;
import zb.pl.window.ArenaWindows;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import zb.pl.presentation.FloatingHealth;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;
import zb.pl.player.MapHazardDamage;

/** Nether enemies and their roles in the Java round loop. */
final class NetherCombat {
    private static final String TAG = "zb.pl.nether";
    private static final String BAR = "zb.pl.nether_health";
    private final ServerWorld world;
    private final ArenaWindows windows;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final IntSupplier firepowerPercent;
    private final NetherProjectiles projectiles;
    private final NetherFlames flames;
    private final WarpedTeleporter teleporter;
    private final NetherRangedAttacks ranged;
    private final DropshipPayloads dropshipPayloads;
    private final BomberCharges bombs;
    private final PortalMotion portalMotion;
    private final LateNetherSkills lateSkills;
    private final AshSuicide ashSuicide;
    private final MapHazardDamage.Router hazardDamage;
    private final Map<MobEntity, Enemy> enemies = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final List<Entity> bars = new ArrayList<>();
    private final ElementalReactions elements;
    private List<ServerPlayerEntity> players = List.of();

    NetherCombat(ServerWorld world, ArenaWindows windows, GunModule guns, MatchEconomy economy, PowerupModule powerups,
                 IntSupplier firepowerPercent, Consumer<ServerPlayerEntity> dropshipDamage, ElementalReactions elements, PortalMotion portalMotion,
                 BomberCharges bombs, ObjIntConsumer<ServerPlayerEntity> blazeDamage, MapHazardDamage.Router immediate, BiPredicate<Vec3d, Integer> shelter,
                 BiConsumer<ServerPlayerEntity, Text> suicideVictim) {
        this.world = world;
        this.windows = windows;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.firepowerPercent = firepowerPercent;
        this.portalMotion = portalMotion;
        this.elements = elements;
        this.bombs = bombs;
        this.hazardDamage = immediate;
        this.projectiles = new NetherProjectiles(world, blazeDamage);
        this.dropshipPayloads = new DropshipPayloads(world, projectiles, dropshipDamage);
        this.flames = new NetherFlames(world, projectiles, elements, immediate);
        this.teleporter = new WarpedTeleporter(world);
        this.ranged = new NetherRangedAttacks(world, elements, immediate, shelter, (mob, kind) -> {
            var enemy = enemies.get(mob);
            return enemy != null && enemy.spec.kind == kind;
        });
        this.lateSkills = new LateNetherSkills(world, projectiles, elements, immediate, shelter);
        this.ashSuicide = new AshSuicide(world, elements, suicideVictim);
    }

    MobEntity spawn(NetherSpec spec, Vec3d point, ArenaWindows.Window window) {
        return spawn(spec, point, window, false, null);
    }

    MobEntity spawn(NetherSpec spec, Vec3d point, ArenaWindows.Window window, boolean exact, Consumer<Vec3d> onDeath) {
        MobEntity mob = NetherAppearance.create(world, spec);
        var rng = world.getRandom();
        Vec3d position = switch (spec.kind) {
            case DROPSHIP -> DropshipFlight.SPAWN;
            case MAGMA_BOSS -> Omegagma.SPAWN;
            case SPIRIT_GHAST -> ghostColumn(point);
            default -> exact ? point : point.add(rng.nextBetween(-1, 1), 0, rng.nextBetween(-1, 1));
        };
        if (position == null) return null;
        mob.refreshPositionAndAngles(position.x, position.y, position.z, 0, 0);
        mob.addCommandTag(TAG);
        mob.addCommandTag("zb.pl.round_mob");
        mob.addCommandTag("zb.pl.debug_clear_mob");
        var member = new Enemy(spec, mob, window, lateSkills.newState(spec, mob),
                spec.kind == NetherSpec.Kind.SUICIDE ? ashSuicide.newFuse() : null);
        member.onDeath = onDeath;
        member.syncHealth();
        enemies.put(mob, member);
        if (spec.acceptsFireMarks()) elements.attach(mob, spec.innateElement(), spec.fireAspect(), amount -> {
            member.health = Math.max(0, member.health - amount);
            member.syncHealth();
            if (member.omegagma != null) member.omegagma.takeDamage(amount);
            if (member.bar != null) member.bar.damage();
        });
        if (!world.spawnEntity(mob)) {
            enemies.remove(mob);
            cleanup(member);
            throw new IllegalStateException("Unable to spawn PL enemy " + spec.id);
        }
        WaveMobNavigation.register(mob);
        if (spec.kind == NetherSpec.Kind.DROPSHIP) {
            member.flight = new DropshipFlight(world, mob, dropshipPayloads, spec);
            attachBar(member, 60, 2.6);
        } else if (spec.kind == NetherSpec.Kind.MAGMA) {
            member.magma = new MagmaGrowth(world, (SlimeEntity) mob);
        } else if (spec.kind == NetherSpec.Kind.MAGMA_BOSS) {
            member.omegagma = new Omegagma(world, (SlimeEntity) mob, () -> guns.untrack(mob), hazardDamage);
        }
        if (spec.floating() || spec.kind == NetherSpec.Kind.MAGMA_BOSS) GravityVortices.anchor(mob, true);
        guns.track(mob, (player, gun, hit) -> hit(member, player, gun, hit), spec.health, null, spec.floating(), () -> member.health);
        if (spec.resistance < 0 || spec.resistance > 100) guns.gunResistance(mob, spec.resistance);
        if (spec.kind == NetherSpec.Kind.BLAZE && spec != NetherSpec.GUARDIAN_BLAZE) {
            member.blazeFlight = new BlazeFlight(world, mob, projectiles, BlazeFlight.destination(world, false), false, false);
        }
        if (spec != NetherSpec.GUARDIAN_BLAZE) portalMotion.register(lateSkills.navigator(member.late, mob), spec.id);
        return mob;
    }

    void neutralizationImpact(Vec3d at, int tenths, Predicate<Vec3d> protectedAt) {
        var affected = enemies.values().stream().filter(enemy -> enemy.health > 0 && enemy.mob.isAlive()
                && !enemy.armed() && enemy.mob.squaredDistanceTo(at) <= 25 && !protectedAt.test(enemy.mob.getPos())).toList();
        for (var enemy : affected) {
            enemy.health -= tenths;
            enemy.syncHealth();
            if (enemy.bar != null) enemy.bar.damage();
            if (enemy.health <= 0) die(enemy);
        }
    }

    private Vec3d ghostColumn(Vec3d initial) {
        var centers = new ArrayList<Vec3d>();
        centers.add(initial);
        PortalStage.magmaPoints().stream().filter(point -> point.squaredDistanceTo(initial) <= 1600)
                .sorted(Comparator.comparingDouble(initial::squaredDistanceTo)).forEach(centers::add);
        for (int[] offset : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) centers.add(initial.add(offset[0], 0, offset[1]));
        for (var point : centers) {
            var entrance = new Vec3d(point.x, 192, point.z);
            if (!world.isChunkLoaded(BlockPos.ofFloored(entrance))) continue;
            var landing = new Vec3d(point.x, 95, point.z);
            boolean occupied = enemies.values().stream().anyMatch(enemy -> enemy.spec.kind == NetherSpec.Kind.SPIRIT_GHAST
                    && enemy.health > 0 && enemy.mob.isAlive()
                    && (enemy.mob.squaredDistanceTo(entrance) <= 9 || enemy.mob.squaredDistanceTo(landing) <= 9));
            if (!occupied) return entrance;
        }
        return null;
    }

    private void attachBar(Enemy member, int segments, double height) {
        member.bar = new FloatingHealth(world, member.mob, segments, member.spec.health, height, 5, 2, BAR, marker -> {
            bars.add(marker);
            world.spawnEntity(marker);
        });
    }

    void armAshSuicide(MobEntity mob) {
        var enemy = enemies.get(mob);
        if (enemy != null && enemy.suicide != null && mob.isAlive()) arm(enemy);
    }

    void tick(List<ServerPlayerEntity> active, int round) {
        players = active;
        flames.firelord(round == 40);
        teleporter.firelord(round == 40);
        projectiles.tick(active);
        ranged.tick(active, round == 40);
        lateSkills.tickHazards(active, round);
        for (var iterator = enemies.values().iterator(); iterator.hasNext();) {
            Enemy enemy = iterator.next();
            if (!enemy.mob.isAlive() || enemy.mob.isRemoved()) {
                cleanup(enemy);
                iterator.remove();
                continue;
            }
            elements.tickMob(enemy.mob);
            if (enemy.suicide != null && enemy.armed()) {
                if (ashSuicide.tick(enemy.mob, enemy.suicide, active, round == 40)) {
                    cleanup(enemy);
                    iterator.remove();
                }
                continue;
            }
            if (enemy.health <= 0) {
                die(enemy);
                continue;
            }
            if (!enemy.inside && enemy.window != null) {
                enemy.inside = windows.route(enemy.window, lateSkills.navigator(enemy.late, enemy.mob));
            }
            if (enemy.bar != null) enemy.bar.tick(enemy.health);
            if (enemy.flight != null) enemy.flight.tick();
            else if (enemy.blazeFlight != null) enemy.blazeFlight.tick(active);
            else if (enemy.suicide != null) {
                ashSuicide.tick(enemy.mob, enemy.suicide, active, round == 40);
                if (enemy.armed()) guns.untrack(enemy.mob);
            } else tickSkill(enemy);
        }
        dropshipPayloads.tick(active);
    }

    private void tickSkill(Enemy enemy) {
        MobEntity mob = enemy.mob;
        var random = world.getRandom();
        enemy.age++;
        switch (enemy.spec.kind) {
            case FIRE_ZOMBIE, SOUL_FIRE -> flames.tickZombie(mob.getPos(), enemy.age, enemy.spec.kind == NetherSpec.Kind.SOUL_FIRE);
            case SKELETON, STRAY, GUARD, WARPED_GUARD ->
                    enemy.timer = ranged.tickCaster(mob, enemy.spec.kind, enemy.timer, players);
            case FLAME, SOUL_FLAME -> enemy.timer = flames.tickFlame(mob, enemy.timer,
                    enemy.spec.kind == NetherSpec.Kind.SOUL_FLAME, enemy.effects);
            case BOMBER -> {
                enemy.timer += random.nextInt(11) == 0 ? 6 : 1;
                if (!(mob.getTarget() instanceof ServerPlayerEntity navigationTarget) || !players.contains(navigationTarget)
                        || !navigationTarget.isAlive() || navigationTarget.isSpectator()) break;
                double distance = navigationTarget.squaredDistanceTo(mob);
                if (distance <= 4) enemy.timer++;
                if (distance <= 25) enemy.timer++;
                if (distance <= 100) enemy.timer++;
                if (distance <= 225) mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 255, false, false));
                if (enemy.timer > 100 && distance < 400) {
                    enemy.timer = 0;
                    bombs.throwRemains(mob, navigationTarget);
                }
            }
            case TELEPORTER -> enemy.timer = teleporter.tick(mob.getPos(), enemy.timer);
            case MAGMA -> {
                int growth = enemy.magma.tick();
                if (growth != 0) {
                    enemy.health = Math.min(20_000, enemy.health + growth);
                    enemy.maximumHealth = Math.min(20_000, enemy.maximumHealth + growth);
                    enemy.syncHealth();
                }
            }
            case MAGMA_BOSS -> enemy.omegagma.tick(players);
            case DROPSHIP -> { }
            default -> lateSkills.tick(enemy.spec, mob, enemy.late, players);
        }
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        var enemy = enemies.get(target);
        if (enemy == null || !enemy.mob.isAlive()) return false;
        damage(enemy, player, 60, 10, false, null);
        return true;
    }

    private void hit(Enemy enemy, ServerPlayerEntity player, CombatStrike gun, EntityHitResult impact) {
        boolean critical = gun.isGun() && GunModule.criticalHit(impact);
        int damage = gun.healthDamage(firepowerPercent.getAsInt(), critical, enemy.spec.critical);
        damage(enemy, player, damage, critical ? gun.criticalGold() : gun.hitGold(), critical, gun);
    }

    private void damage(Enemy enemy, ServerPlayerEntity attacker, int raw, int gold, boolean critical, CombatStrike strike) {
        if (enemy.health <= 0 || enemy.armed() || enemy.omegagma != null && !enemy.omegagma.acceptsWeapons()) return;
        boolean instant = !enemy.spec.resistantToInstantKill() && powerups.active(Powerup.INSTAKILL)
                && (strike == null || strike.allowsInstantKill());
        enemy.health = Math.max(0, enemy.health - (instant ? enemy.health : raw));
        enemy.syncHealth();
        if (instant || raw > 0) {
            lateSkills.hurt(enemy.spec, enemy.mob);
            if (enemy.health > 0 && (enemy.spec.kind == NetherSpec.Kind.FLAME || enemy.spec.kind == NetherSpec.Kind.SOUL_FLAME)) {
                flames.hurt(enemy.mob.getPos(), enemy.spec.kind == NetherSpec.Kind.SOUL_FLAME);
            }
        }
        CombatFeedback.hurt(world, enemy.mob, attacker, strike);
        if (enemy.bar != null) enemy.bar.damage();
        if (enemy.spec.kind == NetherSpec.Kind.TELEPORTER && enemy.health > 0 && raw > 0) {
            enemy.inside |= teleporter.hurt(enemy.mob, enemy.timer, players);
            enemy.timer = WarpedTeleporter.cooldownAfterHit(enemy.timer);
        }
        if (strike != null) {
            if (strike.isGun()) guns.recordCombatHit(attacker, critical);
            if (strike.usesRangedContactEffects()) elements.shot(attacker, enemy.mob);
        }
        if (!elements.noGold(enemy.mob)) CombatFeedback.reward(economy, attacker, powerups.gold(instant ? 50 : gold), critical, strike);
        if (enemy.omegagma != null) enemy.omegagma.takeDamage(raw);
        if (enemy.health > 0) return;
        if (attacker != null) kills.merge(attacker.getUuid(), 1, Integer::sum);
        die(enemy, attacker);
    }

    private void arm(Enemy enemy) {
        if (enemy.armed()) return;
        guns.untrack(enemy.mob);
        ashSuicide.arm(enemy.mob, enemy.suicide, players);
    }

    private void die(Enemy enemy) { die(enemy, null); }

    private void die(Enemy enemy, ServerPlayerEntity attacker) {
        var mob = enemy.mob;
        var at = mob.getPos();
        if (enemy.drop != null) {
            powerups.dropFromMonster(enemy.drop, at);
            enemy.drop = null;
        }
        if (enemy.suicide != null) {
            arm(enemy);
            return;
        }
        cleanup(enemy);
        lateSkills.death(enemy.spec, mob, players);
        if (enemy.onDeath != null) enemy.onDeath.accept(at);
        switch (enemy.spec.kind) {
            case FLAME, SOUL_FLAME -> flames.death(at, enemy.spec.kind == NetherSpec.Kind.SOUL_FLAME, players);
            case TELEPORTER -> teleporter.death(at);
            case DROPSHIP -> {
                enemy.flight.death();
                if (attacker != null) {
                    var message = Text.translatable("zb.zombie.killed", Text.literal(attacker.getName().getString()), NetherAppearance.name(enemy.spec));
                    for (var viewer : world.getPlayers()) viewer.sendMessage(message, false);
                }
            }
            case MAGMA -> enemy.magma.death();
            case MAGMA_BOSS -> enemy.omegagma.death(attacker);
            default -> { }
        }
        if (enemy.spec.playsDeathAnimation()) {
            // The wave and weapons release the target immediately while its original death animation plays.
            if (mob.isAlive()) {
                mob.setHealth(0);
                mob.onDeath(attacker == null ? world.getDamageSources().generic() : world.getDamageSources().playerAttack(attacker));
            }
        } else {
            mob.discard();
        }
    }

    boolean hasScheduledDrop(LivingEntity entity) {
        var enemy = enemies.get(entity);
        return enemy != null && enemy.drop != null;
    }

    MobEntity dropCandidate(Vec3d origin) {
        return enemies.values().stream().filter(enemy -> enemy.mob.isAlive() && !enemy.armed() && enemy.drop == null)
                .map(enemy -> enemy.mob).min(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(origin))).orElse(null);
    }

    void assignDrop(MobEntity mob, Powerup effect) { enemies.get(mob).drop = effect; }

    void purify() {
        for (var unit : enemies.keySet()) {
            unit.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
        }
    }

    int count() { return (int) enemies.keySet().stream().filter(MobEntity::isAlive).count(); }
    int flames() { return (int) enemies.values().stream().filter(e -> e.mob.isAlive() && (e.spec.kind == NetherSpec.Kind.FLAME || e.spec.kind == NetherSpec.Kind.SOUL_FLAME
            || e.spec.kind == NetherSpec.Kind.ASHES || e.spec.kind == NetherSpec.Kind.SOUL)).count(); }
    void spawnGuardianBlaze(Vec3d point, boolean firstRecession) {
        var mob = spawn(NetherSpec.GUARDIAN_BLAZE, point, null, true, null);
        var board = world.getScoreboard();
        var team = board.getTeam("zombie.crimsonguardian.blaze");
        if (team == null) {
            team = board.addTeam("zombie.crimsonguardian.blaze");
            team.setColor(net.minecraft.util.Formatting.GOLD);
        }
        board.addScoreHolderToTeam(mob.getNameForScoreboard(), team);
        enemies.get(mob).blazeFlight = new BlazeFlight(world, mob, projectiles, BlazeFlight.destination(world, true), true, firstRecession);
    }

    int guardianBlazes() {
        return (int) enemies.values().stream().filter(enemy -> enemy.spec == NetherSpec.GUARDIAN_BLAZE && enemy.mob.isAlive()).count();
    }

    void clearGuardianBlazes() {
        for (var enemy : enemies.values().stream().filter(entry -> entry.spec == NetherSpec.GUARDIAN_BLAZE && entry.mob.isAlive()).toList()) {
            var at = enemy.mob.getPos().add(0, 1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, at, 1, -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 10, -1, 0.1);
            sound(SoundEvents.ENTITY_BLAZE_HURT, enemy.mob.getPos(), 1.5f, 1);
            die(enemy);
        }
    }

    void collectFloorActors(List<LivingEntity> actors) {
        for (var mob : enemies.keySet()) if (mob.isAlive() && !guns.captive(mob)) actors.add(mob);
    }

    int kills(UUID id) { return kills.getOrDefault(id, 0); }

    void clear() {
        clearActive();
        kills.clear();
    }

    /** Resolve authored deaths, then retire attacks that would otherwise spill into the new wave. */
    void transitionRound() {
        for (var enemy : List.copyOf(enemies.values())) {
            if (enemy.mob.isAlive() && enemy.suicide == null) die(enemy);
            else {
                var at = enemy.mob.getPos();
                if (enemy.drop != null) powerups.dropFromMonster(enemy.drop, at);
                cleanup(enemy);
                if (enemy.mob.isAlive() && enemy.spec.playsDeathAnimation()) {
                    enemy.mob.setHealth(0);
                    enemy.mob.onDeath(world.getDamageSources().generic());
                } else if (enemy.mob.isAlive()) enemy.mob.discard();
            }
            enemies.remove(enemy.mob);
        }
        lateSkills.clear();
        ranged.clear();
        dropshipPayloads.clear();
        projectiles.clear();
        bombs.clearRemains();
    }

    void clearActive() {
        enemies.values().forEach(enemy -> { cleanup(enemy); enemy.mob.discard(); });
        enemies.clear();
        bars.clear();
        lateSkills.clear();
        ranged.clear();
        dropshipPayloads.clear();
        projectiles.clear();
        bombs.clearRemains();
    }

    private void cleanup(Enemy enemy) {
        elements.remove(enemy.mob);
        WaveMobNavigation.remove(enemy.mob);
        if (enemy.spec == NetherSpec.GUARDIAN_BLAZE) {
            var team = enemy.mob.getScoreboardTeam();
            if (team != null) world.getScoreboard().removeScoreHolderFromTeam(enemy.mob.getNameForScoreboard(), team);
        }
        guns.untrack(enemy.mob);
        ashSuicide.clear(enemy.suicide);
        lateSkills.removeCaster(enemy.late);
        enemy.effects.forEach(projectiles::remove);
        enemy.effects.clear();
        if (enemy.flight != null) enemy.flight.clear();
        if (enemy.bar != null) {
            bars.remove(enemy.bar.entity());
            enemy.bar.clear();
        }
    }

    void onLoad(Entity entity) {
        lateSkills.onLoad(entity);
        ashSuicide.onLoad(entity);
        var tags = entity.getCommandTags();
        if (tags.contains(TAG) && !enemies.containsKey(entity) || tags.contains(BAR) && !bars.contains(entity)
                || tags.contains(NetherProjectiles.TAG) && !projectiles.owns(entity)) {
            WaveMobNavigation.remove(entity);
            entity.discard();
        }
    }

    private void sound(SoundEvent sound, Vec3d position, float volume, float pitch) {
        world.playSound(null, position.x, position.y, position.z, sound, SoundCategory.RECORDS, volume, pitch);
    }

    private static final class Enemy {
        Consumer<Vec3d> onDeath;
        final NetherSpec spec;
        final MobEntity mob;
        final ArenaWindows.Window window;
        final LateNetherSkills.State late;
        final AshSuicide.Fuse suicide;
        int health, maximumHealth, age, timer;
        boolean inside;
        BlazeFlight blazeFlight;
        final List<Entity> effects = new ArrayList<>();
        FloatingHealth bar;
        DropshipFlight flight;
        MagmaGrowth magma;
        Omegagma omegagma;
        Powerup drop;

        Enemy(NetherSpec spec, MobEntity mob, ArenaWindows.Window window, LateNetherSkills.State late, AshSuicide.Fuse suicide) {
            this.spec = spec;
            this.mob = mob;
            this.window = window;
            this.late = late;
            this.suicide = suicide;
            health = maximumHealth = spec.health;
        }

        void syncHealth() { MobHealthView.sync(mob, health, maximumHealth); }

        boolean armed() { return suicide != null && suicide.armed(); }
    }
}
