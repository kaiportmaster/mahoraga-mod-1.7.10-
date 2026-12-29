package mahoraga.client;

import java.util.Random;
import mahoraga.Attack;
import mahoraga.Combat;
import mahoraga.Damage;
import mahoraga.MahoragaConfig;
import mahoraga.Special;
import mahoraga.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

/** Visuals of the summoning, the World Slash, the three maximum adaptation attacks and the boosted state. */
public class Effects {

    private static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    private static float ease(float v) {
        v = 1 - clamp(v);
        return 1 - v * v * v;
    }

    // ---------------------------------------------------------------- drawing helpers

    private static void begin(boolean glow) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LINE_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, glow ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glTranslated(-RenderManager.renderPosX, -RenderManager.renderPosY, -RenderManager.renderPosZ);
    }

    private static void end() {
        GL11.glPopAttrib();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    private static void quad(double[] a, double[] b, double[] c, double[] d, float r, float g, float bl, float a1, float a2) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.setColorRGBA_F(r, g, bl, a1);
        t.addVertex(a[0], a[1], a[2]);
        t.addVertex(b[0], b[1], b[2]);
        t.setColorRGBA_F(r, g, bl, a2);
        t.addVertex(c[0], c[1], c[2]);
        t.addVertex(d[0], d[1], d[2]);
        t.draw();
    }

    private static double[] v(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    private static void line(double[] a, double[] b, float width, float r, float g, float bl, float alpha) {
        GL11.glLineWidth(width);
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINES);
        t.setColorRGBA_F(r, g, bl, alpha);
        t.addVertex(a[0], a[1], a[2]);
        t.addVertex(b[0], b[1], b[2]);
        t.draw();
    }

    /** Flat ring on the ground, fading towards the centre. */
    private static void ring(double x, double y, double z, double radius, double thick, float r, float g, float b, float a) {
        double in = Math.max(0, radius - thick);
        for (int i = 0; i < 48; i++) {
            double a0 = i * Math.PI / 24, a1 = (i + 1) * Math.PI / 24;
            quad(v(x + Math.cos(a0) * radius, y, z + Math.sin(a0) * radius), v(x + Math.cos(a1) * radius, y, z + Math.sin(a1) * radius),
                    v(x + Math.cos(a1) * in, y, z + Math.sin(a1) * in), v(x + Math.cos(a0) * in, y, z + Math.sin(a0) * in),
                    r, g, b, a, 0F);
        }
    }

    /** Vertical wall of light that fades upwards. */
    private static void wall(double x, double y, double z, double radius, double height, float r, float g, float b, float a) {
        for (int i = 0; i < 32; i++) {
            double a0 = i * Math.PI / 16, a1 = (i + 1) * Math.PI / 16;
            double x0 = x + Math.cos(a0) * radius, z0 = z + Math.sin(a0) * radius;
            double x1 = x + Math.cos(a1) * radius, z1 = z + Math.sin(a1) * radius;
            quad(v(x0, y, z0), v(x1, y, z1), v(x1, y + height, z1), v(x0, y + height, z0), r, g, b, a, 0F);
        }
    }

    private static void ball(double x, double y, double z, double rx, double ry, double spin, float r, float g, float b, float a) {
        for (int i = 0; i < 8; i++) {
            double p0 = -Math.PI / 2 + i * Math.PI / 8, p1 = p0 + Math.PI / 8;
            for (int j = 0; j < 16; j++) {
                double t0 = spin + j * Math.PI / 8, t1 = t0 + Math.PI / 8;
                float shade = 0.78F + 0.22F * ((i + j) % 2);
                quad(v(x + Math.cos(p0) * Math.cos(t0) * rx, y + Math.sin(p0) * ry, z + Math.cos(p0) * Math.sin(t0) * rx),
                        v(x + Math.cos(p0) * Math.cos(t1) * rx, y + Math.sin(p0) * ry, z + Math.cos(p0) * Math.sin(t1) * rx),
                        v(x + Math.cos(p1) * Math.cos(t1) * rx, y + Math.sin(p1) * ry, z + Math.cos(p1) * Math.sin(t1) * rx),
                        v(x + Math.cos(p1) * Math.cos(t0) * rx, y + Math.sin(p1) * ry, z + Math.cos(p1) * Math.sin(t0) * rx),
                        r * shade, g * shade, b * shade, a, a);
            }
        }
    }

    private static void cracks(double x, double y, double z, double radius, float alpha, long seed) {
        Random rnd = new Random(seed);
        for (int i = 0; i < 11; i++) {
            double angle = i * Math.PI * 2 / 11 + rnd.nextDouble() * 0.3;
            double[] last = v(x, y, z);
            for (int j = 1; j <= 5; j++) {
                double d = radius * j / 5, a = angle + (rnd.nextDouble() - 0.5) * 0.45;
                double[] next = v(x + Math.cos(a) * d, y, z + Math.sin(a) * d);
                line(last, next, 7F - j, 0.03F, 0.02F, 0.02F, alpha);
                last = next;
            }
        }
    }

    // ---------------------------------------------------------------- summoning

    public static void summon(EntityPlayer p, State s, float pt) {
        float t = s.phaseTicks + pt;
        if (t > 200) return;
        double x = s.sx, y = s.sy + 0.05, z = s.sz;
        double scale = MahoragaConfig.modelScale, centre = y + 3.0 * scale;
        Random rnd = new Random(77);

        begin(false);
        // The cocoon: woven of pale light, grows and trembles until it breaks.
        if (t >= 70 && t < 152) {
            float grow = ease((t - 70) / 60F);
            double pulse = 1 + 0.04 * Math.sin(t * (t > 130 ? 2.4 : 0.6));
            double shake = t > 135 ? Math.sin(t * 9) * 0.06 : 0;
            ball(x + shake, centre, z, 1.9 * grow * pulse, 3.0 * grow * pulse, t * 0.05, 0.96F, 0.94F, 0.84F, 0.95F);
        }
        // Fragments of the shell.
        if (t >= 152 && t < 182) {
            float k = (t - 152) / 30F;
            for (int i = 0; i < 70; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, up = rnd.nextDouble() * 2 - 0.6, speed = 3 + rnd.nextDouble() * 6;
                double px = x + Math.cos(a) * (1.5 + speed * k), pz = z + Math.sin(a) * (1.5 + speed * k);
                double py = centre + up * (1.5 + speed * k) - 5 * k * k;
                double q = 0.3 * (1 - k);
                quad(v(px - q, py, pz), v(px, py + q * 1.6, pz + q), v(px + q, py, pz), v(px, py - q, pz - q),
                        0.95F, 0.93F, 0.85F, 1 - k, 1 - k);
            }
        }
        end();

        begin(true);
        // Threads converging from every side.
        if (t >= 25 && t < 150) {
            float in = clamp((t - 25) / 50F);
            for (int i = 0; i < 46; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, h = rnd.nextDouble() * 7 - 0.5, d = 9 + rnd.nextDouble() * 6;
                double phase = (t * 0.035 + rnd.nextDouble()) % 1.0;
                double head = d * (1 - phase), tail = Math.min(d, head + 3.5);
                line(v(x + Math.cos(a) * head, centre + (h - 3) * head / d, z + Math.sin(a) * head),
                        v(x + Math.cos(a) * tail, centre + (h - 3) * tail / d, z + Math.sin(a) * tail),
                        1.5F, 0.85F, 0.95F, 0.9F, in * 0.85F);
            }
        }
        // Pillar of light and rune rings on the shadow.
        if (t >= 40 && t < 185) {
            float a = clamp((t - 40) / 40F) * (1 - clamp((t - 165) / 20F));
            wall(x, y, z, 1.2 + 0.15 * Math.sin(t * 0.3), 14, 0.55F, 0.75F, 0.65F, 0.35F * a);
            wall(x, y, z, 2.6, 9, 0.35F, 0.45F, 0.5F, 0.22F * a);
            for (int i = 0; i < 3; i++) ring(x, y + i * 0.01, z, 1 + ((t * 0.09 + i * 1.5) % 4.5), 0.25, 0.8F, 0.95F, 0.85F, 0.6F * a);
        }
        // Eight blades of light unfold as he breaks out.
        if (t >= 150 && t < 196) {
            float open = ease((t - 150) / 10F), a = 1 - clamp((t - 174) / 22F);
            double rad = Math.toRadians(s.syaw), rx = Math.cos(rad), rz = Math.sin(rad);
            for (int i = 0; i < 8; i++) {
                double ang = Math.toRadians(-20 + i * 220.0 / 7);
                double len = 7.5 * open, side = Math.cos(ang), up = Math.sin(ang);
                double[] base = v(x + rx * side * 0.8, centre + 0.8 + up * 0.8, z + rz * side * 0.8);
                double[] tip = v(x + rx * side * len, centre + 0.8 + up * len, z + rz * side * len);
                double[] m1 = v(x + rx * (side * len * 0.45 - up * 0.45), centre + 0.8 + up * len * 0.45 + side * 0.45,
                        z + rz * (side * len * 0.45 - up * 0.45));
                double[] m2 = v(x + rx * (side * len * 0.45 + up * 0.45), centre + 0.8 + up * len * 0.45 - side * 0.45,
                        z + rz * (side * len * 0.45 + up * 0.45));
                quad(base, m1, tip, m2, 0.92F, 0.97F, 1F, 0.8F * a, 0.2F * a);
            }
            float k = clamp((t - 152) / 25F);
            ring(x, y + 0.1, z, 14 * ease(k), 2.5, 1F, 0.98F, 0.9F, 1 - k);
            wall(x, y, z, 12 * ease(k), 1.5, 1F, 0.95F, 0.85F, 0.7F * (1 - k));
        }
        end();
    }

    public static void summonOverlay(State s, int w, int h) {
        float t = s.phaseTicks;
        FontRenderer f = Minecraft.getMinecraft().fontRenderer;
        float dark = clamp(t / 30F) * (1 - clamp((t - 150) / 20F));
        if (dark > 0.02F) Gui.drawRect(0, 0, w, h, (int) (110 * dark) << 24);
        // Cinema bars.
        int bar = (int) (h * 0.09F * clamp(t / 20F) * (1 - clamp((t - 255) / 25F)));
        if (bar > 0) {
            Gui.drawRect(0, 0, w, bar, 0xFF000000);
            Gui.drawRect(0, h - bar, w, h, 0xFF000000);
        }
        if (t >= 152 && t < 166) Gui.drawRect(0, 0, w, h, (int) (200 * (1 - (t - 152) / 14F)) << 24 | 0xFFFFFF);
        if (t >= 12 && t < 90) title(f, "Con este tesoro, yo invoco...", w / 2, h - bar - 24, 1.3F, 0xE8E8E8);
        if (t >= 165 && t < 260) {
            title(f, "DIVINO GENERAL", w / 2, h - bar - 46, 1.3F, 0xD8C888);
            title(f, "MAHORAGA", w / 2, h - bar - 30, 2.6F, 0xFFFFFF);
        }
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void title(FontRenderer f, String text, int cx, int y, float scale, int color) {
        GL11.glPushMatrix();
        GL11.glTranslatef(cx, y, 0);
        GL11.glScalef(scale, scale, 1);
        f.drawStringWithShadow(text, -f.getStringWidth(text) / 2, 0, color);
        GL11.glPopMatrix();
    }

    // ---------------------------------------------------------------- World Slash

    /** Gathering of the cut: golden burst, then a swirl of wind, then star glints. */
    private static void charge(EntityPlayer p, double x, double feet, double z, float t) {
        float hit = Attack.WORLD.hit;
        if (t >= hit) return;
        begin(true);
        if (t < 8) {
            float k = t / 8F;
            Random rnd = new Random((long) (t * 1.5F));
            for (int i = 0; i < 9; i++) {
                double a = rnd.nextDouble() * Math.PI * 2;
                double[] last = v(x, feet + 1.5, z);
                for (int j = 1; j <= 4; j++) {
                    double d = (1 + 4 * ease(k)) * j / 4;
                    double[] next = v(x + Math.cos(a) * d + rnd.nextGaussian() * 0.35, feet + 1.5 + rnd.nextGaussian() * 0.6,
                            z + Math.sin(a) * d + rnd.nextGaussian() * 0.35);
                    line(last, next, 5F, 1F, 0.85F, 0.2F, 1 - k * 0.5F);
                    last = next;
                }
            }
            ball(x, feet + 1.6, z, 1.6 * ease(k), 1.6 * ease(k), t, 1F, 0.85F, 0.3F, 0.35F * (1 - k));
        }
        ring(x, feet + 0.05, z, 1.8 + 0.3 * Math.sin(t), 0.7, 1F, 0.82F, 0.25F, 0.8F);
        // Wind ribbons spiralling inwards.
        for (int i = 0; i < 7; i++) {
            double start = t * 0.55 + i * Math.PI * 2 / 7, radius = 3.6 - 2.0 * clamp(t / hit) + 0.3 * (i % 3);
            for (int j = 0; j < 10; j++) {
                double a0 = start + j * 0.17, a1 = start + (j + 1) * 0.17;
                double y0 = feet + 0.2 + (i % 4) * 0.55 + j * 0.05, y1 = y0 + 0.05;
                double[] q0 = v(x + Math.cos(a0) * radius, y0, z + Math.sin(a0) * radius);
                double[] q1 = v(x + Math.cos(a1) * radius, y1, z + Math.sin(a1) * radius);
                quad(q0, q1, v(q1[0], q1[1] + 0.02 * j, q1[2]), v(q0[0], q0[1] + 0.02 * j, q0[2]),
                        0.85F, 0.87F, 0.9F, 0.55F * j / 10F, 0.55F * j / 10F);
            }
        }
        if (t >= hit - 6) {
            // Cross-shaped glints just before the release.
            net.minecraft.util.Vec3 l = p.getLookVec();
            double rx = -l.zCoord, rz = l.xCoord, k = Math.sin((t - hit + 6) / 6 * Math.PI);
            double[] c = v(x + l.xCoord * 1.4, feet + 1.8, z + l.zCoord * 1.4);
            line(v(c[0] - rx * 5 * k, c[1], c[2] - rz * 5 * k), v(c[0] + rx * 5 * k, c[1], c[2] + rz * 5 * k), 4F, 1F, 1F, 0.95F, 1F);
            line(v(c[0], c[1] - 2.5 * k, c[2]), v(c[0], c[1] + 2.5 * k, c[2]), 3F, 1F, 1F, 0.95F, 1F);
        }
        end();
    }

    /** The released cut: a huge white crescent flying forward. */
    public static void slash(double x1, double y1, double z1, double x2, double y2, double z2, float age) {
        double dx = x2 - x1, dy = y2 - y1, dz = z2 - z1, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double flat = Math.sqrt(dx * dx + dz * dz);
        double sx = flat < 0.001 ? 1 : -dz / flat, sz = flat < 0.001 ? 0 : dx / flat;
        float k = clamp(age / mahoraga.WorldSlash.TRAVEL_TICKS), fade = 1 - clamp((age - 8) / 14F);
        begin(false);
        // Dark edge behind the white, so it reads against a bright sky.
        crescent(x1, y1 - 0.12, z1, dx, dy, dz, len, sx, sz, k * 0.97, 0.8, 0.02F, 0.02F, 0.05F, 0.8F * fade);
        end();
        begin(true);
        for (int i = 0; i < 4; i++) {
            double at = Math.max(0.03, k - i * 0.13);
            crescent(x1, y1 + i * 0.03, z1, dx, dy, dz, len, sx, sz, at, i == 0 ? 2.6 : 1.6, 1F, 1F, 1F,
                    fade * (i == 0 ? 1F : 0.45F / i));
        }
        // The line it leaves across space.
        line(v(x1, y1, z1), v(x1 + dx * k, y1 + dy * k, z1 + dz * k), 10F * fade, 0.8F, 0.85F, 0.95F, 0.6F * fade);
        line(v(x1, y1, z1), v(x1 + dx * k, y1 + dy * k, z1 + dz * k), 3F, 1F, 1F, 1F, fade);
        end();
    }

    private static void crescent(double x, double y, double z, double dx, double dy, double dz, double len, double sx, double sz,
                                 double at, double depth, float r, float g, float b, float a) {
        double travelled = len * at, ux = dx / len, uy = dy / len, uz = dz / len;
        double half = Math.max(1, MahoragaConfig.worldSlashWidth * 2.2 * Math.min(1, travelled / 8));
        for (int i = -12; i < 12; i++) {
            double[][] q = new double[4][];
            for (int j = 0; j < 2; j++) {
                double u = (i + j) / 12.0, bend = travelled - u * u * half * 0.8, thick = depth * (1 - u * u);
                q[j] = v(x + ux * bend + sx * u * half, y + uy * bend + u * 0.35, z + uz * bend + sz * u * half);
                q[3 - j] = v(q[j][0] - ux * thick, q[j][1] - uy * thick, q[j][2] - uz * thick);
            }
            quad(q[0], q[1], q[2], q[3], r, g, b, a, 0F);
        }
    }

    /** Speed lines and black and white frames around the release. */
    public static void worldOverlay(State s, int w, int h) {
        int t = s.attackTicks, hit = Attack.WORLD.hit;
        if (t >= 6 && t < hit) lines(w, h, t, 0xFF000000, 0.75F, true);
        if (t >= hit && t < hit + 5) {
            boolean inverted = t == hit + 2 || t == hit + 3;
            if (!MahoragaConfig.impactFrames || !ImpactFrame.draw(w, h, inverted))
                Gui.drawRect(0, 0, w, h, inverted ? 0x60000000 : 0x60FFFFFF);
            lines(w, h, t, inverted ? 0xFFFFFFFF : 0xFF000000, 0.9F, false);
        }
        GL11.glColor4f(1, 1, 1, 1);
    }

    /** Manga style speed lines; vertical while gathering, radial on impact. */
    private static void lines(int w, int h, int seed, int argb, float alpha, boolean vertical) {
        Random rnd = new Random(seed / 2);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, alpha);
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < 46; i++) {
            if (vertical) {
                float x = rnd.nextFloat() * w, length = h * (0.25F + rnd.nextFloat() * 0.5F), thick = 0.5F + rnd.nextFloat() * 2;
                boolean top = i % 2 == 0;
                GL11.glVertex2f(x - thick, top ? 0 : h);
                GL11.glVertex2f(x + thick, top ? 0 : h);
                GL11.glVertex2f(x, top ? length : h - length);
            } else {
                double a = rnd.nextDouble() * Math.PI * 2, far = w + h, near = h * (0.3 + rnd.nextDouble() * 0.4), d = 0.012;
                GL11.glVertex2d(w / 2 + Math.cos(a - d) * far, h / 2 + Math.sin(a - d) * far);
                GL11.glVertex2d(w / 2 + Math.cos(a + d) * far, h / 2 + Math.sin(a + d) * far);
                GL11.glVertex2d(w / 2 + Math.cos(a) * near, h / 2 + Math.sin(a) * near);
            }
        }
        GL11.glEnd();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    // ---------------------------------------------------------------- attacks

    public static void attack(EntityPlayer p, State s, double x, double feet, double z, float pt) {
        Attack a = s.current();
        if (a == null) return;
        float t = s.attackTicks + pt;
        double yaw = Math.toRadians(p.rotationYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
        if (a == Attack.WORLD) charge(p, x, feet, z, t);
        else if (a == Attack.INFERNAL) infernal(s, x, feet, z, fx, fz, rx, rz, t);
        else if (a == Attack.SEISMIC) seismic(s, x, feet, z, t);
        else if (a == Attack.DEVASTATE) devastate(x, feet, z, fx, fz, rx, rz, t);
    }

    private static void infernal(State s, double x, double feet, double z, double fx, double fz, double rx, double rz, float t) {
        int hit = Attack.INFERNAL.hit;
        double range = Attack.INFERNAL.range;
        begin(true);
        if (t < hit) {
            // Two helixes of fire climb into the raised fist.
            float k = clamp(t / hit);
            for (int strand = 0; strand < 3; strand++) {
                double[] last = null;
                for (int i = 0; i <= 24; i++) {
                    double u = i / 24.0 * k, ang = u * 14 + strand * 2.1 - t * 0.6, rad = 2.2 * (1 - u) + 0.25;
                    double[] q = v(x + rx * 0.9 - fx * 0.5 * u + Math.cos(ang) * rad, feet + u * 2.4,
                            z + rz * 0.9 - fz * 0.5 * u + Math.sin(ang) * rad);
                    if (last != null) line(last, q, 6F, 1F, 0.25F + (float) u * 0.5F, 0.02F, 0.9F);
                    last = q;
                }
            }
            ball(x + rx * 0.9 - fx * 0.5, feet + 2.4, z + rz * 0.9 - fz * 0.5, 0.9 * k, 0.9 * k, t, 1F, 0.45F, 0.05F, 0.5F);
            ring(x, feet + 0.05, z, 3.5 * (1 - (t % 8) / 8F), 0.5, 1F, 0.3F, 0F, 0.8F * k);
        } else {
            float k = clamp((t - hit) / 16F), fade = 1 - k;
            // A roaring cone of fire.
            Random rnd = new Random((long) t);
            for (int layer = 0; layer < 3; layer++) {
                double reach = (range + 2 - layer) * ease(k * 2), spread = 0.75 - layer * 0.2;
                float g = 0.2F + layer * 0.3F;
                for (int i = 0; i < 12; i++) {
                    double a0 = i * Math.PI / 6, a1 = (i + 1) * Math.PI / 6;
                    double r0 = reach * spread * (0.8 + rnd.nextDouble() * 0.4);
                    double[] o = v(x + fx * 1.2, feet + 1.7, z + fz * 1.2);
                    double[] e0 = v(x + fx * reach + rx * Math.cos(a0) * r0, feet + 1.7 + Math.sin(a0) * r0 * 0.6,
                            z + fz * reach + rz * Math.cos(a0) * r0);
                    double[] e1 = v(x + fx * reach + rx * Math.cos(a1) * r0, feet + 1.7 + Math.sin(a1) * r0 * 0.6,
                            z + fz * reach + rz * Math.cos(a1) * r0);
                    quad(o, o, e1, e0, 1F, g, 0.03F, 0.75F * fade, 0.1F * fade);
                }
            }
            ball(x + fx * 2.2, feet + 1.7, z + fz * 2.2, 3.2 * ease(k), 2.6 * ease(k), t, 1F, 0.55F, 0.1F, 0.55F * fade);
            ring(x + fx * 2, feet + 0.1, z + fz * 2, 9 * ease(k), 2, 1F, 0.35F, 0.02F, fade);
        }
        end();
        if (t >= hit) {
            begin(false);
            cracks(x + fx * 2, feet + 0.06, z + fz * 2, 4, 1 - clamp((t - hit) / 18F), 5);
            end();
        }
    }

    private static void seismic(State s, double x, double feet, double z, float t) {
        int hit = Attack.SEISMIC.hit;
        double radius = Attack.SEISMIC.range * (1 + 0.1 * Special.stacks(s, Damage.EXPLOSION));
        if (t < hit) {
            // Gathering: rings collapse into the raised fists.
            begin(true);
            float k = clamp(t / hit);
            for (int i = 0; i < 3; i++) {
                double q = ((t * 0.08) + i / 3.0) % 1.0;
                ring(x, feet + 0.05, z, radius * (1 - q), 0.35, 1F, 0.75F, 0.35F, (float) q * k);
            }
            end();
            return;
        }
        float age = t - hit, fade = 1 - clamp((age - 14) / 12F);
        begin(false);
        cracks(x, feet + 0.06, z, radius * ease(age / 8F), fade, 11);
        // Chunks of ground thrown into the air.
        Random rnd = new Random(31);
        for (int i = 0; i < 60; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = 1 + rnd.nextDouble() * (radius - 1);
            double delay = d / radius * 8, up = 0.35 + rnd.nextDouble() * 0.45, size = 0.12 + rnd.nextDouble() * 0.28;
            double q = age - delay;
            double y = up * q - 0.035 * q * q;
            if (q < 0 || y < 0) continue;
            double cx = x + Math.cos(a) * (d + q * 0.08), cz = z + Math.sin(a) * (d + q * 0.08), spin = q * 0.4 + i;
            double ox = Math.cos(spin) * size, oy = Math.sin(spin) * size;
            float shade = 0.18F + rnd.nextFloat() * 0.2F;
            quad(v(cx - ox, feet + y - oy, cz - size), v(cx + oy, feet + y - ox, cz), v(cx + ox, feet + y + oy, cz + size),
                    v(cx - oy, feet + y + ox, cz), shade * 1.2F, shade, shade * 0.75F, 1F, 1F);
        }
        end();
        begin(true);
        for (int wave = 0; wave < 3; wave++) {
            float k = (age - wave * 4) / 10F;
            if (k < 0 || k > 1) continue;
            double r = radius * (wave + 1) / 3 * ease(k);
            ring(x, feet + 0.12 + wave * 0.02, z, r, 1.8, 1F, 0.85F, 0.55F, 1 - k);
            wall(x, feet, z, r, 2.5 * (1 - k) + 0.3, 1F, 0.7F, 0.35F, 0.75F * (1 - k));
        }
        if (age < 8) {
            float k = age / 8F;
            wall(x, feet, z, 1.3, 16 * ease(k * 2), 1F, 0.9F, 0.65F, 0.8F * (1 - k));
            ball(x, feet + 0.3, z, 4 * ease(k), 2 * ease(k), 0, 1F, 0.8F, 0.45F, 0.6F * (1 - k));
        }
        end();
    }

    private static void devastate(double x, double feet, double z, double fx, double fz, double rx, double rz, float t) {
        int hit = Attack.DEVASTATE.hit, stop = Combat.DASH_END;
        begin(true);
        if (t < hit) {
            float k = clamp(t / hit);
            for (int i = 0; i < 3; i++) {
                double q = ((t * 0.09) + i / 3.0) % 1.0;
                ring(x, feet + 0.05, z, 4 * (1 - q), 0.5, 0.95F, 0.15F, 0.1F, (float) q * k);
                wall(x, feet, z, 4 * (1 - q), 1.2, 0.9F, 0.1F, 0.1F, 0.4F * (float) q * k);
            }
        } else if (t < stop) {
            // Shock cone ahead of the shoulder and streaks behind.
            for (int i = 0; i < 16; i++) {
                double a0 = i * Math.PI / 8, a1 = (i + 1) * Math.PI / 8;
                double[] tip = v(x + fx * 3.2, feet + 1.5, z + fz * 3.2);
                double[] e0 = v(x + fx * 0.6 + rx * Math.cos(a0) * 2.3, feet + 1.5 + Math.sin(a0) * 2.0, z + fz * 0.6 + rz * Math.cos(a0) * 2.3);
                double[] e1 = v(x + fx * 0.6 + rx * Math.cos(a1) * 2.3, feet + 1.5 + Math.sin(a1) * 2.0, z + fz * 0.6 + rz * Math.cos(a1) * 2.3);
                quad(tip, tip, e1, e0, 1F, 0.6F, 0.45F, 0.6F, 0F);
            }
            Random rnd = new Random((long) t);
            for (int i = 0; i < 26; i++) {
                double side = (rnd.nextDouble() - 0.5) * 4, y = feet + rnd.nextDouble() * 3.2, back = rnd.nextDouble() * 4;
                double[] a = v(x - fx * back + rx * side, y, z - fz * back + rz * side);
                line(a, v(a[0] - fx * 4, y, a[2] - fz * 4), 2F, 1F, i % 3 == 0 ? 0.3F : 0.95F, i % 3 == 0 ? 0.2F : 0.9F, 0.8F);
            }
        } else {
            float k = clamp((t - stop) / 14F);
            ring(x, feet + 0.1, z, 9 * ease(k), 2.5, 1F, 0.3F, 0.2F, 1 - k);
            wall(x, feet, z, 7 * ease(k), 3 * (1 - k), 1F, 0.45F, 0.3F, 0.7F * (1 - k));
            ball(x + fx, feet + 1.6, z + fz, 4 * ease(k), 3 * ease(k), t, 1F, 0.8F, 0.7F, 0.55F * (1 - k));
        }
        end();
        if (t >= stop) {
            begin(false);
            cracks(x + fx, feet + 0.06, z + fz, 6 * ease((t - stop) / 5F), 1 - clamp((t - stop - 8) / 12F), 23);
            end();
        }
    }

    /** Golden aura while his statistics are boosted by maximum adaptation. */
    public static void aura(EntityPlayer p, double x, double feet, double z, float pt) {
        float t = p.ticksExisted + pt;
        begin(true);
        ring(x, feet + 0.04, z, 1.7 + 0.15 * Math.sin(t * 0.25), 0.6, 1F, 0.8F, 0.2F, 0.55F);
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 + t * 0.04, q = (t * 0.035 + i * 0.37) % 1.0, y = feet + q * 3.6;
            double cx = x + Math.cos(a) * 1.25, cz = z + Math.sin(a) * 1.25;
            line(v(cx, y, cz), v(cx, y + 0.7, cz), 2F, 1F, 0.85F, 0.3F, (float) (1 - q) * 0.8F);
        }
        end();
    }

    /** Particles that follow the attacks, spawned once per tick. */
    public static void particles(EntityPlayer p, State s) {
        Attack a = s.current();
        if (a == null) return;
        int t = s.attackTicks;
        double feet = p.boundingBox.minY;
        double yaw = Math.toRadians(p.rotationYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
        java.util.Random r = p.getRNG();
        if (a == Attack.INFERNAL) {
            for (int i = 0; i < 10; i++)
                p.worldObj.spawnParticle(i % 5 == 0 ? "lava" : "flame", p.posX + r.nextGaussian() * 0.5,
                        feet + 0.3 + r.nextDouble() * 2.2, p.posZ + r.nextGaussian() * 0.5, 0, 0.04, 0);
            if (t >= a.hit && t < a.hit + 5)
                for (int i = 0; i < 70; i++) {
                    double speed = 0.3 + r.nextDouble() * 0.9;
                    p.worldObj.spawnParticle("flame", p.posX + fx, feet + 1.7, p.posZ + fz,
                            fx * speed + r.nextGaussian() * 0.15, r.nextGaussian() * 0.12, fz * speed + r.nextGaussian() * 0.15);
                }
        } else if (a == Attack.SEISMIC && t >= a.hit && t < a.hit + 10) {
            for (int i = 0; i < 40; i++) {
                double g = r.nextDouble() * Math.PI * 2, d = (t - a.hit + 1) * 0.9;
                p.worldObj.spawnParticle(i % 3 == 0 ? "largesmoke" : "explode", p.posX + Math.cos(g) * d, feet + 0.2,
                        p.posZ + Math.sin(g) * d, Math.cos(g) * 0.15, 0.08, Math.sin(g) * 0.15);
            }
        } else if (a == Attack.DEVASTATE && t >= a.hit && t < Combat.DASH_END) {
            for (int i = 0; i < 18; i++)
                p.worldObj.spawnParticle(i % 4 == 0 ? "largesmoke" : "explode", p.posX - fx + r.nextGaussian() * 0.8,
                        feet + r.nextDouble() * 0.5, p.posZ - fz + r.nextGaussian() * 0.8, -fx * 0.2, 0.05, -fz * 0.2);
        }
    }
}
