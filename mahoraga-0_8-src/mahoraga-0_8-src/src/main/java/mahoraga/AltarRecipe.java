package mahoraga;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** The talisman: exact positions on the 9x9 grid, one item taken from each. */
public class AltarRecipe {
    public static final String[] ROWS = {
        ".........",
        ".DDGGEEO.",
        ".DDGTEOO.",
        ".GGWOOOO.",
        ".EEONPOW.",
        ".TTOOOOW.",
        ".EEEGOOO.",
        ".DDDDGGT.",
        "........."};

    private static boolean fits(char c, ItemStack s) {
        if (c == '.') return s == null;
        if (s == null) return false;
        Item item = s.getItem();
        switch (c) {
            case 'D': return item == Item.getItemFromBlock(Blocks.diamond_block);
            case 'G': return item == Item.getItemFromBlock(Blocks.gold_block);
            case 'O': return item == Item.getItemFromBlock(Blocks.obsidian);
            case 'E': return item == Items.ender_eye;
            case 'T': return item == Items.ghast_tear;
            case 'W': return item == Items.skull && s.getItemDamage() == 1;
            case 'P': return item == Items.paper;
            case 'N': return item == Items.nether_star;
            default: return false;
        }
    }

    public static boolean matches(IInventory grid) {
        for (int i = 0; i < 81; i++) if (!fits(ROWS[i / 9].charAt(i % 9), grid.getStackInSlot(i))) return false;
        return true;
    }
}
