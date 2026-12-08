package zb.pl.map.monhan;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import zb.pl.equipment.LoadoutModule;
import zb.pl.settings.PlParticles;
import zb.pl.mixin.DisplayBlock;
import zb.pl.mixin.DisplayTransform;
import zb.pl.mixin.InteractionBounds;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.NameMarker;
import zb.pl.weapon.GunModule;

/** One communal gun case. The display follows its stored stack and never serves as the data source. */
final class WeaponShowcase {
    private static final String TAG = "zb.pl.monhan_showcase";
    private static final String TEXT = "zb.area.showcase.tellraw.";
    private static final Vec3d BASE = new Vec3d(293.5, 92.1, 170.5);
    private final ServerWorld world;
    private final GunModule guns;
    private final Set<Entity> entities = new HashSet<>();
    private Entity interaction;
    private ItemEntity item;
    private ArmorStandEntity name;
    private GunModule.StoredGun stored;

    WeaponShowcase(ServerWorld world, GunModule guns) {
        this.world = world;
        this.guns = guns;
    }

    boolean exists() { return interaction != null; }
    boolean filled() { return stored != null; }
    boolean owns(Entity target) { return exists() && target == interaction; }

    void spawn(ServerPlayerEntity player, int round) {
        if (exists()) return;
        var glass = EntityType.BLOCK_DISPLAY.create(world, SpawnReason.COMMAND);
        interaction = EntityType.INTERACTION.create(world, SpawnReason.COMMAND);
        if (glass == null || interaction == null) throw new IllegalStateException("Cannot create Monhan's weapon case");
        ((DisplayBlock) glass).zb$state(Blocks.GLASS.getDefaultState());
        ((DisplayTransform) glass).zb$transform(new AffineTransformation(new Vector3f(-0.375f, 0, -0.375f), null, new Vector3f(0.75f), null));
        ((InteractionBounds) interaction).zb$width(0.75f);
        ((InteractionBounds) interaction).zb$height(0.75f);
        glass.setPosition(BASE);
        interaction.setPosition(BASE);
        name = NameMarker.create(world, BASE, TAG, Text.empty());
        name.setCustomNameVisible(false);
        add(glass);
        add(interaction);
        add(name);
        name.startRiding(interaction, true);
        for (int index = 0; index <= 25; index++) {
            double angle = index * Math.PI * 2 / 25;
            double x = Math.round(-Math.sin(angle) * 100_000) / 100_000.0;
            double z = Math.round(-Math.cos(angle) * 100_000) / 100_000.0;
            if (round == 40) {
                int fewer = ThreadLocalRandom.current().nextBoolean() ? 0 : -1;
                PlParticles.otherLevels(world, ParticleTypes.END_ROD, BASE, 0, fewer, x, 0, z, 0.1);
            } else {
                PlParticles.mapCue(world, ParticleTypes.END_ROD, BASE, 0, x, 0, z, 0.1);
            }
        }
        ArenaSound.personal(player, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.RECORDS, 2, 2);
    }

    void use(ServerPlayerEntity player) {
        var held = guns.heldAmmo(player);
        var slot = player.getInventory().getSelectedSlot();
        if (!filled()) {
            if (held == null) {
                reject(player, 0);
                return;
            }
            var picked = guns.takeHeld(player);
            if (picked == null) return;
            notify(player, 3, picked.name());
            LoadoutModule.restoreWeaponSlot(player, slot);
            place(picked);
            return;
        }
        if (held == null && !LoadoutModule.isWeaponSlot(player.getMainHandStack())) {
            reject(player, 1);
            return;
        }
        if (guns.owns(player, stored.gun())) {
            reject(player, 2);
            return;
        }
        var take = stored;
        if (held == null) {
            notify(player, 5, take.name());
            guns.restoreStored(player, slot, take);
            empty();
        } else {
            var deposited = guns.takeHeld(player);
            if (deposited == null) return;
            notify(player, 7, deposited.name(), take.name());
            guns.restoreStored(player, slot, take);
            place(deposited);
        }
    }

    void refill() {
        if (stored == null) return;
        stored.refill();
        if (item != null && !item.isRemoved()) item.setStack(stored.display());
    }

    void clearContents() {
        empty();
        ArenaSound.at(world, BASE, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.RECORDS, 1, 1.5f);
    }

    void tick() {
        if (stored == null || interaction == null || interaction.isRemoved()) return;
        if (item != null && !item.isRemoved()) return;
        if (item != null) entities.remove(item);
        showItem();
    }

    private void place(GunModule.StoredGun gun) {
        empty();
        stored = gun;
        showItem();
        name.setCustomName(gun.name());
        name.setCustomNameVisible(true);
    }

    private void showItem() {
        item = new ItemEntity(world, BASE.x, BASE.y, BASE.z, stored.display());
        item.setNoGravity(true);
        item.setVelocity(Vec3d.ZERO);
        item.setInvulnerable(true);
        item.setNeverDespawn();
        item.setPickupDelayInfinite();
        add(item);
    }

    private void empty() {
        if (item != null) {
            entities.remove(item);
            item.discard();
            item = null;
        }
        stored = null;
        if (name != null) {
            name.setCustomName(Text.empty());
            name.setCustomNameVisible(false);
        }
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && !entities.contains(entity)) entity.discard();
    }

    void stop() {
        empty();
        entities.forEach(Entity::discard);
        entities.clear();
        name = null;
        interaction = null;
    }

    private void add(Entity entity) {
        entity.addCommandTag(TAG);
        entities.add(entity);
        world.spawnEntity(entity);
    }

    private void notify(ServerPlayerEntity player, int type, Text... guns) {
        player.sendMessage(Text.translatable(TEXT + type, (Object[]) guns), false);
        var arguments = new Text[guns.length + 1];
        arguments[0] = player.getDisplayName();
        System.arraycopy(guns, 0, arguments, 1, guns.length);
        for (var other : world.getPlayers()) if (other != player) {
            other.sendMessage(Text.translatable(TEXT + (type + 1), (Object[]) arguments), false);
        }
        ArenaSound.personal(player, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, 2);
    }

    private static void reject(ServerPlayerEntity player, int type) {
        player.sendMessage(Text.translatable(TEXT + type), false);
        ArenaSound.personal(player, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
    }
}
