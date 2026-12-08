package zb.pl.weapon;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchActionBar;

/** Per-player marks, stored captives, and the original dream room transitions. */
final class ParadoxDreams {
    static final String CAPTIVE = "zb.pl.paradox_captive";
    private static final Identifier ROOM = Identifier.of("zb_pl", "paradox_dream_room");
    private static final Identifier MODIFIER = Identifier.of("zb_pl", "paradox_dream");
    private static final ChunkTicketType DREAM_TICKET = new ChunkTicketType(0, false, ChunkTicketType.Use.LOADING_AND_SIMULATION);
    private static final ChunkTicketType ARENA_TICKET = new ChunkTicketType(0, false, ChunkTicketType.Use.LOADING_AND_SIMULATION);
    private static final DustColorTransitionParticleEffect MARK = new DustColorTransitionParticleEffect(0x000000, 0x9700c5, 0.9f);
    static final int LIMIT = 30, EROSION_COOLDOWN = 300, DREAM_COOLDOWN = 3000, DREAM_TICKS = 300, TRANSITION_TICKS = 80;
    private static final int CENTER_Z = 18058;
    private final GunModule guns;
    private final MatchActionBar actionBar;
    private final Predicate<ServerPlayerEntity> active;
    private final Map<UUID, Dream> dreams = new LinkedHashMap<>();
    private final Map<MobEntity, Dream> captors = new HashMap<>();
    private final ParadoxVisuals visuals;
    private int nextRoom, arenaUsers;

    private enum Phase { OUTSIDE, ENTERING, INSIDE, LEAVING }

    ParadoxDreams(GunModule guns, MatchActionBar actionBar, Predicate<ServerPlayerEntity> active) {
        this.guns = guns;
        this.actionBar = actionBar;
        this.active = active;
        this.visuals = new ParadoxVisuals(guns.particles());
    }

    void mark(ServerPlayerEntity player, LivingEntity enemy) {
        var dream = dreams.computeIfAbsent(player.getUuid(), id -> new Dream(player));
        dream.erosionCooldown = Math.max(0, dream.erosionCooldown - 3);
        dream.dreamCooldown = Math.max(0, dream.dreamCooldown - 3);
        if (enemy.isAlive() && enemy instanceof MobEntity mob && !captors.containsKey(mob) && guns.allowsWeaponCharge(enemy)) dream.marks.add(mob);
    }

    boolean mayHit(ServerPlayerEntity owner, LivingEntity enemy) {
        if (!(enemy instanceof MobEntity mob)) return true;
        var dream = captors.get(mob);
        return dream == null || (dream.owner == owner && dream.inside);
    }

    boolean dreaming(ServerPlayerEntity player) {
        var dream = dreams.get(player.getUuid());
        return dream != null && dream.inside;
    }

    boolean powered(ServerPlayerEntity player) {
        var dream = dreams.get(player.getUuid());
        return dream != null && dream.phase == Phase.INSIDE;
    }

    boolean delayingRound() { return dreams.values().stream().anyMatch(dream -> dream.phase != Phase.OUTSIDE); }

    Vec3d spawnOrigin(ServerPlayerEntity player) {
        var dream = dreams.get(player.getUuid());
        return dream != null && dream.anchor != null ? dream.anchor.at() : player.getPos();
    }

    void erode(ServerPlayerEntity owner) {
        var dream = dreams.computeIfAbsent(owner.getUuid(), id -> new Dream(owner));
        if (dream.phase != Phase.OUTSIDE) return;
        if (dream.erosionCooldown > 0) { reject(owner); return; }
        dream.erosionCooldown = EROSION_COOLDOWN;
        var at = owner.getPos();
        dream.world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PUFFER_FISH_DEATH, SoundCategory.PLAYERS, 1, 0);
        dream.world.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_TRIDENT_THUNDER, SoundCategory.RECORDS, 1.5f, 1);
        dream.world.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_TOTEM_USE, SoundCategory.RECORDS, 1.5f, 1);
        for (var enemy : List.copyOf(dream.marks)) {
            if (!guns.hittable(enemy) || captors.containsKey(enemy)) continue;
            visuals.slash(dream.world, enemy.getPos().add(0, 1.2, 0), true);
            var strike = new CombatStrike.ModifiedGun(500, 100, 100, true, null, Gun.PARADOX, 100);
            guns.oneShot(owner, false, null, () -> guns.hit(owner, enemy, strike));
            if (guns.remainingHealth(enemy) > 0 && guns.hittable(enemy) && dream.captives.size() < LIMIT
                    && guns.acceptsNeutralization(enemy) && enemy.getCommandTags().contains("zb.pl.debug_clear_mob")) dream.capture(enemy);
        }
        dream.marks.clear();
    }

    void toggle(ServerPlayerEntity owner) {
        var dream = dreams.computeIfAbsent(owner.getUuid(), id -> new Dream(owner));
        if (dream.phase == Phase.INSIDE) { dream.beginExit(); return; }
        if (dream.phase != Phase.OUTSIDE) return;
        if (dream.dreamCooldown > 0) { reject(owner); return; }
        if (dream.captives.isEmpty()) return;
        dream.anchor = new Anchor(owner.getPos(), owner.getYaw(), owner.getPitch());
        if (arenaUsers++ == 0) keepArena(dream.world, true);
        dream.phase = Phase.ENTERING;
        dream.time = 0;
        owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 255, false, false, false));
        setValue(owner.getAttributeInstance(EntityAttributes.JUMP_STRENGTH), 0);
        dream.transitionSound();
    }

    private static void reject(ServerPlayerEntity owner) { owner.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.RECORDS, 1, 0.5f); }

    void tick() {
        visuals.tick();
        var iterator = dreams.values().iterator();
        while (iterator.hasNext()) {
            var dream = iterator.next();
            var owner = dream.owner;
            if (owner.isRemoved() || owner.getWorld() != dream.world || !active.test(owner) || !holdsParadox(owner)) {
                dream.clean();
                iterator.remove();
                continue;
            }
            dream.tick();
        }
    }

    private static boolean holdsParadox(ServerPlayerEntity player) {
        if (Gun.of(player.getOffHandStack()) == Gun.PARADOX) return true;
        var inventory = player.getInventory();
        for (int slot = 0; slot < 9; slot++) if (Gun.of(inventory.getStack(slot)) == Gun.PARADOX) return true;
        return false;
    }

    void hud(ServerPlayerEntity player) {
        var dream = dreams.get(player.getUuid());
        var drop = Text.keybind("key.drop").formatted(Formatting.AQUA, Formatting.BOLD);
        var swap = Text.keybind("key.swapOffhand").formatted(Formatting.AQUA, Formatting.BOLD);
        var limit = number(LIMIT, Formatting.AQUA);
        Text message;
        if (dream == null) message = Text.translatable("zb.item.gun.paradox.actionbar.1", number(0, Formatting.AQUA), limit, drop, swap);
        else if (dream.phase == Phase.INSIDE) message = Text.translatable("zb.item.gun.paradox.actionbar.5", number(dream.time / 20, Formatting.DARK_PURPLE), drop);
        else if (dream.phase != Phase.OUTSIDE) message = Text.translatable("zb.item.gun.paradox.actionbar.4");
        else {
            var count = number(dream.captives.size(), Formatting.AQUA);
            int q = dream.dreamCooldown, f = dream.erosionCooldown;
            var qText = q > 0 ? number(q / 20, Formatting.DARK_PURPLE) : drop;
            var fText = f > 0 ? number(f / 20, Formatting.DARK_PURPLE) : swap;
            String state = q > 0 ? (f > 0 ? "2" : "0") : (f > 0 ? "3" : "1");
            message = Text.translatable("zb.item.gun.paradox.actionbar." + state, count, limit, qText, fText);
        }
        actionBar.show(player, MatchActionBar.Priority.WEAPON_CHARGE, message);
    }

    private static Text number(int number, Formatting color) { return Text.literal(Integer.toString(number)).formatted(color); }

    void remove(UUID owner) {
        var dream = dreams.remove(owner);
        if (dream != null) dream.clean();
    }

    void clear() {
        dreams.values().forEach(Dream::clean);
        dreams.clear();
        captors.clear();
        visuals.clear();
        nextRoom = 0;
    }

    void onLoad(Entity entity) { visuals.onLoad(entity); }

    private static void keepArena(ServerWorld world, boolean keep) {
        var manager = world.getChunkManager();
        for (int x = 17; x <= 25; x++) for (int z = 7; z <= 19; z++) {
            var chunk = new ChunkPos(x, z);
            if (keep) manager.addTicket(ARENA_TICKET, chunk, 2);
            else manager.removeTicket(ARENA_TICKET, chunk, 2);
        }
    }

    private static void setValue(EntityAttributeInstance attribute, double target) {
        if (attribute == null) return;
        attribute.removeModifier(MODIFIER);
        attribute.addTemporaryModifier(new EntityAttributeModifier(MODIFIER, target - attribute.getValue(), EntityAttributeModifier.Operation.ADD_VALUE));
    }

    private static void returnAttributes(ServerPlayerEntity owner) {
        for (var type : List.of(EntityAttributes.JUMP_STRENGTH, EntityAttributes.GRAVITY, EntityAttributes.SAFE_FALL_DISTANCE, EntityAttributes.MOVEMENT_SPEED)) {
            var attribute = owner.getAttributeInstance(type);
            if (attribute != null) attribute.removeModifier(MODIFIER);
        }
    }

    private record Anchor(Vec3d at, float yaw, float pitch) {
        void teleport(ServerPlayerEntity player, ServerWorld world) { player.teleport(world, at.x, at.y, at.z, Set.of(), yaw, pitch, true); }
    }

    private record Captive(Vec3d at, float yaw, float pitch, boolean noAi, boolean invulnerable) {
        void restore(MobEntity body, boolean present) {
            body.setAiDisabled(present ? noAi : true);
            body.setInvulnerable(present ? invulnerable : true);
            body.setVelocity(Vec3d.ZERO);
        }
    }

    private final class Dream {
        final ServerPlayerEntity owner;
        final ServerWorld world;
        final Set<MobEntity> marks = new LinkedHashSet<>();
        final Map<MobEntity, Captive> captives = new LinkedHashMap<>();
        Phase phase = Phase.OUTSIDE;
        Anchor anchor;
        Vec3d safe;
        Entity sky;
        int cx, time, erosionCooldown, dreamCooldown;
        boolean built, roomHeld, inside;

        Dream(ServerPlayerEntity owner) { this.owner = owner; world = owner.getWorld(); }

        void tick() {
            if (erosionCooldown > 0) erosionCooldown--;
            if (dreamCooldown > 0) dreamCooldown--;
            marks.removeIf(body -> !guns.hittable(body) || captors.containsKey(body));
            for (var enemy : marks) {
                guns.particles().weaponFixed(world, MARK, true, true, enemy.getPos().add(0, 1, 0), 1, 0.2, 0);
            }
            captives.keySet().removeIf(body -> {
                if (body.isAlive()) return false;
                captors.remove(body);
                return true;
            });
            if (captives.isEmpty() && (phase == Phase.ENTERING || phase == Phase.INSIDE)) beginExit();
            switch (phase) {
                case ENTERING, LEAVING -> transition();
                case INSIDE -> {
                    if (--time <= 0) beginExit();
                    else maintainBounds();
                }
                case OUTSIDE -> { if (captives.isEmpty()) holdRoom(false); }
            }
            if (phase == Phase.ENTERING || phase == Phase.LEAVING) hud(owner);
        }

        void capture(MobEntity enemy) {
            if (!built) {
                var template = world.getStructureTemplateManager().getTemplate(ROOM).orElseThrow();
                if (cx == 0) cx = 18058 + ++nextRoom * 2048;
                var corner = new BlockPos(cx - 58, 144, CENTER_Z - 58);
                var edge = corner.add(116, 0, 116);
                for (int x = corner.getX() >> 4; x <= edge.getX() >> 4; x++) {
                    for (int z = corner.getZ() >> 4; z <= edge.getZ() >> 4; z++) world.getChunk(x, z);
                }
                built = template.place(world, corner, corner, new StructurePlacementData().setIgnoreEntities(true), world.getRandom(), 2);
                if (!built) return;
            }
            holdRoom(true);
            var saved = new Captive(enemy.getPos(), enemy.getYaw(), enemy.getPitch(), enemy.isAiDisabled(), enemy.isInvulnerable());
            var random = owner.getRandom();
            int x, z;
            do {
                x = random.nextBetween(-8000, 8000);
                z = random.nextBetween(-8000, 8000);
            } while (x * x + z * z > 64_000_000);
            var at = new Vec3d(cx + x * 0.001, 145, CENTER_Z + z * 0.001);
            enemy.getNavigation().stop();
            enemy.setTarget(null);
            enemy.refreshPositionAndAngles(at, saved.yaw(), saved.pitch());
            enemy.addCommandTag(CAPTIVE);
            saved.restore(enemy, false);
            captives.put(enemy, saved);
            captors.put(enemy, this);
        }

        void holdRoom(boolean hold) {
            if (hold == roomHeld) return;
            roomHeld = hold;
            var manager = world.getChunkManager();
            for (int x = (cx - 8) >> 4; x <= (cx + 8) >> 4; x++) {
                for (int z = (CENTER_Z - 8) >> 4; z <= (CENTER_Z + 8) >> 4; z++) {
                    var chunk = new ChunkPos(x, z);
                    if (hold) manager.addTicket(DREAM_TICKET, chunk, 2);
                    else manager.removeTicket(DREAM_TICKET, chunk, 2);
                }
            }
        }

        void transitionSound() {
            owner.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 140, 2, false, false, false));
            owner.playSoundToPlayer(SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.RECORDS, 2, 0);
        }

        void beginExit() {
            phase = Phase.LEAVING;
            time = 0;
            transitionSound();
        }

        void transition() {
            time++;
            if (time == 40) {
                if (phase == Phase.ENTERING) enter();
                else returnPlayer();
            }
            if (time == 70) owner.playSoundToPlayer(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.RECORDS, 2, 0);
            if (time != TRANSITION_TICKS) return;
            if (phase == Phase.ENTERING) {
                phase = Phase.INSIDE;
                time = DREAM_TICKS;
            } else {
                phase = Phase.OUTSIDE;
                releaseAnchor();
            }
        }

        void enter() {
            visuals.slash(world, owner.getEyePos(), false);
            inside = true;
            safe = new Vec3d(cx, 155, CENTER_Z);
            new Anchor(safe, owner.getYaw(), owner.getPitch()).teleport(owner, world);
            sky = visuals.sky(world, new Vec3d(cx, 144, CENTER_Z));
            captives.forEach((mob, saved) -> saved.restore(mob, true));
            returnAttributes(owner);
            setValue(owner.getAttributeInstance(EntityAttributes.GRAVITY), 0.01);
            setValue(owner.getAttributeInstance(EntityAttributes.SAFE_FALL_DISTANCE), 1024);
            var speed = owner.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
            if (speed != null) speed.addTemporaryModifier(new EntityAttributeModifier(MODIFIER, 1.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            owner.playSoundToPlayer(SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.RECORDS, 2, 0);
        }

        void maintainBounds() {
            double distance = Math.hypot(owner.getX() - cx, owner.getZ() - CENTER_Z);
            if (distance > 55 || owner.getY() <= 144) {
                new Anchor(safe, owner.getYaw(), owner.getPitch()).teleport(owner, world);
            } else if (distance <= 54) safe = owner.getPos();
        }

        void returnPlayer() {
            if (inside && anchor != null && !owner.isRemoved()) anchor.teleport(owner, world);
            inside = false;
            if (sky != null) { sky.discard(); sky = null; }
            returnAttributes(owner);
            if (phase == Phase.LEAVING) {
                dreamCooldown = DREAM_COOLDOWN;
                owner.playSoundToPlayer(SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.RECORDS, 2, 0);
            }
            captives.forEach((mob, saved) -> saved.restore(mob, false));
        }

        void releaseAnchor() {
            if (anchor != null && --arenaUsers == 0) keepArena(world, false);
            anchor = null;
        }

        void clean() {
            phase = Phase.OUTSIDE;
            returnPlayer();
            marks.clear();
            captives.forEach((mob, saved) -> {
                captors.remove(mob);
                if (!mob.isAlive()) return;
                var at = saved.at();
                mob.refreshPositionAndAngles(at, saved.yaw(), saved.pitch());
                mob.removeCommandTag(CAPTIVE);
                saved.restore(mob, true);
            });
            captives.clear();
            holdRoom(false);
            releaseAnchor();
        }
    }
}
