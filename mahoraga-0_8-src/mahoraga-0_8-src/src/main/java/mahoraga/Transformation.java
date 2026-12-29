package mahoraga;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

public class Transformation {
    public static final Map<UUID, State> STATES = new HashMap<UUID, State>();

    public static State get(EntityPlayer p) {
        State s = STATES.get(p.getUniqueID());
        if (s == null) STATES.put(p.getUniqueID(), s = State.load(p));
        return s;
    }

    public static void sync(EntityPlayerMP p, State s) {
        Packets.Sync msg = new Packets.Sync(p.getEntityId(), s.write());
        MahoragaMod.net.sendTo(msg, p);
        MahoragaMod.net.sendToAllAround(msg, new TargetPoint(p.dimension, p.posX, p.posY, p.posZ, 128));
    }

    public static void summon(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)) return;
        State s = get(player);
        if (s.phase != State.NONE || !player.onGround || player.ridingEntity != null) return;
        s.setPhase(State.SUMMON);
        s.syaw = player.rotationYaw;
        double rad = Math.toRadians(s.syaw);
        s.sx = player.posX - Math.sin(rad) * 4;
        s.sy = player.boundingBox.minY;
        s.sz = player.posZ + Math.cos(rad) * 4;
        player.worldObj.playSoundAtEntity(player, "mob.wither.spawn", 0.6F, 0.5F);
        sync((EntityPlayerMP) player, s);
    }

    public static void desummon(EntityPlayerMP p, State s) {
        if (s.phase != State.FORM) return;
        s.setPhase(State.DESUMMON);
        sync(p, s);
    }

    public static void tick(EntityPlayerMP p, State s) {
        s.phaseTicks++;
        if (s.phase == State.SUMMON) {
            if (s.phaseTicks == 140) p.worldObj.playSoundAtEntity(p, "mob.enderdragon.growl", 1.5F, 0.6F);
            if (s.phaseTicks == 80) p.worldObj.playSoundAtEntity(p, "portal.travel", 0.5F, 0.5F);
            if (s.phaseTicks == 152) {
                MahoragaMod.wheelSound(p);
                p.worldObj.playSoundAtEntity(p, "ambient.weather.thunder", 2F, 0.7F);
                p.worldObj.playSoundAtEntity(p, "random.explode", 2F, 0.5F);
            }
            if (s.phaseTicks == 204) p.worldObj.playSoundAtEntity(p, "random.explode", 1F, 0.7F);
            if (s.phaseTicks >= State.SUMMON_TICKS) {
                s.setPhase(State.FORM);
                sync(p, s);
            }
        } else if (s.phase == State.DESUMMON && s.phaseTicks >= State.DESUMMON_TICKS) {
            if (s.dying) {
                s.forget();
                s.dying = false;
            } else {
                String lost = Special.unsummon(s);
                if (lost.length() > 0) p.addChatMessage(new net.minecraft.util.ChatComponentText("Unsummoned: " + lost));
            }
            s.setPhase(State.NONE);
            s.save(p);
            sync(p, s);
        }
    }
}
