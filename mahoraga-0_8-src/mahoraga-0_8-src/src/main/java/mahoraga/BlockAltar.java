package mahoraga;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class BlockAltar extends Block {
    public BlockAltar() {
        super(Material.rock);
        setBlockName("mahoraga.altar");
        setBlockTextureName("mahoraga:altar");
        setHardness(50F);
        setResistance(2000F);
        setLightLevel(0.4F);
        setCreativeTab(CreativeTabs.tabCombat);
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, int metadata) {
        return new TileAltar();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
        if (!world.isRemote) player.openGui(MahoragaMod.instance, 0, world, x, y, z);
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        TileEntity te = world.getTileEntity(x, y, z);
        if (te instanceof TileAltar && !world.isRemote) {
            TileAltar altar = (TileAltar) te;
            for (int i = 0; i < altar.getSizeInventory(); i++) {
                ItemStack stack = altar.getStackInSlotOnClosing(i);
                if (stack != null) world.spawnEntityInWorld(new EntityItem(world, x + 0.5, y + 1, z + 0.5, stack));
            }
        }
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    public void randomDisplayTick(World world, int x, int y, int z, Random r) {
        for (int i = 0; i < 3; i++) {
            world.spawnParticle("portal", x + 0.5, y + 1.3, z + 0.5, r.nextDouble() * 2 - 1, -r.nextDouble(), r.nextDouble() * 2 - 1);
        }
        if (r.nextInt(3) == 0) world.spawnParticle("smoke", x + r.nextDouble(), y + 1.05, z + r.nextDouble(), 0, 0.02, 0);
    }
}
