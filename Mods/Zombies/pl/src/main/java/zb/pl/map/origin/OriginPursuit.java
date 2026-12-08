package zb.pl.map.origin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.joml.Vector3f;
import zb.pl.mixin.DisplayTransform;
import zb.pl.perk.PlayerPerks;
import zb.pl.player.PlayerMotion;
import zb.pl.player.SkillDamage;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.MatchNotices;
import zb.pl.settings.PlParticles;
import zb.pl.weapon.FunctionLaserEffects;

/** The returning Origin's three-pass rush and its periodic single-target slash. */
final class OriginPursuit {
    private static final Text SPRINT = Text.translatable("zb.zombie.name.creation.origin.sprint");
    private static final Text SLASH = Text.translatable("zb.zombie.name.creation.origin.slash");
    private static final DustParticleEffect RAIL = new DustParticleEffect(0xffc60000, 1);
    private static final DustColorTransitionParticleEffect DASH_TRAIL = new DustColorTransitionParticleEffect(0xffff0000, 0xff000000, 4);
    private static final TagKey<Block> DASH_PASS = TagKey.of(RegistryKeys.BLOCK, Identifier.of("zb_pl", "origin_dash_pass"));
    private final ServerWorld world;
    private final OriginEffects effects;
    private final SkillDamage.Sink damage, forcedDown;
    private final List<Cut> cuts = new ArrayList<>();
    private final PlayerMotion.Launches launches = new PlayerMotion.Launches();
    private int stage, age, passes, dashCooldown, slashCooldown;
    private UUID target;
    private Vec3d mark;
    private boolean previousAiDisabled, previousGlow;

    OriginPursuit(ServerWorld world, OriginEffects effects, SkillDamage.Sink damage, SkillDamage.Sink forcedDown) {
        this.world = world;
        this.effects = effects;
        this.damage = damage;
        this.forcedDown = forcedDown;
    }

    void reset() {
        stage = age = passes = dashCooldown = 0;
        slashCooldown = 600;
    }

    boolean active() { return stage > 0; }

    void clock(OriginFighter boss, List<ServerPlayerEntity> active) {
        if (dashCooldown > 0) --dashCooldown;
        launches.tick();
        cuts.removeIf(Cut::tick);
        if (slashCooldown > 0 && --slashCooldown > 0) return;
        var targets = eligible(boss, active);
        if (targets.size() < 2) return;
        slashCooldown = 600;
        var player = targets.get(world.getRandom().nextInt(targets.size()));
        var at = player.getPos();
        var display = effects.itemDisplay(at.add(0, 1.2, 0), Items.DIAMOND.getDefaultStack(), "slash");
        var pose = (DisplayTransform) display;
        pose.zb$brightness(new Brightness(15, 0));
        pose.zb$transform(new AffineTransformation(null, null, new Vector3f(6, 15, 0.1f), null));
        OriginEffects.billboard(display);
        effects.add(display);
        cuts.add(new Cut(display));
        effects.sound(SoundEvents.ITEM_TOTEM_USE, at, 2, 1);
        effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 1);
        effects.sound(SoundEvents.ITEM_TRIDENT_THUNDER.value(), at, 2, 0);
        effects.sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, at, 2, 0);
        effects.light(at, 1, true);
        forcedDown.hit(player, 0, Text.translatable("zb.zombie.name.using", boss.name, SLASH));
    }

    boolean canDash(OriginFighter boss, List<ServerPlayerEntity> active) {
        return dashCooldown == 0 && boss.health < boss.maxHealth / 2 && !eligible(boss, active).isEmpty();
    }

    void startDash(OriginFighter boss, List<ServerPlayerEntity> active) {
        previousAiDisabled = boss.body.isAiDisabled();
        previousGlow = boss.body.isGlowing();
        passes = 0;
        windup(boss, active);
    }

    private boolean windup(OriginFighter boss, List<ServerPlayerEntity> active) {
        var targets = eligible(boss, active);
        if (targets.isEmpty()) return false;
        var player = targets.get(world.getRandom().nextInt(targets.size()));
        target = player.getUuid();
        mark = player.getPos();
        stage = 1;
        age = 0;
        ++passes;
        boss.body.setAiDisabled(true);
        boss.body.setGlowing(true);
        boss.body.setVelocity(Vec3d.ZERO);
        var at = boss.body.getPos();
        for (var viewer : world.getPlayers()) {
            if (viewer.squaredDistanceTo(at) > 80 * 80) continue;
            MatchNotices.titleCue(viewer, Text.translatable("zb.zombie.laser"), Text.translatable("zb.zombie.origin.title.2"), 0, 30, 0);
            viewer.sendMessage(Text.translatable("zb.zombie.origin.tellraw.2"), false);
            ArenaSound.personal(viewer, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 2, 1);
        }
        effects.sound(SoundEvents.ENTITY_BREEZE_SHOOT, at, 2, 0);
        return true;
    }

    /** Returns true when the third pass ends and a follow-up can begin. */
    boolean tick(OriginFighter boss, List<ServerPlayerEntity> active) {
        var eligible = eligible(boss, active);
        if (eligible.isEmpty()) {
            cancelDash(boss);
            return false;
        }
        ++age;
        if (stage == 1) {
            if (age <= 30) {
                for (var player : eligible) if (target.equals(player.getUuid())) mark = player.getPos();
            }
            var rotation = OriginTargeting.Rotation.facing(boss.body.getPos(), mark);
            boss.body.setYaw(rotation.yaw());
            boss.body.setHeadYaw(rotation.yaw());
            boss.body.setBodyYaw(rotation.yaw());
            boss.body.setPitch(rotation.pitch());
            warning(boss.body.getPos(), rotation.yaw());
            if (age < 40) return false;
            age = 0;
            stage = 2;
            boss.body.setPitch(0);
            boss.body.setGlowing(false);
            boss.body.setVelocity(Vec3d.ZERO);
            effects.sound(SoundEvents.ITEM_TOTEM_USE, boss.body.getPos(), 2, 1);
        }
        return move(boss, active);
    }

    private void warning(Vec3d from, float yaw) {
        var axis = FunctionLaserEffects.forward(yaw, 0);
        var left = axis.crossProduct(FunctionLaserEffects.forward(yaw, -90)).negate().multiply(0.8);
        var sample = from.add(0, 0.1, 0);
        for (int step = 0; step <= 100; step++) {
            particles(RAIL, sample, sample.add(left), 1, 0, 0, 0, 0);
            particles(RAIL, sample, sample.subtract(left), 1, 0, 0, 0, 0);
            sample = sample.add(axis.multiply(0.5));
        }
    }

    private boolean move(OriginFighter boss, List<ServerPlayerEntity> active) {
        var forward = FunctionLaserEffects.forward(boss.body.getYaw(), 0);
        var origin = boss.body.getPos();
        boolean blocked = false;
        var cause = Text.translatable("zb.zombie.name.using", boss.name, SPRINT);
        for (int step = 0; step < 3; step++) {
            var at = boss.body.getPos();
            var next = at.add(forward);
            if (!passable(at.add(forward.multiply(0.5))) || !passable(next)) {
                blocked = true;
                break;
            }
            boss.move(next, boss.body.getYaw());
            for (var player : active) {
                if (player.squaredDistanceTo(next) > 4) continue;
                var feet = player.getPos();
                damage.hit(player, 160, cause);
                effects.sound(SoundEvents.BLOCK_ANVIL_LAND, feet, 2, 0);
                if (!PlayerPerks.has(player, "no_knockback")) {
                    launches.enqueue(player, new Vec3i(push(feet.x, origin.x), push(feet.y, origin.y) + 3000, push(feet.z, origin.z)));
                }
            }
        }
        var at = boss.body.getPos();
        var trail = at.add(0, 1, 0);
        particles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at, trail, 3, 1, 0.5, 1, 0);
        particles(ParticleTypes.SQUID_INK, at, trail, 10, 1, 0.5, 1, 0.3);
        particles(DASH_TRAIL, at, trail, 3, 1, 0.5, 1, 0);
        effects.sound(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value(), at, 2, 0);
        effects.sound(SoundEvents.ITEM_TRIDENT_THROW.value(), at, 2, 0);
        if (!blocked && age < 7) return false;
        var end = at.add(0, 1.5, 0);
        particles(ParticleTypes.WHITE_SMOKE, at, end, 50, 1, 1, 1, 0.2);
        particles(ParticleTypes.GUST_EMITTER_LARGE, at, end, 1, 0, 0, 0, 0);
        effects.sound(SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, at, 2, 2);
        effects.sound(SoundEvents.BLOCK_END_PORTAL_SPAWN, at, 2, 2);
        if (passes < 3 && windup(boss, active)) return false;
        boolean completed = passes == 3;
        cancelDash(boss);
        return completed;
    }

    private void particles(ParticleEffect effect, Vec3d selector, Vec3d at, int count, double x, double y, double z, double speed) {
        PlParticles.otherLevelsWithin(world, effect, selector, at, 80, count, count, x, y, z, speed);
    }

    private static int push(double feet, double origin) {
        return Math.floorDiv(MathHelper.floor(feet * 10_000) - MathHelper.floor(origin * 10_000), 2);
    }

    private boolean passable(Vec3d at) {
        return world.getBlockState(BlockPos.ofFloored(at.add(0, 0.2, 0))).isIn(DASH_PASS)
                && world.getBlockState(BlockPos.ofFloored(at.add(0, 1.5, 0))).isIn(DASH_PASS);
    }

    private List<ServerPlayerEntity> eligible(OriginFighter boss, List<ServerPlayerEntity> active) {
        return active.stream().filter(player -> !player.isSpectator() && player.squaredDistanceTo(boss.body) <= 6400).toList();
    }

    private void cancelDash(OriginFighter boss) {
        stage = age = 0;
        dashCooldown = 600;
        boss.body.setGlowing(previousGlow);
        boss.body.setAiDisabled(previousAiDisabled);
        mark = null;
        target = null;
    }

    void clear(OriginFighter boss) {
        if (active()) cancelDash(boss);
        launches.clear();
        cuts.forEach(cut -> effects.remove(cut.display));
        cuts.clear();
    }

    private final class Cut {
        final ItemDisplayEntity display;
        int age;

        Cut(ItemDisplayEntity display) { this.display = display; }

        boolean tick() {
            if (++age >= 20) {
                effects.remove(display);
                return true;
            }
            var scale = OriginGeometry.slash()[age];
            ((DisplayTransform) display).zb$transform(new AffineTransformation(null, null,
                    new Vector3f((float) scale[0], (float) scale[1], 0.1f), null));
            return false;
        }
    }
}
