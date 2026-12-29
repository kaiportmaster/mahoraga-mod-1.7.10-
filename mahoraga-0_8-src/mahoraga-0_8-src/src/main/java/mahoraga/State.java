package mahoraga;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

/** Transformation state of one player. Used on the server and mirrored on clients. */
public class State {
    public static final int NONE = 0, SUMMON = 1, FORM = 2, DESUMMON = 3;
    public static final int SUMMON_TICKS = 280, DESUMMON_TICKS = 60;

    public int phase, phaseTicks, attack = -1, attackTicks, combo, comboTicks;
    public boolean sword, block, dying;
    /** "Maximum adaptation" mode. */
    public boolean max;
    /** 0 walk, 1 fast walk, 2 run. */
    public int gait;
    public double hp = MahoragaConfig.maxHp;
    public double sx, sy, sz;
    public float syaw;
    /** Ticks of boosted stats left after using a maximum adaptation ability. */
    public int surge;
    public static final int SURGE_TICKS = 400;
    public int[] cooldowns = new int[Attack.values().length];
    public int[] exposures = new int[Damage.values().length];
    /** Special uses, 0 to 8. */
    public int[] stacks = new int[Damage.values().length];
    public final int[] lastExposure = new int[Damage.values().length];

    public int percent(int category) {
        return Math.min(Adaptation.MAX, exposures[category] * Adaptation.STEP);
    }

    public double maxHp() {
        return MahoragaConfig.maxHp * (1 + 0.15 * stacks[Damage.SWORD.ordinal()]);
    }

    public boolean ready(int category) {
        return percent(category) >= Adaptation.MAX;
    }

    public boolean anyReady() {
        for (int i = 0; i < exposures.length; i++) if (ready(i)) return true;
        return false;
    }

    /** Death: every adaptation is lost. */
    public void forget() {
        exposures = new int[exposures.length];
        stacks = new int[stacks.length];
        hp = MahoragaConfig.maxHp;
    }

    /** Boosted stats: in maximum adaptation, during its attacks and for a while afterwards. */
    public boolean empowered() {
        return phase == FORM && (max || surge > 0);
    }

    public Attack current() {
        return Attack.byId(attack);
    }

    public void setPhase(int p) {
        phase = p;
        phaseTicks = 0;
        attack = -1;
        block = false;
        max = false;
        gait = 0;
        combo = 0;
        surge = 0;
    }

    public NBTTagCompound write() {
        NBTTagCompound t = new NBTTagCompound();
        t.setInteger("phase", phase);
        t.setInteger("phaseTicks", phaseTicks);
        t.setInteger("attack", attack);
        t.setInteger("attackTicks", attackTicks);
        t.setInteger("combo", combo);
        t.setInteger("gait", gait);
        t.setInteger("surge", surge);
        t.setBoolean("sword", sword);
        t.setBoolean("max", max);
        t.setBoolean("block", block);
        t.setBoolean("dying", dying);
        t.setDouble("hp", hp);
        t.setDouble("sx", sx);
        t.setDouble("sy", sy);
        t.setDouble("sz", sz);
        t.setFloat("syaw", syaw);
        t.setIntArray("cooldowns", cooldowns.clone());
        t.setIntArray("exposures", exposures.clone());
        t.setIntArray("stacks", stacks.clone());
        return t;
    }

    public void read(NBTTagCompound t) {
        phase = t.getInteger("phase");
        phaseTicks = t.getInteger("phaseTicks");
        attack = t.getInteger("attack");
        attackTicks = t.getInteger("attackTicks");
        combo = t.getInteger("combo");
        gait = t.getInteger("gait");
        surge = t.getInteger("surge");
        sword = t.getBoolean("sword");
        max = t.getBoolean("max");
        block = t.getBoolean("block");
        dying = t.getBoolean("dying");
        hp = t.getDouble("hp");
        sx = t.getDouble("sx");
        sy = t.getDouble("sy");
        sz = t.getDouble("sz");
        syaw = t.getFloat("syaw");
        int[] c = t.getIntArray("cooldowns"), e = t.getIntArray("exposures");
        System.arraycopy(c, 0, cooldowns, 0, Math.min(c.length, cooldowns.length));
        System.arraycopy(e, 0, exposures, 0, Math.min(e.length, exposures.length));
        int[] st = t.getIntArray("stacks");
        System.arraycopy(st, 0, stacks, 0, Math.min(st.length, stacks.length));
    }

    public static State load(EntityPlayer p) {
        State s = new State();
        NBTTagCompound root = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (root.hasKey("mahoraga")) s.read(root.getCompoundTag("mahoraga"));
        s.hp = Math.min(s.hp, s.maxHp());
        // A saved transformation is never resumed: the player always loads in normal form.
        s.setPhase(NONE);
        s.dying = false;
        return s;
    }

    public void save(EntityPlayer p) {
        NBTTagCompound root = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        root.setTag("mahoraga", write());
        p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, root);
    }
}
