package zb.pl.weapon;

import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.Gun;

import zb.pl.presentation.ParticleAudience;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.DisplayText;
import zb.pl.presentation.ArenaSound;

/** Spring essence and winter splash use the four-season weapon hit routing. */
final class SeasonalCombat {
    private static final String TAG = "zb.pl.spring_essence";
    private static final Text LABEL = Text.translatable("zb.item.gun.season_spring.revive_essence").styled(style -> style.withItalic(false));
    private static final DustParticleEffect SPRING_GREEN = new DustParticleEffect(ColorHelper.fromFloats(1, .48f, 1, .72f), .55f);
    private static final DustParticleEffect SPRING_PINK = new DustParticleEffect(ColorHelper.fromFloats(1, 1, .75f, .86f), .45f);
    private static final DustParticleEffect WINTER_BLUE = new DustParticleEffect(ColorHelper.fromFloats(1, .6f, .88f, 1), .65f);
    private static final List<Vec3d> WINTER_DUST = List.of(new Vec3d(.32, .25, 0), new Vec3d(-.32, .25, 0),
            new Vec3d(0, .25, .32), new Vec3d(0, .25, -.32));
    private static final Identifier FROZEN_MOVEMENT = Identifier.of("zb_pl", "season_winter_freeze");
    private static final EntityAttributeModifier FREEZE = new EntityAttributeModifier(FROZEN_MOVEMENT, -1,
            EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private final Map<LivingEntity, Frozen> frozen = new HashMap<>();
    private final List<Essence> essences = new ArrayList<>();
    private final GunModule guns;
    private final ParticleAudience particles;
    private final Predicate<ServerPlayerEntity> active;
    private final Predicate<LivingEntity> missesHeat;

    SeasonalCombat(GunModule guns, Predicate<ServerPlayerEntity> active, Predicate<LivingEntity> fireEnemy) {
        this.guns = guns;
        this.particles = guns.particles();
        this.active = active;
        this.missesHeat = fireEnemy;
    }

    int adjust(ServerPlayerEntity player, Gun gun, LivingEntity entity, int base, boolean critical) {
        return switch (gun.family()) {
            case SPRING -> {
                if (player.getRandom().nextInt(100) < (gun.maximum() ? 15 : 8)) spawn(player.getWorld(), entity.getPos(), gun.maximum() ? 6 : 4);
                yield base;
            }
            case SUMMER -> missesHeat.test(entity) ? base / 2 : base;
            case WINTER -> winter(player, gun, entity, base, critical);
            default -> base;
        };
    }

    private int winter(ServerPlayerEntity player, Gun gun, LivingEntity target, int base, boolean critical) {
        var world = player.getWorld();
        var at = target.getPos();
        int rate = Math.max(1, gun.shotIntervalTicks() * (guns.hasPerk(player, WeaponPerks.Kind.QUICK_FIRE) ? 75 : 100) / 100);
        freeze(target, gun.maximum(), rate);
        particles.weapon(world, ParticleTypes.SNOWFLAKE, true, false, at.x, at.y + 1, at.z, 16, 0.5, 0.3, 0.5, 0.02);
        particles.weapon(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState()), true, false,
                at.x, at.y + 1, at.z, 8, 0.3, 0.2, 0.3, 0.05);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 0.5f, 1.6f);
        for (var neighbor : guns.targets(world, at, gun.maximum() ? 4 : 3)) {
            if (neighbor.squaredDistanceTo(at) < 0.01 * 0.01
                    || guns.contactOnly(neighbor)) continue;
            freeze(neighbor, gun.maximum(), rate);
            int damage = Math.max(1, base / 2 * (missesHeat.test(neighbor) ? 2 : 1));
            // Splash inherits the bullet's critical damage, but pays the regular hit reward.
            var splash = new CombatStrike.ModifiedGun(damage, gun.hitGold(), gun.hitGold(), true, null, gun, 100);
            guns.hitSplash(player, neighbor, splash, critical);
        }
        return missesHeat.test(target) ? base * 2 : base;
    }

    private void freeze(LivingEntity target, boolean upgraded, int ticks) {
        if (target.getCommandTags().contains("cantslow")) return;
        var speed = target.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(FROZEN_MOVEMENT)) speed.addTemporaryModifier(FREEZE);
        var status = frozen.computeIfAbsent(target, ignored -> new Frozen());
        if (upgraded) status.upgraded = ticks;
        else status.basic = ticks;
    }

    private static void unfreeze(LivingEntity target) {
        var speed = target.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(FROZEN_MOVEMENT);
    }

    private boolean updateFreeze(LivingEntity target, Frozen status) {
        int remaining = Math.max(status.basic, status.upgraded);
        if (remaining <= 0 || !target.isAlive()) {
            unfreeze(target);
            return true;
        }
        if (remaining % 3 == 0 && !target.getCommandTags().contains("cantslow")) {
            var world = (ServerWorld) target.getWorld();
            var at = target.getPos();
            particles.weapon(world, ParticleTypes.SNOWFLAKE, true, false, at.x, at.y + 1, at.z, 2, .3, .45, .3, .005);
            for (var offset : WINTER_DUST) {
                var dust = at.add(offset);
                particles.weapon(world, WINTER_BLUE, true, false, dust.x, dust.y, dust.z, 1, .02, .12, .02, 0);
            }
        }
        status.basic = Math.max(0, status.basic - 1);
        status.upgraded = Math.max(0, status.upgraded - 1);
        if (status.basic > 0 || status.upgraded > 0) return false;
        unfreeze(target);
        return true;
    }

    private static final class Frozen { int basic, upgraded; }

    private void spawn(ServerWorld world, Vec3d at, int healing) {
        var stack = Items.EMERALD.getDefaultStack();
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "revive_essence"));
        stack.set(DataComponentTypes.CUSTOM_NAME, LABEL);
        var random = world.getRandom();
        int vx = random.nextBetween(-22, 22);
        int vz = random.nextBetween(-22, 22);
        if (vx == 0 && vz == 0) vx = 12;
        var item = new ItemEntity(world, at.x, at.y + 0.6, at.z, stack, vx * .01,
                random.nextBetween(24, 36) * .01, vz * .01);
        item.setPickupDelayInfinite();
        item.setInvulnerable(true);
        item.addCommandTag(TAG);
        var title = EntityType.TEXT_DISPLAY.create(world, SpawnReason.COMMAND);
        var essence = new Essence(item, title, healing);
        essences.add(essence);
        if (!world.spawnEntity(item)) {
            essences.remove(essence);
            return;
        }
        if (title != null) {
            title.setPosition(item.getPos());
            title.setText(LABEL);
            title.setViewRange(0.75f);
            var text = (DisplayText) title;
            text.zb$background(0);
            text.zb$flags((byte) 1);
            var transform = (DisplayTransform) title;
            transform.zb$billboard(DisplayEntity.BillboardMode.CENTER);
            transform.zb$brightness(new Brightness(15, 15));
            transform.zb$transform(new AffineTransformation(new Vector3f(0, 0.6f, 0), null, new Vector3f(0.65f), null));
            title.addCommandTag(TAG);
            world.spawnEntity(title);
            title.startRiding(item, true);
        }
        world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.6f, 1.8f);
    }

    void tick() {
        essences.removeIf(Essence::tick);
        frozen.entrySet().removeIf(entry -> updateFreeze(entry.getKey(), entry.getValue()));
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && essences.stream().noneMatch(essence -> entity == essence.item || entity == essence.title)) {
            entity.discard();
        }
    }

    void clear() {
        essences.forEach(Essence::remove);
        essences.clear();
        frozen.keySet().forEach(SeasonalCombat::unfreeze);
        frozen.clear();
    }

    private final class Essence {
        final ItemEntity item;
        final Entity title;
        final int healing;

        Essence(ItemEntity item, Entity title, int healing) {
            this.item = item;
            this.title = title;
            this.healing = healing;
        }

        boolean tick() {
            int age = item.getItemAge();
            if (!item.isAlive() || age >= 400) {
                remove();
                return true;
            }
            var world = (ServerWorld) item.getWorld();
            var at = item.getPos();
            if (age % 4 == 0) {
                particles.weapon(world, SPRING_GREEN, true, false, at.x, at.y + .25, at.z, 2, .12, .15, .12, 0);
                particles.weapon(world, SPRING_PINK, true, false, at.x, at.y + .2, at.z, 1, .16, .1, .16, 0);
            }
            if (age < 10) return false;
            var recipient = world.getPlayers().stream().filter(player -> active.test(player) && player.squaredDistanceTo(at) <= 2.25)
                    .min(Comparator.comparingDouble(player -> player.squaredDistanceTo(at))).orElse(null);
            if (recipient == null) return false;
            recipient.heal(healing);
            ArenaSound.personal(recipient, at, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.35f, 1.8f);
            particles.weapon(world, ParticleTypes.HAPPY_VILLAGER, true, false, at.x, at.y + 0.3, at.z, 6, 0.2, 0.2, 0.2, 0);
            remove();
            return true;
        }

        void remove() {
            if (title != null) title.discard();
            item.discard();
        }
    }
}
