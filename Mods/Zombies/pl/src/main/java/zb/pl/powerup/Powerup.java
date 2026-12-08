package zb.pl.powerup;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

public enum Powerup {
    MAXAMMO("maxammo", Items.ARROW, 0),
    INSTAKILL("instakill", Items.PLAYER_HEAD, 200),
    DOUBLEGOLD("doublegold", Items.SUNFLOWER, 600),
    TRIPLEGOLD("triplegold", Items.SUNFLOWER, 600),
    QUADRUPLEGOLD("quadruplegold", Items.SUNFLOWER, 600),
    BONUSGOLD("bonusgold", Items.GOLD_BLOCK, 0),
    SHOPPINGSPREE("shoppingspree", Items.ENDER_CHEST, 400),
    CARPENTER("carpenter", Items.PLAYER_HEAD, 0),
    PURIFICATION("purification", Items.ICE, 0);

    public final String id;
    final Item icon;
    final int duration;

    Powerup(String id, Item icon, int duration) {
        this.id = id;
        this.icon = icon;
        this.duration = duration;
    }
}
