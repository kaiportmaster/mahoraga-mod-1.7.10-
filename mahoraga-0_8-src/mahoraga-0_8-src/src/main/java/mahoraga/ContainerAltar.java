package mahoraga;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Slots: 0-80 grid, 81 result, 82-117 player. */
public class ContainerAltar extends Container {
    private final TileAltar altar;
    private final IInventory result = new InventoryCraftResult();

    public ContainerAltar(InventoryPlayer inventory, TileAltar altar) {
        this.altar = altar;
        for (int i = 0; i < 81; i++) addSlotToContainer(new Slot(altar, i, 5 + i % 9 * 18, 3 + i / 9 * 18));
        addSlotToContainer(new Slot(result, 0, 196, 75) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }

            // Only while the recipe is still complete.
            @Override
            public boolean canTakeStack(EntityPlayer p) {
                return AltarRecipe.matches(ContainerAltar.this.altar);
            }

            @Override
            public void onPickupFromSlot(EntityPlayer p, ItemStack stack) {
                consume();
                super.onPickupFromSlot(p, stack);
            }
        });
        for (int i = 0; i < 27; i++) addSlotToContainer(new Slot(inventory, i + 9, 5 + i % 9 * 18, 167 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i, 5 + i * 18, 223));
        update();
    }

    private void update() {
        result.setInventorySlotContents(0, AltarRecipe.matches(altar) ? new ItemStack(MahoragaMod.talisman) : null);
    }

    private void consume() {
        for (int i = 0; i < 81; i++) altar.decrStackSize(i, 1);
        update();
    }

    @Override
    public void detectAndSendChanges() {
        update();
        super.detectAndSendChanges();
    }

    @Override
    public boolean canInteractWith(EntityPlayer p) {
        return altar.isUseableByPlayer(p);
    }

    // Double click must not collect the result.
    @Override
    public boolean func_94530_a(ItemStack stack, Slot slot) {
        return slot.inventory != result && super.func_94530_a(stack, slot);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        Slot slot = (Slot) inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return null;
        ItemStack stack = slot.getStack();
        if (index == 81) {
            // Returning null stops vanilla from repeating the craft.
            if (AltarRecipe.matches(altar) && mergeItemStack(stack.copy(), 82, 118, true)) consume();
            return null;
        }
        ItemStack copy = stack.copy();
        boolean moved = index < 81 ? mergeItemStack(stack, 82, 118, false)
                : index < 109 ? mergeItemStack(stack, 109, 118, false) : mergeItemStack(stack, 82, 109, false);
        if (!moved) return null;
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        return copy;
    }
}
