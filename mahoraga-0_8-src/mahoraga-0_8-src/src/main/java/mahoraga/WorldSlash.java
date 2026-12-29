package mahoraga;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

/** A spatial cut with its own hit detection. Direction is fixed on release; it passes through walls. */
public class WorldSlash {
    /** Distance from the line that still counts as a hit. */
    private static final double MARGIN = 0.6;
    /** Ticks needed to cover the whole range (0.25 s). */
    public static final int TRAVEL_TICKS = 5;

    private static class Cut {
        World world;
        double x, y, z;
        Vec3 dir;
        int tick;
        final Set<Object> done = new HashSet<Object>();
    }

    private static final Map<UUID, Cut> ACTIVE = new HashMap<UUID, Cut>();

    public static void execute(EntityPlayerMP p) {
        Cut c = new Cut();
        c.world = p.worldObj;
        c.dir = p.getLookVec();
        c.x = p.posX;
        c.y = p.posY + 1.6;
        c.z = p.posZ;
        ACTIVE.put(p.getUniqueID(), c);
        c.world.playSoundAtEntity(p, "random.anvil_use", 1.5F, 1.9F);
        c.world.playSoundAtEntity(p, "random.break", 2F, 0.5F);
        c.world.playSoundAtEntity(p, "fireworks.largeBlast", 2F, 0.5F);
        double len = Attack.WORLD.range;
        MahoragaMod.net.sendToAllAround(Packets.Fx.beam(p, c.x + c.dir.xCoord * len, c.y + c.dir.yCoord * len,
                c.z + c.dir.zCoord * len, true), new TargetPoint(p.dimension, c.x, c.y, c.z, 128));
        c.world.playSoundAtEntity(p, "ambient.weather.thunder", 1.5F, 1.8F);
        MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
    }

    @SuppressWarnings("unchecked")
    public static void tick(EntityPlayerMP p) {
        Cut c = ACTIVE.get(p.getUniqueID());
        if (c == null) return;
        if (p.worldObj != c.world) {
            ACTIVE.remove(p.getUniqueID());
            return;
        }
        double step = Attack.WORLD.range / (double) TRAVEL_TICKS;
        for (double d = step * c.tick; d <= step * (c.tick + 1); d += 0.5) {
            double x = c.x + c.dir.xCoord * d, y = c.y + c.dir.yCoord * d, z = c.z + c.dir.zCoord * d;
            // The crescent is wide and thin; it opens up over the first blocks.
            double w = Math.max(MARGIN, MahoragaConfig.worldSlashWidth * Math.min(1, d / 6));
            AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x - w, y - MARGIN, z - w, x + w, y + MARGIN, z + w);
            for (Entity e : (List<Entity>) c.world.getEntitiesWithinAABBExcludingEntity(p, box)) {
                // A multipart boss is hit through its parts, but only once.
                if (e instanceof IEntityMultiPart || !Combat.valid(p, e)) continue;
                Object key = e instanceof EntityDragonPart ? ((EntityDragonPart) e).entityDragonObj : e;
                if (c.done.add(key)) hit(p, e, c.dir);
            }
            if (MahoragaConfig.destroyBlocks) cut(p, MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z));
        }
        if (++c.tick >= TRAVEL_TICKS) ACTIVE.remove(p.getUniqueID());
    }

    private static void hit(EntityPlayerMP p, Entity e, Vec3 dir) {
        if (!Combat.hurtSpatial(p, e, Attack.WORLD.damage)) return;
        double y = (e.boundingBox.minY + e.boundingBox.maxY) / 2;
        MahoragaMod.net.sendToAllAround(Packets.Fx.impact(e.posX, y, e.posZ),
                new TargetPoint(p.dimension, e.posX, y, e.posZ, 128));
        p.worldObj.playSoundEffect(e.posX, y, e.posZ, "random.anvil_land", 0.8F, 1.6F);
        // Large enemies (bosses) are not pushed or slowed.
        if (e.width < 2.5F) {
            e.addVelocity(dir.xCoord * 1.0, 0.35, dir.zCoord * 1.0);
            e.velocityChanged = true;
            if (e instanceof EntityLiving) {
                ((EntityLiving) e).getNavigator().clearPathEntity();
                ((EntityLiving) e).addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 5));
            }
        }
    }

    private static void cut(EntityPlayerMP p, int x, int y, int z) {
        World w = p.worldObj;
        Block b = w.getBlock(x, y, z);
        if (b.getBlockHardness(w, x, y, z) < 0 || w.getTileEntity(x, y, z) != null) return;
        if (!MahoragaConfig.breakable.contains(String.valueOf(Block.blockRegistry.getNameForObject(b)))) return;
        if (!w.canMineBlock(p, x, y, z)) return;
        // Protection mods can veto this event.
        BlockEvent.BreakEvent e = new BlockEvent.BreakEvent(x, y, z, w, b, w.getBlockMetadata(x, y, z), p);
        if (!MinecraftForge.EVENT_BUS.post(e)) w.func_147480_a(x, y, z, false);
    }
}
