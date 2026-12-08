package zb.pl.mob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.ObjIntConsumer;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import zb.pl.player.MapHazardDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** Schedules Creation fighter skills. CombatMobs owns base health and rewards. */
final class CreationCombat {
    private static final String CREATION = "zb.zombie.name.creation.";
    private static final Set<Integer> FLASH_ON = Set.of(0, 9, 20, 27);
    private static final Set<Integer> FLASH_OFF = Set.of(2, 15, 24, 29);
    private static final Set<Integer> FUSE_TONES = Set.of(0, 2, 9, 15, 20, 24, 28, 29);
    private final ServerWorld world;
    private final MapHazardDamage.Router damage;
    private final ObjIntConsumer<ServerPlayerEntity> destructionDamage;
    private final CreationGear gear;
    private final Map<MobEntity, Fighter> fighters = new HashMap<>();
    private final CreationShovels shovels;
    private final CreationSwords swords;
    private final GiantLasers lasers;
    private final CollapseLaser collapseLaser;
    private final CreationPickaxes pickaxes;
    private final RampartShields ramparts;
    private final GiantSwords diamondSwords;
    private Team flashTeam;

    CreationCombat(ServerWorld world, GunModule guns, IntSupplier gunPercent, CreationGear gear,
                   MapHazardDamage.Router immediate) {
        this.world = world;
        this.damage = immediate;
        this.gear = gear;
        collapseLaser = new CollapseLaser(world, immediate.source(MapHazardDamage.Hazard.COLLAPSE_LASER));
        destructionDamage = immediate.source(MapHazardDamage.Hazard.DESTRUCTION_BLAST);
        swords = new CreationSwords(world, guns, immediate);
        shovels = new CreationShovels(world, guns, immediate);
        pickaxes = new CreationPickaxes(world, guns, immediate);
        ramparts = new RampartShields(world, guns, gunPercent);
        lasers = new GiantLasers(world, immediate);
        diamondSwords = new GiantSwords(world, immediate);
    }

    void prepare(MobEntity mob, MobSpec spec) {
        if (spec.kind == MobSpec.Kind.TERMINAL) {
            ActorVisibility.setCombatName(mob, Text.translatable("zb.zombie.name.terminal").formatted(Formatting.DARK_RED));
            ((ZombieEntity) mob).setBaby(true);
            gear.equip(mob, spec.id);
            return;
        }
        Kind kind = Kind.from(spec);
        if (kind == null) return;
        var name = Text.translatable(kind.nameKey);
        if (kind == Kind.DIAMOND) name.formatted(Formatting.AQUA);
        if (kind == Kind.MUTATE) name.formatted(Formatting.DARK_RED);
        ActorVisibility.setCombatName(mob, name);
        gear.equip(mob, spec.id);
        if (kind.giant) mob.getAttributeInstance(EntityAttributes.SCALE).setBaseValue(6);
        fighters.put(mob, new Fighter(kind));
    }

    boolean owns(MobEntity entity) { return fighters.containsKey(entity); }

    int observerWeapons() {
        return swords.alive() + shovels.alive() + pickaxes.alive();
    }

    void tick(List<ServerPlayerEntity> active) {
        shovels.tick(active);
        swords.tick(active);
        lasers.tick(active);
        collapseLaser.tick(active);
        pickaxes.tick(active);
        diamondSwords.tick(active);
    }

    void tickFighter(MobEntity mob, List<ServerPlayerEntity> active) {
        var spec = fighters.get(mob);
        if (spec == null) return;
        switch (spec.kind) {
            case SAMPLE, CALAMITY -> {
                if (spec.unarmed) break;
                if ((int) (mob.getHealth() * 100 / mob.getMaxHealth()) <= 50) ++spec.timer;
                if (spec.timer > 40 && swords.throwSword(mob.getPos(), weaponOrigin(mob), active, spec.kind == Kind.CALAMITY)) {
                    spec.unarmed = true;
                    mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                }
            }
            case ELUDE, AVERT -> {
                if (spec.timer <= 100) {
                    int roll = world.getRandom().nextInt(11);
                    spec.timer += roll <= 2 ? 3 : roll <= 5 ? 5 : roll == 6 ? -10 : 0;
                }
                if (spec.timer < 200) ++spec.timer;
                if (spec.timer == 200 && mob.getTarget() instanceof ServerPlayerEntity player && active.contains(player)
                        && player.isAlive() && !player.isSpectator()
                        && shovels.launch(mob.getPos(), weaponOrigin(mob), player, active, spec.kind == Kind.AVERT)) {
                    spec.timer = 0;
                }
            }
            case COLLAPSE -> {
                if (++spec.timer == 70) {
                    GravityVortices.anchor(mob, true);
                    collapseLaser.start(mob, active);
                }
                if (spec.timer > 90) {
                    spec.timer = 0;
                    GravityVortices.anchor(mob, false);
                }
            }
            case RAMPART -> ramparts.tick(mob);
            case DESTRUCTION -> tickDestruction(mob, spec, active);
            case DEFEND, BENEDICTION -> {
                if (spec.unarmed) break;
                spec.timer = CreationPickaxes.charge(spec.timer, Math.round(mob.getHealth() * 10), Math.round(mob.getMaxHealth() * 10));
                if (spec.timer >= CreationPickaxes.READY && pickaxes.launch(mob, weaponOrigin(mob), active,
                        spec.kind == Kind.BENEDICTION, () -> spec.unarmed = false)) {
                    spec.unarmed = true;
                    spec.timer = 0;
                }
            }
            case LASR -> {
                giantMelee(mob, spec, active, MapHazardDamage.Hazard.GIANT_LASER_MELEE, 200);
                tickLaserGiant(mob, spec, active);
            }
            case DIAMOND -> {
                giantMelee(mob, spec, active, MapHazardDamage.Hazard.GIANT_DIAMOND_MELEE, 220);
                tickDiamondGiant(mob, spec, active);
            }
            case RAINBOW -> {
                giantMelee(mob, spec, active, MapHazardDamage.Hazard.GIANT_RAINBOW_MELEE, 250);
                spec.timer = RainbowArmor.slow(mob, spec.timer);
            }
            case RGB -> {
                giantMelee(mob, spec, active, MapHazardDamage.Hazard.GIANT_RGB_MELEE, 250);
                spec.timer = RainbowArmor.inventory(mob, spec.timer, true);
            }
            case MUTATE -> {
                giantMelee(mob, spec, active, MapHazardDamage.Hazard.GIANT_MUTATE_MELEE, 250);
                tickLaserGiant(mob, spec, active);
                tickDiamondGiant(mob, spec, active);
            }
        }
    }

    void drawRamparts() { ramparts.draw(); }

    void debugReleaseRamparts() { ramparts.debugReleaseAll(); }

    boolean shielded(MobEntity mob) { return ramparts.shielded(mob); }

    private Fighter remove(MobEntity mob) {
        var fighter = fighters.remove(mob);
        if (fighter != null && fighter.kind == Kind.RAMPART) ramparts.remove(mob);
        if (flashTeam != null && world.getScoreboard().getScoreHolderTeam(mob.getNameForScoreboard()) == flashTeam) {
            world.getScoreboard().removeScoreHolderFromTeam(mob.getNameForScoreboard(), flashTeam);
        }
        return fighter;
    }

    void removeFighter(MobEntity mob) { remove(mob); }

    void hurt(MobEntity mob) {
        var fighter = fighters.get(mob);
        if (fighter == null || fighter.kind.giant) return;
        ironHurt(world, mob.getPos());
    }

    void death(MobEntity mob) {
        var fighter = remove(mob);
        if (fighter == null || fighter.kind.giant) return;
        ironDeath(world, mob.getPos());
    }

    static void ironHurt(ServerWorld world, Vec3d at) { ironImpact(world, at, 1); }

    static void ironDeath(ServerWorld world, Vec3d at) {
        ironImpact(world, at, 0);
        PlParticles.otherLevels(world, ParticleTypes.FIREWORK, at.add(0, 1.5, 0), 5, -1, 0.05, 0.05, 0.05, 0.1);
    }

    private static void ironImpact(ServerWorld world, Vec3d at, float pitch) {
        ArenaSound.at(world, at, SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, SoundCategory.RECORDS, 1, pitch);
        var stone = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
        PlParticles.otherLevels(world, stone, at.add(0, 1.5, 0), 5, -1, 0.05, 0.05, 0.05, 0);
    }

    boolean slash(ServerPlayerEntity player, Entity target) {
        return swords.slash(target) || shovels.slash(target);
    }

    void clear() {
        ramparts.clear();
        fighters.clear();
        shovels.clear();
        swords.clear();
        lasers.clear();
        collapseLaser.clear();
        pickaxes.clear();
        diamondSwords.clear();
        if (flashTeam != null) world.getScoreboard().removeTeam(flashTeam);
        flashTeam = null;
    }

    void onLoad(Entity entity) {
        swords.onLoad(entity);
        shovels.onLoad(entity);
        pickaxes.onLoad(entity);
        diamondSwords.onLoad(entity);
    }

    private void tickDestruction(MobEntity mob, Fighter fighter, List<ServerPlayerEntity> active) {
        if (!fighter.primed) {
            if ((int) (mob.getHealth() * 100 / mob.getMaxHealth()) > 40
                    && active.stream().noneMatch(player -> !player.isSpectator() && player.squaredDistanceTo(mob) <= 25)) return;
            fighter.primed = true;
            mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, -1, 2, false, false, false));
            PlParticles.otherLevels(world, ParticleTypes.LAVA, mob.getPos().add(0, 1.5, 0), 5, -1, 0);
            fuseCue(mob.getPos());
            return;
        }
        var at = mob.getPos();
        int age = fighter.timer++;
        PlParticles.otherLevels(world, ParticleTypes.LARGE_SMOKE, at.add(0, 1.5, 0), 2, -1, 0.1);
        if (FLASH_ON.contains(age)) {
            if (flashTeam == null) {
                flashTeam = world.getScoreboard().getTeam("pl_creation_fuse");
                if (flashTeam == null) flashTeam = world.getScoreboard().addTeam("pl_creation_fuse");
                flashTeam.setColor(Formatting.RED);
            }
            world.getScoreboard().addScoreHolderToTeam(mob.getNameForScoreboard(), flashTeam);
            mob.setGlowing(true);
        }
        if (FLASH_OFF.contains(age)) mob.setGlowing(false);
        if (FUSE_TONES.contains(age)) fuseCue(at);
        if (age == 30) {
            remove(mob);
            mob.discard();
            explode(at, active);
        }
    }

    private void fuseCue(Vec3d at) {
        sound(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), at, 1.5f, 1.7f);
    }

    private void explode(Vec3d at, List<ServerPlayerEntity> active) {
        var center = at.add(0, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, 5, -1, 3);
        PlParticles.otherLevels(world, ParticleTypes.EXPLOSION, center, -1, 1, 0);
        PlParticles.otherLevels(world, ParticleTypes.FIREWORK, center, 10, -1, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.LAVA, center, 5, -1, 0);
        PlParticles.otherLevels(world, ParticleTypes.FLAME, center, 10, -1, 0.1);
        PlParticles.otherLevels(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, center, 10, -1, 0.05);
        sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), at, 2, 1);
        for (var player : active) {
            if (!player.isAlive() || player.isSpectator() || player.squaredDistanceTo(at) > 16) continue;
            var feet = player.getPos();
            PlParticles.otherLevels(world, ParticleTypes.FLASH, feet.add(0, 1, 0), 1, -1, 0);
            sound(SoundEvents.ENTITY_PLAYER_HURT, feet, 1.5f, 0);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0));
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 20, 0, false, false, false));
            destructionDamage.accept(player, 120);
            player.sendMessage(Text.translatable("zb.zombie.destruction", Text.translatable(CREATION + "destruction"))
                    .styled(style -> style.withColor(Formatting.YELLOW).withItalic(false)), false);
        }
    }

    private void tickDiamondGiant(MobEntity giant, Fighter state, List<ServerPlayerEntity> active) {
        if (++state.diamondTimer <= 100) return;
        state.diamondTimer = 0;
        if (!state.unarmed && diamondSwords.cast(giant, active, state.kind == Kind.MUTATE)) state.unarmed = true;
    }

    private void tickLaserGiant(MobEntity giant, Fighter state, List<ServerPlayerEntity> active) {
        if (++state.timer < 3) return;
        state.timer = 0;
        lasers.cast(giant, active, state.kind == Kind.MUTATE);
    }

    private void giantMelee(MobEntity giant, Fighter fighter, List<ServerPlayerEntity> active,
                            MapHazardDamage.Hazard hazard, int amount) {
        if (++fighter.melee < 11) return;
        fighter.melee = 0;
        if (giant.getTarget() instanceof ServerPlayerEntity target && active.contains(target) && target.isAlive()
                && !target.isSpectator() && target.squaredDistanceTo(giant) <= 25) damage.hit(hazard, target, amount);
    }

    private static Vec3d weaponOrigin(MobEntity owner) {
        return owner.getPos().add(FunctionLaserEffects.localOffset(owner.getYaw(), owner.getPitch(), -0.2, 1.5, 0.3));
    }

    private void sound(SoundEvent effect, Vec3d at, float volume, float pitch) {
        world.playSound(null, at.x, at.y, at.z, effect, SoundCategory.RECORDS, volume, pitch);
    }

    private void particle(ParticleEffect effect, Vec3d at, int count, double spread, double speed) {
        PlParticles.other(world, effect, true, false, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    private enum Kind {
        SAMPLE(CREATION + "sample"), ELUDE(CREATION + "elude"), COLLAPSE(CREATION + "collapse"),
        RAMPART(CREATION + "rampart"), DESTRUCTION(CREATION + "destruction"), DEFEND(CREATION + "defend"),
        AVERT(CREATION + "avert"), BENEDICTION(CREATION + "benediction"), CALAMITY(CREATION + "calamity"),
        LASR("zb.zombie.name.giant.lasr"), DIAMOND("zb.zombie.name.giant.diamond"), RAINBOW("zb.zombie.name.giant.rainbow"),
        RGB("zb.zombie.name.giant.rgb"), MUTATE("zb.zombie.name.giant.mutate");

        final String nameKey;
        final boolean giant;
        Kind(String nameKey) {
            this.nameKey = nameKey;
            this.giant = nameKey.startsWith("zb.zombie.name.giant.");
        }

        static Kind from(MobSpec spec) {
            if (spec == MobSpec.GIANT_LASER) return LASR;
            if (spec == MobSpec.GIANT_DIAMOND) return DIAMOND;
            if (spec == MobSpec.GIANT_RAINBOW) return RAINBOW;
            if (spec == MobSpec.GIANT_RGB) return RGB;
            if (spec == MobSpec.GIANT_MUTATE) return MUTATE;
            if (spec.kind != MobSpec.Kind.CREATION) return null;
            return valueOf(spec.id.split("/")[1].toUpperCase(java.util.Locale.ROOT));
        }
    }

    private static final class Fighter {
        final Kind kind;
        int timer, melee, diamondTimer;
        boolean unarmed, primed;
        Fighter(Kind kind) {
            this.kind = kind;
            if (kind == Kind.RGB) timer = RainbowArmor.SPAWN_FRAME;
        }
    }
}
