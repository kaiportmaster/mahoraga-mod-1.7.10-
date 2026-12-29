package mahoraga;

import net.minecraft.entity.player.EntityPlayerMP;

public class Adaptation {
    public static final int STEP = 5, MAX = 50, HITS_TO_MAX = MAX / STEP;

    /**
     * Registers an exposure and returns the damage that gets through.
     * instant: a separate hit; otherwise continuous damage, counted once every 3 seconds.
     */
    public static double apply(EntityPlayerMP p, State s, Damage type, double amount, boolean instant) {
        int i = type.ordinal();
        // Resistance equals the progress: 5% per hit, never more than 50%.
        double result = amount * (1 - s.percent(i) / 100.0);
        int last = s.lastExposure[i], now = p.ticksExisted;
        if (!instant && last != 0 && now >= last && now - last < 60) return result;
        s.lastExposure[i] = now;
        if (s.exposures[i] < HITS_TO_MAX) {
            s.exposures[i]++;
            // Banner at the start and when the bar is full; the panel shows the rest.
            if (s.exposures[i] == 1 || s.ready(i)) MahoragaMod.net.sendTo(Packets.Fx.notice(i, s.percent(i)), p);
            if (s.ready(i)) MahoragaMod.wheelSound(p);
            else p.worldObj.playSoundAtEntity(p, "random.orb", 0.4F, 0.5F);
        }
        Transformation.sync(p, s);
        return result;
    }
}
