package mahoraga.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import mahoraga.Adaptation;
import mahoraga.Attack;
import mahoraga.Special;
import mahoraga.Damage;
import mahoraga.MahoragaConfig;
import mahoraga.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.boss.BossStatus;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.lwjgl.opengl.GL11;

public class Hud {
    private double lagHp = -1;
    private long lastTime;
    private static final int[] COLORS = {0xFFFF7020, 0xFFFFB030, 0xFFD0D0D0, 0xFF80C0FF,
            0xFF90E060, 0xFFC060FF, 0xFFB09070, 0xFF3080FF, 0xFF909090};

    @SubscribeEvent
    public void pre(RenderGameOverlayEvent.Pre e) {
        State s = ClientProxy.local();
        if (s == null) return;
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) {
            // Full screen effects go under the HUD. The 2D projection may not be set up yet.
            if (s.phase != State.NONE) Minecraft.getMinecraft().entityRenderer.setupOverlayRendering();
            GL11.glDisable(GL11.GL_LIGHTING);
            int w = e.resolution.getScaledWidth(), h = e.resolution.getScaledHeight();
            if (s.phase == State.SUMMON) Effects.summonOverlay(s, w, h);
            if (s.phase == State.FORM && s.current() == Attack.WORLD) Effects.worldOverlay(s, w, h);
            return;
        }
        if (s.phase != State.FORM) return;
        switch (e.type) {
            case HEALTH:
            case ARMOR:
            case FOOD:
            case AIR:
            case EXPERIENCE:
            case HOTBAR:
            case HEALTHMOUNT:
            case PLAYER_LIST:
                e.setCanceled(true);
                break;
            default:
        }
    }

    @SubscribeEvent
    public void post(RenderGameOverlayEvent.Post e) {
        State s = ClientProxy.local();
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) GL11.glDisable(GL11.GL_LIGHTING);
        if (e.type != RenderGameOverlayEvent.ElementType.ALL || s == null || s.phase != State.FORM) {
            if (s == null || s.phase != State.FORM) lagHp = -1;
            if (e.type == RenderGameOverlayEvent.ElementType.ALL && s != null) {
                special(Minecraft.getMinecraft().fontRenderer, s, e.resolution.getScaledWidth(), e.resolution.getScaledHeight());
                GL11.glColor4f(1, 1, 1, 1);
            }
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer f = mc.fontRenderer;
        int w = e.resolution.getScaledWidth(), h = e.resolution.getScaledHeight();

        // Boss bar, moved down if a vanilla boss bar is showing.
        int bw = (int) (w * 0.52F), bx = (w - bw) / 2;
        int top = BossStatus.bossName != null && BossStatus.statusBarTime > 0 ? 30 : 6;
        long now = System.currentTimeMillis();
        if (lagHp < s.hp) lagHp = s.hp;
        lagHp = Math.max(s.hp, lagHp - Math.min(100, now - lastTime) * 0.15);
        lastTime = now;
        boolean critical = s.hp < s.maxHp() * 0.25;
        text(f, "MAHORAGA", w / 2, top, 0xFFFFFF);
        Gui.drawRect(bx - 1, top + 10, bx + bw + 1, top + 18, 0xFF8A8A8A);
        Gui.drawRect(bx, top + 11, bx + bw, top + 17, 0xFF151015);
        Gui.drawRect(bx, top + 11, bx + (int) (bw * lagHp / s.maxHp()), top + 17, 0xFFE0C070);
        Gui.drawRect(bx, top + 11, bx + (int) (bw * s.hp / s.maxHp()), top + 17, critical ? 0xFFFF1818 : 0xFF8E1020);
        text(f, String.format("%,d / %,d HP", (int) Math.ceil(s.hp), (int) Math.round(s.maxHp())), w / 2, top + 20,
                critical ? 0xFF5050 : 0xDDDDDD);
        if (critical) {
            int a = (int) (50 + 40 * Math.sin(now / 200.0)) << 24;
            Gui.drawRect(0, 0, w, 3, a | 0xFF0000);
            Gui.drawRect(0, h - 3, w, h, a | 0xFF0000);
            Gui.drawRect(0, 0, 3, h, a | 0xFF0000);
            Gui.drawRect(w - 3, 0, w, h, a | 0xFF0000);
        }

        if (ClientProxy.noticeTicks > 0) notice(f, w, top + 42, now);
        if (s.empowered())
            text(f, "PODER M\u00c1XIMO" + (s.surge > 0 ? " " + (s.surge + 19) / 20 + "s" : ""), w / 2, top + 30, 0xFFD040);
        panel(f, s);
        special(f, s, w, h);
        if (ClientProxy.unlockTicks > 0 && ClientProxy.unlockDelay == 0) unlocked(f, w, h);
        abilities(f, s, w, h);
        if (s.combo >= 2)
            text(f, s.combo >= 6 ? "COMBO x" + s.combo + " - FINISHER!" : "COMBO x" + s.combo, w / 2, h - 78,
                    s.combo >= 6 ? 0xFF4040 : s.combo >= 4 ? 0xFFB040 : 0xFFFFFF);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private void text(FontRenderer f, String s, int cx, int y, int color) {
        f.drawStringWithShadow(s, cx - f.getStringWidth(s) / 2, y, color);
    }

    private void notice(FontRenderer f, int w, int y, long now) {
        int t = ClientProxy.noticeTicks, pct = ClientProxy.noticePercent;
        String name = Damage.values()[ClientProxy.noticeCategory].name();
        String msg = pct >= Adaptation.MAX ? "ADAPTATION COMPLETE! " + name + " RESISTANCE: " + Adaptation.MAX + "%"
                : pct <= Adaptation.STEP ? "ADAPTATION DETECTED - ANALYZING: " + name : name + " ADAPTATION: " + pct + "%";
        int half = f.getStringWidth(msg) / 2 + 20;
        float slide = Math.min(1F, Math.min(t, 55 - t) / 6F);
        y -= (int) ((1 - slide) * 20);
        if (pct >= Adaptation.MAX && t > 49) Gui.drawRect(0, 0, w, 2000, 0x50FFFFFF);
        Gui.drawRect(w / 2 - half, y, w / 2 + half, y + 22, 0xC0101014);
        wheel(w / 2 - half + 9, y + 10, 6, now * (pct >= Adaptation.MAX ? 0.6F : 0.08F), COLORS[ClientProxy.noticeCategory]);
        text(f, msg, w / 2 + 6, y + 6, pct >= Adaptation.MAX ? 0xFFE060 : 0xFFFFFF);
        Gui.drawRect(w / 2 - half + 4, y + 18, w / 2 + half - 4, y + 20, 0xFF303030);
        Gui.drawRect(w / 2 - half + 4, y + 18, w / 2 - half + 4 + (half * 2 - 8) * pct / Adaptation.MAX, y + 20, 0xFFD0B050);
    }

    /** A plain eight-spoke wheel drawn with lines. */
    private void wheel(int x, int y, int r, float angle, int color) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor3f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
        GL11.glBegin(GL11.GL_LINES);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(angle + i * 45), b = Math.toRadians(angle + i * 45 + 45);
            GL11.glVertex2d(x, y);
            GL11.glVertex2d(x + Math.cos(a) * r * 1.3, y + Math.sin(a) * r * 1.3);
            GL11.glVertex2d(x + Math.cos(a) * r, y + Math.sin(a) * r);
            GL11.glVertex2d(x + Math.cos(b) * r, y + Math.sin(b) * r);
        }
        GL11.glEnd();
        GL11.glColor3f(1, 1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private void panel(FontRenderer f, State s) {
        int y = 60;
        for (Damage d : Damage.values()) {
            int i = d.ordinal();
            if (s.exposures[i] == 0) continue;
            // Normal progress (0 to 70%); special uses have their own panel.
            int pct = s.percent(i);
            Gui.drawRect(3, y, 100, y + 14, 0xA0101014);
            Gui.drawRect(5, y + 3, 12, y + 10, COLORS[i]);
            f.drawString(d.name(), 15, y + 3, 0xFFFFFF);
            String v = pct >= Adaptation.MAX ? "DONE" : pct + "%";
            f.drawString(v, 98 - f.getStringWidth(v), y + 3, pct >= Adaptation.MAX ? 0xFFE060 : 0xBBBBBB);
            Gui.drawRect(3, y + 12, 3 + 97 * pct / Adaptation.MAX, y + 14, COLORS[i]);
            y += 16;
        }
    }

    private void special(FontRenderer f, State s, int w, int h) {
        int mode = MahoragaConfig.hudMode, rows = 0;
        for (int n : s.stacks) if (n > 0) rows++;
        if (mode == 2 || rows == 0) return;
        int width = mode == 1 ? 190 : 92, row = mode == 1 ? 19 : 10;
        int corner = MahoragaConfig.hudCorner;
        int x = corner == 0 ? 3 : w - width - (corner == 2 ? 3 : 56);
        int y = corner == 2 ? 30 : h - (corner == 0 ? 40 : 4) - rows * row;
        // Nine detailed rows would cover the progress list: fall back to the compact view.
        if (mode == 1 && y < 90 && corner != 2) {
            width = 92;
            row = 10;
            y = h - (corner == 0 ? 40 : 4) - rows * row;
        }
        Gui.drawRect(x, y - 2, x + width, y + rows * row, 0x90101014);
        for (Damage d : Damage.values()) {
            int i = d.ordinal(), n = s.stacks[i];
            if (n == 0) continue;
            f.drawString(mode == 1 && row > 10 ? Special.NAMES[i] : Special.SHORT[i], x + 3, y, COLORS[i]);
            String count = n + "/8";
            f.drawString(count, x + width - 3 - f.getStringWidth(count), y, 0xFFFFFF);
            if (row > 10) f.drawString(Special.effect(d, n), x + 6, y + 9, 0xAAAAAA);
            y += row;
        }
    }

    private void unlocked(FontRenderer f, int w, int h) {
        int i = ClientProxy.unlockCategory, n = ClientProxy.unlockUses, y = h / 2 - 66;
        String a = Special.NAMES[i] + " " + n + "/8";
        text(f, a, w / 2, y, COLORS[i]);
        text(f, Special.effect(Damage.values()[i], n), w / 2, y + 11, 0xDDDDDD);
    }

    private void abilities(FontRenderer f, State s, int w, int h) {
        if (s.max) {
            maximum(f, s, w, h);
            return;
        }
        if (s.anyReady()) text(f, "ADAPTACI\u00d3N M\u00c1XIMA LISTA (" + name(InputHandler.mode) + ")", w / 2, h - 58, 0xFFD040);
        Attack[] list;
        String[] names;
        KeyBinding[] keys;
        if (s.sword) {
            list = new Attack[] {Attack.SLASH_H, Attack.SLASH_V, Attack.THRUST, Attack.COMBO, Attack.COUNTER};
            names = new String[] {"SLASH", "VERT", "STAB", "COMBO", "CNTR"};
            keys = new KeyBinding[] {InputHandler.punch, InputHandler.vertical, InputHandler.uppercut,
                    InputHandler.dbl, InputHandler.counter};
        } else {
            list = new Attack[] {Attack.PUNCH, Attack.HEAVY, Attack.UPPERCUT, Attack.DOUBLE, Attack.KICK, Attack.SWEEP,
                    Attack.CHARGE, Attack.SLAM, Attack.GRAB, Attack.THROW, Attack.COUNTER};
            names = new String[] {"PUNCH", "HEAVY", "UPPR", "DBL", "KICK", "SWEEP", "CHRG", "SLAM", "GRAB", "THROW", "CNTR"};
            keys = new KeyBinding[] {InputHandler.punch, InputHandler.heavy, InputHandler.uppercut, InputHandler.dbl,
                    InputHandler.kick, InputHandler.sweep, InputHandler.charge, InputHandler.slam, InputHandler.grab,
                    InputHandler.throwKey, InputHandler.counter};
        }
        int size = 30, x = (w - list.length * (size + 2)) / 2, y = h - size - 4;
        for (int i = 0; i < list.length; i++) icon(f, s, list[i], names[i], keys[i], x + i * (size + 2), y, size);
        icon(f, s, Attack.WORLD, "WORLD", InputHandler.world, w - 48, h - 82, 44);
        String state = s.block ? "BLOCKING" : s.sword ? "SWORD MODE" : "PHYSICAL MODE";
        text(f, state, w / 2, y - 12, s.sword ? 0x80C0FF : 0xFFFFFF);
        f.drawStringWithShadow("Hold " + name(InputHandler.desummon) + " to desummon", 4, y - 24, 0x999999);
    }

    private void maximum(FontRenderer f, State s, int w, int h) {
        KeyBinding[] keys = InputHandler.maxKeys();
        int rows = 0;
        for (int i = 0; i < s.exposures.length; i++) if (s.ready(i)) rows++;
        int y = h - 8 - rows * 11;
        text(f, "ADAPTACI\u00d3N M\u00c1XIMA", w / 2, y - 14, 0xFFD040);
        for (Damage d : Damage.values()) {
            int i = d.ordinal();
            if (!s.ready(i)) continue;
            Attack attack = Special.attack(d);
            int next = Math.min(Special.MAX, s.stacks[i] + 1);
            String state = attack != null && s.cooldowns[attack.ordinal()] > 0
                    ? " (" + (s.cooldowns[attack.ordinal()] + 19) / 20 + "s)"
                    : attack == null && s.stacks[i] >= Special.MAX ? " (8/8)" : " " + next + "/8";
            text(f, "[" + name(keys[i]) + "] " + Special.NAMES[i] + state, w / 2, y, COLORS[i]);
            y += 11;
        }
        f.drawStringWithShadow("Hold " + name(InputHandler.desummon) + " to desummon", 4, h - 28, 0x999999);
    }

    private String name(KeyBinding k) {
        return k.getKeyCode() == -100 ? "LMB" : k.getKeyCode() == -99 ? "RMB"
                : GameSettings.getKeyDisplayString(k.getKeyCode());
    }

    private void icon(FontRenderer f, State s, Attack a, String label, KeyBinding key, int x, int y, int size) {
        int cd = s.cooldowns[a.ordinal()];
        Gui.drawRect(x - 1, y - 1, x + size + 1, y + size + 1, cd == 0 ? 0xFFD0B050 : 0xFF404040);
        Gui.drawRect(x, y, x + size, y + size, cd == 0 ? 0xE0302028 : 0xE0121014);
        text(f, label, x + size / 2, y + 4, cd == 0 ? 0xFFFFFF : 0x777777);
        if (cd > 0) {
            Gui.drawRect(x, y + size - size * cd / Math.max(1, a.cooldown), x + size, y + size, 0x90000000);
            text(f, String.format("%.1f", cd / 20F), x + size / 2, y + size - 11, 0xFF9060);
        } else {
            text(f, name(key), x + size / 2, y + size - 11, 0xD0B050);
        }
        if (a == Attack.WORLD && cd == 0) text(f, "READY", x + size / 2, y - 11, 0xFFE060);
    }
}
