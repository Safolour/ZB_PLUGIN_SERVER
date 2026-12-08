package zb.pl.mob;

import zb.pl.presentation.ActorVisibility;
import zb.pl.mob.CombatArmor;
import zb.pl.mob.MobEntityHooks;
import zb.pl.mob.WaveMobNavigation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.IntSupplier;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterials;
import net.minecraft.item.equipment.trim.ArmorTrimPatterns;
import net.minecraft.item.equipment.trim.ArmorTrimPattern;
import net.minecraft.item.equipment.trim.ArmorTrimMaterial;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillagerProfession;
import net.minecraft.village.VillagerType;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.CombatFeedback;
import zb.pl.element.ElementalReactions;
import zb.pl.window.ArenaWindows;
import zb.pl.mob.boss.ChaosGolem;
import zb.pl.mob.boss.GolemGroundWave;
import zb.pl.mob.boss.LamdaBoss;
import zb.pl.mob.boss.LamdaOrdnance;
import zb.pl.mob.boss.UltimateChaos;
import zb.pl.mob.boss.UltimateChaosElectric;
import zb.pl.mob.boss.UltimateChaosStorm;
import zb.pl.player.MapHazardDamage;
import zb.pl.player.PlayerMotion;
import zb.pl.player.SkillDamage;
import zb.pl.powerup.Powerup;
import zb.pl.powerup.PowerupModule;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.GunModule;
import zb.pl.weapon.GravityVortices;

/** First PL window enemies, their equipment, health and gun rewards. */
public final class CombatMobs {
    private static final String MATCH_ENTITY = "zb.pl.combat";
    private static final int[] ZOMBIE_COLORS = {0, 1776411, 3684408, 4539717, 5921370};
    private static final int[] RESEARCHER_COLORS = {16777215, 15987699, 15592941, 15329769, 14803425, 11816720, 10832143, 10963215};
    private static final Item[] RESEARCHER_ITEMS = {Items.REPEATER, Items.LEVER, Items.HOPPER, Items.GLASS_BOTTLE, Items.BOOK, Items.PAPER};
    private static final int[] SUPER_EMPOWERED_COLORS = {10813440, 13565952, 15466496};
    private static final int[] EMPOWERED_COLORS = {16744576, 16737637, 16728128};
    private final Map<MobEntity, Mob> mobs = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Set<Entity> bossParts = new HashSet<>();
    private final Set<Entity> ultimateBars = new HashSet<>();
    private final List<ChaosGolem> chaosGolems = new ArrayList<>();
    private final List<GolemGroundWave> golemGroundWaves = new ArrayList<>();
    private final List<LamdaBoss> lamdas = new ArrayList<>();
    private final ServerWorld world;
    private final ArenaWindows windows;
    private final GunModule guns;
    private final MatchEconomy economy;
    private final PowerupModule powerups;
    private final IntSupplier firepowerPercent;
    private final MapHazardDamage.Router hazardDamage;
    private final ObjIntConsumer<ServerPlayerEntity> lamdaDamage;
    private final ObjIntConsumer<ServerPlayerEntity> ultimateChaosDamage;
    private final ObjIntConsumer<ServerPlayerEntity> ultimateChaosGenericDamage;
    private final UltimateChaosElectric ultimateChaosElectric;
    private final UltimateChaosStorm ultimateChaosStorm;
    private final LamdaOrdnance lamdaOrdnance;
    private final PlayerMotion.Launches launches = new PlayerMotion.Launches();
    private final PortalMotion portalMotion = new PortalMotion();
    private final NetherCombat nether;
    private final CreationCombat creation;
    private final CreeperCombat creepers;
    private final RainbowCombat rainbow;
    private final CreationSupport support;
    private final BomberCharges bombs;
    private final AircraftCombat aircraft;
    private List<ServerPlayerEntity> activePlayers = List.of();
    private boolean ultimateDefeated;

    public CombatMobs(ServerWorld world, ArenaWindows windows, GunModule guns, MatchEconomy economy, PowerupModule powerups, IntSupplier firepowerPercent, Consumer<ServerPlayerEntity> dropshipDamage,
                      SkillDamage.Sink skillDamage, ObjIntConsumer<ServerPlayerEntity> chipRedHealth, ElementalReactions elements, ObjIntConsumer<ServerPlayerEntity> blazeDamage,
                      MapHazardDamage.Router immediate, BiPredicate<Vec3d, Integer> shelter, BiConsumer<ServerPlayerEntity, Text> suicideVictim) {
        this.world = world;
        this.windows = windows;
        this.guns = guns;
        this.economy = economy;
        this.powerups = powerups;
        this.firepowerPercent = firepowerPercent;
        this.hazardDamage = immediate;
        lamdaDamage = immediate.source(MapHazardDamage.Hazard.LAMDA_ATTACK);
        ultimateChaosDamage = immediate.source(MapHazardDamage.Hazard.ULTIMATE_CHAOS_ATTACK);
        ultimateChaosGenericDamage = immediate.source(MapHazardDamage.Hazard.ULTIMATE_CHAOS_GENERIC);
        this.ultimateChaosElectric = new UltimateChaosElectric(world, ultimateChaosDamage, ultimateChaosGenericDamage);
        this.ultimateChaosStorm = new UltimateChaosStorm(world, ultimateChaosDamage);
        this.lamdaOrdnance = new LamdaOrdnance(world, this::addLamdaProjectile, this::removeLamdaProjectile, lamdaDamage);
        this.bombs = new BomberCharges(world, guns, economy, powerups, elements, immediate, ultimateChaosDamage);
        this.aircraft = new AircraftCombat(world, guns, immediate);
        this.nether = new NetherCombat(world, windows, guns, economy, powerups, firepowerPercent, dropshipDamage, elements, portalMotion, bombs, blazeDamage, immediate, shelter, suicideVictim);
        var gear = new CreationGear(world);
        this.creation = new CreationCombat(world, guns, firepowerPercent, gear, immediate);
        this.rainbow = new RainbowCombat(world, gear, immediate, chipRedHealth);
        this.support = new CreationSupport(world, gear, guns, immediate);
        this.creepers = new CreeperCombat(world, guns, immediate, launches, this::creeperBlast);
    }

    public boolean supports(String id) {
        return ChaosGolem.SPAWN_ID.equals(id) || LamdaBoss.SPAWN.equals(id) || MobSpec.forId(id) != null || NetherSpec.from(id) != null;
    }

    public MobEntity spawnEncounterMob(String id, Vec3d at) {
        return spawnEncounterMob(id, at, null);
    }

    public MobEntity spawnEncounterMob(String id, Vec3d at, java.util.function.Consumer<Vec3d> onDeath) {
        var spec = NetherSpec.from(id);
        if (spec == null) throw new IllegalArgumentException("Unsupported Nether encounter reinforcement " + id);
        return nether.spawn(spec, at, null, true, onDeath);
    }

    public void neutralizationImpact(Vec3d at, int tenths, java.util.function.Predicate<Vec3d> protectedAt) {
        nether.neutralizationImpact(at, tenths, protectedAt);
    }

    public void spawn(String id, Vec3d spawner, ArenaWindows.Window window) {
        spawn(id, spawner, window, false);
    }

    public void spawn(String id, Vec3d spawner, ArenaWindows.Window window, boolean exact) {
        if (LamdaBoss.SPAWN.equals(id)) {
            lamdas.add(new LamdaBoss(world, guns, economy, powerups,
                    player -> kills.merge(player, 1, Integer::sum), bossParts, lamdaDamage, lamdaOrdnance, launches, () -> lamdas));
            return;
        }
        var netherSpec = NetherSpec.from(id);
        if (netherSpec != null) {
            nether.spawn(netherSpec, spawner, window, exact, null);
            return;
        }
        if (id.equals(ChaosGolem.SPAWN_ID)) {
            chaosGolems.add(new ChaosGolem(world, guns, economy, powerups,
                    player -> kills.merge(player, 1, Integer::sum), bossParts, golemGroundWaves::add,
                    this::golemMeleeCenters));
            return;
        }
        var spec = MobSpec.forId(id);
        if (spec == null) throw new IllegalArgumentException("Unsupported mob: " + id);
        spawn(spec, spawner, window, exact || spec == MobSpec.COLLAPSE_0 || spec == MobSpec.COLLAPSE_1);
    }

    private void addLamdaProjectile(Entity display) {
        display.addCommandTag(LamdaBoss.TAG);
        bossParts.add(display);
        world.spawnEntity(display);
    }

    private void removeLamdaProjectile(Entity display) {
        bossParts.remove(display);
        display.discard();
    }

    private List<Vec3d> golemMeleeCenters() {
        // The old swing scanned all active rigs with the golem's left-hand locator, including other golems.
        return chaosGolems.stream().filter(ChaosGolem::countsForRound).map(ChaosGolem::meleeCenter).toList();
    }

    private void spawn(MobSpec spec, Vec3d spawner, ArenaWindows.Window window, boolean exact) {
        MobEntity entity = switch (spec.kind) {
            case RESEARCHER -> EntityType.ZOMBIE_VILLAGER.create(world, SpawnReason.COMMAND);
            case WORM -> EntityType.SILVERFISH.create(world, SpawnReason.COMMAND);
            case CREEPER -> EntityType.SKELETON.create(world, SpawnReason.COMMAND);
            case NUCLEAR_CREEPER -> EntityType.CREEPER.create(world, SpawnReason.COMMAND);
            default -> EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
        };
        if (entity == null) throw new IllegalStateException("Could not create " + spec.id);
        var random = world.getRandom();
        var point = spec.kind == MobSpec.Kind.NUCLEAR_CREEPER ? CreeperCombat.NUCLEAR_SPAWN
                : exact ? spawner : spawner.add(random.nextBetween(-1, 1), 0, random.nextBetween(-1, 1));
        entity.refreshPositionAndAngles(point.x, point.y, point.z, 0, 0);
        entity.setPersistent();
        entity.setCanPickUpLoot(false);
        entity.addCommandTag(MATCH_ENTITY);
        entity.addCommandTag("zb.pl.round_mob");
        entity.addCommandTag("zb.pl.debug_clear_mob");
        var mob = new Mob(window, spec, hazardDamage);
        attribute(entity, EntityAttributes.MAX_HEALTH, spec.health / 10f);
        attribute(entity, EntityAttributes.ATTACK_DAMAGE, spec.attack);
        attribute(entity, EntityAttributes.MOVEMENT_SPEED, spec.speed / 100.0);
        attribute(entity, EntityAttributes.ARMOR, 0);
        attribute(entity, EntityAttributes.BURNING_TIME, 0);
        attribute(entity, EntityAttributes.SAFE_FALL_DISTANCE, 10);
        attribute(entity, EntityAttributes.KNOCKBACK_RESISTANCE, Math.max(0, Math.min(1, spec.knockResistance / 100.0)));
        entity.setHealth(entity.getMaxHealth());
        int initialArmor = 0;
        switch (spec.kind) {
            case NORMAL -> prepareZombie(entity, spec);
            case BIONIC -> prepareBionic(entity, spec.variant());
            case WORM -> prepareWorm(entity, spec);
            case RAINBOW -> rainbow.prepare(entity, spec);
            case CREATION, TERMINAL -> {
                creation.prepare(entity, spec);
                if (spec == MobSpec.COLLAPSE_0 || spec == MobSpec.COLLAPSE_1) GravityVortices.anchor(entity, true);
            }
            case SUPPORT -> support.prepare(entity, spec);
            case CREEPER -> {
                attribute(entity, EntityAttributes.SCALE, 0.8);
                entity.setSilent(true);
                hideNavigator(entity);
            }
            case NUCLEAR_CREEPER -> {
                entity.addCommandTag("cantslow");
                entity.addCommandTag("cantpuncher");
                GravityVortices.anchor(entity, true);
            }
            case RESEARCHER -> prepareResearcher((ZombieVillagerEntity) entity, spec);
            case AUTOMATION -> prepareAutomation(entity, spec);
            case EMPOWERED, SUPER_EMPOWERED -> initialArmor = prepareEmpowered(entity, spec);
            case CHAOS -> initialArmor = prepareChaos(entity, spec);
            case TNT_THROW, TNT_BURST -> prepareBomber(entity, spec.kind == MobSpec.Kind.TNT_BURST);
            case OBVIATE, DISPERSE -> {
                prepareAircraft(entity, spec);
                aircraft.add((ZombieEntity) entity, spec.kind == MobSpec.Kind.DISPERSE);
            }
            case GIANT -> {
                if (spec == MobSpec.GIANT || spec == MobSpec.GIANT_1 || spec == MobSpec.GIANT_2 || spec == MobSpec.GIANT_3) prepareGiant(entity, spec);
                else creation.prepare(entity, spec);
            }
            case ULTIMATE_CHAOS -> {
                prepareUltimate(entity);
                GravityVortices.anchor(entity, true);
                initialArmor = 30;
            }
        }
        mob.armor = new CombatArmor(initialArmor);
        mobs.put(entity, mob);
        if (!world.spawnEntity(entity)) {
            mobs.remove(entity);
            creation.removeFighter(entity);
            support.remove(entity, false);
            aircraft.remove(entity);
            throw new IllegalStateException("Could not spawn " + spec.id);
        }
        if (spec.kind == MobSpec.Kind.ULTIMATE_CHAOS) {
            mob.ultimate = new UltimateChaos(world, (ZombieEntity) entity, label -> {
                ultimateBars.add(label);
                world.spawnEntity(label);
            }, bombs, mob.armor, ultimateChaosElectric, ultimateChaosStorm, ultimateChaosDamage, ultimateChaosGenericDamage);
        }
        WaveMobNavigation.register(entity);
        creepers.add(entity, spec);
        GunModule.Target target = (shooter, gun, hit) -> hit(entity, mob, shooter, gun, hit);
        if (mob.ultimate != null) {
            guns.trackBoss(entity, target, spec.health, mob.armor, false, mob.ultimate::health, GunModule.TargetShape.STANDARD);
        } else {
            boolean floating = spec.kind == MobSpec.Kind.OBVIATE || spec.kind == MobSpec.Kind.DISPERSE;
            guns.track(entity, target, spec.health, mob.armor, floating,
                    () -> creepers.health(entity, mob.healthTenths(entity)),
                    spec.kind == MobSpec.Kind.GIANT ? GunModule.TargetShape.GIANT : GunModule.TargetShape.STANDARD);
        }
        if (spec.knockResistance < 0 || spec.knockResistance > 100) guns.gunResistance(entity, spec.knockResistance);
        portalMotion.register(entity, spec.id);
    }

    private void prepareBionic(MobEntity mob, int variant) {
        ActorVisibility.setCombatName(mob, Text.translatable("zb.zombie.name.bionicszombie").formatted(Formatting.WHITE));
        mob.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, 0xffffff));
        if (variant >= 1) mob.equipStack(EquipmentSlot.CHEST, dye(Items.LEATHER_CHESTPLATE, 0xffffff));
        if (variant >= 2) mob.equipStack(EquipmentSlot.FEET, dye(Items.LEATHER_BOOTS, 0xffffff));
        if (variant >= 3) mob.equipStack(EquipmentSlot.HEAD, dye(Items.LEATHER_HELMET, 0xffffff));
        var sword = decorative(List.of(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD).get(variant));
        sword.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        mob.equipStack(EquipmentSlot.MAINHAND, sword);
        for (var slot : EquipmentSlot.values()) mob.setEquipmentDropChance(slot, 0);
    }

    private void prepareWorm(MobEntity mob, MobSpec spec) {
        int stage = switch (spec) {
            case WORM_GAMMA -> 1;
            case WORM_BETA -> 2;
            case WORM_ALPHA -> 3;
            default -> 0;
        };
        ActorVisibility.setCombatName(mob, Text.translatable("zb.zombie.name.worm." + stage).formatted(Formatting.GRAY));
        attribute(mob, EntityAttributes.SCALE, 1 << stage);
        hideNavigator(mob);
        mob.setGlowing(true);
        mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, StatusEffectInstance.INFINITE, 0, false, false));
    }

    private static void hideNavigator(MobEntity mob) {
        ActorVisibility.hide(mob);
    }

    private void prepareZombie(MobEntity entity, MobSpec spec) {
        var random = world.getRandom();
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.normalzombie").formatted(Formatting.GRAY));
        int tier = spec.variant();
        if (tier >= 3) {
            boolean iron = tier >= 5;
            entity.equipStack(EquipmentSlot.CHEST, decorative(iron ? Items.IRON_CHESTPLATE : Items.CHAINMAIL_CHESTPLATE));
            entity.equipStack(EquipmentSlot.LEGS, decorative(iron ? Items.IRON_LEGGINGS : Items.CHAINMAIL_LEGGINGS));
            if (tier == 4 || tier == 7) entity.equipStack(EquipmentSlot.FEET, decorative(iron ? Items.IRON_BOOTS : Items.CHAINMAIL_BOOTS));
        } else {
            entity.equipStack(EquipmentSlot.LEGS, zombieLeather(Items.LEATHER_LEGGINGS));
            if (tier >= 1) entity.equipStack(EquipmentSlot.CHEST, zombieLeather(Items.LEATHER_CHESTPLATE));
            if (tier == 2) entity.equipStack(EquipmentSlot.FEET, zombieLeather(Items.LEATHER_BOOTS));
        }
        int roll = random.nextInt(11);
        switch (spec) {
            case ZOMBIE_0, ZOMBIE_1 -> {
                if (roll < 10) entity.equipStack(EquipmentSlot.MAINHAND,
                        decorative(roll >= (spec == MobSpec.ZOMBIE_1 ? 8 : 9) ? Items.STONE_AXE : Items.WOODEN_AXE));
            }
            case ZOMBIE_2 -> {
                if (roll < 10) entity.equipStack(roll < 8 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND, decorative(Items.STONE_AXE));
            }
            case ZOMBIE_3, ZOMBIE_4, ZOMBIE_5 -> {
                if (tier == 3 || roll < 10) entity.equipStack(EquipmentSlot.MAINHAND,
                        decorative(roll == 8 || roll == 9 ? Items.IRON_AXE : Items.STONE_AXE));
            }
            case ZOMBIE_6, ZOMBIE_7 -> {
                if (roll < 10) entity.equipStack(EquipmentSlot.MAINHAND, decorative(tier == 7 && roll == 9 ? Items.DIAMOND_AXE : Items.IRON_AXE));
            }
            default -> throw new IllegalArgumentException("Unexpected normal zombie " + spec);
        }
    }

    private ItemStack zombieLeather(Item item) {
        return dye(item, ZOMBIE_COLORS[world.getRandom().nextInt(ZOMBIE_COLORS.length)]);
    }

    private static ItemStack decorative(Item item) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        return stack;
    }

    private void prepareResearcher(ZombieVillagerEntity entity, MobSpec spec) {
        var random = world.getRandom();
        entity.setVillagerData(entity.getVillagerData().withType(world.getRegistryManager(), VillagerType.PLAINS)
                .withProfession(world.getRegistryManager(), VillagerProfession.LIBRARIAN).withLevel(2));
        boolean baby = random.nextInt(11) <= spec.variant() + 1;
        entity.setBaby(baby);
        attribute(entity, EntityAttributes.SCALE, 0.8);
        attribute(entity, EntityAttributes.MOVEMENT_SPEED, (spec.speed - (baby ? spec == MobSpec.RESEARCHER_3 ? 6 : 7 : 0)) / 100.0);
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.researcher").formatted(Formatting.WHITE));
        entity.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.WHITE_STAINED_GLASS));
        entity.equipStack(EquipmentSlot.CHEST, dye(Items.LEATHER_CHESTPLATE, RESEARCHER_COLORS[random.nextInt(RESEARCHER_COLORS.length)]));
        entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(RESEARCHER_ITEMS[random.nextInt(RESEARCHER_ITEMS.length)]));
    }

    private void prepareAutomation(MobEntity entity, MobSpec spec) {
        int tier = spec.variant();
        int[] colors = {0x3d8e18, 0x1b8aa0, 0x1bc699, 0x2f7f30, 0x0c1f8c, 0x410581, 0x810505};
        int[] dyed = {9945371, 687259, 2543553, 2055197, 7807, 5111935, 10816267};
        var material = switch (tier) {
            case 1, 2 -> ArmorTrimMaterials.DIAMOND;
            case 4 -> ArmorTrimMaterials.LAPIS;
            case 5 -> ArmorTrimMaterials.AMETHYST;
            case 6 -> ArmorTrimMaterials.REDSTONE;
            default -> ArmorTrimMaterials.EMERALD;
        };
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.automation").withColor(colors[tier]));
        entity.equipStack(EquipmentSlot.HEAD, dye(Items.LEATHER_HELMET, dyed[tier]));
        entity.equipStack(EquipmentSlot.CHEST, ironTrim(Items.IRON_CHESTPLATE, material, ArmorTrimPatterns.DUNE));
        entity.equipStack(EquipmentSlot.LEGS, ironTrim(Items.IRON_LEGGINGS, material, ArmorTrimPatterns.SNOUT));
        var boots = new ItemStack(Items.IRON_BOOTS);
        boots.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        entity.equipStack(EquipmentSlot.FEET, boots);
    }

    private ItemStack ironTrim(Item item, RegistryKey<ArmorTrimMaterial> material, RegistryKey<ArmorTrimPattern> pattern) {
        var equipment = new ItemStack(item);
        equipment.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        var registries = world.getRegistryManager();
        equipment.set(DataComponentTypes.TRIM, new ArmorTrim(registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(material),
                registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(pattern)));
        return equipment;
    }

    private int prepareEmpowered(MobEntity entity, MobSpec spec) {
        int variant = world.getRandom().nextInt(3);
        boolean stronger = spec.kind == MobSpec.Kind.SUPER_EMPOWERED;
        int color = (stronger ? SUPER_EMPOWERED_COLORS : EMPOWERED_COLORS)[variant];
        ActorVisibility.setCombatName(entity, Text.translatable(stronger ? "zb.zombie.name.superempowered" : "zb.zombie.name.empowered")
                .formatted(stronger ? Formatting.DARK_RED : Formatting.RED));
        attribute(entity, EntityAttributes.MOVEMENT_SPEED, (spec.speed + variant) / 100.0);
        entity.equipStack(EquipmentSlot.CHEST, dye(Items.LEATHER_CHESTPLATE, color));
        entity.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, color));
        entity.equipStack(EquipmentSlot.FEET, dye(Items.LEATHER_BOOTS, color));
        var axe = new ItemStack(Items.DIAMOND_AXE);
        axe.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        entity.equipStack(EquipmentSlot.MAINHAND, axe);
        return 20 * variant;
    }

    private int prepareChaos(MobEntity entity, MobSpec spec) {
        int variant = world.getRandom().nextInt(3);
        int[][] colors = {{16101809, 15360610, 15743289}, {16760253, 16734810, 15671328}, {16756398, 16736095, 16711680}};
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.chaoszombie").withColor(0xff4d4d));
        attribute(entity, EntityAttributes.MOVEMENT_SPEED, (spec.speed + variant) / 100.0);
        entity.equipStack(EquipmentSlot.HEAD, dye(Items.LEATHER_HELMET, 16772846));
        entity.equipStack(EquipmentSlot.CHEST, dye(Items.LEATHER_CHESTPLATE, colors[variant][0]));
        entity.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, colors[variant][1]));
        entity.equipStack(EquipmentSlot.FEET, dye(Items.LEATHER_BOOTS, colors[variant][2]));
        entity.equipStack(EquipmentSlot.MAINHAND, decorative(Items.DIAMOND_SWORD));
        return variant * 20;
    }

    private void prepareBomber(MobEntity entity, boolean burst) {
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.bomber").formatted(Formatting.YELLOW));
        entity.equipStack(EquipmentSlot.HEAD, decorative(Items.TNT));
        entity.equipStack(EquipmentSlot.CHEST, dye(Items.LEATHER_CHESTPLATE, burst ? 16176646 : 14633739));
        entity.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, burst ? 16775895 : 16773079));
        entity.equipStack(EquipmentSlot.FEET, dye(Items.LEATHER_BOOTS, 16774610));
        var held = decorative(Items.TNT);
        if (!burst) {
            var registry = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            held.addEnchantment(registry.getOrThrow(net.minecraft.enchantment.Enchantments.KNOCKBACK), 3);
            held.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        }
        entity.equipStack(EquipmentSlot.MAINHAND, held);
        if (burst) entity.equipStack(EquipmentSlot.OFFHAND, decorative(Items.TNT));
    }

    private void prepareAircraft(MobEntity entity, MobSpec spec) {
        boolean disperse = spec.kind == MobSpec.Kind.DISPERSE;
        hideNavigator(entity);
        entity.setSilent(true);
        entity.setBaby(!disperse);
        ActorVisibility.setCombatName(entity, Text.translatable(disperse ? "zb.zombie.name.disperse" : "zb.zombie.name.obviate").formatted(Formatting.DARK_PURPLE));
        attribute(entity, EntityAttributes.SCALE, disperse ? 1 : 1.2);
        attribute(entity, EntityAttributes.GRAVITY, disperse || spec.variant() == 2 ? 0.004 : 0.06);
        entity.equipStack(EquipmentSlot.HEAD, AircraftCombat.head(disperse));
        var chest = ironTrim(Items.IRON_CHESTPLATE, ArmorTrimMaterials.AMETHYST, ArmorTrimPatterns.EYE);
        chest.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT)
                .getOrThrow(net.minecraft.enchantment.Enchantments.PROTECTION), 1);
        chest.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        entity.equipStack(EquipmentSlot.CHEST, chest);
        entity.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, disperse ? 7804810 : 12619210));
    }

    private void prepareUltimate(MobEntity entity) {
        entity.setInvulnerable(true);
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.ultimatechaoszombie").formatted(Formatting.RED));
        entity.equipStack(EquipmentSlot.HEAD, dye(Items.LEATHER_HELMET, 16711680));
        entity.equipStack(EquipmentSlot.CHEST, decorative(Items.IRON_CHESTPLATE));
        entity.equipStack(EquipmentSlot.LEGS, dye(Items.LEATHER_LEGGINGS, 16767963));
        entity.equipStack(EquipmentSlot.FEET, dye(Items.LEATHER_BOOTS, 16711680));
        entity.equipStack(EquipmentSlot.MAINHAND, decorative(Items.DIAMOND_SWORD));
    }

    private void prepareGiant(MobEntity entity, MobSpec spec) {
        ActorVisibility.setCombatName(entity, Text.translatable("zb.zombie.name.giant").formatted(Formatting.DARK_AQUA));
        attribute(entity, EntityAttributes.SCALE, 6);
        var kit = switch (spec) {
            case GIANT_1 -> List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
            case GIANT_2 -> List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
            case GIANT_3 -> List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
            default -> List.of(Items.AIR, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);
        };
        var slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        for (int index = 0; index < slots.size(); index++) entity.equipStack(slots.get(index), decorative(kit.get(index)));
        world.playSound(null, 300, 99, 124, net.minecraft.sound.SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE,
                net.minecraft.sound.SoundCategory.RECORDS, 10, 0);
    }

    public void armAshSuicide(MobEntity mob) { nether.armAshSuicide(mob); }

    public void tick(List<ServerPlayerEntity> activePlayers, int round) {
        this.activePlayers = activePlayers;
        if (ultimateDefeated) {
            ultimateDefeated = false;
            if (round == 20) finishRoundTwentyEnemies();
        }
        launches.tick();
        portalMotion.tick();
        aircraft.tick(activePlayers);
        nether.tick(activePlayers, round);
        creation.tick(activePlayers);
        creepers.tick(activePlayers);
        rainbow.tick(activePlayers);
        bombs.tick(activePlayers);
        golemGroundWaves.removeIf(wave -> !wave.tick(activePlayers));
        chaosGolems.forEach(golem -> golem.tick(activePlayers));
        chaosGolems.removeIf(golem -> !golem.alive());
        lamdaOrdnance.tick(activePlayers);
        lamdas.forEach(boss -> boss.tick(activePlayers));
        lamdas.removeIf(boss -> !boss.alive());
        support.beforeFighters(activePlayers);
        var hatched = new ArrayList<WormSpawn>();
        for (var iterator = mobs.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            var entity = entry.getKey();
            var mob = entry.getValue();
            if (entity.isRemoved() || !entity.isAlive()) {
                guns.untrack(entity);
                aircraft.remove(entity);
                if (entity.getHealth() <= 0) finishMobDeath(entity, mob, hatched::add);
                else {
                    creation.removeFighter(entity);
                    creepers.death(entity, activePlayers);
                    support.remove(entity, false);
                }
                rainbow.remove(entity);
                if (mob.ultimate != null) mob.ultimate.finishRemoval(activePlayers);
                WaveMobNavigation.remove(entity);
                iterator.remove();
                continue;
            }
            if (guns.captive(entity)) continue;
            if (!mob.inside && mob.window != null) mob.inside = windows.route(mob.window, entity);
            if (mob.ultimate != null) mob.ultimate.tick(activePlayers);
            creation.tickFighter(entity, activePlayers);
            creepers.tickFighter(entity, activePlayers);
            rainbow.tickFighter(entity, activePlayers);
            support.tick(entity, activePlayers);
            aircraft.tickFighter(entity, activePlayers);
            if (entity instanceof ZombieEntity zombie && (mob.spec.kind != MobSpec.Kind.GIANT || !creation.owns(entity))) {
                mob.skills.tick(world, zombie, activePlayers, bombs);
            }
        }
        creation.drawRamparts();
        ultimateChaosElectric.tick(activePlayers);
        ultimateChaosStorm.tick(activePlayers);
        hatched.forEach(this::spawnWorm);
        support.afterWaveTick(activePlayers);
    }

    public void purify() {
        nether.purify();
        for (var mob : mobs.keySet()) {
            if (!creepers.usesHealth(mob) && mobs.get(mob).spec != MobSpec.FUSION) mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
        }
    }

    public boolean hasScheduledDrop(LivingEntity entity) {
        var mob = mobs.get(entity);
        return mob != null ? mob.drop != null : nether.hasScheduledDrop(entity);
    }

    public boolean assignDrop(Powerup effect, Vec3d origin) {
        var regular = mobs.keySet().stream().filter(mob -> mobs.get(mob).drop == null && mob.isAlive())
                .min(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(origin))).orElse(null);
        var warm = nether.dropCandidate(origin);
        if (warm != null && (regular == null || warm.squaredDistanceTo(origin) < regular.squaredDistanceTo(origin))) {
            nether.assignDrop(warm, effect);
            return true;
        }
        if (regular == null) return false;
        mobs.get(regular).drop = effect;
        return true;
    }

    public void slash(ServerPlayerEntity player, Entity target) {
        if (lamdas.stream().anyMatch(boss -> boss.slash(player, target)) || creation.slash(player, target)
                || nether.slash(player, target) || bombs.slash(player, target)) {
            player.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
            return;
        }
        if (target instanceof MobEntity mob && mobs.containsKey(mob) && mob.isAlive()) {
            var targetMob = mobs.get(mob);
            if (!creation.shielded(mob)) {
                damage(mob, targetMob, player, targetMob.armor.reduce(60), 10, false, null);
            }
            player.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
        }
    }

    public int alive() {
        return mobs.size() + nether.count() + (int) chaosGolems.stream().filter(ChaosGolem::countsForRound).count()
                + (int) lamdas.stream().filter(LamdaBoss::countsForRound).count();
    }

    /** The eye selector counted mob actors, including weapons and hitboxes outside the round total. */
    public int observerEnemyCount() {
        int waveBodies = (int) mobs.keySet().stream().filter(MobEntity::isAlive).count();
        return waveBodies + nether.count() + (int) chaosGolems.stream().filter(ChaosGolem::countsForRound).count()
                + lamdas.stream().filter(LamdaBoss::countsForRound).mapToInt(LamdaBoss::observerBodies).sum()
                + creepers.observerVisuals() + creation.observerWeapons() + bombs.observerWeapons();
    }

    public List<LivingEntity> floorActors() {
        List<LivingEntity> actors = new ArrayList<>();
        for (var mob : mobs.keySet()) if (mob.isAlive() && !guns.captive(mob)) actors.add(mob);
        nether.collectFloorActors(actors);
        return actors;
    }

    public int flames() {
        return nether.flames();
    }

    public int guardianBlazes() { return nether.guardianBlazes(); }

    public void spawnGuardianBlazes(int count, boolean firstRecession) {
        for (int index = 0; index < count; index++) nether.spawnGuardianBlaze(new Vec3d(300.5, 100, 127.5), firstRecession);
    }

    public void clearGuardianBlazes() { nether.clearGuardianBlazes(); }

    public int kills(UUID player) { return kills.getOrDefault(player, 0) + nether.kills(player); }

    public int debugClearMobs() {
        creation.debugReleaseRamparts();
        return guns.debugClearTargets();
    }

    public void clearNetherEncounterMobs() { nether.clearActive(); }

    public void transitionRound() {
        creation.debugReleaseRamparts();
        nether.transitionRound();
        chaosGolems.forEach(ChaosGolem::retire);
        lamdas.forEach(LamdaBoss::retire);
        for (var entry : List.copyOf(mobs.entrySet())) {
            var entity = entry.getKey();
            var mob = entry.getValue();
            if (entity.isAlive()) {
                if (creepers.usesHealth(entity)) finishNuclearDeath(entity, mob, null);
                else if (mob.ultimate != null) {
                    mob.ultimate.finishDeath(activePlayers);
                    releaseScheduledDrop(entity, mob);
                    entity.discard();
                } else {
                    entity.setHealth(0);
                    entity.onDeath(world.getDamageSources().generic());
                    // Do not hatch a new wave actor while the old one is being removed.
                    finishMobDeath(entity, mob, child -> { });
                }
            }
            guns.untrack(entity);
            WaveMobNavigation.remove(entity);
        }
        clearWaveEffects();
        mobs.clear();
        ultimateDefeated = false;
    }

    private void clearWaveEffects() {
        launches.clear();
        portalMotion.clear();
        golemGroundWaves.clear();
        lamdaOrdnance.clear();
        bombs.clear();
        ultimateChaosElectric.clear();
        ultimateChaosStorm.clear();
        aircraft.clear();
        creation.clear();
        creepers.clear();
        rainbow.clear();
        support.clear();
        ultimateBars.forEach(Entity::discard);
        ultimateBars.clear();
    }

    public void clear() {
        chaosGolems.forEach(ChaosGolem::discard);
        chaosGolems.clear();
        lamdas.forEach(LamdaBoss::discard);
        lamdas.clear();
        nether.clear();
        clearWaveEffects();
        mobs.forEach((entity, mob) -> {
            if (mob.ultimate != null) mob.ultimate.clear();
            guns.untrack(entity);
            WaveMobNavigation.remove(entity);
            entity.discard();
        });
        mobs.clear();
        kills.clear();
        ultimateDefeated = false;
    }

    public void onLoad(Entity entity) {
        bombs.onLoad(entity);
        ultimateChaosStorm.onLoad(entity);
        aircraft.onLoad(entity);
        nether.onLoad(entity);
        creation.onLoad(entity);
        creepers.onLoad(entity);
        rainbow.onLoad(entity);
        if (entity.getCommandTags().contains(UltimateChaos.BAR_TAG) && !ultimateBars.contains(entity)) entity.discard();
        if ((entity.getCommandTags().contains(ChaosGolem.TAG) || entity.getCommandTags().contains(LamdaBoss.TAG)) && !bossParts.contains(entity)) entity.discard();
        if (entity.getCommandTags().contains(MATCH_ENTITY) && !mobs.containsKey(entity)) {
            WaveMobNavigation.remove(entity);
            entity.discard();
        }
    }

    private void hit(MobEntity entity, Mob mob, ServerPlayerEntity shooter, CombatStrike gun, EntityHitResult impact) {
        boolean critical = gun.isGun() && GunModule.criticalHit(impact);
        int heat = firepowerPercent.getAsInt();
        int damage = gun.healthDamage(mob.armor, heat, critical, mob.spec.critical);
        damage(entity, mob, shooter, damage, critical ? gun.criticalGold() : gun.hitGold(), critical, gun);
    }

    private void damage(MobEntity entity, Mob mob, ServerPlayerEntity attacker, int healthDamage, int gold,
                        boolean critical, CombatStrike strike) {
        boolean gunHit = strike != null && strike.isGun();
        boolean instantKill = powerups.active(Powerup.INSTAKILL) && (strike == null || strike.allowsInstantKill());
        if (creepers.usesHealth(entity)) {
            if (!creepers.hittable(entity)) return;
            int amount = instantKill ? mob.spec.health : healthDamage;
            creepers.hit(entity, attacker, amount, gunHit);
            if (gunHit) guns.recordCombatHit(attacker, critical);
            CombatFeedback.reward(economy, attacker, powerups.gold(gold), critical, strike);
            if (creepers.depleted(entity)) finishNuclearDeath(entity, mob, attacker);
            return;
        }
        if (mob.ultimate != null) {
            if (mob.ultimate.dead()) return;
            mob.ultimate.damage(healthDamage);
            MobHealthView.sync(entity, mob.ultimate.health(), mob.spec.health);
            CombatFeedback.hurt(world, entity, attacker, strike);
            if (gunHit) guns.recordCombatHit(attacker, critical);
            CombatFeedback.reward(economy, attacker, powerups.gold(gold), critical, strike);
            if (mob.ultimate.dead()) {
                if (attacker != null) kills.merge(attacker.getUuid(), 1, Integer::sum);
                releaseScheduledDrop(entity, mob);
                mob.ultimate.finishDeath(activePlayers);
                ultimateDefeated = true;
                entity.discard();
            }
            return;
        }
        boolean instant = mob.spec.kind != MobSpec.Kind.GIANT && mob.spec.kind != MobSpec.Kind.TERMINAL && instantKill;
        float damage = instant ? entity.getHealth() + entity.getAbsorptionAmount() + 1
                : healthDamage / 10.0f;
        if (aircraft.crashing(entity)) return;
        if (aircraft.owns(entity) && damage >= entity.getHealth()) {
            if (!aircraft.crash(entity)) return;
            if (gunHit) guns.recordCombatHit(attacker, critical);
            if (attacker != null) kills.merge(attacker.getUuid(), 1, Integer::sum);
            if (mob.drop != null) powerups.dropFromMonster(mob.drop, entity.getPos());
            CombatFeedback.reward(economy, attacker, powerups.gold(instant ? 50 : gold), critical, strike);
            return;
        }
        var source = attacker == null ? world.getDamageSources().generic() : world.getDamageSources().playerAttack(attacker);
        if (strike != null && !strike.showsHurtFeedback()) {
            if (damage <= 0) return;
            entity.setHealth(entity.getHealth() - damage);
            if (!entity.isAlive()) entity.onDeath(source);
        } else {
            entity.timeUntilRegen = 0;
            if (!entity.damage(world, source, damage)) return;
        }
        creation.hurt(entity);
        if (entity.isAlive()) {
            creepers.hit(entity, attacker, healthDamage, gunHit);
            support.onHit(entity);
            aircraft.hurt(entity);
        }
        if (gunHit) guns.recordCombatHit(attacker, critical);
        if (!entity.isAlive()) {
            if (attacker != null) kills.merge(attacker.getUuid(), 1, Integer::sum);
            finishMobDeath(entity, mob, this::spawnWorm);
        } else if (entity instanceof ZombieEntity zombie) mob.skills.hit(world, zombie, bombs);
        CombatFeedback.reward(economy, attacker, powerups.gold(instant ? 50 : gold), critical, strike);
    }

    private void finishRoundTwentyEnemies() {
        bombs.clearPlanted();
        for (var entry : List.copyOf(mobs.entrySet())) {
            var entity = entry.getKey();
            if (!entity.isAlive() || entry.getValue().ultimate != null) continue;
            entity.kill(world);
            finishMobDeath(entity, entry.getValue(), this::spawnWorm);
        }
    }

    private void finishMobDeath(MobEntity entity, Mob mob, Consumer<WormSpawn> hatch) {
        if (mob.deathResolved) return;
        mob.deathResolved = true;
        releaseScheduledDrop(entity, mob);
        creation.death(entity);
        creepers.death(entity, activePlayers);
        support.remove(entity, true);
        if (entity instanceof ZombieEntity zombie) mob.skills.death(world, zombie, activePlayers, bombs);
        var child = mob.spec.wormChild();
        if (child != null) hatch.accept(new WormSpawn(child, entity.getPos()));
    }

    private void finishNuclearDeath(MobEntity entity, Mob mob, ServerPlayerEntity attacker) {
        releaseScheduledDrop(entity, mob);
        if (attacker != null) {
            kills.merge(attacker.getUuid(), 1, Integer::sum);
            creepers.announceNuclearKill(attacker);
        }
        creepers.death(entity, activePlayers);
        entity.discard();
    }

    private void releaseScheduledDrop(MobEntity entity, Mob mob) {
        if (mob.drop == null) return;
        Powerup effect = mob.drop;
        mob.drop = null;
        powerups.dropFromMonster(effect, entity.getPos());
    }

    private void spawnWorm(WormSpawn child) { spawn(child.spec, child.position, null, true); }

    private void creeperBlast(MobEntity source, Vec3d at, boolean lightning) {
        int radius = lightning ? 5 : 3;
        for (var entry : mobs.entrySet()) {
            var target = entry.getKey();
            if (target == source || !target.isAlive() || creation.shielded(target)) continue;
            double distance = target.squaredDistanceTo(at);
            if (distance > radius * radius) continue;
            if (!creepers.usesHealth(target) && entry.getValue().spec.kind != MobSpec.Kind.GIANT
                    && entry.getValue().spec.kind != MobSpec.Kind.TERMINAL) {
                Vec3d impulse = CreeperCombat.blastMobMotion(at, target.getPos());
                target.setVelocity(impulse);
                target.velocityModified = true;
            }
            int tiers = 1 + (distance <= (lightning ? 9 : 4) ? 1 : 0) + (distance <= 1 ? 1 : 0);
            float amount = tiers * (lightning ? 40 : 20);
            var mob = entry.getValue();
            if (creepers.blastDamage(target, (int) (amount * 10))) {
                if (creepers.depleted(target)) finishNuclearDeath(target, mob, null);
            } else {
                target.setHealth(target.getHealth() - amount);
            }
        }
    }

    private static ItemStack dye(Item item, int color) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color));
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        return stack;
    }

    private static void attribute(MobEntity entity, RegistryEntry<EntityAttribute> key, double value) {
        var attribute = entity.getAttributeInstance(key);
        if (attribute != null) attribute.setBaseValue(value);
    }

    private record WormSpawn(MobSpec spec, Vec3d position) {}

    private static final class Mob {
        final ArenaWindows.Window window;
        final MobSpec spec;
        final MobSkills skills;
        CombatArmor armor;
        UltimateChaos ultimate;
        Powerup drop;
        boolean inside;
        boolean deathResolved;

        Mob(ArenaWindows.Window window, MobSpec spec, MapHazardDamage.Router damage) {
            this.window = window;
            this.spec = spec;
            this.skills = new MobSkills(spec, damage);
        }

        int healthTenths(MobEntity entity) { return Math.round(entity.getHealth() * 10); }
    }
}
