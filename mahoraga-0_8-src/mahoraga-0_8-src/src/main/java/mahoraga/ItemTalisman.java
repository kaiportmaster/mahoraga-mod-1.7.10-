package mahoraga;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public class ItemTalisman extends Item {
    public ItemTalisman() {
        setUnlocalizedName("mahoraga.talisman");
        setTextureName("mahoraga:talisman");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabCombat);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) Transformation.summon(player);
        return stack;
    }
}
