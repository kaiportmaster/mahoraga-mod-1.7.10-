package mahoraga.client;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import mahoraga.Attack;
import mahoraga.CommonProxy;
import mahoraga.Damage;
import mahoraga.Packets;
import mahoraga.State;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {
    public static class View {
        public final State s = new State();
        public float bodyYaw, prevBodyYaw;
        public int airTicks, landTicks, prepTicks;
        public boolean initialised;
        /** Animation of a new special use, and of a reflected projectile. */
        public int stackTicks, stackLength, stackType, stackUses, reflectTicks;
    }

    public static class Beam {
        public Packets.Fx fx;
        public int life = 14;
        /** Total duration; the World Slash lingers longer. */
        public int length = 14;
    }

    public static final Map<Integer, View> VIEWS = new ConcurrentHashMap<Integer, View>();
    public static final List<Beam> BEAMS = new CopyOnWriteArrayList<Beam>();
    public static int noticeCategory = -1, noticePercent, noticeTicks, shakeTicks;
    public static int unlockCategory, unlockUses, unlockTicks, unlockDelay;
    public static final int SPIN_TICKS = 30, BUFF_TICKS = 40;

    @Override
    public void init() {
        InputHandler input = new InputHandler();
        input.register();
        Object[] handlers = {this, input, new Renderer(), new Hud()};
        for (Object h : handlers) {
            MinecraftForge.EVENT_BUS.register(h);
            FMLCommonHandler.instance().bus().register(h);
        }
    }

    public static View view(EntityPlayer p) {
        return p == null ? null : VIEWS.get(p.getEntityId());
    }

    public static State local() {
        View v = view(Minecraft.getMinecraft().thePlayer);
        return v == null ? null : v.s;
    }

    @Override
    public void sync(int entityId, NBTTagCompound tag) {
        View v = VIEWS.get(entityId);
        if (v == null) VIEWS.put(entityId, v = new View());
        v.s.read(tag);
    }

    @Override
    public Object altarGui(net.minecraft.entity.player.InventoryPlayer inventory, mahoraga.TileAltar altar) {
        return new GuiAltar(inventory, altar);
    }

    @Override
    public void fx(Packets.Fx f) {
        if (f.type == Packets.Fx.STACK) {
            View v = VIEWS.get(f.a);
            int uses = (int) f.x1;
            if (v != null) {
                v.stackType = f.b;
                v.stackUses = uses;
                v.stackTicks = v.stackLength = BUFF_TICKS;
            }
            EntityPlayer self = Minecraft.getMinecraft().thePlayer;
            if (self != null && self.getEntityId() == f.a) {
                unlockCategory = f.b;
                unlockUses = uses;
                unlockTicks = 80;
                unlockDelay = SPIN_TICKS;
            }
            return;
        }
        if (f.type == Packets.Fx.REFLECT) {
            View v = VIEWS.get(f.a);
            if (v != null) v.reflectTicks = 8;
            net.minecraft.world.World w = Minecraft.getMinecraft().theWorld;
            if (w != null) for (int i = 0; i < 10; i++) w.spawnParticle("fireworksSpark", f.x1, f.y1, f.z1,
                    w.rand.nextGaussian() * 0.1, w.rand.nextGaussian() * 0.1, w.rand.nextGaussian() * 0.1);
            return;
        }
        if (f.type == Packets.Fx.NOTICE) {
            noticeCategory = f.a;
            noticePercent = f.b;
            noticeTicks = 55;
        } else if (f.type == Packets.Fx.SHAKE) {
            shakeTicks = 8;
        } else if (f.type == Packets.Fx.JUMP) {
            View v = VIEWS.get(f.a);
            EntityPlayer self = Minecraft.getMinecraft().thePlayer;
            if (v != null && (self == null || self.getEntityId() != f.a)) v.prepTicks = 4;
        } else {
            Beam b = new Beam();
            b.fx = f;
            if (f.type == Packets.Fx.BEAM && f.a == 1) b.life = b.length = 22;
            BEAMS.add(b);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END || mc.theWorld == null || mc.isGamePaused()) return;
        if (noticeTicks > 0) noticeTicks--;
        if (unlockDelay > 0) {
            // The name appears the moment the wheel stops.
            if (--unlockDelay == 0 && Minecraft.getMinecraft().thePlayer != null)
                Minecraft.getMinecraft().thePlayer.playSound("random.anvil_land", 1F, 0.6F);
        } else if (unlockTicks > 0) unlockTicks--;
        if (shakeTicks > 0) shakeTicks--;
        Audio.tick(local());
        for (Beam b : BEAMS) if (--b.life <= 0) BEAMS.remove(b);
        for (Map.Entry<Integer, View> entry : VIEWS.entrySet()) {
            View v = entry.getValue();
            State s = v.s;
            Object o = mc.theWorld.getEntityByID(entry.getKey());
            if (!(o instanceof EntityPlayer) || s.phase == State.NONE) {
                v.initialised = false;
                continue;
            }
            EntityPlayer p = (EntityPlayer) o;
            s.phaseTicks++;
            if (s.attack >= 0) s.attackTicks++;
            for (int i = 0; i < s.cooldowns.length; i++) if (s.cooldowns[i] > 0) s.cooldowns[i]--;
            if (s.surge > 0) s.surge--;

            // Heavy turning: the body lags behind the view direction.
            if (!v.initialised) {
                v.bodyYaw = p.rotationYaw;
                v.initialised = true;
            }
            v.prevBodyYaw = v.bodyYaw;
            float diff = wrap(p.rotationYaw - v.bodyYaw);
            v.bodyYaw += diff * 0.22F;

            boolean onGround = p == mc.thePlayer ? p.onGround : Math.abs(p.posY - p.prevPosY) < 0.02;
            if (v.landTicks > 0) v.landTicks--;
            if (v.prepTicks > 0 && --v.prepTicks == 0)
                for (int i = 0; i < 14; i++) particle(p, "explode", 1.0, 0.1);
            if (!onGround) v.airTicks++;
            else {
                if (v.airTicks > 7 && s.phase == State.FORM) {
                    v.landTicks = 10;
                    if (p == mc.thePlayer) shakeTicks = 8;
                    for (int i = 0; i < 30; i++) particle(p, "explode", 1.5, 0.1);
                }
                v.airTicks = 0;
            }
            if (v.reflectTicks > 0) v.reflectTicks--;
            if (v.stackTicks > 0) v.stackTicks--;
            if (s.phase == State.FORM) Effects.particles(p, s);
            // A faint lasting aura for the body upgrades.
            if (s.phase == State.FORM && p.ticksExisted % 6 == 0) {
                int power = s.stacks[Damage.PHYSICAL.ordinal()], guard = s.stacks[Damage.OTHER.ordinal()];
                for (int i = 0; i < (power + 1) / 3; i++) particle(p, "mobSpell", 0.8, 2.5);
                if (guard >= 4) particle(p, "townaura", 1.0, 2.5);
            }
            effects(p, s);
        }
    }

    private void effects(EntityPlayer p, State s) {
        int t = s.phaseTicks;
        if (s.phase == State.SUMMON) {
            int n = t < 40 ? 2 : t < 140 ? 12 : 4;
            double spread = t < 40 ? 0.7 : 4;
            double rad = Math.toRadians(s.syaw);
            for (int i = 0; i < n; i++) {
                p.worldObj.spawnParticle(i % 2 == 0 ? "largesmoke" : "portal",
                        p.posX - Math.sin(rad) * 2 + (p.getRNG().nextDouble() - 0.5) * spread * 2, s.sy + 0.1,
                        p.posZ + Math.cos(rad) * 2 + (p.getRNG().nextDouble() - 0.5) * spread * 2, 0, 0.05, 0);
            }
            if (t >= 198 && t < 220) for (int i = 0; i < 25; i++) particle(p, "largesmoke", 0.8, 2);
        }
        if (s.phase == State.DESUMMON) for (int i = 0; i < 12; i++) particle(p, "largesmoke", 1.2, 3);
    }

    private static void particle(EntityPlayer p, String name, double spread, double height) {
        p.worldObj.spawnParticle(name, p.posX + (p.getRNG().nextDouble() - 0.5) * spread * 2,
                p.boundingBox.minY + p.getRNG().nextDouble() * height,
                p.posZ + (p.getRNG().nextDouble() - 0.5) * spread * 2, 0, 0.03, 0);
    }

    public static float wrap(float a) {
        return net.minecraft.util.MathHelper.wrapAngleTo180_float(a);
    }

    @SubscribeEvent
    public void disconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Audio.reset();
        VIEWS.clear();
        BEAMS.clear();
        noticeTicks = 0;
        unlockTicks = 0;
        unlockDelay = 0;
    }
}
