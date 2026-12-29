package mahoraga.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import mahoraga.Attack;
import mahoraga.MahoragaConfig;
import mahoraga.MahoragaMod;
import mahoraga.State;
import mahoraga.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import org.lwjgl.opengl.GL11;

public class Renderer {
    private boolean pushed;

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static boolean hidesPlayer(State s) {
        return s.phase == State.FORM || (s.phase == State.SUMMON && s.phaseTicks >= 212)
                || (s.phase == State.DESUMMON && s.phaseTicks < 45);
    }

    @SubscribeEvent
    public void playerPre(RenderPlayerEvent.Pre e) {
        ClientProxy.View v = ClientProxy.view(e.entityPlayer);
        if (v == null || v.s.phase == State.NONE) return;
        if (hidesPlayer(v.s)) {
            e.setCanceled(true);
        } else if (v.s.phase == State.SUMMON && v.s.phaseTicks >= 202) {
            // The punch throws the player back. Visual only: no damage, no real movement.
            float k = Math.min(1F, (v.s.phaseTicks + e.partialRenderTick - 202) / 10F);
            double rad = Math.toRadians(v.s.syaw);
            GL11.glPushMatrix();
            GL11.glTranslated(Math.sin(rad) * 2.5 * k, Math.sin(k * Math.PI) * 0.8, -Math.cos(rad) * 2.5 * k);
            pushed = true;
        }
    }

    @SubscribeEvent
    public void playerPost(RenderPlayerEvent.Post e) {
        if (pushed) {
            GL11.glPopMatrix();
            pushed = false;
        }
    }

    @SubscribeEvent
    public void living(LivingEvent.LivingUpdateEvent e) {
        // Faint dark particles while the talisman is held.
        if (!e.entity.worldObj.isRemote || !(e.entity instanceof EntityPlayer) || e.entity.ticksExisted % 6 != 0) return;
        EntityPlayer p = (EntityPlayer) e.entity;
        if (p.getHeldItem() != null && p.getHeldItem().getItem() == MahoragaMod.talisman && p != null)
            p.worldObj.spawnParticle("smoke", p.posX + (p.getRNG().nextDouble() - 0.5),
                    p.boundingBox.minY + 1, p.posZ + (p.getRNG().nextDouble() - 0.5), 0, 0.02, 0);
    }

    @SubscribeEvent
    public void world(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        float pt = e.partialTicks;
        for (Object o : mc.theWorld.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            ClientProxy.View v = ClientProxy.view(p);
            if (v != null && v.s.phase != State.NONE) mahoraga(mc, p, v, pt);
        }
        for (ClientProxy.Beam b : ClientProxy.BEAMS) {
            Packets.Fx f = b.fx;
            float a = b.life / (float) b.length;
            if (f.type == Packets.Fx.IMPACT) {
                // A short fracture around the target.
                double r = 1.6 * a;
                line(f.x1 - r, f.y1 - r * 0.6, f.z1 - r, f.x1 + r, f.y1 + r * 0.6, f.z1 + r, 4F, 1F, 1F, 1F, a);
                crack(f.x1 - r, f.y1 + r, f.z1 + r, f.x1 + r, f.y1 - r, f.z1 - r, 0.3 * a, 3F, 0.08F, 0F, 0.15F, a);
            } else if (f.a == 1) {
                Effects.slash(f.x1, f.y1, f.z1, f.x2, f.y2, f.z2, b.length - b.life + pt);
            } else {
                line(f.x1, f.y1, f.z1, f.x2, f.y2, f.z2, 6F, 0.4F, 0.35F, 0.3F, a);
            }
        }
        for (Object o : mc.theWorld.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            ClientProxy.View v = ClientProxy.view(p);
            if (v == null) continue;
            double x = lerp(p.prevPosX, p.posX, pt), z = lerp(p.prevPosZ, p.posZ, pt);
            double feet = lerp(p.prevPosY, p.posY, pt) - p.yOffset;
            if (v.s.phase == State.SUMMON) Effects.summon(p, v.s, pt);
            if (v.s.phase != State.FORM) continue;
            if (v.s.empowered()) Effects.aura(p, x, feet, z, pt);
            if (v.s.current() == Attack.SLAM) attackEffects(p, v.s, pt);
            else Effects.attack(p, v.s, x, feet, z, pt);
        }
        Entity t = InputHandler.target;
        if (t != null) {
            double x = lerp(t.prevPosX, t.posX, pt), y = t.boundingBox.maxY + 0.4, z = lerp(t.prevPosZ, t.posZ, pt);
            line(x - 0.3, y + 0.4, z, x, y, z, 3F, 1F, 0.2F, 0.2F, 1F);
            line(x + 0.3, y + 0.4, z, x, y, z, 3F, 1F, 0.2F, 0.2F, 1F);
        }
    }

    private void mahoraga(Minecraft mc, EntityPlayer p, ClientProxy.View v, float pt) {
        State s = v.s;
        double x = lerp(p.prevPosX, p.posX, pt), y = lerp(p.prevPosY, p.posY, pt) - p.yOffset;
        double z = lerp(p.prevPosZ, p.posZ, pt);
        float yaw = v.prevBodyYaw + ClientProxy.wrap(v.bodyYaw - v.prevBodyYaw) * pt;
        float headDiff = ClientProxy.wrap(p.rotationYaw - yaw);
        float sink = 0, alpha = 1, t = s.phaseTicks + pt;

        if (s.phase == State.SUMMON) {
            shadow(x + (s.sx - p.posX) * 0.5, s.sy + 0.02, z + (s.sz - p.posZ) * 0.5,
                    t < 40 ? 0.3F + t / 80F : Math.min(4.5F, 0.8F + (t - 40) / 10F));
            if (t < 152) return;
            float approach = Math.max(0, Math.min(1, (t - 220) / 55F));
            x = lerp(s.sx, x, approach);
            z = lerp(s.sz, z, approach);
            y = s.sy;
            yaw = s.syaw + 180 * (1 - approach);
            headDiff = 0;
        } else if (s.phase == State.DESUMMON) {
            shadow(x, y + 0.02, z, 2F);
            float k = Math.max(0, (t - 20) / 40F);
            alpha = Math.max(0, 1 - k);
            sink = k * 2F;
        }

        Animator anim = new Animator();
        anim.build(p, v, pt, headDiff);

        int light = mc.theWorld.getLightBrightnessForSkyBlocks((int) Math.floor(p.posX), (int) Math.floor(p.boundingBox.minY + 2),
                (int) Math.floor(p.posZ), 0);
        mc.entityRenderer.enableLightmap(pt);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
        RenderHelper.enableStandardItemLighting();
        GL11.glPushMatrix();
        GL11.glTranslated(x - RenderManager.renderPosX, y - sink - RenderManager.renderPosY, z - RenderManager.renderPosZ);
        GL11.glRotatef(180 - yaw, 0, 1, 0);
        float scale = MahoragaConfig.modelScale;
        GL11.glScalef(scale, scale, scale);
        GL11.glTranslatef(0, anim.rootY, 0);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.02F);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, alpha);
        mc.getTextureManager().bindTexture(Model.TEXTURE);
        Model.render(anim.pose);
        if (s.phase == State.FORM && s.current() == Attack.DEVASTATE && s.attackTicks >= Attack.DEVASTATE.hit
                && s.attackTicks < mahoraga.Combat.DASH_END) {
            // Afterimages trailing the dash (the model faces -Z).
            GL11.glDepthMask(false);
            for (int i = 1; i <= 4; i++) {
                GL11.glPushMatrix();
                GL11.glTranslatef(0, 0, i * 2.2F);
                GL11.glColor4f(1F, 0.45F, 0.4F, 0.4F - i * 0.08F);
                Model.render(anim.pose);
                GL11.glPopMatrix();
            }
            GL11.glDepthMask(true);
            GL11.glColor4f(1, 1, 1, alpha);
        }
        if (s.phase == State.FORM && s.current() != null) {
            float at = s.attackTicks + pt;
            if (s.current() == Attack.THROW && at >= 6 && at < Attack.THROW.hit) heldBlock(mc, p, anim);
            if (swinging(s.current(), at)) trail(p, v, pt, headDiff, anim);
        }
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
        GL11.glPopMatrix();
        RenderHelper.disableStandardItemLighting();
        mc.entityRenderer.disableLightmap(pt);
    }

    private static boolean swinging(Attack a, float t) {
        switch (a) {
            case SLASH_H: return t > 6 && t < 14;
            case SLASH_V: return t > 8 && t < 14;
            case THRUST: return t > 5 && t < 11;
            case COMBO: return t > 3 && t < 10 || t > 15 && t < 22 || t > 27 && t < 33;
            default: return false;
        }
    }

    /** A fading ribbon between the hilt and the tip of the sword, built from earlier poses. */
    private void trail(EntityPlayer p, ClientProxy.View v, float pt, float headDiff, Animator now) {
        float[][] hilt = new float[9][], tip = new float[9][];
        for (int i = 0; i < 9; i++) {
            Animator a = i == 0 ? now : new Animator();
            if (i > 0) {
                a.timeShift = i * 0.4F;
                a.build(p, v, pt, headDiff);
            }
            hilt[i] = Model.point(a.pose, "fR", 1.50F, 2.10F, -0.38F);
            tip[i] = Model.point(a.pose, "fR", 1.62F, 1.16F, -0.46F);
            hilt[i][1] += a.rootY - now.rootY;
            tip[i][1] += a.rootY - now.rootY;
        }
        boolean finisher = v.s.current() == Attack.COMBO && v.s.attackTicks + pt > 27;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDepthMask(false);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        for (int i = 0; i < 8; i++) {
            float alpha = (finisher ? 0.9F : 0.65F) * (1 - i / 8F);
            t.setColorRGBA_F(finisher ? 1F : 0.8F, finisher ? 0.9F : 0.9F, finisher ? 0.55F : 1F, alpha);
            t.addVertex(hilt[i][0], hilt[i][1], hilt[i][2]);
            t.addVertex(tip[i][0], tip[i][1], tip[i][2]);
            t.addVertex(tip[i + 1][0], tip[i + 1][1], tip[i + 1][2]);
            t.addVertex(hilt[i + 1][0], hilt[i + 1][1], hilt[i + 1][2]);
        }
        t.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    /** The block ripped from the ground, following the left hand until the release. */
    private void heldBlock(Minecraft mc, EntityPlayer p, Animator anim) {
        int x = MathHelper.floor_double(p.posX), z = MathHelper.floor_double(p.posZ);
        int y = MathHelper.floor_double(p.boundingBox.minY - 0.5);
        Block b = mc.theWorld.getBlock(x, y, z);
        if (!b.getMaterial().isSolid()) return;
        IIcon icon = b.getIcon(2, mc.theWorld.getBlockMetadata(x, y, z));
        if (icon == null) return;
        float[] h = Model.point(anim.pose, "fL", -1.41F, 1.75F, -0.10F);
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        Tessellator t = Tessellator.instance;
        float r = 0.55F;
        t.startDrawingQuads();
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                float[] n = new float[3];
                n[axis] = side;
                t.setNormal(n[0], n[1], n[2]);
                for (int c = 0; c < 4; c++) {
                    int a = c == 1 || c == 2 ? 1 : -1, d = c >= 2 ? 1 : -1;
                    float[] q = {h[0], h[1], h[2]};
                    q[axis] += side * r;
                    q[(axis + 1) % 3] += a * r;
                    q[(axis + 2) % 3] += d * r;
                    t.addVertexWithUV(q[0], q[1], q[2], a < 0 ? icon.getMinU() : icon.getMaxU(),
                            d < 0 ? icon.getMinV() : icon.getMaxV());
                }
            }
        }
        t.draw();
        mc.getTextureManager().bindTexture(Model.TEXTURE);
    }

    /** Ground shockwave of the slam. */
    private void attackEffects(EntityPlayer p, State s, float pt) {
        Attack a = s.current();
        float t = s.attackTicks + pt;
        double x = lerp(p.prevPosX, p.posX, pt), z = lerp(p.prevPosZ, p.posZ, pt);
        double feet = lerp(p.prevPosY, p.posY, pt) - p.yOffset + 0.08;
        if (a == Attack.SLAM && t >= 18 && t < 30) {
            float k = (t - 18) / 12F, fade = 1 - k;
            for (int ring = 0; ring < 2; ring++) {
                double r = Attack.SLAM.range * Math.max(0, k - ring * 0.2) * 1.2;
                for (int i = 0; i < 32; i++) {
                    double a0 = i * Math.PI / 16, a1 = (i + 1) * Math.PI / 16;
                    line(x + Math.cos(a0) * r, feet, z + Math.sin(a0) * r, x + Math.cos(a1) * r, feet,
                            z + Math.sin(a1) * r, 6F, 0.85F, 0.8F, 0.7F, fade);
                }
            }
            for (int i = 0; i < 9; i++) {
                double g = i * Math.PI * 2 / 9, r = 1.5 + 2.5 * Math.min(1, k * 3);
                double mx = x + Math.cos(g + 0.18) * r * 0.55, mz = z + Math.sin(g + 0.18) * r * 0.55;
                line(x, feet, z, mx, feet, mz, 4F, 0.08F, 0.05F, 0.04F, fade);
                line(mx, feet, mz, x + Math.cos(g) * r, feet, z + Math.sin(g) * r, 2F, 0.08F, 0.05F, 0.04F, fade);
            }
        }
    }

    /** A jagged crack along a segment; it flickers a few times per second. */
    private static void crack(double x1, double y1, double z1, double x2, double y2, double z2, double size,
                              float width, float r, float g, float b, float alpha) {
        java.util.Random rnd = new java.util.Random(System.currentTimeMillis() / 90);
        double px = x1, py = y1, pz = z1;
        for (int i = 1; i <= 12; i++) {
            double k = i / 12.0, j = i == 12 ? 0 : size * 2;
            double x = lerp(x1, x2, k) + (rnd.nextDouble() - 0.5) * j;
            double y = lerp(y1, y2, k) + (rnd.nextDouble() - 0.5) * j;
            double z = lerp(z1, z2, k) + (rnd.nextDouble() - 0.5) * j;
            line(px, py, pz, x, y, z, width, r, g, b, alpha);
            px = x;
            py = y;
            pz = z;
        }
    }

    private static void flatStart() {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LINE_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glTranslated(-RenderManager.renderPosX, -RenderManager.renderPosY, -RenderManager.renderPosZ);
    }

    private static void flatEnd() {
        GL11.glPopAttrib();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glPopMatrix();
    }

    private static void shadow(double x, double y, double z, float radius) {
        flatStart();
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_TRIANGLE_FAN);
        t.setColorRGBA_F(0.01F, 0F, 0.03F, 0.88F);
        t.addVertex(x, y, z);
        for (int i = 0; i <= 40; i++) {
            double a = i * Math.PI / 20, r = radius * (1 + 0.08 * Math.sin(a * 5 + System.currentTimeMillis() / 250.0));
            t.addVertex(x + Math.cos(a) * r, y, z + Math.sin(a) * r);
        }
        t.draw();
        flatEnd();
    }

    private static void line(double x1, double y1, double z1, double x2, double y2, double z2,
                             float width, float r, float g, float b, float a) {
        flatStart();
        GL11.glLineWidth(width);
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINES);
        t.setColorRGBA_F(r, g, b, a);
        t.addVertex(x1, y1, z1);
        t.addVertex(x2, y2, z2);
        t.draw();
        GL11.glLineWidth(1F);
        flatEnd();
    }
}
