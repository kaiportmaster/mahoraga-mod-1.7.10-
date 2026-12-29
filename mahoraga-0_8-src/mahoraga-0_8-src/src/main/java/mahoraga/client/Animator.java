package mahoraga.client;

import java.util.HashMap;
import java.util.Map;
import mahoraga.Attack;
import mahoraga.MahoragaConfig;
import mahoraga.State;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

/**
 * Procedural poses in degrees. The model faces -Z: positive X swings a hanging limb forward,
 * negative X leans the torso forward, positive Y on the torso drives the right shoulder forward.
 */
public class Animator {
    public final Map<String, float[]> pose = new HashMap<String, float[]>();
    public float rootY;
    /** Ticks into the past, used to sample earlier poses for the sword trail. */
    public float timeShift;

    private float[] p(String n) {
        float[] r = pose.get(n);
        if (r == null) pose.put(n, r = new float[3]);
        return r;
    }

    private void add(String n, float x, float y, float z) {
        float[] r = p(n);
        r[0] += x;
        r[1] += y;
        r[2] += z;
    }

    private void blend(String n, float x, float y, float z, float w) {
        float[] r = p(n);
        r[0] += (x - r[0]) * w;
        r[1] += (y - r[1]) * w;
        r[2] += (z - r[2]) * w;
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    private static float sin(float x) {
        return MathHelper.sin(x);
    }

    public void build(EntityPlayer player, ClientProxy.View v, float pt, float headDiff) {
        State s = v.s;
        float age = player.ticksExisted + pt;
        boolean critical = s.hp < s.maxHp() * 0.25;
        float breath = sin(age * (critical ? 0.2F : 0.09F));

        // Idle: raised shoulders, inclined torso, breathing.
        add("upper", -6 + breath * (critical ? 4 : 2), 0, 0);
        add("sR", breath * 2, 0, 7 + breath * 2);
        add("sL", breath * 2, 0, -7 - breath * 2);
        add("fR", 14, 0, 0);
        add("fL", 14, 0, 0);
        add("wingR", 0, 0, 5 + breath * 3);
        add("wingL", 0, 0, -5 - breath * 3);
        add("tail", sin(age * 0.07F) * 5, 0, 0);
        // Occasional secondary idles.
        float cycle = age % 640, w = smooth(sin((age % 160) / 160F * 3.14159F) * 2 - 0.8F);
        if (cycle < 160) add("head", 0, sin(age * 0.05F) * 35 * w, 0);
        else if (cycle < 320) { add("sR", 0, 0, 10 * w); add("sL", 0, 0, -10 * w); }
        else if (cycle < 480) { add("upper", -10 * w, 0, 0); add("head", 12 * w, 0, 0); }

        // Head leads the turn, torso follows.
        add("head", -player.rotationPitch * 0.4F, -Math.max(-60, Math.min(60, headDiff)) * 0.7F, 0);
        add("upper", 0, -Math.max(-40, Math.min(40, headDiff)) * 0.25F, 0);

        float amount = player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * pt;
        float swing = (player.limbSwing - player.limbSwingAmount * (1 - pt)) * 0.45F;
        amount = Math.min(1, amount);
        if (s.gait == 1) fastWalk(age, amount);
        else walkOrRun(swing, amount, s.gait == 2, age);

        if (v.prepTicks > 0) {
            float c = smooth((4 - v.prepTicks + pt) / 3F);
            blend("tR", 50, 0, 6, c);
            blend("tL", 50, 0, -6, c);
            blend("kR", -90, 0, 0, c);
            blend("kL", -90, 0, 0, c);
            blend("sR", -50, 0, 14, c);
            blend("sL", -50, 0, -14, c);
            add("upper", -22 * c, 0, 0);
            rootY -= 0.65F * c;
        }
        if (v.airTicks > 2) {
            float a = Math.min(1, v.airTicks / 6F);
            // Legs extend on take-off, then stay slightly bent.
            float bend = smooth((v.airTicks - 4) / 5F);
            blend("tR", 5 + 25 * bend, 0, 0, a);
            blend("kR", -5 - 45 * bend, 0, 0, a);
            blend("tL", -5 + 15 * bend, 0, 0, a);
            blend("kL", -5 - 30 * bend, 0, 0, a);
            add("sR", 30 * a, 0, 22 * a);
            add("sL", 30 * a, 0, -22 * a);
            add("wingR", 0, 0, (20 + sin(age * 0.6F) * 8) * a);
            add("wingL", 0, 0, -(20 + sin(age * 0.6F) * 8) * a);
        }
        if (v.landTicks > 0) {
            float l = sin(v.landTicks / 10F * 3.14159F);
            add("tR", 45 * l, 0, 0);
            add("tL", 45 * l, 0, 0);
            add("kR", -80 * l, 0, 0);
            add("kL", -80 * l, 0, 0);
            add("upper", -22 * l, 0, 0);
            rootY -= 0.55F * l;
        }
        if (s.block) {
            blend("sR", 70, 0, -30, 1);
            blend("sL", 70, 0, 30, 1);
            blend("fR", 85, 0, -20, 1);
            blend("fL", 85, 0, 20, 1);
            add("head", -12, 0, 0);
        }

        p("wheel")[1] += (age * (critical ? 1.5F : 0.3F)) % 360;
        if (s.sword && !s.block) {
            // Sword stance: blade raised in front, body side-on.
            add("sR", 42, 0, 6);
            add("fR", 48, 0, 0);
            add("sL", 25, 0, -5);
            add("fL", 45, 0, 0);
            add("upper", 0, -18, 0);
            add("head", 0, 14, 0);
        }
        if (v.reflectTicks > 0) {
            float k = sin(v.reflectTicks / 8F * 3.14159F);
            blend("sL", 80, 0, -10, k);
            blend("fL", 45, 0, 0, k);
        }
        // A new special use: not while attacking, and it never moves the player.
        if (v.stackTicks > 0 && s.phase == State.FORM) {
            // Speeds up, then stops dead. Whole turns, so the stop leaves no jump.
            float spin = (v.stackLength - v.stackTicks + pt) / ClientProxy.SPIN_TICKS;
            if (spin < 1) p("wheel")[1] += 1440 * spin * spin;
        }
        if (s.current() == Attack.DEVASTATE && s.attackTicks < 20) p("wheel")[1] += 1440 * smooth(s.attackTicks / 20F);
        if (s.current() == Attack.INFERNAL || s.current() == Attack.SEISMIC)
            p("wheel")[1] += 720 * smooth(s.attackTicks / (float) s.current().hit);
        if (s.current() != null) attack(s.current(), Math.max(0, s.attackTicks + pt - timeShift));
        if (s.phase == State.SUMMON) summon(s.phaseTicks + pt);
        if (s.phase == State.DESUMMON) {
            float t = s.phaseTicks + pt, k = smooth(t / 20F);
            blend("head", -40, 0, 0, k);
            blend("upper", -20, 0, 0, k);
            p("wheel")[1] += 360 * smooth(t / 40F);
            if (s.dying) {
                blend("tR", 70, 0, 0, k);
                blend("kR", -100, 0, 0, k);
                blend("kL", -90, 0, 0, k);
                rootY -= 1.1F * k;
            }
        }
    }

    private void walkOrRun(float swing, float amount, boolean running, float age) {
        float stride = (running ? 50 : 30) * amount, knee = (running ? 80 : 40) * amount;
        add("tR", sin(swing) * stride, 0, 0);
        add("tL", -sin(swing) * stride, 0, 0);
        add("kR", -Math.max(0, MathHelper.cos(swing)) * knee, 0, 0);
        add("kL", -Math.max(0, -MathHelper.cos(swing)) * knee, 0, 0);
        add("sR", -sin(swing) * stride * 0.8F, 0, 0);
        add("sL", sin(swing) * stride * 0.8F, 0, 0);
        add("upper", running ? -18 * amount : 0, sin(swing) * 6 * amount, 0);
        rootY += Math.abs(MathHelper.cos(swing)) * 0.12F * amount;
        if (running) {
            add("fR", 45 * amount, 0, 0);
            add("fL", 45 * amount, 0, 0);
            add("wingR", 0, -35 * amount, 0);
            add("wingL", 0, 35 * amount, 0);
            add("wheel", sin(age * 3) * 2, 0, 0);
        }
    }

    /** Heavy, long steps with a fixed 0.6 s cycle. */
    private void fastWalk(float age, float amount) {
        float c = age * 6.2832F / 12F;
        add("tR", sin(c) * 42 * amount, 0, 0);
        add("tL", -sin(c) * 42 * amount, 0, 0);
        add("kR", -(8 + Math.max(0, MathHelper.cos(c)) * 62) * amount, 0, 0);
        add("kL", -(8 + Math.max(0, -MathHelper.cos(c)) * 62) * amount, 0, 0);
        add("sR", -sin(c) * 40 * amount, 0, 0);
        add("sL", sin(c) * 40 * amount, 0, 0);
        add("fR", 16 * amount, 0, 0);
        add("fL", 16 * amount, 0, 0);
        add("upper", -9 * amount + sin(c * 2) * 1.5F * amount, sin(c) * 5 * amount, 0);
        add("head", 5 * amount - sin(c * 2) * amount, -sin(c) * 3 * amount, 0);
        add("wingR", 0, 0, sin(c * 2) * 5 * amount);
        add("wingL", 0, 0, -sin(c * 2) * 5 * amount);
        add("wheel", sin(c * 2 - 0.8F) * 3 * amount, 0, 0);
        rootY += (Math.abs(MathHelper.cos(c)) * 0.16F - 0.06F) * amount;
    }

    private void summon(float t) {
        if (t < 180) {
            // Curled up inside the cocoon, arms crossed; he breaks out of it at tick 152.
            float curled = 1 - smooth((t - 150) / 7F);
            blend("sR", 70, 0, -35, curled);
            blend("sL", 70, 0, 35, curled);
            blend("fR", 95, 0, -20, curled);
            blend("fL", 95, 0, 20, curled);
            add("upper", -35 * curled, 0, 0);
            add("head", -35 * curled, 0, 0);
            // Wide open roar, then settle.
            float roar = smooth((t - 150) / 6F) * (1 - smooth((t - 168) / 12F));
            blend("sR", 25, 0, 75, roar);
            blend("sL", 25, 0, -75, roar);
            add("upper", 18 * roar, 0, 0);
            add("head", 30 * roar, 0, 0);
            add("wingR", 0, 0, 35 * roar);
            add("wingL", 0, 0, -35 * roar);
            p("wheel")[1] += 1440 * smooth((t - 150) / 30F);
        } else if (t < 228) {
            punchPlayer(t - 180);
        }
    }

    /** The punch during the summoning. */
    private void punchPlayer(float t) {
        float wind = smooth(t / 20F), go = smooth((t - 20) / 4F), back = smooth((t - 30) / 15F);
        float w = wind * (1 - back);
        blend("sR", -55 + 150 * go, 0, 25 - 25 * go, w);
        blend("fR", 110 - 105 * go, 0, 0, w);
        blend("upper", 5 - 25 * go, -45 + 85 * go, 0, w);
    }

    /*
     * Keyframes per attack: "tick: part x y z, part x y z". "root" moves the whole body down or up.
     * A part that a frame does not mention is at its stance value in that frame.
     */
    private static String[] frames(Attack a) {
        switch (a) {
            case PUNCH: return new String[] {
                "4: sR -40 0 18, fR 115 0 0, upper -4 -28 0, head 0 20 0",
                "6: sR 92 0 -4, fR 0 0 0, upper -12 30 0, head 0 -20 0",
                "8: sR 92 0 -4, fR 0 0 0, upper -15 36 0, head 0 -24 0",
                "11: sR 40 0 8, fR 80 0 0, upper -8 8 0"};
            case HEAVY: return new String[] {
                "10: root -0.45 0 0, sR -95 0 40, fR 130 0 0, sL 55 0 -20, fL 50 0 0, upper 16 -65 0, lower 0 -15 0, head 0 55 0, tR 5 0 10, kR -40 0 0, tL 45 0 -5, kL -50 0 0",
                "14: root -0.35 0 0, sR 98 0 -8, fR 0 0 0, sL -45 0 -25, fL 80 0 0, upper -28 45 0, lower 0 20 0, head 10 -45 0, tR -25 0 8, kR -10 0 0, tL 40 0 -5, kL -55 0 0",
                "20: root -0.4 0 0, sR 80 0 -28, fR 10 0 0, sL -45 0 -25, fL 80 0 0, upper -36 58 0, lower 0 25 0, head 12 -55 0, tR -25 0 8, kR -10 0 0, tL 45 0 -5, kL -60 0 0"};
            case UPPERCUT: return new String[] {
                "7: root -0.95 0 0, sR -55 0 14, fR 60 0 0, upper -32 -30 0, head 20 20 0, tR 55 0 6, kR -100 0 0, tL 55 0 -6, kL -100 0 0",
                "9: root 0.1 0 0, sR 105 0 0, fR 70 0 0, upper 0 15 0, tR 5 0 0, kR -10 0 0, tL 5 0 0, kL -10 0 0",
                "13: root 0.35 0 0, sR 172 0 -5, fR 15 0 0, sL -30 0 -30, upper 20 28 0, head 25 -20 0",
                "17: root 0.2 0 0, sR 165 0 -5, fR 20 0 0, upper 15 22 0, head 20 -15 0"};
            case DOUBLE: return new String[] {
                "3: sR -40 0 20, fR 110 0 0, sL 55 0 -20, fL 95 0 0, upper -5 -35 0",
                "6: sR 92 0 -5, fR 0 0 0, sL 45 0 -20, fL 105 0 0, upper -14 34 0, head 0 -22 0",
                "8: sR 92 0 -5, fR 0 0 0, sL 45 0 -20, fL 105 0 0, upper -14 38 0, head 0 -24 0",
                "12: sL -40 0 -20, fL 110 0 0, sR 50 0 18, fR 100 0 0, upper -8 30 0",
                "15: sL 92 0 5, fL 0 0 0, sR 45 0 20, fR 105 0 0, upper -14 -36 0, head 0 24 0",
                "18: sL 92 0 5, fL 0 0 0, sR 45 0 20, fR 105 0 0, upper -14 -40 0, head 0 26 0",
                "21: sL 55 0 -18, fL 90 0 0, sR 55 0 18, fR 90 0 0, upper -8 0 0"};
            case KICK: return new String[] {
                "5: root -0.15 0 0, tR 75 0 0, kR -115 0 0, kL -15 0 0, tL 8 0 0, upper 0 -25 0, sR -30 0 30, sL 40 0 -35, lower 0 -12 0",
                "8: root -0.1 0 0, tR 100 0 0, kR -3 0 0, tL -8 0 0, kL -8 0 0, upper 24 15 0, sR -45 0 40, sL 30 0 -45, lower 0 22 0",
                "11: tR 110 0 0, kR -10 0 0, upper 27 20 0, sR -45 0 40, sL 30 0 -45, lower 0 28 0",
                "14: tR 60 0 0, kR -95 0 0, upper 8 0 0, sR -15 0 25, sL 20 0 -30"};
            case SWEEP: return new String[] {
                "8: root -0.9 0 0, lower 0 -55 0, upper -28 -10 0, tL 60 0 -8, kL -110 0 0, tR 15 0 45, kR -30 0 0, sR 15 0 70, sL 15 0 -70",
                "11: root -1.05 0 0, lower 0 80 0, upper -30 0 0, tL 65 0 -8, kL -120 0 0, tR 20 0 75, kR 0 0 0, sR -10 0 85, sL 30 0 -65",
                "18: root -1.0 0 0, lower 0 310 0, upper -25 0 0, tL 60 0 -8, kL -110 0 0, tR 20 0 70, kR 0 0 0, sR 0 0 80, sL 10 0 -75",
                "26: lower 0 360 0"};
            case CHARGE: return new String[] {
                "4: root -0.35 0 0, upper -18 -8 0, head 8 6 0, sR -20 0 16, fR 60 0 0, sL -18 0 -16, fL 50 0 0, tL 40 0 0, kL -70 0 0, tR -20 0 0, kR -40 0 0",
                "7: root -0.75 0 0, upper -40 -24 0, head 30 20 0, sR -60 0 22, fR 95 0 0, sL -50 0 -22, fL 75 0 0, tL 55 0 0, kL -95 0 0, tR -30 0 0, kR -55 0 0",
                "10: root -0.3 0 0, upper -46 20 0, head 34 -18 0, sR 20 0 -10, fR 105 0 0, sL -50 0 -20, fL 55 0 0",
                "22: root -0.3 0 0, upper -46 20 0, head 34 -18 0, sR 20 0 -10, fR 105 0 0, sL -50 0 -20, fL 55 0 0",
                "25: root -0.55 0 0, upper -58 52 0, head 36 -40 0, sR 62 0 -35, fR 120 0 0, sL -75 0 -30, fL 30 0 0, tL 55 0 -6, kL -60 0 0, tR -35 0 6, kR -15 0 0",
                "27: root -0.45 0 0, upper -20 30 0, head 12 -22 0, sR 45 0 8, fR 80 0 0, sL -20 0 -25, fL 45 0 0, tL 30 0 -6, kL -45 0 0, tR -10 0 6, kR -30 0 0"};
            case INFERNAL: return new String[] {
                "6: root -0.3 0 0, sR 30 0 35, fR 100 0 0, sL 40 0 -30, fL 60 0 0, upper -8 -20 0, head -20 20 0, tR 5 0 10, tL 35 0 -8, kR -35 0 0, kL -40 0 0",
                "12: root -0.55 0 0, sR -70 0 40, fR 120 0 0, sL 75 0 -15, fL 25 0 0, upper 6 -60 0, head 0 50 0, tR -10 0 14, tL 45 0 -10, kR -40 0 0, kL -60 0 0",
                "17: root -0.6 0 0, sR -90 0 45, fR 128 0 0, sL 80 0 -15, fL 20 0 0, upper 10 -72 0, head 0 60 0, tR -15 0 14, tL 48 0 -10, kR -40 0 0, kL -65 0 0",
                "20: root -0.75 0 0, sR 95 0 -6, fR 0 0 0, sL -55 0 -30, fL 80 0 0, upper -32 50 0, head 16 -46 0, tR -38 0 8, tL 55 0 -8, kR -6 0 0, kL -70 0 0",
                "30: root -0.7 0 0, sR 92 0 -8, fR 0 0 0, sL -55 0 -30, fL 80 0 0, upper -28 55 0, head 14 -50 0, tR -36 0 8, tL 52 0 -8, kR -6 0 0, kL -66 0 0",
                "36: root -0.3 0 0, sR 45 0 8, fR 70 0 0, upper -10 12 0"};
            case SEISMIC: return new String[] {
                "8: root -0.8 0 0, sR 10 0 40, sL 10 0 -40, fR 60 0 0, fL 60 0 0, upper -25 0 0, head 25 0 0, tR 45 0 16, tL 45 0 -16, kR -90 0 0, kL -90 0 0",
                "16: root 1.6 0 0, sR 185 0 -10, sL 185 0 10, fR 40 0 0, fL 40 0 0, upper 22 0 0, head 20 0 0, tR 50 0 10, tL 20 0 -10, kR -90 0 0, kL -60 0 0",
                "21: root 2.2 0 0, sR 200 0 -14, sL 200 0 14, fR 25 0 0, fL 25 0 0, upper 30 0 0, head 25 0 0, tR 60 0 10, tL 40 0 -10, kR -100 0 0, kL -90 0 0",
                "26: root -1.35 0 0, sR 40 0 -10, sL 40 0 10, fR 3 0 0, fL 3 0 0, upper -70 0 0, head 40 0 0, tR 80 0 14, tL 35 0 -14, kR -125 0 0, kL -115 0 0",
                "40: root -1.25 0 0, sR 40 0 -10, sL 40 0 10, fR 8 0 0, fL 8 0 0, upper -64 0 0, head 30 0 0, tR 76 0 14, tL 32 0 -14, kR -118 0 0, kL -108 0 0",
                "47: root -0.4 0 0, sR 55 0 15, sL 55 0 -15, fR 45 0 0, fL 45 0 0, upper -20 0 0, tR 25 0 8, kR -45 0 0, kL -40 0 0"};
            case DEVASTATE: return new String[] {
                "8: root -0.6 0 0, sR 20 0 50, sL 20 0 -50, fR 90 0 0, fL 90 0 0, upper 15 0 0, head 30 0 0, tR 25 0 18, tL 25 0 -18, kR -55 0 0, kL -55 0 0",
                "18: root -1.0 0 0, sR -70 0 25, sL -70 0 -25, fR 60 0 0, fL 60 0 0, upper -50 0 0, head 40 0 0, tR 65 0 10, tL 40 0 -10, kR -110 0 0, kL -85 0 0",
                "21: root -0.5 0 0, sR 85 0 -30, fR 110 0 0, sL -60 0 -25, fL 40 0 0, upper -58 40 0, head 42 -32 0, tR 60 0 0, kR -40 0 0, tL -45 0 0, kL -25 0 0",
                "35: root -0.5 0 0, sR 85 0 -30, fR 110 0 0, sL -60 0 -25, fL 40 0 0, upper -58 40 0, head 42 -32 0, tL 60 0 0, kL -40 0 0, tR -45 0 0, kR -25 0 0",
                "38: root -0.9 0 0, sR 100 0 45, sL 100 0 -45, fR 10 0 0, fL 10 0 0, upper 18 0 0, head 20 0 0, tR 40 0 14, tL -30 0 -14, kR -70 0 0, kL -20 0 0",
                "48: root -0.6 0 0, sR 60 0 35, sL 60 0 -35, fR 30 0 0, fL 30 0 0, upper -10 0 0, tR 30 0 12, tL -20 0 -12, kR -50 0 0, kL -20 0 0"};
            case SLAM: return new String[] {
                "5: root -0.35 0 0, sR 5 0 30, sL 5 0 -30, fR 35 0 0, fL 35 0 0, upper -12 0 0, tR 22 0 14, kR -45 0 0, tL 22 0 -14, kL -45 0 0",
                "9: root -0.85 0 0, sR -55 0 28, sL -55 0 -28, fR 45 0 0, fL 45 0 0, upper -32 0 0, head 20 0 0, tR 50 0 14, kR -95 0 0, tL 50 0 -14, kL -95 0 0",
                "13: root 0.35 0 0, sR 165 0 -8, sL 165 0 8, fR 40 0 0, fL 40 0 0, upper 16 0 0, head 10 0 0, tR 8 0 12, kR -12 0 0, tL 8 0 -12, kL -12 0 0",
                "15: root 0.6 0 0, sR 192 0 -16, sL 192 0 16, fR 28 0 0, fL 28 0 0, upper 32 0 0, head 24 0 0, tR 4 0 12, tL 4 0 -12",
                "18: root -1.2 0 0, sR 42 0 -12, sL 42 0 12, fR 3 0 0, fL 3 0 0, upper -66 0 0, head 38 0 0, tR 75 0 12, kR -115 0 0, tL 25 0 -12, kL -105 0 0",
                "20: root -1.38 0 0, sR 34 0 -12, sL 34 0 12, fR 12 0 0, fL 12 0 0, upper -74 0 0, head 14 0 0, tR 82 0 14, kR -128 0 0, tL 30 0 -14, kL -118 0 0",
                "26: root -1.15 0 0, sR 45 0 -12, sL 45 0 12, fR 8 0 0, fL 8 0 0, upper -62 0 0, head 30 0 0, tR 75 0 12, kR -115 0 0, tL 25 0 -12, kL -105 0 0",
                "30: root -0.6 0 0, sR 65 0 15, sL 65 0 -15, fR 45 0 0, fL 45 0 0, upper -25 0 0, head 12 0 0, tR 35 0 8, kR -60 0 0, tL 15 0 -8, kL -55 0 0"};
            case GRAB: return new String[] {
                "4: upper -6 -22 0, head 0 18 0, sR 55 0 22, fR 35 0 0, sL 20 0 -20, fL 30 0 0",
                "7: root -0.35 0 0, sR 82 0 40, fR 12 0 0, sL 72 0 -40, fL 20 0 0, upper -22 -10 0, head 8 6 0, kR -45 0 0, kL -45 0 0, tR 30 0 0, tL 15 0 0",
                "10: root -0.35 0 0, sR 90 0 -20, fR 30 0 0, sL 90 0 20, fL 30 0 0, upper -26 0 0, head 6 0 0, kR -45 0 0, kL -45 0 0, tR 30 0 0, tL 15 0 0",
                "13: root -0.55 0 0, sR 62 0 -18, fR 95 0 0, sL 62 0 18, fL 95 0 0, upper -8 -16 0, kR -65 0 0, kL -65 0 0, tR 40 0 6, tL 35 0 -6",
                "16: root 0.15 0 0, sR 158 0 -18, fR 45 0 0, sL 158 0 18, fL 45 0 0, upper 26 -40 0, head 8 30 0, tR -10 0 8, kR -15 0 0, tL 25 0 -8, kL -30 0 0",
                "18: root 0.05 0 0, sR 168 0 -18, fR 65 0 0, sL 168 0 18, fL 65 0 0, upper 30 -52 0, head 6 40 0, tR -14 0 8, kR -20 0 0, tL 30 0 -8, kL -35 0 0",
                "20: root -0.35 0 0, sR 90 0 0, fR 0 0 0, sL 90 0 0, fL 0 0 0, upper -30 30 0, head 14 -22 0, tL 42 0 0, kL -48 0 0, tR -22 0 0",
                "23: root -0.55 0 0, sR 40 0 -10, fR 10 0 0, sL 40 0 10, fL 10 0 0, upper -46 40 0, head 24 -30 0, tL 48 0 0, kL -58 0 0, tR -26 0 0",
                "26: root -0.2 0 0, sR 25 0 8, fR 30 0 0, sL 25 0 -8, fL 30 0 0, upper -18 14 0"};
            case THROW: return new String[] {
                "3: root -0.3 0 0, upper -20 6 0, head -12 0 0, sL 30 0 -8, fL 15 0 0, kR -40 0 0, kL -35 0 0, tR 22 0 0, tL 18 0 0",
                "6: root -0.95 0 0, upper -52 12 0, head -6 -8 0, sL 42 0 -5, fL 8 0 0, sR -20 0 30, tR 62 0 0, kR -112 0 0, tL 45 0 0, kL -90 0 0",
                "9: root -0.35 0 0, upper -10 30 0, head 6 -24 0, sL 15 0 -25, fL 100 0 0, sR 45 0 20, tR 35 0 0, kR -50 0 0",
                "11: sL -110 0 -45, fL 105 0 0, sR 80 0 10, fR 20 0 0, upper 18 55 0, head 0 -44 0, tR 34 0 0, kR -35 0 0, tL -8 0 0",
                "14: root -0.3 0 0, sL 118 0 2, fL 0 0 0, sR -40 0 28, upper -24 -36 0, head 4 30 0, tL -18 0 0, tR 45 0 0, kR -55 0 0",
                "17: root -0.5 0 0, sL 62 0 26, fL 6 0 0, sR -45 0 28, upper -38 -55 0, head 14 44 0, tR 48 0 0, kR -62 0 0, tL -22 0 0",
                "22: root -0.2 0 0, sL 35 0 14, fL 25 0 0, sR -10 0 15, upper -16 -22 0, head 6 16 0, tR 20 0 0, kR -25 0 0"};
            case COUNTER: return new String[] {
                "3: root -0.5 0 0, upper -18 -30 0, head 14 26 0, kR -48 0 0, kL -40 0 0, sL 80 0 30, fL 95 0 0, sR -35 0 20, fR 110 0 0, tR 28 0 8, tL -12 0 -8",
                "16: root -0.5 0 0, upper -18 -30 0, head 14 26 0, kR -48 0 0, kL -40 0 0, sL 80 0 30, fL 95 0 0, sR -35 0 20, fR 110 0 0, tR 28 0 8, tL -12 0 -8"};
            case COUNTER_HIT: return new String[] {
                "1: root -0.5 0 0, sR -62 0 22, fR 112 0 0, sL 75 0 20, fL 70 0 0, upper -10 -52 0, head 8 42 0, tR 28 0 8, kR -45 0 0, kL -40 0 0",
                "2: root -0.55 0 0, sR 94 0 -6, fR 0 0 0, sL -35 0 -25, fL 80 0 0, upper -22 42 0, head 12 -34 0, tL 38 0 0, kL -48 0 0, tR -22 0 6, kR -8 0 0",
                "5: root -0.6 0 0, sR 90 0 -20, fR 0 0 0, sL -40 0 -28, fL 80 0 0, upper -28 54 0, head 14 -44 0, tL 42 0 0, kL -54 0 0, tR -24 0 6, kR -8 0 0",
                "9: root -0.3 0 0, sR 45 0 10, fR 75 0 0, sL 20 0 -15, fL 60 0 0, upper -10 14 0, head 4 -10 0, kR -20 0 0, kL -20 0 0"};
            case SLASH_H: return new String[] {
                "3: root -0.15 0 0, sR 55 0 60, fR 75 0 0, sL 30 0 -18, upper -2 -35 0, head 0 28 0",
                "6: root -0.35 0 0, sR 72 0 100, fR 58 0 0, sL 55 0 -25, fL 55 0 0, upper 6 -72 0, lower 0 -18 0, head 0 58 0, tR 28 0 8, kR -45 0 0, tL 12 0 -8, kL -25 0 0",
                "9: root -0.5 0 0, sR 92 0 4, fR 0 0 0, sL 10 0 -40, upper -14 8 0, head 0 -6 0, tR -14 0 10, kR -15 0 0, tL 30 0 -8, kL -40 0 0",
                "11: root -0.55 0 0, sR 82 0 -64, fR 0 0 0, sL -30 0 -48, upper -18 68 0, lower 0 22 0, head 2 -54 0, tR -14 0 10, kR -15 0 0, tL 30 0 -8, kL -40 0 0",
                "13: root -0.5 0 0, sR 66 0 -88, fR 18 0 0, sL -35 0 -48, upper -20 82 0, lower 0 26 0, head 4 -64 0, tR -14 0 10, kR -15 0 0, tL 30 0 -8, kL -40 0 0",
                "17: root -0.25 0 0, sR 50 0 -30, fR 45 0 0, sL 5 0 -20, upper -8 30 0, head 0 -22 0"};
            case SLASH_V: return new String[] {
                "4: root -0.25 0 0, sR 110 0 0, fR 70 0 0, sL 100 0 14, fL 65 0 0, upper -6 -10 0, kR -30 0 0, kL -30 0 0",
                "8: root 0.3 0 0, sR 198 0 -8, fR 58 0 0, sL 172 0 20, fL 52 0 0, upper 34 -10 0, head 20 8 0, tR -8 0 6, tL 10 0 -6, kL -12 0 0",
                "11: root -0.85 0 0, sR 45 0 -6, fR 3 0 0, sL 45 0 25, fL 10 0 0, upper -50 10 0, head 32 0 0, tR 60 0 0, kR -90 0 0, tL -10 0 0, kL -60 0 0",
                "13: root -1.02 0 0, sR 18 0 -6, fR 0 0 0, sL 24 0 25, upper -62 12 0, head 40 0 0, tR 68 0 0, kR -102 0 0, tL -12 0 0, kL -70 0 0",
                "17: root -0.85 0 0, sR 25 0 -6, fR 0 0 0, sL 30 0 25, upper -53 10 0, head 35 0 0, tR 60 0 0, kR -90 0 0, tL -10 0 0, kL -60 0 0",
                "21: root -0.3 0 0, sR 65 0 0, fR 40 0 0, sL 40 0 5, upper -18 -8 0, head 10 0 0"};
            case THRUST: return new String[] {
                "3: root -0.2 0 0, sR 5 0 14, fR 100 0 0, sL 55 0 -10, upper 0 -30 0, head 0 24 0, tL 10 0 0, kL -20 0 0",
                "5: root -0.45 0 0, sR -52 0 16, fR 132 0 0, sL 82 0 -8, fL 15 0 0, upper 6 -58 0, head 0 48 0, tR -10 0 0, kR -45 0 0, tL 20 0 0, kL -45 0 0",
                "7: root -0.75 0 0, sR 94 0 -4, fR -3 0 0, sL -58 0 -28, fL 25 0 0, upper -28 40 0, head 14 -34 0, tR 68 0 0, kR -72 0 0, tL -42 0 0, kL -6 0 0",
                "9: root -0.85 0 0, sR 97 0 -5, fR -6 0 0, sL -62 0 -30, fL 20 0 0, upper -34 46 0, head 18 -38 0, tR 72 0 0, kR -80 0 0, tL -46 0 0, kL -6 0 0",
                "12: root -0.7 0 0, sR 92 0 -5, fR -2 0 0, sL -50 0 -25, upper -24 38 0, head 10 -32 0, tR 58 0 0, kR -70 0 0, tL -35 0 0, kL -10 0 0",
                "15: root -0.3 0 0, sR 20 0 8, fR 100 0 0, sL 10 0 -10, upper -6 -10 0, head 0 8 0, tR 15 0 0, kR -25 0 0"};
            case COMBO: return new String[] {
                "3: root -0.3 0 0, sR 74 0 98, fR 55 0 0, sL 45 0 -25, upper 4 -68 0, head 0 52 0, tL -12 0 -8, kL -15 0 0, tR 34 0 8, kR -45 0 0",
                "6: root -0.5 0 0, sR 90 0 -28, fR 0 0 0, sL -10 0 -40, upper -14 46 0, head 0 -32 0, tR -12 0 8, kR -15 0 0, tL 34 0 -8, kL -45 0 0",
                "9: root -0.5 0 0, sR 72 0 -82, fR 22 0 0, sL -28 0 -45, upper -16 78 0, head 0 -60 0, tR -12 0 8, kR -15 0 0, tL 34 0 -8, kL -45 0 0",
                "12: root -0.3 0 0, sR 105 0 -80, fR 55 0 0, sL 10 0 -35, upper 2 70 0, head 0 -52 0, tR -12 0 8, kR -15 0 0, tL 34 0 -8, kL -45 0 0",
                "15: root -0.3 0 0, sR 122 0 -68, fR 48 0 0, sL 15 0 -35, upper 10 64 0, head 0 -46 0, tR -12 0 8, kR -15 0 0, tL 34 0 -8, kL -45 0 0",
                "18: root -0.55 0 0, sR 78 0 30, fR 0 0 0, sL -15 0 -45, upper -18 -34 0, head 0 26 0, tL -12 0 -8, kL -15 0 0, tR 34 0 8, kR -45 0 0",
                "21: root -0.55 0 0, sR 52 0 84, fR 14 0 0, sL -30 0 -45, upper -18 -72 0, head 0 54 0, tL -12 0 -8, kL -15 0 0, tR 34 0 8, kR -45 0 0",
                "24: root -0.15 0 0, sR 125 0 35, fR 65 0 0, sL 100 0 0, fL 60 0 0, upper 4 -28 0, head 0 20 0",
                "27: root 0.45 0 0, sR 200 0 -5, fR 58 0 0, sL 172 0 20, fL 50 0 0, upper 34 0 0, head 20 0 0, tR -8 0 6, tL 10 0 -6",
                "30: root -1.05 0 0, sR 30 0 -5, fR 0 0 0, sL 38 0 25, upper -60 0 0, head 40 0 0, tR 70 0 0, kR -105 0 0, tL -12 0 0, kL -70 0 0",
                "35: root -0.85 0 0, sR 28 0 -5, fR 0 0 0, sL 32 0 25, upper -52 0 0, head 35 0 0, tR 60 0 0, kR -90 0 0, tL -10 0 0, kL -60 0 0",
                "38: root -0.3 0 0, sR 65 0 0, fR 40 0 0, sL 35 0 5, upper -16 -8 0, head 10 0 0"};
            case WORLD: return new String[] {
                "8: root -0.2 0 0, upper -12 -28 0, head -22 22 0, sR 20 0 45, fR 70 0 0, sL 30 0 -18, tL 34 0 -8, kL -40 0 0, tR -12 0 8, kR -22 0 0",
                "18: root -0.45 0 0, sR -25 0 96, fR 78 0 0, sL 62 0 -18, fL 30 0 0, upper -8 -62 0, head -16 48 0, tL 34 0 -8, kL -40 0 0, tR -12 0 8, kR -22 0 0",
                "21: root -0.55 0 0, sR -32 0 106, fR 88 0 0, sL 68 0 -18, fL 30 0 0, upper -6 -74 0, head -14 58 0, tL 34 0 -8, kL -40 0 0, tR -12 0 8, kR -22 0 0",
                "25: root -0.65 0 0, sR 94 0 -30, fR 0 0 0, sL -42 0 -32, upper -18 50 0, head 4 -38 0, tL 48 0 -8, kL -55 0 0, tR -22 0 8, kR -8 0 0",
                "27: root -0.68 0 0, sR 94 0 -50, fR 0 0 0, sL -45 0 -32, upper -20 66 0, head 6 -50 0, tL 50 0 -8, kL -58 0 0, tR -24 0 8, kR -8 0 0",
                "36: root -0.62 0 0, sR 92 0 -52, fR 4 0 0, sL -42 0 -32, upper -18 64 0, head 6 -48 0, tL 48 0 -8, kL -55 0 0, tR -22 0 8, kR -8 0 0",
                "42: root -0.3 0 0, sR 40 0 -10, fR 35 0 0, sL -5 0 -15, upper -8 20 0, head 0 -14 0, tL 20 0 0, kL -25 0 0"};
            default: return null;
        }
    }

    private static final Map<Attack, java.util.List<Object[]>> PARSED = new HashMap<Attack, java.util.List<Object[]>>();

    private static java.util.List<Object[]> parse(Attack a) {
        java.util.List<Object[]> out = PARSED.get(a);
        if (out != null) return out;
        out = new java.util.ArrayList<Object[]>();
        for (String frame : frames(a)) {
            String[] halves = frame.split(":");
            Map<String, float[]> parts = new HashMap<String, float[]>();
            for (String entry : halves[1].split(",")) {
                String[] w = entry.trim().split(" ");
                parts.put(w[0], new float[] {Float.parseFloat(w[1]), Float.parseFloat(w[2]), Float.parseFloat(w[3])});
            }
            out.add(new Object[] {Float.valueOf(halves[0].trim()), parts});
        }
        PARSED.put(a, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private void attack(Attack a, float t) {
        if (a == Attack.HURT) {
            float k = sin(Math.min(1, t / a.total) * 3.14159F);
            add("upper", 28 * k, 0, 0);
            add("sR", -35 * k, 0, 35 * k);
            add("sL", -35 * k, 0, -35 * k);
            add("tR", 30 * k, 0, 0);
            add("kR", -55 * k, 0, 0);
            add("kL", -40 * k, 0, 0);
            rootY -= 0.4F * k;
            return;
        }
        java.util.List<Object[]> list = parse(a);
        java.util.Set<String> names = new java.util.HashSet<String>();
        for (Object[] f : list) names.addAll(((Map<String, float[]>) f[1]).keySet());

        // Find the two frames around t. Before the first and after the last one is the stance.
        float from = 0, to = a.total;
        Map<String, float[]> before = null, after = null;
        for (Object[] f : list) {
            float at = (Float) f[0];
            if (at <= t) {
                from = at;
                before = (Map<String, float[]>) f[1];
            } else {
                to = at;
                after = (Map<String, float[]>) f[1];
                break;
            }
        }
        float x = Math.max(0, Math.min(1, (t - from) / Math.max(0.01F, to - from)));
        // Short segments are the strikes: they accelerate into the impact. Long ones ease in and out.
        float k = to - from <= 4 ? x * x : smooth(x);
        // A full turn (sweep) ends where it started, so it must not unwind.
        boolean turned = a == Attack.SWEEP && from >= a.total;
        for (String n : names) {
            boolean root = n.equals("root");
            float[] stance = root ? new float[] {rootY, 0, 0} : p(n).clone();
            float[] u = value(before, n, stance, root), v = value(after, n, stance, root);
            if (turned) continue;
            if (root) rootY = u[0] + (v[0] - u[0]) * k;
            else blend(n, u[0] + (v[0] - u[0]) * k, u[1] + (v[1] - u[1]) * k, u[2] + (v[2] - u[2]) * k, 1);
        }
        extras(a, t);
    }

    /** 0 to 1 while entering the window, back to 0 when leaving it. */
    private static float window(float t, float from, float to, float fade) {
        return smooth((t - from) / fade) * smooth((to - t) / fade);
    }

    /** Motion that keyframes cannot describe: running legs, muscle tension, wheel turns. */
    private void extras(Attack a, float t) {
        if (a == Attack.CHARGE) {
            // Real running strides, so the body never slides forward.
            float w = window(t, 8, 26, 2), c = (t - 8) * 0.95F;
            blend("tR", 12 + sin(c) * 62, 0, 4, w);
            blend("tL", 12 - sin(c) * 62, 0, -4, w);
            blend("kR", -15 - Math.max(0, MathHelper.cos(c)) * 95, 0, 0, w);
            blend("kL", -15 - Math.max(0, -MathHelper.cos(c)) * 95, 0, 0, w);
            add("sL", sin(c) * 38 * w, 0, 0);
            add("sR", -sin(c) * 14 * w, 0, 0);
            add("upper", 0, sin(c) * 8 * w, 0);
            rootY += Math.abs(MathHelper.cos(c)) * 0.28F * w;
        } else if (a == Attack.SLAM) {
            // Brief hold overhead, then the ground shakes the whole body.
            float k = window(t, 18, 27, 1.5F) * sin(t * 3.4F);
            rootY += 0.08F * k;
            add("upper", 2.5F * k, 0, 0);
            add("wingR", 0, 0, 35 * window(t, 16, 28, 3));
            add("wingL", 0, 0, -35 * window(t, 16, 28, 3));
        } else if (a == Attack.GRAB) {
            float k = window(t, 10, 18, 2) * sin(t * 2.6F);
            add("fR", 4 * k, 0, 0);
            add("fL", 4 * k, 0, 0);
        } else if (a == Attack.COUNTER) {
            float k = window(t, 3, 18, 2) * sin(t * 2.2F);
            add("sL", 2 * k, 0, 0);
            add("fL", 3 * k, 0, 0);
            p("wheel")[1] += 90 * smooth(t / 16F);
        } else if (a == Attack.COUNTER_HIT) {
            p("wheel")[1] += 360 * smooth(t / 10F);
        } else if (a == Attack.WORLD) {
            // The hand trembles with tension; the wheel speeds up and slows down over whole turns.
            float k = window(t, 8, 24, 3) * sin(t * 4.5F);
            add("sR", 2.5F * k, 0, 0);
            add("fR", 4 * k, 0, 0);
            p("wheel")[1] += 1080 * smooth(t / a.total);
        }
    }

    private float[] value(Map<String, float[]> frame, String name, float[] stance, boolean root) {
        float[] v = frame == null ? null : frame.get(name);
        if (v == null) return stance;
        return root ? new float[] {rootY + v[0], 0, 0} : v;
    }
}
