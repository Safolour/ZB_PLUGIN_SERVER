package zb.lobby.games;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.MutableText;

/** The catalog icon profiles and lore bounds captured in the original replay. */
public enum GameCatalog {
    CURSED_CAVES("cc", Items.ZOMBIE_HEAD, 5, true, null),
    DARK_DUNGEON("dd", Items.PLAYER_HEAD, 11, true,
            "6748ea7080afcdf07b1510fdce777665a76a6c6e2c166d39e1c345a6bb9c5f1e"),
    ELEMENTAL_REACTION("ee", Items.PLAYER_HEAD, 11, false,
            "1140eebaea137947b59ab6e17217f1518ef95a26eefb9d34f7717260d54b6a01"),
    PORTAL_LABORATORY("lab", Items.PLAYER_HEAD, 7, true,
            "f220bf5b22c7539bde9b7445567dce74ae42004ecb6b2824e261661d498cd2b4");

    private final String id;
    private final Item icon;
    private final int loreCount;
    private final boolean playable;
    private final ProfileComponent profile;

    GameCatalog(String id, Item icon, int loreCount, boolean playable, String skin) {
        this.id = id;
        this.icon = icon;
        this.loreCount = loreCount;
        this.playable = playable;
        if (skin == null) {
            profile = null;
        } else {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin + "\"}}}";
            String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
            PropertyMap properties = new PropertyMap();
            properties.put("textures", new Property("textures", value));
            profile = new ProfileComponent(Optional.empty(), Optional.empty(), properties);
        }
    }

    public String id() { return id; }
    public int loreCount() { return loreCount; }
    public boolean playable() { return playable; }

    public ItemStack stack() {
        ItemStack stack = new ItemStack(icon);
        if (profile != null) {
            stack.set(DataComponentTypes.PROFILE, profile);
        }
        return stack;
    }

    public MutableText title() { return GameMenuModule.original(id + ".name"); }
}
