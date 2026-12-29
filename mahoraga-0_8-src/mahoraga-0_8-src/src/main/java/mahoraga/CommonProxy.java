package mahoraga;

import net.minecraft.nbt.NBTTagCompound;

public class CommonProxy {
    public void init() {}
    public void sync(int entityId, NBTTagCompound tag) {}
    public void fx(Packets.Fx fx) {}
    public Object altarGui(net.minecraft.entity.player.InventoryPlayer inventory, TileAltar altar) { return null; }
}
