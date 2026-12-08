package zb.pl.mob;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameMode;
import zb.pl.player.MapHazardDamage;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;

/** Owns the navigation, damage flashes and crash schedule of the two aircraft. */
final class AircraftCombat {
    private static final String OBVIATE_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTI1NmY3ZmY1MmU3YmZkODE4N2I4M2RkMzRkZjM0NTAyOTUyYjhkYjlmYWZiNzI4OGViZWJiNmU3OGVmMTVmIn19fQ==";
    private static final String DISPERSE_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvY2MxZTJiODJkYjEwYWQyNWNhNDEzNDVlOTI0NWY1ODQ3ZTc2NzYwY2QyNDVjNDhlNWFmMWZkODk4NWVmOTE1In19fQ==";
    private final ServerWorld world;
    private final GunModule guns;
    private final AircraftMissiles missiles;
    private final Map<MobEntity, Flight> flights = new HashMap<>();
    private Team flashTeam;

    AircraftCombat(ServerWorld world, GunModule guns, MapHazardDamage.Router damage) {
        this.world = world;
        this.guns = guns;
        missiles = new AircraftMissiles(world, damage);
    }

    static ItemStack head(boolean disperse) {
        var item = new ItemStack(Items.PLAYER_HEAD);
        var profile = new PropertyMap();
        profile.put("textures", new Property("textures", disperse ? DISPERSE_SKIN : OBVIATE_SKIN));
        item.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), profile));
        return item;
    }

    void add(ZombieEntity body, boolean disperse) { flights.put(body, new Flight(body, disperse)); }
    boolean owns(MobEntity body) { return flights.containsKey(body); }

    boolean crashing(MobEntity body) {
        var flight = flights.get(body);
        return flight != null && flight.crashAge >= 0;
    }

    boolean crash(MobEntity body) {
        var flight = flights.get(body);
        if (flight == null || flight.crashAge >= 0) return false;
        flight.crashAge = 0;
        body.setInvulnerable(true);
        guns.suspendTarget(body);
        return true;
    }

    void hurt(MobEntity body) {
        var flight = flights.get(body);
        if (flight != null) missiles.sound(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, body.getPos(), 1.5f, flight.disperse ? 0.8f : 1);
    }

    void tickFighter(MobEntity body, List<ServerPlayerEntity> active) {
        var flight = flights.get(body);
        if (flight != null) flight.tick(active);
    }

    void tick(List<ServerPlayerEntity> active) { missiles.tick(active); }
    void onLoad(Entity entity) { missiles.onLoad(entity); }

    void remove(MobEntity body) {
        var flight = flights.remove(body);
        if (flight != null) flight.unflash();
    }

    void clear() {
        flights.clear();
        missiles.clear();
        if (flashTeam != null) {
            world.getScoreboard().removeTeam(flashTeam);
            flashTeam = null;
        }
    }

    private static boolean eligible(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator(); }

    private final class Flight {
        private final ZombieEntity body;
        private final boolean disperse;
        private int flyClock, flashClock, ambientClock, shotClock;
        private int crashAge = -1;
        private Boolean rising;
        private Team previousTeam;

        Flight(ZombieEntity body, boolean disperse) {
            this.body = body;
            this.disperse = disperse;
        }

        void tick(List<ServerPlayerEntity> active) {
            if (disperse && crashAge < 0) fly(active);
            if (crashAge < 0) flash();
            if (!disperse && crashAge < 0) fly(active);
            if (crashAge >= 0) {
                fall(active);
                return;
            }
            ambient();
            int time = ++shotClock;
            if (time <= 80) {
                int roll = world.getRandom().nextInt(6);
                if (roll == 0) shotClock += 2;
                else if (roll == 1) shotClock -= 2;
            }
            if (shotClock == 100 || !disperse && shotClock == 90) {
                if (body.getTarget() instanceof ServerPlayerEntity target && active.contains(target) && eligible(target)
                        && (disperse || target.interactionManager.getGameMode() == GameMode.ADVENTURE)
                        && target.squaredDistanceTo(body) <= (disperse ? 400 : 225)) missiles.launch(body, target, disperse);
            }
            if (shotClock == (disperse ? 200 : 100)) shotClock = 0;
        }

        private void fly(List<ServerPlayerEntity> active) {
            int level = MathHelper.floor(body.getY());
            if (level >= (disperse ? 101 : 98)) rising = false;
            if (level <= (disperse ? 99 : 96)) rising = true;
            if (Boolean.TRUE.equals(rising)) {
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 20, 1, false, false));
                body.removeStatusEffect(StatusEffects.SLOW_FALLING);
            } else if (Boolean.FALSE.equals(rising)) {
                body.removeStatusEffect(StatusEffects.LEVITATION);
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 20, 1, false, false));
            }
            if (++flyClock != 10) return;
            flyClock = 0;
            if (!(body.getTarget() instanceof ServerPlayerEntity target) || !active.contains(target) || !eligible(target)) return;
            var heading = FunctionLaserEffects.forward(body.getYaw(), body.getPitch());
            body.lookAt(EntityAnchor.FEET, target.getPos());
            body.setHeadYaw(body.getYaw());
            body.setBodyYaw(body.getYaw());
            if (target.squaredDistanceTo(body) <= (disperse ? 225 : 100)) return;
            var feet = body.getPos();
            var behind = feet.subtract(heading.multiply(10));
            double x = (float) ((MathHelper.floor(feet.x) - MathHelper.floor(behind.x)) * 0.02);
            double z = (float) ((MathHelper.floor(feet.z) - MathHelper.floor(behind.z)) * 0.02);
            body.setVelocity(x, 0, z);
        }

        private void flash() {
            int percent = Math.round(body.getHealth() * 10) * 100 / Math.round(body.getMaxHealth() * 10);
            ++flashClock;
            if (flashClock == 2 || percent == 100) {
                var scoreboard = world.getScoreboard();
                if (flashTeam == null) {
                    flashTeam = scoreboard.getTeam("pl_aircraft_flash");
                    if (flashTeam == null) flashTeam = scoreboard.addTeam("pl_aircraft_flash");
                    flashTeam.setColor(Formatting.DARK_PURPLE);
                }
                if (body.getScoreboardTeam() != flashTeam) previousTeam = body.getScoreboardTeam();
                scoreboard.addScoreHolderToTeam(body.getNameForScoreboard(), flashTeam);
            }
            if (flashClock == 2) {
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, StatusEffectInstance.INFINITE, 0, false, false));
            }
            if (flashClock >= percent) {
                flashClock = 0;
                unflash();
                missiles.full(disperse ? ParticleTypes.WAX_OFF : ParticleTypes.WAX_ON, body.getPos().add(0, 1, 0),
                        disperse ? 15 : 10, disperse ? 0.4 : 0.3, 0.5);
                missiles.sound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), body.getPos(), 1, disperse ? 1.8f : 2);
            }
            if (percent <= 5) crash(body);
        }

        private void unflash() {
            body.removeStatusEffect(StatusEffects.GLOWING);
            if (flashTeam != null && body.getScoreboardTeam() == flashTeam) {
                var scoreboard = world.getScoreboard();
                var name = body.getNameForScoreboard();
                scoreboard.removeScoreHolderFromTeam(name, flashTeam);
                if (previousTeam != null && scoreboard.getTeam(previousTeam.getName()) == previousTeam) {
                    scoreboard.addScoreHolderToTeam(name, previousTeam);
                }
            }
            previousTeam = null;
        }

        private void ambient() {
            if (++ambientClock % 5 == 1) {
                if (disperse) missiles.full(ParticleTypes.DRIPPING_OBSIDIAN_TEAR, body.getPos().add(0, 1, 0), 2, 0.4, 0);
                else missiles.full(ParticleTypes.FALLING_LAVA, body.getPos(), 1, 0, 0);
            }
            if (ambientClock % 40 == 0) {
                missiles.sound(disperse ? SoundEvents.BLOCK_BEACON_AMBIENT : SoundEvents.ENTITY_VEX_AMBIENT,
                        body.getPos(), disperse ? 1.5f : 2, disperse ? 1 : 0);
            }
            if (ambientClock == 80) ambientClock = 0;
        }

        private void fall(List<ServerPlayerEntity> active) {
            if (++crashAge == 1) {
                unflash();
                body.removeStatusEffect(StatusEffects.SLOW_FALLING);
                body.removeStatusEffect(StatusEffects.LEVITATION);
                if (disperse) body.getAttributeInstance(EntityAttributes.GRAVITY).setBaseValue(0.07);
                body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, StatusEffectInstance.INFINITE, 2, false, false));
                missiles.sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, body.getPos(), 1.5f, 0);
                missiles.sound(SoundEvents.BLOCK_BEACON_DEACTIVATE, body.getPos(), 1.5f, 0);
                missiles.full(ParticleTypes.END_ROD, body.getPos().add(0, 1, 0), 10, 0, 0.1);
                missiles.sound(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, body.getPos(), 1.5f, 0);
            }
            var at = body.getPos();
            var trail = at.add(0, 1, 0);
            missiles.full(ParticleTypes.FIREWORK, trail, 1, 0, 0.03);
            missiles.full(ParticleTypes.LARGE_SMOKE, trail, 1, 0, 0.03);
            if (disperse) missiles.full(ParticleTypes.CAMPFIRE_COSY_SMOKE, trail, 1, 0, 0.03);
            if (missiles.blocked(at)) {
                missiles.crash(at, disperse, active);
                body.discard();
            } else if (crashAge >= 200) body.discard();
        }
    }
}
