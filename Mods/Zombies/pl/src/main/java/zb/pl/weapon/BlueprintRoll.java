package zb.pl.weapon;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import com.google.gson.JsonObject;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import zb.pl.presentation.ParticleAudience;

/** A Blueprint's rolled properties follow that specific item through upgrades, display and Echo. */
public record BlueprintRoll(int upgrades, int progress, int damageTenths, int ammo, int clip, int interval, int reload,
                     int halfSteps, int punch, int gold, int criticalGold, int pellets, int additional, int delay,
                     int spreadX, int spreadY, int offsetX, int offsetY, int quality, List<Text> lines,
                     ParticleEffect particle, SoundEvent sound, float pitch) implements CombatStrike {
    private static final String LORE = "zb.item.gun.blueprint.lore.";
    private static final List<String> SOUNDS = List.of("block.note_block.xylophone", "block.iron.break", "block.bone_block.break",
            "block.cherry_leaves.break", "block.chain.break", "block.trial_spawner.close_shutter", "block.trial_spawner.eject_item");

    /** Persist gameplay roll data; the companion ItemStack retains its generated display lore. */
    public JsonObject encode() {
        var json = new JsonObject();
        json.addProperty("upgrades", upgrades);
        json.addProperty("progress", progress);
        json.addProperty("damageTenths", damageTenths);
        json.addProperty("ammo", ammo);
        json.addProperty("clip", clip);
        json.addProperty("interval", interval);
        json.addProperty("reload", reload);
        json.addProperty("halfSteps", halfSteps);
        json.addProperty("punch", punch);
        json.addProperty("gold", gold);
        json.addProperty("criticalGold", criticalGold);
        json.addProperty("pellets", pellets);
        json.addProperty("additional", additional);
        json.addProperty("delay", delay);
        json.addProperty("spreadX", spreadX);
        json.addProperty("spreadY", spreadY);
        json.addProperty("offsetX", offsetX);
        json.addProperty("offsetY", offsetY);
        json.addProperty("quality", quality);
        json.add("particle", encodeParticle(particle));
        json.addProperty("sound", sound.id().toString());
        json.addProperty("pitch", pitch);
        return json;
    }

    public static BlueprintRoll decode(JsonObject json, List<Text> lines) {
        ParticleEffect particle = decodeParticle(json.getAsJsonObject("particle"));
        return new BlueprintRoll(json.get("upgrades").getAsInt(), json.get("progress").getAsInt(),
                json.get("damageTenths").getAsInt(), json.get("ammo").getAsInt(), json.get("clip").getAsInt(),
                json.get("interval").getAsInt(), json.get("reload").getAsInt(), json.get("halfSteps").getAsInt(),
                json.get("punch").getAsInt(), json.get("gold").getAsInt(), json.get("criticalGold").getAsInt(),
                json.get("pellets").getAsInt(), json.get("additional").getAsInt(), json.get("delay").getAsInt(),
                json.get("spreadX").getAsInt(), json.get("spreadY").getAsInt(), json.get("offsetX").getAsInt(),
                json.get("offsetY").getAsInt(), json.get("quality").getAsInt(), List.copyOf(lines), particle,
                SoundEvent.of(Identifier.of(json.get("sound").getAsString())), json.get("pitch").getAsFloat());
    }

    /** Extracts the generated-stat lines from the Blueprint item's saved lore component. */
    public static List<Text> linesFromItemLore(List<Text> lore) {
        if (lore == null || lore.size() < 8) throw new IllegalArgumentException("Saved Blueprint has no complete lore");
        return List.copyOf(lore.subList(5, lore.size() - 3));
    }

    private static JsonObject encodeParticle(ParticleEffect particle) {
        var json = new JsonObject();
        if (particle instanceof DustParticleEffect dust) {
            json.addProperty("type", "dust");
            json.addProperty("color", packedColor(dust.getColor()));
            json.addProperty("scale", dust.getScale());
        } else if (particle instanceof DustColorTransitionParticleEffect transition) {
            json.addProperty("type", "dust_transition");
            json.addProperty("from", packedColor(transition.getFromColor()));
            json.addProperty("to", packedColor(transition.getToColor()));
            json.addProperty("scale", transition.getScale());
        } else {
            throw new IllegalArgumentException("Unsupported Blueprint particle: " + particle.getType());
        }
        return json;
    }

    private static ParticleEffect decodeParticle(JsonObject json) {
        float scale = json.get("scale").getAsFloat();
        return switch (json.get("type").getAsString()) {
            case "dust" -> new DustParticleEffect(json.get("color").getAsInt(), scale);
            case "dust_transition" -> new DustColorTransitionParticleEffect(
                    json.get("from").getAsInt(), json.get("to").getAsInt(), scale);
            default -> throw new IllegalArgumentException("Unknown Blueprint particle type: " + json.get("type"));
        };
    }

    private static int packedColor(org.joml.Vector3f color) {
        return Math.clamp(Math.round(color.x * 255), 0, 255) << 16
                | Math.clamp(Math.round(color.y * 255), 0, 255) << 8
                | Math.clamp(Math.round(color.z * 255), 0, 255);
    }

    public static BlueprintRoll roll(Random random, int upgrades, int limit) {
        int progress = Math.clamp(upgrades * 1000 / limit, 0, 1000);
        var roll = new Roller(random, progress);
        int damage = roll.stat(4, 10, 100, false, BlueprintRoll::tenths);
        int ammo = roll.stat(5, 0, 1000, false, Integer::toString);
        int clip = roll.stat(6, 1, 99, false, Integer::toString);
        int interval = roll.stat(7, 5, 20, true, BlueprintRoll::seconds);
        int reload = roll.stat(8, 30, 100, true, BlueprintRoll::seconds);
        int range = roll.stat(9, 2, 64, false, value -> Integer.toString(value / 2));
        int punch = roll.stat(10, -200, 200, false, value -> tenths(Math.floorDiv(value, 10)));
        int spreadX = 0, spreadY = 0, offsetX = 0, offsetY = 0, pellets = 1, additional = 0, delay = 0;
        if (progress >= 500) {
            int px = roll.quality(), py = roll.quality();
            spreadX = 2 * (100 - px);
            spreadY = 2 * (100 - py);
            roll.line(16, tenths((spreadX + spreadY) / 2), (px + py) / 2);
            px = roll.quality();
            py = roll.quality();
            offsetX = (49 * (100 - px) + 50) / 100;
            offsetY = (49 * (100 - py) + 50) / 100;
            roll.line(17, tenths((offsetX + offsetY) / 2), (px + py + 1) / 2);
            pellets = roll.stat(15, 1, 3, false, Integer::toString);
        }
        if (progress >= 750) {
            delay = roll.stat(14, 1, 10, true, Integer::toString);
            additional = roll.stat(13, 0, 2, false, value -> Integer.toString(value + 1));
        }
        int gold = roll.stat(11, -15, 10, false, Integer::toString);
        int critical = roll.stat(12, -20, 15, false, Integer::toString);
        int colorA = random.nextInt(0x1000000), colorB = random.nextInt(0x1000000);
        ParticleEffect dust = random.nextBoolean() ? new DustColorTransitionParticleEffect(colorA, colorB, 0.7f)
                : new DustParticleEffect(colorA, 0.7f);
        String sound = SOUNDS.get(random.nextInt(SOUNDS.size()));
        return new BlueprintRoll(upgrades, progress, damage, ammo, clip, interval, reload, range, punch, gold, critical,
                pellets, additional, delay, spreadX, spreadY, offsetX, offsetY, roll.sum / roll.values.size(), List.copyOf(roll.values),
                dust, SoundEvent.of(Identifier.ofVanilla(sound)), random.nextBetween(0, 2000) / 1000f);
    }

    @Override public int knockbackPower() { return punch; }
    @Override public int hitGold() { return gold; }
    @Override public boolean isGun() { return true; }

    public List<Text> shopStatLines() {
        return Gun.shopStatLines(List.of(tenths(damageTenths), Integer.toString(ammo), Integer.toString(clip),
                Gun.seconds(interval), Gun.seconds(reload), Integer.toString(halfSteps / 2)));
    }

    public ItemStack item() {
        var item = Gun.BLUEPRINT.createItem();
        if (progress >= 250) item.set(DataComponentTypes.ITEM_MODEL, Identifier.of("custom", "tools/function" + (progress / 250 - 1)));
        item.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("zb.item.gun.blueprint.name", percent(quality)));
        var lore = new ArrayList<Text>();
        for (int first : new int[]{0, 1, 18, 19}) lore.add(Text.translatable(LORE + first));
        lore.add(Text.empty());
        lore.addAll(lines);
        lore.add(Text.empty());
        lore.add(Text.translatable(LORE + "3", countText()));
        lore.add(Text.empty());
        lore.add(Text.translatable("zb.item.gun.end.0"));
        lore.add(Text.translatable("zb.item.gun.end.1"));
        item.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return item;
    }

    public void play(ServerPlayerEntity player) {
        var at = player.getPos();
        player.getWorld().playSound(null, at.x, at.y, at.z, sound, SoundCategory.RECORDS, 1, pitch);
    }

    public List<GunRayAim> aim(Vec3d eye, float yaw, float pitch, Random random) {
        int crosshairX = rollOffset(random, offsetX);
        int crosshairY = rollOffset(random, offsetY);
        var initial = GunRayAim.facing(eye, GunRayAim.localForward(yaw, pitch));
        var rays = new ArrayList<GunRayAim>(pellets);
        for (int index = 0; index < pellets; index++) {
            float pelletYaw = spreadX == 0 ? initial.yaw() : shifted(initial.yaw(), rollOffset(random, spreadX));
            float pelletPitch = spreadY == 0 ? initial.pitch() : shiftedPitch(initial.pitch(), rollOffset(random, spreadY));
            if (crosshairX != 0 || crosshairY != 0) {
                pelletYaw = shifted(pelletYaw, crosshairX);
                pelletPitch = shiftedPitch(pelletPitch, crosshairY);
            }
            var first = GunRayAim.localForward(pelletYaw, pelletPitch);
            rays.add(new GunRayAim(first, GunRayAim.facing(eye, first).forward()));
        }
        return rays;
    }

    private static int rollOffset(Random random, int magnitude) {
        int hundredths = magnitude * 5;
        return hundredths == 0 ? 0 : random.nextBetween(-hundredths, hundredths);
    }

    private static float shifted(float angle, int offset) {
        return (float) ((MathHelper.floor(angle * 100.0) + offset) * 0.01);
    }

    private static float shiftedPitch(float pitch, int offset) {
        return Math.clamp(shifted(pitch, offset), -90.0f, 90.0f);
    }

    private Text countText() { return Text.literal("§b" + upgrades + "§r"); }

    public void trace(ParticleAudience particles, ServerPlayerEntity player, Vec3d from, Vec3d direction, int firstSample, int lastSample) {
        for (int sample = firstSample; sample <= lastSample; sample++) {
            traceSample(particles, player, from.add(direction.multiply((sample - firstSample) * 0.5)), sample);
        }
    }

    public void traceSample(ParticleAudience particles, ServerPlayerEntity player, Vec3d at, int sample) {
        particles.weaponTrail(player.getWorld(), particle, at.x, at.y, at.z, 1, 0, 0, 0, 0, sample < 10);
    }

    private static String tenths(int value) { return String.format(Locale.ROOT, "%.1f", value / 10.0); }
    private static String seconds(int value) { return String.format(Locale.ROOT, "%.2f", value / 20.0); }

    static Text percent(int value) {
        int red = Math.clamp((75 - value) * 255 / 25, 0, 255);
        int green = Math.min(255, value * 255 / 50);
        int blue = Math.max(0, (value - 75) * 255 / 25);
        int color = red << 16 | green << 8 | blue;
        return Text.translatable(LORE + "2", Text.literal(Integer.toString(value)).withColor(color))
                .styled(style -> style.withColor(color).withItalic(false));
    }

    private static final class Roller {
        final Random random;
        final int progress;
        final List<Text> values = new ArrayList<>();
        int sum;

        Roller(Random random, int progress) {
            this.random = random;
            this.progress = progress;
        }

        int quality() {
            int raw = random.nextInt(1000) < progress ? random.nextBetween(progress, 1000) : random.nextBetween(0, 1000);
            return Math.max(1, (raw + 9) / 10);
        }

        int stat(int lore, int min, int max, boolean inverted, IntFunction<String> formatting) {
            int rating = quality();
            int value = min + (max - min) * (inverted ? 100 - rating : rating) / 100;
            line(lore, formatting.apply(value), rating);
            return value;
        }

        void line(int lore, String shown, int rating) {
            values.add(Text.translatable(LORE + lore, Text.literal("§a" + shown + "§r"), percent(rating)));
            sum += rating;
        }
    }
}
