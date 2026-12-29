package mahoraga;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

public class Packets {
    public static final int SWORD = 100, BLOCK_ON = 101, BLOCK_OFF = 102, DESUMMON = 103;
    /** USE + damage category: a maximum adaptation ability. */
    public static final int USE = 110;
    public static final int WALK = 104, FAST_WALK = 105, RUN = 106, JUMP = 107;

    public static class Action implements IMessage {
        public int id;
        public Action() {}
        public Action(int id) { this.id = id; }
        public void fromBytes(ByteBuf b) { id = b.readByte(); }
        public void toBytes(ByteBuf b) { b.writeByte(id); }
    }

    public static class ActionHandler implements IMessageHandler<Action, IMessage> {
        public IMessage onMessage(Action m, MessageContext ctx) {
            EntityPlayerMP p = ctx.getServerHandler().playerEntity;
            State s = Transformation.get(p);
            if (s.phase != State.FORM) return null;
            Attack a = Attack.byId(m.id);
            if (a != null) Combat.start(p, s, a);
            else if (m.id == DESUMMON) Transformation.desummon(p, s);
            else {
                // Physical, sword, maximum adaptation (only when a bar is full).
                if (m.id == SWORD && s.attack < 0) {
                    if (s.max) s.max = false;
                    else if (!s.sword) s.sword = true;
                    else {
                        s.sword = false;
                        s.max = s.anyReady();
                    }
                }
                if (m.id >= USE) Special.use(p, s, m.id - USE);
                if (m.id == BLOCK_ON && s.attack < 0) s.block = true;
                if (m.id == BLOCK_OFF) s.block = false;
                if (m.id >= WALK && m.id <= RUN) s.gait = m.id - WALK;
                if (m.id == JUMP) {
                    MahoragaMod.net.sendToAllAround(Fx.jump(p.getEntityId()),
                            new cpw.mods.fml.common.network.NetworkRegistry.TargetPoint(p.dimension, p.posX, p.posY, p.posZ, 128));
                    return null;
                }
                Transformation.sync(p, s);
            }
            return null;
        }
    }

    public static class Sync implements IMessage {
        public int entityId;
        public NBTTagCompound tag;
        public Sync() {}
        public Sync(int entityId, NBTTagCompound tag) { this.entityId = entityId; this.tag = tag; }
        public void fromBytes(ByteBuf b) { entityId = b.readInt(); tag = ByteBufUtils.readTag(b); }
        public void toBytes(ByteBuf b) { b.writeInt(entityId); ByteBufUtils.writeTag(b, tag); }
    }

    public static class SyncHandler implements IMessageHandler<Sync, IMessage> {
        public IMessage onMessage(Sync m, MessageContext ctx) {
            MahoragaMod.proxy.sync(m.entityId, m.tag);
            return null;
        }
    }

    public static class Fx implements IMessage {
        public static final int NOTICE = 0, BEAM = 1, SHAKE = 2, IMPACT = 3, JUMP = 4, STACK = 5, REFLECT = 6;
        public int type, a, b;
        public double x1, y1, z1, x2, y2, z2;

        public static Fx notice(int category, int percent) {
            Fx f = new Fx();
            f.a = category;
            f.b = percent;
            return f;
        }

        public static Fx shake() {
            Fx f = new Fx();
            f.type = SHAKE;
            return f;
        }

        public static Fx impact(double x, double y, double z) {
            Fx f = new Fx();
            f.type = IMPACT;
            f.x1 = x;
            f.y1 = y;
            f.z1 = z;
            return f;
        }

        public static Fx jump(int entityId) {
            Fx f = new Fx();
            f.type = JUMP;
            f.a = entityId;
            return f;
        }

        /** a = player, b = category, x1 = uses now. */
        public static Fx stack(int entityId, int category, int uses) {
            Fx f = new Fx();
            f.type = STACK;
            f.a = entityId;
            f.b = category;
            f.x1 = uses;
            return f;
        }

        public static Fx reflect(int entityId, double x, double y, double z) {
            Fx f = new Fx();
            f.type = REFLECT;
            f.a = entityId;
            f.x1 = x;
            f.y1 = y;
            f.z1 = z;
            return f;
        }

        public static Fx beam(EntityPlayerMP p, double x, double y, double z, boolean world) {
            Fx f = new Fx();
            f.type = BEAM;
            f.a = world ? 1 : 0;
            f.x1 = p.posX;
            f.y1 = p.posY + 1.6;
            f.z1 = p.posZ;
            f.x2 = x;
            f.y2 = y;
            f.z2 = z;
            return f;
        }

        public void fromBytes(ByteBuf in) {
            type = in.readByte();
            a = in.readInt();
            b = in.readInt();
            x1 = in.readDouble(); y1 = in.readDouble(); z1 = in.readDouble();
            x2 = in.readDouble(); y2 = in.readDouble(); z2 = in.readDouble();
        }

        public void toBytes(ByteBuf out) {
            out.writeByte(type);
            out.writeInt(a);
            out.writeInt(b);
            out.writeDouble(x1); out.writeDouble(y1); out.writeDouble(z1);
            out.writeDouble(x2); out.writeDouble(y2); out.writeDouble(z2);
        }
    }

    public static class FxHandler implements IMessageHandler<Fx, IMessage> {
        public IMessage onMessage(Fx m, MessageContext ctx) {
            MahoragaMod.proxy.fx(m);
            return null;
        }
    }
}
