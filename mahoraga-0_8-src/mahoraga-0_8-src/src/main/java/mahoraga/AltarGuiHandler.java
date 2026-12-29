package mahoraga;

import cpw.mods.fml.common.network.IGuiHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class AltarGuiHandler implements IGuiHandler {
    public Object getServerGuiElement(int id, EntityPlayer p, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(x, y, z);
        return te instanceof TileAltar ? new ContainerAltar(p.inventory, (TileAltar) te) : null;
    }

    public Object getClientGuiElement(int id, EntityPlayer p, World world, int x, int y, int z) {
        TileEntity te = world.getTileEntity(x, y, z);
        return te instanceof TileAltar ? MahoragaMod.proxy.altarGui(p.inventory, (TileAltar) te) : null;
    }
}
