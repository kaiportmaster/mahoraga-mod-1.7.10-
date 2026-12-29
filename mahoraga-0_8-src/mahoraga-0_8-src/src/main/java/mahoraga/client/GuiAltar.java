package mahoraga.client;

import mahoraga.ContainerAltar;
import mahoraga.TileAltar;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import org.lwjgl.opengl.GL11;

public class GuiAltar extends GuiContainer {
    public GuiAltar(InventoryPlayer inventory, TileAltar altar) {
        super(new ContainerAltar(inventory, altar));
        xSize = 222;
        ySize = 242;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
        drawRect(guiLeft, guiTop - 1, guiLeft + xSize, guiTop + ySize, 0xF0141018);
        for (Object o : inventorySlots.inventorySlots) {
            Slot s = (Slot) o;
            int x = guiLeft + s.xDisplayPosition, y = guiTop + s.yDisplayPosition;
            drawRect(x - 1, y - 1, x + 17, y + 17, s.slotNumber == 81 ? 0xFFD0B050 : 0xFF6A2028);
            drawRect(x, y, x + 16, y + 16, 0xFF3A343E);
        }
        drawCenteredString(fontRendererObj, "Ten Shadows", guiLeft + 195, guiTop + 10, 0xD0B050);
        drawCenteredString(fontRendererObj, "Altar", guiLeft + 195, guiTop + 20, 0xD0B050);
        drawCenteredString(fontRendererObj, ">>", guiLeft + 178, guiTop + 79, 0xFFFFFF);
        GL11.glColor4f(1, 1, 1, 1);
    }
}
