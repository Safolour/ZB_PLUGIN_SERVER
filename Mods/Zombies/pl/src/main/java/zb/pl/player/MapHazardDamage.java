package zb.pl.player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ObjIntConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.entity.LivingEntity;
import zb.pl.presentation.ActorVisibility;
import net.minecraft.util.Identifier;
import net.minecraft.util.Formatting;

/** Routes authored generic hits through the vanilla hurt window and then the room's defenses. */
public final class MapHazardDamage {
    public static final RegistryKey<DamageType> DROPSHIP_BOMB_TYPE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("zb_pl", "dropship_tnt"));
    public static final Text DROPSHIP_BOMB_CAUSE = Text.translatable("zb.zombie.name.using",
            Text.translatable("zb.zombie.name.remains.dropship").formatted(Formatting.RED),
            Text.translatable("zb.zombie.name.remains.dropship.tnt").formatted(Formatting.RED));
    @FunctionalInterface
    public interface Router {
        void hit(Hazard hazard, ServerPlayerEntity player, int tenths);

        default void hitFrom(Hazard hazard, Entity attacker, ServerPlayerEntity player, int tenths) {
            hit(hazard, player, tenths);
        }

        default ObjIntConsumer<ServerPlayerEntity> source(Hazard hazard) {
            return (player, tenths) -> hit(hazard, player, tenths);
        }
    }

    public enum Hazard {
        LAVA("zb.zombie.name.lava", Formatting.RED.getColorValue()),
        FLOOR_CRIMSON("zb.zombie.name.floor.crimson", 0xdc143c),
        FLOOR_WARPED("zb.zombie.name.floor.warped", 0x008b8b),
        FLOOR_ASHES("zb.zombie.name.floor.ashes", 0x2f4f4f),
        FLOOR_SPIRIT("zb.zombie.name.floor.spirit", 0xd9fcff),
        GUARDIAN_EYE("zb.zombie.name.guardianeye.0", Formatting.WHITE.getColorValue()),
        SUSPENSE_BEAM("zb.zombie.name.suspenseguardian", 0xffbe59),
        TWILIGHT_BEAM("zb.zombie.name.twilight", Formatting.AQUA.getColorValue()),
        ECLIPSE("zb.zombie.name.eclipse", Formatting.BLUE.getColorValue()),
        WARPED_LASER("zb.zombie.name.warpedguardian", 0x008b8b),
        OMEGAGMA("zb.zombie.name.remains.magmaslimeboss", Formatting.DARK_RED.getColorValue()),
        BLAZE_FIRE("zb.zombie.name.remains.blaze", Formatting.YELLOW.getColorValue()),
        FIRE_ARCHER(Text.translatable("zb.zombie.name.nether.crimson.fireskeleton").formatted(Formatting.YELLOW), DamageTypes.MOB_ATTACK),
        WARPED_ARCHER(Text.translatable("zb.zombie.name.nether.warped.warpedskeleton").withColor(0x008b8b), DamageTypes.MOB_ATTACK),
        CRIMSON_GUARD_ZOMBIE(Text.translatable("zb.zombie.name.nether.crimson.guardianzombie").withColor(0xdc143c), DamageTypes.MOB_ATTACK),
        WARPED_GUARD_ZOMBIE(Text.translatable("zb.zombie.name.nether.warped.guardianzombie").withColor(0x008b8b), DamageTypes.MOB_ATTACK),
        ASH_SKELETON(Text.translatable("zb.zombie.name.nether.ashes.ashesskeleton").formatted(Formatting.DARK_RED), DamageTypes.MOB_ATTACK),
        SPIRIT_GHAST_BOLT(Text.translatable("zb.zombie.name.nether.spirit.ghast").formatted(Formatting.DARK_AQUA), DamageTypes.MOB_ATTACK),
        SPIRIT_ARCHER(Text.translatable("zb.zombie.name.nether.spirit.spiritskeleton").withColor(0xd9fcff), DamageTypes.MOB_ATTACK),
        ASH_METEOR(Text.translatable("zb.zombie.name.nether.ashes.meteor").withColor(0xc8aebb), DamageTypes.GENERIC),
        ASHES_BURST(Text.translatable("zb.zombie.name.nether.ashes.ashes").formatted(Formatting.DARK_GRAY), DamageTypes.MOB_ATTACK),
        SOUL_BURST(Text.translatable("zb.zombie.name.nether.spirit.soul").formatted(Formatting.WHITE), DamageTypes.MOB_ATTACK),
        ANNIHILATE_BURST(Text.translatable("zb.zombie.name.nether.spirit.annihilate").formatted(Formatting.BLACK), DamageTypes.GENERIC),
        ASH_WIZARD(Text.translatable("zb.zombie.name.nether.ashes.asheswizard").formatted(Formatting.DARK_PURPLE), DamageTypes.MOB_ATTACK),
        SAMPLE_SWORD(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.sample"),
                Text.translatable("zb.zombie.name.ironsword").formatted(Formatting.WHITE)), DamageTypes.GENERIC),
        CALAMITY_SWORD(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.calamity"),
                Text.translatable("zb.zombie.name.diamondsword").formatted(Formatting.AQUA)), DamageTypes.GENERIC),
        ELUDE_SHOVEL(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.elude"),
                Text.translatable("zb.zombie.name.ironshovel").formatted(Formatting.WHITE)), DamageTypes.GENERIC),
        AVERT_SHOVEL(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.avert"),
                Text.translatable("zb.zombie.name.diamondshovel").formatted(Formatting.AQUA)), DamageTypes.GENERIC),
        DEFEND_PICKAXE(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.defend"),
                Text.translatable("zb.zombie.name.ironpickaxe").formatted(Formatting.WHITE)), DamageTypes.GENERIC),
        BENEDICTION_PICKAXE(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.benediction"),
                Text.translatable("zb.zombie.name.diamondpickaxe").formatted(Formatting.AQUA)), DamageTypes.GENERIC),
        DESTRUCTION_BLAST(Text.translatable("zb.zombie.name.creation.destruction"), DamageTypes.GENERIC),
        COLLAPSE_LASER(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.collapse"),
                Text.translatable("zb.zombie.name.deadeye")), DamageTypes.GENERIC),
        CREATION_RESONANCE(Text.translatable("zb.zombie.name.creation.resonance"), DamageTypes.GENERIC),
        CREATION_ELECTRIFICATION(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.electrification"),
                Text.translatable("zb.zombie.name.electric").withColor(0xfff6bb)), DamageTypes.GENERIC),
        CREATION_CRADLE(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.creation.cradle"),
                Text.translatable("zb.zombie.name.deadeye")), DamageTypes.GENERIC),
        CREATION_QUELL(Text.translatable("zb.zombie.name.creation.quell"), DamageTypes.GENERIC),
        GIANT_LASER(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.giant.lasr"),
                Text.translatable("zb.zombie.name.giantdeadeye")), DamageTypes.GENERIC),
        MUTATE_LASER(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.giant.mutate").formatted(Formatting.DARK_RED),
                Text.translatable("zb.zombie.name.giantdeadeye")), DamageTypes.GENERIC),
        GIANT_DIAMOND_SWORD(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.giant.diamond").formatted(Formatting.AQUA),
                Text.translatable("zb.zombie.name.giant.diamond.sword")), DamageTypes.GENERIC),
        MUTATE_SWORD(Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.giant.mutate").formatted(Formatting.DARK_RED),
                Text.translatable("zb.zombie.name.giant.diamond.sword")), DamageTypes.GENERIC),
        GIANT_LASER_MELEE(Text.translatable("zb.zombie.name.giant.lasr"), DamageTypes.GENERIC),
        GIANT_DIAMOND_MELEE(Text.translatable("zb.zombie.name.giant.diamond").formatted(Formatting.AQUA), DamageTypes.GENERIC),
        GIANT_RAINBOW_MELEE(Text.translatable("zb.zombie.name.giant.rainbow"), DamageTypes.GENERIC),
        GIANT_RGB_MELEE(Text.translatable("zb.zombie.name.giant.rgb"), DamageTypes.GENERIC),
        GIANT_MUTATE_MELEE(Text.translatable("zb.zombie.name.giant.mutate"), DamageTypes.GENERIC),
        RAINBOW_RIFLE(rainbow("rifle"), DamageTypes.MOB_ATTACK),
        RAINBOW_SHOTGUN(rainbow("shotgun"), DamageTypes.MOB_ATTACK),
        RAINBOW_SNIPER(rainbow("sniper"), DamageTypes.MOB_ATTACK),
        RAINBOW_ROCKET(rainbow("rocketlauncher"), DamageTypes.GENERIC),
        RAINBOW_ROCKET_IMPACT(rainbow("rocketlauncher"), DamageTypes.MOB_ATTACK),
        CREEPER(Text.translatable("zb.zombie.name.creeper").formatted(Formatting.DARK_GREEN), DamageTypes.GENERIC),
        LIGHTNING_CREEPER(Text.translatable("zb.zombie.name.lightningcreeper").formatted(Formatting.AQUA), DamageTypes.GENERIC),
        NUCLEAR_CREEPER(Text.translatable("zb.zombie.name.nuclearcreeper"), DamageTypes.GENERIC),
        AUTOMATION_EXPLOSION("zb.zombie.name.automation", 0xff5555),
        CHAOS_STATIC(Text.translatable("zb.zombie.name.chaoszombie").withColor(0xff4d4d), DamageTypes.MOB_ATTACK),
        GIANT_MELEE(Text.translatable("zb.zombie.name.giant").formatted(Formatting.DARK_AQUA), DamageTypes.GENERIC),
        OBVIATE("zb.zombie.name.obviate", 0xaa00aa),
        DISPERSE("zb.zombie.name.disperse", 0xaa00aa),
        BOMBER_TNT(Text.translatable("zb.zombie.name.bomber").formatted(Formatting.YELLOW), DamageTypes.MOB_ATTACK),
        REMAINS_CRIMSON_TNT(remainsBomb("crimson", 0xdc143c), DamageTypes.MOB_ATTACK),
        REMAINS_WARPED_TNT(remainsBomb("warped", 0x008b8b), DamageTypes.MOB_ATTACK),
        REMAINS_ASHES_TNT(remainsBomb("ashes", 0x2f4f4f), DamageTypes.MOB_ATTACK),
        REMAINS_SPIRIT_TNT(remainsBomb("spirit", 0xd9fcff), DamageTypes.MOB_ATTACK),
        CRIMSON_FLAME(Text.translatable("zb.zombie.name.nether.crimson.flame").formatted(Formatting.RED), DamageTypes.MOB_ATTACK),
        SOUL_FLAME(Text.translatable("zb.zombie.name.nether.warped.soulflame").withColor(0xaaefe2), DamageTypes.MOB_ATTACK),
        OBSERVER_EYE(Text.translatable("zb.zombie.name.observereye"), DamageTypes.GENERIC),
        ULTIMATE_CHAOS_GENERIC(Text.translatable("zb.zombie.name.ultimatechaoszombie").formatted(Formatting.RED), DamageTypes.GENERIC),
        ULTIMATE_CHAOS_ATTACK(Text.translatable("zb.zombie.name.ultimatechaoszombie").formatted(Formatting.RED), DamageTypes.MOB_ATTACK),
        LAMDA_ATTACK(Text.translatable("zb.zombie.name.lamda"), DamageTypes.MOB_ATTACK);

        private final Text cause;
        private final RegistryKey<DamageType> type;

        private static Text remainsBomb(String element, int color) {
            return Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.bomber").formatted(Formatting.YELLOW),
                    Text.translatable("zb.zombie.name.remains.bomber.tnt." + element).withColor(color));
        }

        private static Text rainbow(String weapon) {
            return Text.translatable("zb.zombie.name.using", Text.translatable("zb.zombie.name.rainbowzombie"),
                    Text.translatable("zb.zombie.name.rainbow" + weapon));
        }

        Hazard(String key, int color) { this(Text.translatable(key).withColor(color), DamageTypes.GENERIC); }

        Hazard(Text cause, RegistryKey<DamageType> type) {
            this.cause = cause;
            this.type = type;
        }
    }

    private record Hit(int tenths, Text cause) {}

    private final DamageSource dropshipBomb;
    private final Map<Hazard, DamageSource> sources = new EnumMap<>(Hazard.class);
    private final Map<DamageSource, Hazard> kinds = new IdentityHashMap<>();
    private final Map<UUID, Hit> accepted = new HashMap<>();

    public MapHazardDamage(ServerWorld world) {
        // Private identities retain the native feedback of each authored damage type.
        var damageTypes = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE);
        dropshipBomb = new DamageSource(damageTypes.getOrThrow(DROPSHIP_BOMB_TYPE));
        for (var kind : Hazard.values()) {
            var source = new DamageSource(damageTypes.getOrThrow(kind.type));
            sources.put(kind, source);
            kinds.put(source, kind);
        }
    }

    public void hitDropshipBomb(ServerPlayerEntity player, int hundredths) {
        player.damage(player.getWorld(), dropshipBomb, hundredths / 100f);
    }

    public void hit(Hazard hazard, ServerPlayerEntity player, int tenths) {
        player.damage(player.getWorld(), sources.get(hazard), tenths / 10.0f);
    }

    /** Keeps the original attacker/knockback for sources which name an attacker. */
    public void hitFrom(Hazard hazard, Entity attacker, ServerPlayerEntity player, int tenths) {
        var source = new DamageSource(sources.get(hazard).getTypeRegistryEntry(), attacker);
        kinds.put(source, hazard);
        try {
            player.damage(player.getWorld(), source, tenths / 10.0f);
        } finally {
            kinds.remove(source);
        }
    }

    /** Only deltas accepted by vanilla's hurt window enter the per-player settlement. */
    public void accept(ServerPlayerEntity player, DamageSource source, float raw) {
        int tenths = Math.round(raw * 10);
        if (tenths <= 0) return;
        var hazard = kinds.get(source);
        Text cause = hazard != null ? hazard.cause
                : source.getAttacker() instanceof LivingEntity actor ? ActorVisibility.combatName(actor) : null;
        accepted.merge(player.getUuid(), new Hit(tenths, cause), (earlier, hit) -> new Hit(
                (int) Math.min(Integer.MAX_VALUE, (long) earlier.tenths() + hit.tenths()), hit.cause()));
    }

    /** Apply accepted damage collectively before the next round tick. */
    public void settle(List<ServerPlayerEntity> online, SkillDamage.Sink sink) {
        if (accepted.isEmpty()) return;
        for (var player : online) {
            Hit hit = accepted.remove(player.getUuid());
            if (hit != null) sink.hit(player, hit.tenths(), hit.cause());
        }
        accepted.clear();
    }

    public void clear(ServerPlayerEntity player) { accepted.remove(player.getUuid()); }
    public void clear() { accepted.clear(); }
}
