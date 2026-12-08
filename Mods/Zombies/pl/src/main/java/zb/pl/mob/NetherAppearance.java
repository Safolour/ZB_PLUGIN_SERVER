package zb.pl.mob;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.Optional;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterials;
import net.minecraft.item.equipment.trim.ArmorTrimPatterns;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import zb.pl.presentation.ActorVisibility;

/** Entity types, equipment and attributes belonging to the lab's Nether waves. */
final class NetherAppearance {
    private static final String GUARD_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzI0ZTc4MjEzNDE4MWVlMmMwZjM2Yzg2NDdhOTJhNDRhNDVlZGMyMTZjMDVlZmNhNmZiZGMwM2NkZjEzMDMxMCJ9fX0=";
    private static final String BOMB_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjU3MWJhZDQwN2UyMTg1NDIyMTZhYmQwNjQ2NmI4YTk4N2RkMTg0NWM1NzViN2Y4YTRmZTIxYWM4ZGYzIn19fQ==";

    private static final String WARPED_GUARD_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNGY4YjJmMTNiNzM0MGY3NzQ0NTRkODIwOWU1ZmYyZTIxZGYzMzg1ZGY1MmJmMzE4YjJmNjJjNjJhMTI4NGM0OSJ9fX0=";
    private static final String TELEPORTER_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYjRiYWE5ZGNmODQyNTU3ODJiNTcyMjM1NzQzNzllNDJjMjM1MGYzYjg4ODE5YmE1YWVmZGRhNGVjMGU3In19fQ==";

    private static final String MELT_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZGRiZjhmNmNjZWZkOWU5Y2Y0NWNiYzIzZGI1ODFkYjI4OGM4MmRmOTQxZWYxZTNhMTZmMTgyYTY1ZTE4ZDIifX19";
    private static final String FOLLOWER_SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzg5NTdkNTAyM2M5MzdjNGM0MWFhMjQxMmQ0MzQxMGJkYTIzY2Y3OWE5ZjZhYjM2Yjc2ZmVmMmQ3YzQyOSJ9fX0=";

    private NetherAppearance() {}

    /** A legacy size change retained the combat attributes already saved on the entity. */
    static void resizeMagma(SlimeEntity cube, int nativeSize) {
        var movement = cube.getAttributeBaseValue(EntityAttributes.MOVEMENT_SPEED);
        var attack = cube.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE);
        var armor = cube.getAttributeBaseValue(EntityAttributes.ARMOR);
        var maximum = cube.getAttributeBaseValue(EntityAttributes.MAX_HEALTH);
        cube.setSize(nativeSize, false);
        attribute(cube, EntityAttributes.MOVEMENT_SPEED, movement);
        attribute(cube, EntityAttributes.ATTACK_DAMAGE, attack);
        attribute(cube, EntityAttributes.ARMOR, armor);
        attribute(cube, EntityAttributes.MAX_HEALTH, maximum);
    }

    static MobEntity create(ServerWorld world, NetherSpec spec) {
        var type = switch (spec.kind) {
            case SKELETON -> EntityType.SKELETON;
            case STRAY, SPIRIT_ARCHER -> EntityType.STRAY;
            case ASH_SKELETON, ASH_WIZARD -> EntityType.WITHER_SKELETON;
            case SUICIDE -> EntityType.HUSK;
            case METEOR -> EntityType.STRIDER;
            case DROPSHIP, SPIRIT_GHAST -> EntityType.GHAST;
            case BLAZE -> EntityType.BLAZE;
            case MAGMA, MAGMA_BOSS -> EntityType.MAGMA_CUBE;
            default -> EntityType.ZOMBIE;
        };
        var mob = type.create(world, SpawnReason.COMMAND);
        if (mob == null) throw new IllegalStateException("Cannot create PL enemy " + spec.id);
        mob.setPersistent();
        mob.setCanPickUpLoot(false);
        if (mob instanceof SlimeEntity cube) cube.setSize(1, true);
        attribute(mob, EntityAttributes.ATTACK_DAMAGE, spec.attack);
        if (spec.speed != 0) attribute(mob, EntityAttributes.MOVEMENT_SPEED, spec.speed / 100.0);
        attribute(mob, EntityAttributes.ARMOR, 0);
        attribute(mob, EntityAttributes.SAFE_FALL_DISTANCE, 10);
        attribute(mob, EntityAttributes.KNOCKBACK_RESISTANCE, Math.clamp(spec.resistance / 100.0, 0, 1));
        attribute(mob, EntityAttributes.BURNING_TIME, 0);
        ActorVisibility.setCombatName(mob, name(spec));
        switch (spec.kind) {
            case FIRE_ZOMBIE -> {
                leather(mob, 16755200, 16755200, 16755200);
                mob.getEquippedStack(EquipmentSlot.FEET).set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                var stick = decorative(Items.BLAZE_ROD);
                stick.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT), 1);
                mob.equipStack(EquipmentSlot.MAINHAND, stick);
            }
            case SKELETON -> {
                var helmet = dyed(Items.LEATHER_HELMET, spec.variant() == 0 ? 16756224 : 16740096);
                helmet.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                mob.equipStack(EquipmentSlot.HEAD, helmet);
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.FIRE_CHARGE));
            }
            case GUARD -> {
                mob.equipStack(EquipmentSlot.HEAD, head(GUARD_SKIN));
                leather(mob, 13959682, 10878976, 9764864);
            }
            case FLAME -> {
                prepareFlame(mob);
                attribute(mob, EntityAttributes.BURNING_TIME, Integer.MAX_VALUE);
            }
            case BOMBER -> {
                mob.equipStack(EquipmentSlot.HEAD, decorative(Items.TNT));
                var chest = decorative(Items.NETHERITE_CHESTPLATE);
                var registries = world.getRegistryManager();
                chest.set(DataComponentTypes.TRIM, new ArmorTrim(
                        registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(ArmorTrimMaterials.REDSTONE),
                        registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(ArmorTrimPatterns.BOLT)));
                mob.equipStack(EquipmentSlot.CHEST, chest);
                mob.equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 16776701));
                mob.equipStack(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 9109504));
                var bomb = bomberHead();
                bomb.addEnchantment(registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK), 2);
                bomb.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
                mob.equipStack(EquipmentSlot.MAINHAND, bomb);
            }
            case DROPSHIP -> {
                mob.addCommandTag("cantpuncher");
                attribute(mob, EntityAttributes.SCALE, 0.5);
                mob.setAiDisabled(true);
                mob.setNoGravity(true);
            }
            case BLAZE -> {
                mob.setAiDisabled(true);
                mob.setNoGravity(true);
            }
            case MAGMA_BOSS -> {
                mob.addCommandTag("cantpuncher");
                mob.setAiDisabled(true);
            }
            case SOUL_FIRE -> {
                boolean first = spec.variant() == 0;
                if (first) leather(mob, 38774, 164794, 83579);
                else leather(mob, 33125, 29604, 13404);
                mob.getEquippedStack(EquipmentSlot.FEET).set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                var hoe = decorative(first ? Items.DIAMOND_HOE : Items.NETHERITE_HOE);
                hoe.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK), 1);
                mob.equipStack(EquipmentSlot.MAINHAND, hoe);
            }
            case STRAY -> {
                var helmet = dyed(Items.LEATHER_HELMET, 299397);
                helmet.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                mob.equipStack(EquipmentSlot.HEAD, helmet);
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.ENDER_EYE));
            }
            case WARPED_GUARD -> {
                mob.equipStack(EquipmentSlot.HEAD, head(WARPED_GUARD_SKIN));
                leather(mob, 52443, 38576, 28270);
                if (spec.variant() == 1) {
                    var chest = decorative(Items.DIAMOND_CHESTPLATE);
                    var registries = world.getRegistryManager();
                    chest.set(DataComponentTypes.TRIM, new ArmorTrim(
                            registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(ArmorTrimMaterials.LAPIS),
                            registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(ArmorTrimPatterns.FLOW)));
                    mob.equipStack(EquipmentSlot.CHEST, chest);
                }
            }
            case SOUL_FLAME -> prepareFlame(mob);
            case TELEPORTER -> {
                mob.equipStack(EquipmentSlot.HEAD, head(TELEPORTER_SKIN));
                leather(mob, 7616924, 7616924, 7616924);
                var registries = world.getRegistryManager();
                var trim = new ArmorTrim(registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(ArmorTrimMaterials.AMETHYST),
                        registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(ArmorTrimPatterns.COAST));
                for (var slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    mob.getEquippedStack(slot).set(DataComponentTypes.TRIM, trim);
                }
                var armor = decorative(Items.IRON_HORSE_ARMOR);
                armor.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                mob.equipStack(EquipmentSlot.MAINHAND, armor);
            }
            case MELT -> {
                mob.equipStack(EquipmentSlot.HEAD, head(MELT_SKIN));
                leather(mob, 16769093, 16769093, 16769093);
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.GOLDEN_SWORD));
            }
            case ASH_SKELETON -> {
                mob.equipStack(EquipmentSlot.HEAD, glowing(dyed(Items.LEATHER_HELMET, 10485760)));
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.MOJANG_BANNER_PATTERN));
            }
            case ASH_WIZARD -> {
                mob.equipStack(EquipmentSlot.HEAD, glowing(dyed(Items.LEATHER_HELMET, 8920225)));
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(spec.variant() == 0 ? Items.DIAMOND_SHOVEL : Items.NETHERITE_SHOVEL));
            }
            case SUICIDE -> {
                var kit = new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
                equipTrimmed(world, mob, kit, null, ArmorTrimMaterials.GOLD, ArmorTrimPatterns.SPIRE);
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.NETHERITE_SWORD));
            }
            case METEOR -> {
                mob.setAiDisabled(true);
                mob.setNoGravity(true);
                mob.setInvulnerable(true);
            }
            case ASHES, SOUL -> {
                mob.setSilent(true);
                ActorVisibility.hide(mob);
            }
            case SPIRIT_GHAST -> {
                attribute(mob, EntityAttributes.SCALE, 0.3);
                mob.setAiDisabled(true);
                mob.setNoGravity(true);
                mob.setSilent(true);
                SpiritGhast.conceal(mob);
            }
            case FOLLOWER -> {
                mob.equipStack(EquipmentSlot.HEAD, head(FOLLOWER_SKIN));
                var kit = new Item[]{Items.AIR, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
                equipTrimmed(world, mob, kit, new int[]{0, 8519680, 5767168, 3276800}, ArmorTrimMaterials.GOLD, ArmorTrimPatterns.HOST);
                mob.equipStack(EquipmentSlot.MAINHAND, glowing(decorative(spec.variant() == 0 ? Items.GOLDEN_SWORD : Items.DIAMOND_SWORD)));
            }
            case ANNIHILATE -> {
                var kit = new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
                equipTrimmed(world, mob, kit, new int[4], ArmorTrimMaterials.AMETHYST, ArmorTrimPatterns.SILENCE);
                mob.equipStack(EquipmentSlot.MAINHAND, glowing(decorative(Items.IRON_SWORD)));
                if (mob instanceof net.minecraft.entity.mob.ZombieEntity zombie) zombie.setBaby(true);
                mob.setGlowing(true);
            }
            case SPIRIT_ARCHER -> {
                var helmet = dyed(Items.LEATHER_HELMET, 15072767);
                helmet.set(DataComponentTypes.TRIM, trim(world, ArmorTrimMaterials.DIAMOND, ArmorTrimPatterns.FLOW));
                mob.equipStack(EquipmentSlot.HEAD, helmet);
                mob.equipStack(EquipmentSlot.MAINHAND, decorative(Items.NETHER_STAR));
            }
            case MAGMA -> mob.setInvulnerable(true);
        }
        return mob;
    }

    private static void equipTrimmed(ServerWorld world, MobEntity mob, Item[] kit, int[] colors,
                                     net.minecraft.registry.RegistryKey<net.minecraft.item.equipment.trim.ArmorTrimMaterial> material,
                                     net.minecraft.registry.RegistryKey<net.minecraft.item.equipment.trim.ArmorTrimPattern> pattern) {
        var slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        var trim = trim(world, material, pattern);
        for (int index = 0; index < kit.length; index++) {
            if (kit[index] == Items.AIR) continue;
            var piece = colors == null ? decorative(kit[index]) : dyed(kit[index], colors[index]);
            piece.set(DataComponentTypes.TRIM, trim);
            mob.equipStack(slots[index], piece);
        }
    }

    private static ArmorTrim trim(ServerWorld world,
                                  net.minecraft.registry.RegistryKey<net.minecraft.item.equipment.trim.ArmorTrimMaterial> material,
                                  net.minecraft.registry.RegistryKey<net.minecraft.item.equipment.trim.ArmorTrimPattern> pattern) {
        var registries = world.getRegistryManager();
        return new ArmorTrim(registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getOrThrow(material),
                registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getOrThrow(pattern));
    }

    static ItemStack bomberHead() { return head(BOMB_SKIN); }

    private static void prepareFlame(MobEntity mob) {
        mob.setSilent(true);
        ActorVisibility.hide(mob);
    }

    private static ItemStack glowing(ItemStack item) {
        item.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return item;
    }

    static Text name(NetherSpec spec) {
        return switch (spec.kind) {
            case FIRE_ZOMBIE -> Text.translatable("zb.zombie.name.nether.crimson.firezombie").formatted(Formatting.YELLOW);
            case SKELETON -> Text.translatable("zb.zombie.name.nether.crimson.fireskeleton").formatted(Formatting.YELLOW);
            case GUARD -> Text.translatable("zb.zombie.name.nether.crimson.guardianzombie").withColor(0xdc143c);
            case FLAME -> Text.translatable("zb.zombie.name.nether.crimson.flame").formatted(Formatting.RED);
            case BOMBER -> Text.translatable("zb.zombie.name.remains.bomber").withColor(0xffc2b7);
            case DROPSHIP -> Text.translatable("zb.zombie.name.remains.dropship").formatted(Formatting.RED);
            case BLAZE -> Text.translatable("zb.zombie.name.remains.blaze").formatted(Formatting.YELLOW);
            case MAGMA -> Text.translatable("zb.zombie.name.remains.magmaslime").formatted(Formatting.DARK_RED);
            case MAGMA_BOSS -> Omegagma.NAME;
            case SOUL_FIRE -> Text.translatable("zb.zombie.name.nether.warped.soulfirezombie").formatted(Formatting.DARK_AQUA);
            case STRAY -> Text.translatable("zb.zombie.name.nether.warped.warpedskeleton").withColor(0x008b8b);
            case WARPED_GUARD -> Text.translatable("zb.zombie.name.nether.warped.guardianzombie").withColor(0x008b8b);
            case SOUL_FLAME -> Text.translatable("zb.zombie.name.nether.warped.soulflame").withColor(0xaaefe2);
            case TELEPORTER -> Text.translatable("zb.zombie.name.nether.warped.teleporter").formatted(Formatting.DARK_PURPLE);
            case MELT -> Text.translatable("zb.zombie.name.nether.ashes.meltzombie").formatted(Formatting.YELLOW);
            case ASH_SKELETON -> Text.translatable("zb.zombie.name.nether.ashes.ashesskeleton").formatted(Formatting.DARK_RED);
            case ASH_WIZARD -> Text.translatable("zb.zombie.name.nether.ashes.asheswizard").formatted(Formatting.DARK_PURPLE);
            case SUICIDE -> Text.translatable("zb.zombie.name.nether.ashes.suicidezombie").formatted(Formatting.WHITE);
            case METEOR -> Text.translatable("zb.zombie.name.nether.ashes.meteor").withColor(0xc8aebb);
            case ASHES -> Text.translatable("zb.zombie.name.nether.ashes.ashes").formatted(Formatting.DARK_GRAY);
            case SPIRIT_GHAST -> Text.translatable("zb.zombie.name.nether.spirit.ghast").formatted(Formatting.DARK_AQUA);
            case FOLLOWER -> Text.translatable("zb.zombie.name.nether.spirit.follower",
                    Text.translatable("zb.zombie.name.monhan").withColor(0xff674e)).formatted(Formatting.RED);
            case ANNIHILATE -> Text.translatable("zb.zombie.name.nether.spirit.annihilate").formatted(Formatting.BLACK);
            case SPIRIT_ARCHER -> Text.translatable("zb.zombie.name.nether.spirit.spiritskeleton").withColor(0xd9fcff);
            case SOUL -> Text.translatable("zb.zombie.name.nether.spirit.soul").formatted(Formatting.WHITE);
        };
    }

    static void attribute(MobEntity mob, RegistryEntry<EntityAttribute> key, double value) {
        var attribute = mob.getAttributeInstance(key);
        if (attribute != null) attribute.setBaseValue(value);
    }

    private static void leather(MobEntity mob, int chest, int legs, int feet) {
        mob.equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, chest));
        mob.equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, legs));
        mob.equipStack(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, feet));
    }

    private static ItemStack dyed(Item item, int color) {
        var stack = decorative(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color));
        return stack;
    }

    private static ItemStack decorative(Item item) {
        var stack = new ItemStack(item);
        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        return stack;
    }

    static ItemStack head(String skin) {
        var stack = new ItemStack(Items.PLAYER_HEAD);
        var properties = new PropertyMap();
        properties.put("textures", new Property("textures", skin));
        stack.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
        return stack;
    }
}
