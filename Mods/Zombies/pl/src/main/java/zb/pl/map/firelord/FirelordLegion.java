package zb.pl.map.firelord;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.economy.MatchEconomy;
import zb.pl.map.temperature.HeatModel;
import zb.pl.mob.CombatMobs;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.PowerupModule;
import zb.pl.weapon.GunModule;

/** Independent P4 wave and meteor clocks precede the second neutralization bomb. */
final class FirelordLegion {
    private enum Stage { IDLE, INTRO, ARCHERS, FOLLOWERS, COMMANDER, BOMB, DONE }
    private static final String FOLLOWER_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzU0MDcwMTFlZTcyYTU2YjVhN2VjMDhlYTNiMTM4NzBmYmZiYmUxOGQ5NTAyNjdhMTEzNjNiZjJmYjFjM2I2MiJ9fX0=";
    private final ServerWorld world;
    private final FirelordVisuals visuals;
    private final CombatMobs mobs;
    private final FirelordReinforcements arrivals;
    private final NeutralizationMeteors meteors;
    private final NeutralizationBomb bomb;
    private final SpiritCommander commander;
    private final LegionSouls souls;
    private final List<MobEntity> waveMobs = new ArrayList<>();
    private Stage stage = Stage.IDLE;
    private int ticks, landedAt, count, meteorClock;

    FirelordLegion(ServerWorld world, FirelordVisuals visuals, FirelordShelter shelter, CombatMobs mobs, GunModule guns,
                   MatchEconomy economy, PowerupModule powerups, HeatModel heat, SkillDamage.Sink meteorDamage,
                   NeutralizationBomb bomb, Consumer<UUID> awardKill, Runnable clearApostleCastDisplays) {
        this.world = world;
        this.visuals = visuals;
        this.mobs = mobs;
        this.bomb = bomb;
        arrivals = new FirelordReinforcements(world, visuals, FirelordReinforcements.Pace.LEGION);
        meteors = new NeutralizationMeteors(world, visuals, shelter, meteorDamage);
        commander = new SpiritCommander(world, visuals, guns, economy, powerups, heat, awardKill, clearApostleCastDisplays);
        souls = new LegionSouls(world, visuals, shelter, at -> {
            var spirit = mobs.spawnEncounterMob("nether/spirit/soul/0", at);
            if (stage == Stage.FOLLOWERS) waveMobs.add(spirit);
        });
    }

    void start() {
        change(Stage.INTRO);
        meteorClock = 50;
        count = world.getRandom().nextBetween(13, 15);
    }

    boolean done() { return stage == Stage.DONE; }
    int alive() { return commander.alive(); }
    boolean slash(ServerPlayerEntity player, Entity target) { return commander.slash(player, target); }

    void tick(List<ServerPlayerEntity> active) {
        if (stage == Stage.IDLE) return;
        commander.tick();
        souls.tick();
        if (done()) return;
        meteors.tick(active);
        if (++meteorClock >= 350) {
            meteorClock = 0;
            FirelordNeutralization.warn(visuals);
        }
        meteors.schedule(meteorClock);
        ++ticks;
        switch (stage) {
            case INTRO -> {
                if (ticks == 80) {
                    visuals.chat(Text.translatable("zb.zombie.firelord.5", Text.literal("30").formatted(Formatting.YELLOW)));
                    for (var player : world.getPlayers()) if (FirelordArena.inArena(player)) {
                        player.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 2, 0);
                    }
                    beginWave(Stage.ARCHERS, count, FirelordReinforcements.Trail.ARCHER);
                    arrivals.tick((index, at) -> land(at));
                }
            }
            case ARCHERS, FOLLOWERS, COMMANDER -> {
                arrivals.tick((index, at) -> land(at));
                waveMobs.removeIf(mob -> !mob.isAlive() || mob.isRemoved());
                int sinceFirst = ticks - (landedAt == 0 ? 1 : landedAt);
                if (sinceFirst < 600 && !cleared(sinceFirst)) return;
                switch (stage) {
                    case ARCHERS -> beginWave(Stage.FOLLOWERS, count, FirelordReinforcements.Trail.FOLLOWER);
                    case FOLLOWERS -> beginWave(Stage.COMMANDER, 16, FirelordReinforcements.Trail.COMMANDER);
                    case COMMANDER -> {
                        arrivals.clear();
                        change(Stage.BOMB);
                        bomb.start(NeutralizationBomb.Release.LEGION);
                    }
                    default -> throw new IllegalStateException("Unexpected Firelord wave " + stage);
                }
            }
            case BOMB -> {
                if (bomb.tick(active)) {
                    meteors.clear();
                    change(Stage.DONE);
                }
            }
            default -> { }
        }
    }

    private boolean cleared(int sinceFirst) {
        if (landedAt == 0 || arrivals.pending()) return false;
        return switch (stage) {
            case ARCHERS -> sinceFirst >= 20 && waveMobs.isEmpty();
            case FOLLOWERS -> sinceFirst >= 20 && waveMobs.isEmpty() && !souls.pending();
            case COMMANDER -> commander.alive() == 0;
            default -> false;
        };
    }

    void clear() {
        arrivals.clear();
        meteors.clear();
        commander.clear();
        souls.clear();
        change(Stage.IDLE);
    }

    private void beginWave(Stage next, int count, FirelordReinforcements.Trail trail) {
        change(next);
        arrivals.begin(count, trail, at -> true);
    }

    private void change(Stage next) {
        stage = next;
        ticks = 0;
        landedAt = 0;
        waveMobs.clear();
    }

    private void land(Vec3d at) {
        boolean first = landedAt == 0;
        if (first) landedAt = ticks;
        switch (stage) {
            case ARCHERS -> waveMobs.add(mobs.spawnEncounterMob("nether/spirit/spirit_archer/0", at));
            case FOLLOWERS -> {
                var follower = mobs.spawnEncounterMob("nether/spirit/monhan_follower/0", at,
                        souls::queue);
                waveMobs.add(follower);
                follower.equipStack(EquipmentSlot.MAINHAND, Items.IRON_SWORD.getDefaultStack());
                follower.equipStack(EquipmentSlot.HEAD, FirelordEquipment.head(FOLLOWER_SKIN));
                follower.equipStack(EquipmentSlot.CHEST, FirelordEquipment.dye(Items.LEATHER_CHESTPLATE, 11_908_533, null));
                follower.equipStack(EquipmentSlot.LEGS, FirelordEquipment.dye(Items.LEATHER_LEGGINGS, 7_777_719, null));
                follower.equipStack(EquipmentSlot.FEET, FirelordEquipment.dye(Items.LEATHER_BOOTS, 480_104, null));
            }
            case COMMANDER -> {
                if (first) commander.spawnCommander(at);
                else commander.spawnMinion(at);
            }
            default -> throw new IllegalStateException("No reinforcement in " + stage);
        }
        arrivals.landingCue(at);
    }

}
