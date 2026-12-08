package zb.pl.map.temperature;

import zb.pl.settings.PlParticles;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.GameMode;
import zb.pl.presentation.ArenaSound;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import zb.pl.presentation.MatchNotices;

/** Lab heat effects, clickable instructions and ticker display. */
public final class TemperatureModule {
    private static final Box ARENA = new Box(286, 90, 129, 315, 116, 174);
    private static final String TEXT = "zb.area.temperature.";
    private final ServerWorld world;
    private final HeatModel heat = new HeatModel();
    private final TemperatureDisplay display;
    private int previousTier;
    private int lastDisplay = -1;
    private int hurtTicks;

    public TemperatureModule(ServerWorld world) {
        this.world = world;
        this.display = new TemperatureDisplay(world);
    }

    public HeatModel model() { return heat; }
    public boolean owns(Entity entity) { return display.owns(entity); }
    public void onLoad(Entity entity) { display.onLoad(entity); }

    public void newRound(int round) {
        heat.round(round);
        if (heat.showsTemperature()) rebuildDisplay();
        else clearDisplay();
    }

    public void announceNether() {
        rebuildDisplay();
        for (var player : world.getPlayers()) {
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.AMBIENT, 10, 1);
            player.sendMessage(Text.translatable("zb.area.nether").formatted(Formatting.YELLOW), false);
        }
    }

    public void tick(int mobs, int flames, int guardianTargets, List<ServerPlayerEntity> active,
                     Consumer<ServerPlayerEntity> damage) {
        if (!heat.showsTemperature()) return;
        heat.tick(mobs, flames, guardianTargets);
        updateDisplay();
        if (heat.tier() < 4) return;
        if (++hurtTicks < 20) return;
        hurtTicks = 0;
        for (var player : active) {
            if (player.interactionManager.getGameMode() != GameMode.ADVENTURE || !ARENA.intersects(player.getBoundingBox())) continue;
            criticalTitle(player, 100, 0);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2, false, true));
            ArenaSound.at(world, player.getPos(), SoundEvents.ENTITY_PLAYER_HURT_ON_FIRE, SoundCategory.AMBIENT, 2, 0);
            var at = player.getPos().add(0, 1, 0);
            boolean finalRound = heat.round() == 40;
            boolean reduced = finalRound && world.getRandom().nextBoolean();
            PlParticles.otherLevels(world, ParticleTypes.FLASH, at, 1, reduced ? 1 : -1, 0);
            PlParticles.otherLevels(world, ParticleTypes.FLAME, at, 10, finalRound ? 5 : -1, 0.2);
            PlParticles.otherLevels(world, ParticleTypes.LAVA, at, 3, reduced ? 2 : finalRound ? 1 : -1, 0);
            damage.accept(player);
        }
    }

    public void raise(int degrees) {
        heat.raise(degrees);
        if (heat.showsTemperature()) updateDisplay();
    }

    public void purify() {
        if (!heat.showsTemperature()) return;
        heat.purify(world.getRandom().nextBetween(16, 24));
        updateDisplay();
    }

    public void help(ServerPlayerEntity player) {
        int tier = heat.tier();
        player.sendMessage(Text.translatable(TEXT + "tellraw.5"), false);
        var descriptions = List.of(Text.translatable(TEXT + "tellraw.11"), Text.translatable(TEXT + "tellraw.12", "30%"),
                Text.translatable(TEXT + "tellraw.13"), Text.translatable(TEXT + "tellraw.12", "60%"),
                Text.translatable(TEXT + "tellraw.14"), Text.translatable(TEXT + "tellraw.15"));
        for (int index = 0; index <= 5; index++) {
            String min = Integer.toString(index == 0 ? 0 : index == 5 ? 100 : index * 20 + 1);
            String max = Integer.toString(index == 4 ? 99 : (index + 1) * 20);
            String key = TEXT + "tellraw." + (index == 5 ? (index == tier ? 10 : 9) : (index == tier ? 8 : 7));
            var message = index == 5 ? Text.translatable(key, min, descriptions.get(index))
                    : Text.translatable(key, min, max, descriptions.get(index));
            player.sendMessage(message, false);
        }
        player.sendMessage(Text.translatable(TEXT + "tellraw.6"), false);
    }

    public void clear() {
        heat.round(0);
        clearDisplay();
    }

    private void clearDisplay() {
        display.clear();
        previousTier = 0;
        lastDisplay = -1;
        hurtTicks = 0;
    }

    private void rebuildDisplay() {
        display.clear();
        lastDisplay = -1;
        updateDisplay();
    }

    private void updateDisplay() {
        int current = heat.temperature();
        if (current != lastDisplay) {
            display.show(current);
            lastDisplay = current;
        }
        int tier = heat.tier();
        if (tier > previousTier) rise(tier);
        previousTier = tier;
    }

    private void rise(int tier) {
        Text result = switch (tier) {
            case 1 -> Text.translatable(TEXT + "tellraw.1", "30%");
            case 2 -> Text.translatable(TEXT + "tellraw.2");
            case 3 -> Text.translatable(TEXT + "tellraw.1", "60%");
            case 4 -> Text.translatable(TEXT + "tellraw.3");
            default -> Text.translatable(TEXT + "tellraw.4");
        };
        var threshold = Integer.toString(tier == 5 ? 100 : tier * 20 + 1);
        for (var player : world.getPlayers()) {
            player.sendMessage(Text.translatable(TEXT + "tellraw.0", threshold, result,
                    Text.translatable("zb.zombie.name.monhan").withColor(0xff674e)), false);
            player.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.AMBIENT, 2, 1);
            if (tier >= 4) criticalTitle(player, 60, 10);
        }
    }

    private static void criticalTitle(ServerPlayerEntity player, int stay, int fade) {
        MatchNotices.title(player, Text.translatable(TEXT + "title.0"), Text.translatable(TEXT + "title.1"), 0, stay, fade);
    }
}
