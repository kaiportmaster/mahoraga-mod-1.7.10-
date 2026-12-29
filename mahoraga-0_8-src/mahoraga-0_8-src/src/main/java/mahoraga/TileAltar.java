package mahoraga;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;

/** Holds the 9x9 grid, so ingredients stay in the world when the screen closes or the player leaves. */
public class TileAltar extends TileEntity implements IInventory {
    private ItemStack[] items = new ItemStack[81];

    public int getSizeInventory() { return items.length; }
    public ItemStack getStackInSlot(int i) { return items[i]; }

    public ItemStack decrStackSize(int i, int count) {
        if (items[i] == null) return null;
        ItemStack out;
        if (items[i].stackSize <= count) {
            out = items[i];
            items[i] = null;
        } else {
            out = items[i].splitStack(count);
        }
        markDirty();
        return out;
    }

    public ItemStack getStackInSlotOnClosing(int i) {
        ItemStack out = items[i];
        items[i] = null;
        return out;
    }

    public void setInventorySlotContents(int i, ItemStack stack) {
        items[i] = stack;
        markDirty();
    }

    public String getInventoryName() { return "container.mahoraga.altar"; }
    public boolean hasCustomInventoryName() { return false; }
    public int getInventoryStackLimit() { return 64; }

    public boolean isUseableByPlayer(EntityPlayer p) {
        return worldObj.getTileEntity(xCoord, yCoord, zCoord) == this && p.getDistanceSq(xCoord + 0.5, yCoord + 0.5, zCoord + 0.5) <= 64;
    }

    public void openInventory() {}
    public void closeInventory() {}
    public boolean isItemValidForSlot(int i, ItemStack stack) { return true; }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        items = new ItemStack[81];
        NBTTagList list = tag.getTagList("Items", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound t = list.getCompoundTagAt(i);
            int slot = t.getByte("Slot") & 255;
            if (slot < items.length) items[slot] = ItemStack.loadItemStackFromNBT(t);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < items.length; i++) {
            if (items[i] == null) continue;
            NBTTagCompound t = new NBTTagCompound();
            t.setByte("Slot", (byte) i);
            items[i].writeToNBT(t);
            list.appendTag(t);
        }
        tag.setTag("Items", list);
    }
}
