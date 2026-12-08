package zb.pl.shop.lucky;

import java.text.NumberFormat;
import java.time.Month;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import zb.pl.economy.MatchEconomy;
import zb.pl.presentation.ArenaSound;
import zb.pl.presentation.NameMarker;
import zb.pl.shop.lucky.LuckyGuarantee.Selection;
import zb.pl.shop.lucky.LuckyPrizes.Prize;

/** Stateful double chest with the original roll, owner-only claiming and shopping sale. */
public final class LuckyChest {
    public interface Awards {
        /** Equip or refill the prize and send the receipt, or return the original rejection suffix. */
        int claim(ServerPlayerEntity player, Prize prize);
    }

    /** Physical left/right chest halves and the authored sound and prize positions. */
    public record Site(Vec3d origin, Vec3d center, Direction facing, BlockPos left, BlockPos right, String entityTag) {
        public Site {
            Objects.requireNonNull(origin);
            Objects.requireNonNull(center);
            left = left.toImmutable();
            right = right.toImmutable();
            if (!facing.getAxis().isHorizontal() || !left.offset(facing.rotateYClockwise()).equals(right)
                    || Objects.requireNonNull(entityTag).isBlank()) {
                throw new IllegalArgumentException("Invalid lucky double chest site");
            }
        }
    }

    public record Rules(int standardPrice, int salePrice, int reservationDraws, int reservationPrice) {
        public Rules {
            if (standardPrice < 0 || salePrice < 0 || reservationDraws < 1 || reservationPrice < 0) {
                throw new IllegalArgumentException("Invalid lucky chest prices or reservation threshold");
            }
        }
    }

    public static final Rules STANDARD_RULES = new Rules(1000, 100, 4, 1000);

    private enum Stage { IDLE, ROLLING, READY }
    private static final String TEXT = "zb.luckychest.";
    private static final Set<Integer> ROLL_FRAMES = Set.of(194, 188, 182, 176, 168, 160, 152, 144, 134, 124,
            114, 104, 92, 80, 68, 56, 42, 28, 14);
    private static final float[] PITCH = {0.64f, 1, 1.5f, 1};
    private static final int LID_EVENT = 1;
    private static final int BLOCK_FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private final ServerWorld world;
    private final MatchEconomy economy;
    private final Site site;
    private final Rules rules;
    private final LuckyPrizes prizes;
    private final IntSupplier round;
    private final Supplier<Month> month;
    private final BooleanSupplier shoppingSale;
    private final Awards awards;
    private final LuckyGuarantee guarantee;
    private final Set<Entity> parts = new HashSet<>();
    private Stage stage = Stage.IDLE;
    private ArmorStandEntity price, itemName, countdown;
    private ItemEntity icon;
    private UUID buyer;
    private Prize shown, forced;
    private int remaining, notes, lastPrice;
    private boolean discounted, active;

    public LuckyChest(ServerWorld world, MatchEconomy economy, Site site, Rules rules, LuckyPrizes prizes,
                      IntSupplier round, Supplier<Month> month, BooleanSupplier shoppingSale, Awards awards) {
        this.world = world;
        this.economy = economy;
        this.site = site;
        this.rules = rules;
        this.prizes = prizes;
        this.guarantee = new LuckyGuarantee(economy, rules.reservationDraws(), rules.reservationPrice());
        this.round = round;
        this.month = month;
        this.shoppingSale = shoppingSale;
        this.awards = awards;
    }

    public void start() {
        stop();
        active = true;
        ensureBlocks();
        label(2, Text.translatable(TEXT + "1"));
        price = label(1.75, Text.empty());
        priceText();
    }

    public boolean owns(World world, BlockPos position) {
        return active && this.world == world && (site.left().equals(position) || site.right().equals(position));
    }

    private void ensureBlocks() {
        var chest = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, site.facing());
        var left = chest.with(ChestBlock.CHEST_TYPE, ChestType.LEFT);
        var right = chest.with(ChestBlock.CHEST_TYPE, ChestType.RIGHT);
        if (world.getBlockState(site.left()) == left && world.getBlockState(site.right()) == right) return;
        // The authored round transitions also replace Y=92. Reattach both chest halves after the terrain copy.
        world.setBlockState(site.left(), left, BLOCK_FLAGS);
        world.setBlockState(site.right(), right, BLOCK_FLAGS);
        setLid(stage != Stage.IDLE);
    }

    private void setLid(boolean open) {
        int viewers = open ? 1 : 0;
        world.addSyncedBlockEvent(site.left(), Blocks.CHEST, LID_EVENT, viewers);
        world.addSyncedBlockEvent(site.right(), Blocks.CHEST, LID_EVENT, viewers);
    }
    public LuckyGuarantee guarantee() { return guarantee; }
    public List<Prize> pool() { return prizes.available(round.getAsInt(), month.get()); }

    public Selection chooseReservation(UUID player, Prize prize, boolean change) {
        return guarantee.choose(player, prize, pool(), change);
    }

    public void use(ServerPlayerEntity player) {
        if (!active) return;
        if (stage == Stage.ROLLING || stage == Stage.READY) {
            if (!player.getUuid().equals(buyer)) reject(player, 4);
            else if (stage == Stage.READY) {
                int error = awards.claim(player, shown);
                if (error == 0) close();
                else reject(player, error);
            }
            return;
        }
        var available = pool();
        if (available.isEmpty()) return;
        discounted = shoppingSale.getAsBoolean();
        if (!economy.spend(player.getUuid(), discounted ? rules.salePrice() : rules.standardPrice())) {
            reject(player, 2);
            return;
        }
        buyer = player.getUuid();
        stage = Stage.ROLLING;
        remaining = 200;
        notes = 0;
        forced = guarantee.draw(buyer, discounted);
        price.setCustomName(Text.empty().append(Text.literal(player.getGameProfile().getName()).formatted(Formatting.YELLOW, Formatting.BOLD))
                .append(" ").append(Text.translatable(TEXT + "3")));
        itemName = label(1.5, Text.empty());
        roll(available);
        ArenaSound.at(world, site.origin(), SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.AMBIENT, 1, 1);
        setLid(true);
    }

    public void tick() {
        if (!active) return;
        ensureBlocks();
        // A client that begins watching the chest mid-roll also receives its current lid state.
        if (stage != Stage.IDLE && world.getTime() % 10 == 0) setLid(true);
        if (stage == Stage.IDLE) {
            int cost = price();
            if (cost != lastPrice) priceText();
            return;
        }
        --remaining;
        if (stage == Stage.ROLLING) {
            if (discounted && remaining == 125) remaining = 1;
            if (ROLL_FRAMES.contains(remaining)) roll(pool());
            if (remaining == 0) finishRoll();
        } else if (remaining <= 0) {
            var player = world.getServer().getPlayerManager().getPlayer(buyer);
            if (player != null) player.sendMessage(Text.translatable(TEXT + "tellraw.5"), false);
            close();
        } else if (remaining % 2 == 0) updateCountdown();
    }

    private int price() { return shoppingSale.getAsBoolean() ? rules.salePrice() : rules.standardPrice(); }

    private void priceText() {
        lastPrice = price();
        price.setCustomName(Text.literal(NumberFormat.getIntegerInstance(Locale.US).format(lastPrice) + " ")
                .formatted(Formatting.YELLOW, Formatting.BOLD)
                .append(Text.translatable(TEXT + "2").styled(style -> style.withBold(false))));
    }

    private void roll(List<Prize> available) {
        if (available.isEmpty()) return;
        var random = world.getRandom();
        var candidate = available.get(random.nextInt(available.size()));
        if (candidate.equals(shown) && available.size() > 1) {
            int slot = available.indexOf(shown);
            int alternate = random.nextInt(available.size() - 1);
            candidate = available.get(alternate >= slot ? alternate + 1 : alternate);
        }
        display(candidate);
        ArenaSound.at(world, site.center(), SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.RECORDS, 1, PITCH[notes++ % PITCH.length]);
    }

    private void display(Prize candidate) {
        shown = candidate;
        if (icon == null) {
            var center = site.center();
            icon = new ItemEntity(world, center.x, center.y + 1, center.z, candidate.icon());
            icon.setNoGravity(true);
            icon.setVelocity(Vec3d.ZERO);
            icon.setInvulnerable(true);
            icon.setNeverDespawn();
            icon.setPickupDelayInfinite();
            add(icon);
        } else {
            icon.setStack(candidate.icon());
        }
        itemName.setCustomName(candidate.name());
    }

    private void finishRoll() {
        if (forced != null) display(forced);
        stage = Stage.READY;
        remaining = 200;
        countdown = label(2.5, Text.empty());
        updateCountdown();
        price.setCustomName(Text.translatable(TEXT + "4"));
        var player = world.getServer().getPlayerManager().getPlayer(buyer);
        if (player == null) return;
        player.sendMessage(Text.translatable(TEXT + "tellraw.6", shown.name(), Text.literal("10").formatted(Formatting.RED),
                Text.literal("0").formatted(Formatting.RED)), false);
        for (var other : world.getPlayers()) if (other != player) {
            other.sendMessage(Text.translatable(TEXT + "tellraw.7", player.getDisplayName().copy().formatted(Formatting.WHITE), shown.name()), false);
        }
    }

    private void updateCountdown() {
        countdown.setCustomName(Text.literal(remaining / 20 + "." + remaining % 20 / 2 + "s").formatted(Formatting.RED));
    }

    private void close() {
        remove(icon);
        remove(itemName);
        remove(countdown);
        icon = null;
        itemName = countdown = null;
        buyer = null;
        shown = forced = null;
        remaining = 0;
        stage = Stage.IDLE;
        priceText();
        ArenaSound.at(world, site.origin(), SoundEvents.BLOCK_CHEST_CLOSE, SoundCategory.AMBIENT, 1, 1);
        setLid(false);
    }

    public void onLoad(Entity entity) {
        if (entity.getWorld() == world && entity.getCommandTags().contains(site.entityTag()) && !parts.contains(entity)) entity.discard();
    }

    public void stop() {
        parts.forEach(Entity::discard);
        parts.clear();
        // The lifecycle restores the underlying floor templates immediately after stopping the match systems.
        if (active) setLid(false);
        active = false;
        icon = null;
        price = itemName = countdown = null;
        buyer = null;
        shown = forced = null;
        stage = Stage.IDLE;
        remaining = 0;
        guarantee.reset();
    }

    private ArmorStandEntity label(double y, Text text) {
        var label = NameMarker.create(world, site.center().add(0, y, 0), site.entityTag(), text);
        add(label);
        return label;
    }

    private void add(Entity entity) {
        entity.addCommandTag(site.entityTag());
        parts.add(entity);
        world.spawnEntity(entity);
    }

    private void remove(Entity entity) {
        if (entity == null) return;
        parts.remove(entity);
        entity.discard();
    }

    private void reject(ServerPlayerEntity player, int reason) {
        Vec3d source = switch (reason) {
            case 4, 8, 9, 13 -> site.center();
            default -> player.getPos();
        };
        ArenaSound.personal(player, source, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.RECORDS, 1, 0);
        player.sendMessage(Text.translatable(TEXT + "tellraw." + reason), false);
    }

}
