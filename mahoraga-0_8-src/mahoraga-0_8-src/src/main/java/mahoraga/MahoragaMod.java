package mahoraga;

import net.minecraft.block.Block;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = MahoragaMod.ID, name = "Mahoraga", version = "0.8", acceptedMinecraftVersions = "[1.7.10]")
public class MahoragaMod {
    public static final String ID = "mahoraga";

    @SidedProxy(clientSide = "mahoraga.client.ClientProxy", serverSide = "mahoraga.CommonProxy")
    public static CommonProxy proxy;

    public static SimpleNetworkWrapper net;
    public static Item talisman;
    public static Block altar;

    @Mod.Instance(ID)
    public static MahoragaMod instance;

    /** The turn of the wheel, heard by everyone nearby. */
    public static void wheelSound(net.minecraft.entity.player.EntityPlayer p) {
        if (MahoragaConfig.wheelVolume > 0) p.worldObj.playSoundAtEntity(p, ID + ":wheel", (float) MahoragaConfig.wheelVolume, 1F);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        MahoragaConfig.load(new java.io.File(e.getSuggestedConfigurationFile().getParentFile(), "mahoraga-0.8.cfg"));
        talisman = new ItemTalisman();
        GameRegistry.registerItem(talisman, "talisman");
        altar = new BlockAltar();
        GameRegistry.registerBlock(altar, "altar");
        GameRegistry.registerTileEntity(TileAltar.class, "mahoragaAltar");
        net = NetworkRegistry.INSTANCE.newSimpleChannel(ID);
        net.registerMessage(Packets.ActionHandler.class, Packets.Action.class, 0, Side.SERVER);
        net.registerMessage(Packets.SyncHandler.class, Packets.Sync.class, 1, Side.CLIENT);
        net.registerMessage(Packets.FxHandler.class, Packets.Fx.class, 2, Side.CLIENT);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        // The talisman is made only at the altar inside a shrine.
        NetworkRegistry.INSTANCE.registerGuiHandler(instance, new AltarGuiHandler());
        GameRegistry.registerWorldGenerator(new ShrineGenerator(), 10);
        ServerEvents events = new ServerEvents();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance().bus().register(events);
        proxy.init();
    }
}
