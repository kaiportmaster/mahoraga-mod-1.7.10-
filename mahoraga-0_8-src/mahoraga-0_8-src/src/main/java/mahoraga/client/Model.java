package mahoraga.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Draws the original GLB triangles, split into jointed parts. */
public class Model {
    public static final ResourceLocation TEXTURE = new ResourceLocation("mahoraga", "textures/entity/mahoraga.png");

    private static class Part {
        String name;
        float x, y, z;
        final List<float[]> verts = new ArrayList<float[]>();
        final List<Part> children = new ArrayList<Part>();
        int list = -1;
    }

    private static final List<Part> ROOTS = new ArrayList<Part>();

    private static void load() {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(Minecraft.getMinecraft().getResourceManager()
                    .getResource(new ResourceLocation("mahoraga", "model/mahoraga.mesh")).getInputStream(), "UTF-8"));
            Map<String, Part> parts = new HashMap<String, Part>();
            Part current = null;
            for (String line; (line = in.readLine()) != null;) {
                String[] f = line.split(" ");
                if (f[0].equals("p")) {
                    current = new Part();
                    current.name = f[1];
                    current.x = Float.parseFloat(f[3]);
                    current.y = Float.parseFloat(f[4]);
                    current.z = Float.parseFloat(f[5]);
                    parts.put(current.name, current);
                    if (f[2].equals("-")) ROOTS.add(current);
                    else parts.get(f[2]).children.add(current);
                } else {
                    float[] v = new float[5];
                    for (int i = 0; i < 5; i++) v[i] = Float.parseFloat(f[i + 1]);
                    current.verts.add(v);
                }
            }
            in.close();
        } catch (Exception e) {
            throw new RuntimeException("Cannot load the Mahoraga model", e);
        }
    }

    /** Where a rest-pose point of a part ends up under a pose, in model space. */
    public static float[] point(Map<String, float[]> pose, String part, float x, float y, float z) {
        if (ROOTS.isEmpty()) load();
        float[] v = {x, y, z};
        for (Part r : ROOTS) if (follow(r, pose, part, v)) break;
        return v;
    }

    private static boolean follow(Part p, Map<String, float[]> pose, String name, float[] v) {
        boolean found = p.name.equals(name);
        for (int i = 0; !found && i < p.children.size(); i++) found = follow(p.children.get(i), pose, name, v);
        float[] r = pose.get(p.name);
        if (found && r != null) {
            v[0] -= p.x;
            v[1] -= p.y;
            v[2] -= p.z;
            turn(v, 1, 2, r[0]);
            turn(v, 2, 0, r[1]);
            turn(v, 0, 1, r[2]);
            v[0] += p.x;
            v[1] += p.y;
            v[2] += p.z;
        }
        return found;
    }

    private static void turn(float[] v, int a, int b, float degrees) {
        double rad = Math.toRadians(degrees), c = Math.cos(rad), s = Math.sin(rad);
        double va = v[a], vb = v[b];
        v[a] = (float) (va * c - vb * s);
        v[b] = (float) (va * s + vb * c);
    }

    public static void render(Map<String, float[]> pose) {
        if (ROOTS.isEmpty()) load();
        for (Part p : ROOTS) draw(p, pose);
    }

    private static void draw(Part p, Map<String, float[]> pose) {
        GL11.glPushMatrix();
        float[] r = pose.get(p.name);
        if (r != null) {
            GL11.glTranslatef(p.x, p.y, p.z);
            GL11.glRotatef(r[2], 0, 0, 1);
            GL11.glRotatef(r[1], 0, 1, 0);
            GL11.glRotatef(r[0], 1, 0, 0);
            GL11.glTranslatef(-p.x, -p.y, -p.z);
        }
        if (p.list < 0) compile(p);
        GL11.glCallList(p.list);
        for (Part c : p.children) draw(c, pose);
        GL11.glPopMatrix();
    }

    private static void compile(Part p) {
        p.list = GL11.glGenLists(1);
        GL11.glNewList(p.list, GL11.GL_COMPILE);
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_TRIANGLES);
        for (int i = 0; i + 2 < p.verts.size(); i += 3) {
            float[] a = p.verts.get(i), b = p.verts.get(i + 1), c = p.verts.get(i + 2);
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len == 0) continue;
            t.setNormal(nx / len, ny / len, nz / len);
            for (float[] v : new float[][] {a, b, c}) t.addVertexWithUV(v[0], v[1], v[2], v[3], v[4]);
        }
        t.draw();
        GL11.glEndList();
    }
}
