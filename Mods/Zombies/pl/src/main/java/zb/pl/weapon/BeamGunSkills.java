package zb.pl.weapon;

import zb.pl.presentation.ActorVisibility;
import zb.pl.presentation.ParticleAudience;
import zb.pl.weapon.CombatStrike;
import zb.pl.weapon.Gun;
import zb.pl.weapon.GunRayAim;
import zb.pl.weapon.ResonanceEffects;
import zb.pl.weapon.WeaponSlows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zb.pl.presentation.MatchActionBar;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_CHARGE;
import static zb.pl.presentation.MatchActionBar.Priority.WEAPON_STATUS;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayItem;
import zb.pl.player.PlayerAbsorption;
import zb.pl.mixin.DisplayTransform;

/** Parallax holds a two-mode beam. Resonance builds charge for a separate timed cast. */
final class BeamGunSkills {
    private static final String TAG = "zb.pl.parallax_beam";
    private static final Set<String> CREATION_VARIANTS = Set.of("avert", "benediction", "calamity", "collapse", "cradle",
            "defend", "destruction", "electrification", "elude", "quell", "rampart", "resonance", "sample", "virus");
    private static final CombatStrike PULSE = new CombatStrike.ModifiedGun(500, 50, 50, true,
            "zb.item.gun.tellraw.resonance.0", Gun.RESONANCE, 100);
    private final GunModule guns;
    private final ParticleAudience particles;
    private final MatchActionBar actionBar;
    private final Predicate<ServerPlayerEntity> active;
    private final Map<UUID, Beam> beams = new HashMap<>();
    private final Map<UUID, Resonance> resonances = new HashMap<>();

    BeamGunSkills(GunModule guns, MatchActionBar actionBar, Predicate<ServerPlayerEntity> active) {
        this.guns = guns;
        this.particles = guns.particles();
        this.actionBar = actionBar;
        this.active = active;
    }

    boolean casting(ServerPlayerEntity player) {
        var resonance = resonances.get(player.getUuid());
        return resonance != null && resonance.age >= 0;
    }

    void requestBeam(ServerPlayerEntity player) {
        if (!active.test(player)) return;
        var beam = beams.computeIfAbsent(player.getUuid(), id -> new Beam(player));
        beam.lease = 6;
    }

    void requestResonance(ServerPlayerEntity player) {
        if (!active.test(player) || !guns.holdsResonance(player)) return;
        var resonance = resonances.computeIfAbsent(player.getUuid(), id -> new Resonance(player));
        if (resonance.age >= 0) return;
        if (resonance.charge < 1000) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.RECORDS, 1, 0.5f);
            return;
        }
        resonance.begin();
    }

    int resonanceDurability(ServerPlayerEntity player, int otherwise) {
        var state = resonances.get(player.getUuid());
        return state != null && state.age >= 0 ? (100 - Math.max(0, state.age - 1)) * 100 : otherwise;
    }

    void chargedByHit(ServerPlayerEntity player) {
        var resonance = resonances.computeIfAbsent(player.getUuid(), id -> new Resonance(player));
        if (resonance.age < 0) resonance.charge = Math.min(1000, resonance.charge + 3);
    }

    void tick(List<ServerPlayerEntity> players, Function<ServerPlayerEntity, Gun> selected) {
        beams.values().removeIf(beam -> {
            var gun = selected.apply(beam.player);
            if (beam.player.isRemoved() || !active.test(beam.player) || gun != Gun.PARALLAX || beam.lease-- <= 0) {
                beam.remove();
                return true;
            }
            beam.tick();
            return false;
        });
        for (var player : players) {
            boolean held = guns.holdsResonance(player);
            var state = resonances.get(player.getUuid());
            if (state != null && state.player != player) {
                int carried = state.cancel();
                state = new Resonance(player);
                state.charge = carried;
                resonances.put(player.getUuid(), state);
            }
            boolean owns = guns.owns(player, Gun.RESONANCE);
            if (state != null && state.age >= 0 && (!active.test(player) || !held || state.slot != player.getInventory().getSelectedSlot())) state.cancel();
            if (!owns || !active.test(player)) continue;
            if (state == null) state = new Resonance(player);
            resonances.put(player.getUuid(), state);
            if (state.age >= 0) state.cast();
            else if (++state.regen == 20) {
                state.regen = 0;
                state.charge = Math.min(1000, state.charge + 2);
            }
            if (held && (state.age >= 0 || !guns.showingReload(player))) state.caption();
        }
    }

    void onLoad(Entity entity) {
        if (entity.getCommandTags().contains(TAG) && beams.values().stream().noneMatch(beam -> beam.model == entity)) entity.discard();
    }

    private record BeamTrace(int steps, Vec3d at, List<LivingEntity> targets, List<GunModule.Barrier> shields) {}

    private BeamTrace trace(ServerWorld world, Vec3d from, Vec3d look) {
        var candidates = guns.targets(world, from, Double.POSITIVE_INFINITY);
        var at = from;
        for (int steps = 0; ; steps++) {
            var cell = BlockPos.ofFloored(at);
            if (cell.getY() <= -65 || cell.getY() >= 2032 || !world.isChunkLoaded(cell)
                    || !GunModule.penetrable(world.getBlockState(cell))) return new BeamTrace(steps, at, List.of(), List.of());
            var targets = new ArrayList<LivingEntity>();
            for (var target : candidates) {
                if (!guns.shieldBody(target) && guns.touchesProjectileSample(target, at)) targets.add(target);
            }
            var shields = guns.barriersAt(at);
            if (!targets.isEmpty() || !shields.isEmpty()) return new BeamTrace(steps, at, targets, shields);
            at = at.add(look.multiply(0.5));
        }
    }

    void clear() {
        beams.values().forEach(Beam::remove);
        beams.clear();
        resonances.values().forEach(Resonance::finish);
        resonances.clear();
    }

    private final class Beam {
        final ServerPlayerEntity player;
        ItemDisplayEntity model;
        int lease;
        boolean red;

        Beam(ServerPlayerEntity player) { this.player = player; }

        void tick() {
            var look = GunRayAim.localForward(player.getYaw(), player.getPitch());
            var from = player.getEyePos().add(look);
            var world = player.getWorld();
            var facing = GunRayAim.facing(from, look);
            var ray = GunRayAim.facing(from, facing.forward()).forward();
            var trace = trace(world, from, ray);
            if (model == null) {
                model = EntityType.ITEM_DISPLAY.create(world, SpawnReason.COMMAND);
                if (model == null) return;
                model.addCommandTag(TAG);
                model.setPosition(from);
                red = player.isSneaking();
                styleModel();
                world.spawnEntity(model);
            } else if (red != player.isSneaking()) {
                red = player.isSneaking();
                styleModel();
            }
            model.refreshPositionAndAngles(from.x, from.y, from.z, facing.yaw(), facing.pitch());
            ((DisplayTransform) model).zb$transform(new AffineTransformation(null, null,
                    new Vector3f(1, 1, trace.steps() * 0.5f), null));
            if (!red) trace.targets().forEach(target -> guns.slow(target, WeaponSlows.Kind.PARALLAX));
            if (!guns.beamPulse(player)) return;
            var fee = guns.beginShot(player, Gun.PARALLAX);
            guns.oneShot(player, true, fee, () -> {
                int punch = red ? -Gun.PARALLAX.punch() : 125;
                for (var target : trace.targets()) {
                    if (guns.touchContactTarget(player, target, Gun.PARALLAX, trace.at())) continue;
                    if (red) guns.cutArmor(target);
                    int damage = red ? (creation(target) ? 50 : 10) : 20;
                    guns.hitAt(player, target, new CombatStrike.ModifiedGun(Gun.PARALLAX, damage), trace.at(), ray, punch, !red);
                }
                var shieldHit = new CombatStrike.ModifiedGun(Gun.PARALLAX, red ? 10 : 20);
                for (var shield : trace.shields()) guns.strikeBarrier(player, shieldHit, shield, trace.at());
                return true;
            });
            guns.finishShot(player, fee, null);
        }

        private boolean creation(LivingEntity entity) {
            var name = ActorVisibility.customCombatName(entity);
            if (name == null || !(name.getContent() instanceof TranslatableTextContent translated)) return false;
            String prefix = "zb.zombie.name.creation.";
            String key = translated.getKey();
            return key.startsWith(prefix) && CREATION_VARIANTS.contains(key.substring(prefix.length()));
        }

        private void styleModel() {
            var stack = Items.STICK.getDefaultStack();
            stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", red ? "parallax0" : "parallax"));
            ((DisplayItem) model).zb$item(stack);
        }

        void remove() { if (model != null) model.discard(); }
    }

    private final class Resonance {
        final ServerPlayerEntity player;
        int charge, regen, age = -1, healClock, slot;
        boolean rooted;
        double jumpStrength;
        StatusEffectInstance savedSpeed, savedSlow;

        Resonance(ServerPlayerEntity player) { this.player = player; }

        void begin() {
            age = regen = healClock = 0;
            slot = player.getInventory().getSelectedSlot();
            var speed = player.getStatusEffect(StatusEffects.SPEED);
            savedSpeed = speed == null ? null : new StatusEffectInstance(speed);
            var slow = player.getStatusEffect(StatusEffects.SLOWNESS);
            savedSlow = slow == null ? null : new StatusEffectInstance(slow);
            var jump = player.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
            if (jump != null) {
                jumpStrength = jump.getBaseValue();
                jump.setBaseValue(-1);
            }
            rooted = true;
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 255, false, false, false));
            var at = player.getPos();
            player.getWorld().playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.PLAYERS, 1.5f, 0);
        }

        void cast() {
            charge = 400 + (100 - age) * 6;
            var world = player.getWorld();
            var at = player.getPos();
            ResonanceEffects.windup(particles, world, at, age);
            if (age >= 20) {
                if (age == 20) {
                    unroot();
                    guns.requestEchoCopy(player, Gun.RESONANCE);
                }
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 2, false, false, false));
                if ((age - 20) % 6 == 0) pulse(world);
                if (--healClock <= 0) heal(world, at);
            }
            if (age == 100) finish();
            else age++;
        }

        private void unroot() {
            if (!rooted) return;
            rooted = false;
            var jump = player.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
            if (jump != null && jump.getBaseValue() == -1) jump.setBaseValue(jumpStrength);
            var slow = player.getStatusEffect(StatusEffects.SLOWNESS);
            if (slow != null && slow.getAmplifier() == 255) {
                player.removeStatusEffect(StatusEffects.SLOWNESS);
                restore(savedSlow);
            }
            savedSlow = null;
        }

        private void restore(StatusEffectInstance old) {
            if (old == null) return;
            int time = old.isInfinite() ? -1 : old.getDuration() - age;
            if (old.isInfinite() || time > 0) {
                player.addStatusEffect(new StatusEffectInstance(old.getEffectType(), time, old.getAmplifier(), old.isAmbient(),
                        old.shouldShowParticles(), old.shouldShowIcon()));
            }
        }

        private void heal(ServerWorld world, Vec3d at) {
            var allies = world.getPlayers().stream().filter(other -> active.test(other) && other.squaredDistanceTo(at) <= 25).toList();
            healClock = allies.size() + 1;
            ResonanceEffects.healing(particles, world, at);
            for (var ally : allies) {
                ally.heal(1);
                PlayerAbsorption.add(ally, 1);
            }
        }

        private void pulse(ServerWorld world) {
            guns.oneShot(player, () -> tracePulse(world));
        }

        private boolean tracePulse(ServerWorld world) {
            var eye = player.getEyePos();
            var look = GunRayAim.localForward(player.getYaw(), player.getPitch());
            var heading = GunRayAim.facing(eye, look);
            var seen = new HashSet<LivingEntity>();
            var struck = new HashSet<LivingEntity>();
            var linked = new HashSet<Text>();
            // A pulse can travel at most 30 blocks and can turn toward a target up to 30 blocks away.
            var possible = guns.targets(world, eye, 62);
            var sample = eye;
            for (int point = 0; point < 60; point++) {
                var cell = BlockPos.ofFloored(sample);
                if (!world.isChunkLoaded(cell) || !GunModule.penetrable(world.getBlockState(cell))) break;
                ResonanceEffects.ray(particles, world, sample);
                var nearby = new Box(sample, sample).expand(0.5);
                for (var target : possible) {
                    if (!available(target) || seen.contains(target) || !target.getBoundingBox().intersects(nearby)
                            || !guns.touchesProjectileSample(target, sample)) continue;
                    seen.add(target);
                    link(target, struck, linked);
                    var next = nextPulseTarget(possible, seen, sample);
                    if (next != null) heading = GunRayAim.lookAt(sample, next.getEyePos());
                }
                sample = sample.add(heading.forward().multiply(0.5));
            }
            return !struck.isEmpty();
        }

        private boolean available(LivingEntity target) {
            return guns.hittable(target) && !guns.shieldBody(target);
        }

        private LivingEntity nextPulseTarget(List<LivingEntity> possible, Set<LivingEntity> seen, Vec3d at) {
            LivingEntity nearest = null;
            double range = 30 * 30;
            for (var target : possible) {
                if (!available(target) || seen.contains(target)) continue;
                double distance = target.squaredDistanceTo(at);
                if (distance > range || distance == range && nearest != null) continue;
                nearest = target;
                range = distance;
            }
            return nearest;
        }

        private void link(LivingEntity target, Set<LivingEntity> struck, Set<Text> linked) {
            var name = ActorVisibility.customCombatName(target);
            if (name == null) {
                if (struck.add(target)) pulseDamage(target);
                return;
            }
            if (!linked.add(name)) return;
            for (var same : guns.targets(player.getWorld(), player.getPos(), Double.POSITIVE_INFINITY)) {
                if (available(same) && name.equals(ActorVisibility.customCombatName(same)) && struck.add(same)) pulseDamage(same);
            }
        }

        private void pulseDamage(LivingEntity target) {
            var feet = target.getPos();
            if (!guns.touchContactTarget(player, target, PULSE, feet)) {
                guns.hitAt(player, target, PULSE, feet, null, 0, false);
            }
        }

        void caption() {
            Text text;
            if (age >= 0) text = Text.translatable("zb.item.gun.resonance.actionbar.2");
            else if (charge >= 1000) text = Text.translatable("zb.item.gun.resonance.actionbar.1", Text.keybind("key.drop").formatted(Formatting.DARK_BLUE, Formatting.BOLD));
            else text = Text.translatable("zb.item.gun.resonance.actionbar.0", Text.literal(Integer.toString(charge)).formatted(Formatting.AQUA), Text.literal("1000").formatted(Formatting.AQUA));
            actionBar.show(player, age >= 0 ? WEAPON_STATUS : WEAPON_CHARGE, text);
        }

        int cancel() {
            if (age < 0) return charge;
            int rest = 400 + Math.max(0, 100 - age) * 6;
            finish();
            charge = rest;
            return rest;
        }

        void finish() {
            if (age < 0) return;
            var current = player.getStatusEffect(StatusEffects.SPEED);
            if (age >= 20 && (current == null || current.getAmplifier() <= 2)) {
                player.removeStatusEffect(StatusEffects.SPEED);
                restore(savedSpeed);
            }
            unroot();
            age = -1;
            charge = 0;
            regen = 0;
            savedSpeed = null;

        }
    }
}
