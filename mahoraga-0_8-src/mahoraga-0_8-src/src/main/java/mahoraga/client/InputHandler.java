package mahoraga.client;

import java.util.ArrayList;
import java.util.List;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import mahoraga.Attack;
import mahoraga.Combat;
import mahoraga.Damage;
import mahoraga.Special;
import mahoraga.MahoragaConfig;
import mahoraga.MahoragaMod;
import mahoraga.Packets;
import mahoraga.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingEvent;
import java.util.UUID;
import net.minecraft.util.MovementInput;
import net.minecraftforge.client.event.MouseEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class InputHandler {
    public static KeyBinding punch, vertical, heavy, uppercut, dbl, kick, sweep, charge, slam, grab, throwKey,
            counter, world, hudMode, hudCorner, sword, mode, lock, block, run, fastWalk, desummon;
    public static Entity target;
    private static final List<KeyBinding> OWN = new ArrayList<KeyBinding>();
    private final boolean[] held = new boolean[32];
    private boolean active, blockSent;
    private int savedView, desummonHeld;

    private static KeyBinding key(String name, int code) {
        KeyBinding k = new KeyBinding("key.mahoraga." + name, code, "key.categories.mahoraga");
        ClientRegistry.registerKeyBinding(k);
        OWN.add(k);
        return k;
    }

    public void register() {
        punch = key("punch", -100);
        vertical = key("vertical", -99);
        heavy = key("heavy", Keyboard.KEY_F);
        uppercut = key("uppercut", Keyboard.KEY_R);
        dbl = key("double", Keyboard.KEY_C);
        kick = key("kick", Keyboard.KEY_V);
        sweep = key("sweep", Keyboard.KEY_Z);
        charge = key("charge", Keyboard.KEY_B);
        slam = key("slam", Keyboard.KEY_G);
        grab = key("grab", Keyboard.KEY_T);
        throwKey = key("throw", Keyboard.KEY_H);
        counter = key("counter", Keyboard.KEY_Q);
        world = key("world", Keyboard.KEY_Y);
        sword = key("sword", Keyboard.KEY_2);
        mode = key("mode", Keyboard.KEY_TAB);
        lock = key("lock", Keyboard.KEY_E);
        block = key("block", Keyboard.KEY_LCONTROL);
        run = key("run", Keyboard.KEY_LSHIFT);
        fastWalk = key("fastwalk", Keyboard.KEY_LMENU);
        desummon = key("desummon", Keyboard.KEY_X);
        hudMode = key("hudmode", Keyboard.KEY_N);
        hudCorner = key("hudcorner", Keyboard.KEY_M);
        // Minecraft 1.7.10 gives a shared key to only one binding (the last in the list).
        // Put ours first so vanilla keys keep working; we read the hardware state directly.
        List<KeyBinding> all = ReflectionHelper.getPrivateValue(KeyBinding.class, null, "keybindArray", "field_74516_a");
        all.removeAll(OWN);
        all.addAll(0, OWN);
        KeyBinding.resetKeyBindingArrayAndHash();
    }

    private boolean keysChecked;

    /** Two Mahoraga controls on one key: both go back to their defaults. */
    private void fixDuplicateKeys(Minecraft mc) {
        keysChecked = true;
        java.util.Set<KeyBinding> wrong = new java.util.HashSet<KeyBinding>();
        for (KeyBinding a : OWN)
            for (KeyBinding b : OWN)
                if (a != b && a.getKeyCode() != 0 && a.getKeyCode() == b.getKeyCode()) {
                    wrong.add(a);
                    wrong.add(b);
                }
        if (wrong.isEmpty()) return;
        for (KeyBinding k : wrong) k.setKeyCode(k.getKeyCodeDefault());
        KeyBinding.resetKeyBindingArrayAndHash();
        mc.gameSettings.saveOptions();
    }

    public static boolean down(KeyBinding k) {
        int c = k.getKeyCode();
        if (c < 0) return Mouse.isButtonDown(c + 100);
        return c > 0 && c < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(c);
    }

    private static boolean transformed() {
        State s = ClientProxy.local();
        return s != null && s.phase != State.NONE;
    }

    /** Keys of the maximum adaptation mode, in the order of the damage categories. */
    public static KeyBinding[] maxKeys() {
        return new KeyBinding[] {heavy, uppercut, kick, slam, sweep, charge, dbl, grab, throwKey};
    }

    private boolean pressed(int slot, KeyBinding k) {
        boolean now = down(k), was = held[slot];
        held[slot] = now;
        return now && !was;
    }

    private void send(int id) {
        MahoragaMod.net.sendToServer(new Packets.Action(id));
    }

    /** Runs every frame: camera lock and key edges. */
    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            target = null;
            if (active) restoreCamera(mc);
            return;
        }
        if (!keysChecked) fixDuplicateKeys(mc);
        State s = ClientProxy.local();
        boolean shaking = ClientProxy.shakeTicks > 0;
        if (shaking && e.phase == TickEvent.Phase.END) mc.thePlayer.rotationPitch -= shakeOffset;
        if (e.phase != TickEvent.Phase.START) return;

        if (transformed()) {
            if (!active) {
                active = true;
                savedView = mc.gameSettings.thirdPersonView;
            }
            // Forced every frame before rendering, so first person is never drawn.
            mc.gameSettings.thirdPersonView = 1;
            float max = MahoragaConfig.cameraDistance;
            float d = s.phase == State.SUMMON ? 4F + (max - 4F) * Math.min(1F, s.phaseTicks / 140F) : max;
            if (s.current() == Attack.WORLD) d *= 0.85F;
            setDistance(mc, d);
        } else if (active) {
            restoreCamera(mc);
        }
        shakeOffset = shaking ? (float) Math.sin(System.nanoTime() / 2.0E7) * (heavy(s) ? 2.2F : 0.8F) : 0F;
        mc.thePlayer.rotationPitch += shakeOffset;

        if (mc.currentScreen != null || s == null) return;
        boolean mode3 = pressed(16, hudMode), corner = pressed(17, hudCorner);
        if (mode3 || corner) {
            if (mode3) MahoragaConfig.hudMode = (MahoragaConfig.hudMode + 1) % 3;
            if (corner) MahoragaConfig.hudCorner = (MahoragaConfig.hudCorner + 1) % 3;
            MahoragaConfig.saveHud();
        }
        if (s.phase != State.FORM) return;
        if (s.max) {
            KeyBinding[] max = maxKeys();
            for (int i = 0; i < max.length; i++) if (pressed(20 + i, max[i])) send(Packets.USE + i);
            KeyBinding[] normal = {punch, vertical, heavy, uppercut, dbl, kick, sweep, charge, slam, grab, throwKey};
            for (int i = 0; i < normal.length; i++) held[i] = down(normal[i]);
            if (pressed(11, counter)) send(Attack.COUNTER.ordinal());
            if (pressed(13, sword) | pressed(14, mode)) send(Packets.SWORD);
            if (pressed(15, lock)) target = target == null ? findTarget(mc) : null;
            return;
        }
        // A held key must not fire as soon as the mode changes.
        KeyBinding[] max = maxKeys();
        for (int i = 0; i < max.length; i++) held[20 + i] = down(max[i]);
        if (pressed(0, punch)) send((s.sword ? Attack.SLASH_H : Attack.PUNCH).ordinal());
        if (pressed(1, vertical) && s.sword) send(Attack.SLASH_V.ordinal());
        if (pressed(2, heavy) && !s.sword) send(Attack.HEAVY.ordinal());
        if (pressed(3, uppercut)) send((s.sword ? Attack.THRUST : Attack.UPPERCUT).ordinal());
        if (pressed(4, dbl)) send((s.sword ? Attack.COMBO : Attack.DOUBLE).ordinal());
        if (pressed(5, kick) && !s.sword) send(Attack.KICK.ordinal());
        if (pressed(6, sweep) && !s.sword) send(Attack.SWEEP.ordinal());
        if (pressed(7, charge) && !s.sword) send(Attack.CHARGE.ordinal());
        if (pressed(8, slam) && !s.sword) send(Attack.SLAM.ordinal());
        if (pressed(9, grab) && !s.sword) send(Attack.GRAB.ordinal());
        if (pressed(10, throwKey) && !s.sword) send(Attack.THROW.ordinal());
        if (pressed(11, counter)) send(Attack.COUNTER.ordinal());
        if (pressed(12, world)) send(Attack.WORLD.ordinal());
        if (pressed(13, sword) | pressed(14, mode)) send(Packets.SWORD);
        if (pressed(15, lock)) target = target == null ? findTarget(mc) : null;
    }

    private float shakeOffset;

    /** Attacks that shake the camera harder. */
    private static boolean heavy(State s) {
        if (s == null) return false;
        Attack a = s.current();
        return a == Attack.WORLD || a == Attack.INFERNAL || a == Attack.SEISMIC || a == Attack.DEVASTATE
                || s.phase == State.SUMMON;
    }

    private void restoreCamera(Minecraft mc) {
        active = false;
        target = null;
        mc.gameSettings.thirdPersonView = savedView;
        setDistance(mc, 4F);
        if (mc.thePlayer != null) mc.thePlayer.stepHeight = 0.5F;
    }

    private void setDistance(Minecraft mc, float d) {
        ReflectionHelper.setPrivateValue(EntityRenderer.class, mc.entityRenderer, d, "thirdPersonDistance", "field_78490_B");
        ReflectionHelper.setPrivateValue(EntityRenderer.class, mc.entityRenderer, d, "thirdPersonDistanceTemp", "field_78491_C");
    }

    private Entity findTarget(Minecraft mc) {
        Entity best = null;
        double bestAngle = 35;
        for (Object o : mc.theWorld.loadedEntityList) {
            Entity en = (Entity) o;
            if (!Combat.valid(mc.thePlayer, en) || mc.thePlayer.getDistanceToEntity(en) > 32) continue;
            double a = Math.abs(ClientProxy.wrap(yawTo(mc, en) - mc.thePlayer.rotationYaw));
            if (a < bestAngle) {
                bestAngle = a;
                best = en;
            }
        }
        return best;
    }

    private float yawTo(Minecraft mc, Entity e) {
        return (float) Math.toDegrees(Math.atan2(e.posZ - mc.thePlayer.posZ, e.posX - mc.thePlayer.posX)) - 90F;
    }

    private static final UUID SPEED_ID = UUID.fromString("6c1f0f6e-2d0b-4a7e-9a55-0d6a1b7c9e21");
    private int sentGait;

    private int gait(Minecraft mc, State s) {
        if (mc.currentScreen != null || s.block || s.attack >= 0) return 0;
        if (down(run) && mc.thePlayer.movementInput.moveForward > 0) return 2;
        boolean moving = mc.thePlayer.movementInput.moveForward != 0 || mc.thePlayer.movementInput.moveStrafe != 0;
        return down(fastWalk) && moving ? 1 : 0;
    }

    private void speed(Minecraft mc, int gait, boolean empowered) {
        IAttributeInstance speed = mc.thePlayer.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        AttributeModifier old = speed.getModifier(SPEED_ID);
        if (old != null) speed.removeModifier(old);
        double factor = gait == 2 ? MahoragaConfig.runSpeed : gait == 1 ? MahoragaConfig.fastWalkSpeed : 1;
        if (empowered) factor *= MahoragaConfig.maxSpeedMultiplier;
        if (factor != 1) speed.applyModifier(new AttributeModifier(SPEED_ID, "Mahoraga gait", factor - 1, 2).setSaved(false));
    }

    /** Take-off speed that reaches the configured multiple of the normal jump height. */
    private static double jumpVelocity() {
        double low = 0.42, high = 2;
        for (int i = 0; i < 30; i++) {
            double v = (low + high) / 2, height = 0;
            for (double m = v; m > 0; m = (m - 0.08) * 0.98) height += m;
            if (height < 1.252 * MahoragaConfig.jumpHeight) low = v;
            else high = v;
        }
        return low;
    }

    @SubscribeEvent
    public void jumped(LivingEvent.LivingJumpEvent e) {
        State s = ClientProxy.local();
        if (e.entityLiving != Minecraft.getMinecraft().thePlayer || s == null || s.phase != State.FORM) return;
        // Added on top, so jump boost potions still count.
        e.entityLiving.motionY += jumpVelocity() - 0.42;
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.isGamePaused()) return;
        State s = ClientProxy.local();
        boolean form = s != null && s.phase == State.FORM;

        if (transformed() && !(mc.thePlayer.movementInput instanceof Movement))
            mc.thePlayer.movementInput = new Movement(mc.thePlayer.movementInput);
        else if (!transformed() && mc.thePlayer.movementInput instanceof Movement)
            mc.thePlayer.movementInput = ((Movement) mc.thePlayer.movementInput).original;

        if (e.phase == TickEvent.Phase.START) {
            if (form) s.gait = gait(mc, s);
            speed(mc, form ? s.gait : 0, form && s.empowered());
            // Adaptive Breathing: extra push, only in water.
            if (form && mc.thePlayer.isInWater()) {
                int n = Special.stacks(s, Damage.WATER);
                if (n > 0) mc.thePlayer.moveFlying(mc.thePlayer.movementInput.moveStrafe,
                        mc.thePlayer.movementInput.moveForward, 0.002F * n);
            }
            // The World Slash plants his feet at once.
            if (form && s.current() == Attack.WORLD) mc.thePlayer.motionX = mc.thePlayer.motionZ = 0;
        }

        if (e.phase != TickEvent.Phase.END || !form) {
            if (!form) desummonHeld = 0;
            return;
        }
        boolean free = mc.currentScreen == null;
        boolean blocking = free && down(block);
        if (blocking != blockSent || (blocking && !s.block && s.attack < 0 && mc.thePlayer.ticksExisted % 5 == 0)) {
            send(blocking ? Packets.BLOCK_ON : Packets.BLOCK_OFF);
            blockSent = blocking;
        }
        // Hold for one second, so it cannot happen by accident.
        desummonHeld = free && down(desummon) && s.attack < 0 ? desummonHeld + 1 : 0;
        if (desummonHeld == 20) send(Packets.DESUMMON);

        mc.thePlayer.stepHeight = 1.0F;
        // Vanilla sprint is replaced by Mahoraga's own speeds.
        mc.thePlayer.setSprinting(false);
        if (s.gait != sentGait || (s.gait != 0 && mc.thePlayer.ticksExisted % 20 == 0)) {
            send(Packets.WALK + s.gait);
            sentGait = s.gait;
        }
        if (s.current() == Attack.CHARGE && s.attackTicks >= 6 && s.attackTicks <= 24) {
            double rad = Math.toRadians(mc.thePlayer.rotationYaw);
            mc.thePlayer.motionX = -Math.sin(rad) * 0.9;
            mc.thePlayer.motionZ = Math.cos(rad) * 0.9;
        }
        if (s.current() == Attack.DEVASTATE && s.attackTicks >= Attack.DEVASTATE.hit && s.attackTicks < Combat.DASH_END) {
            double rad = Math.toRadians(mc.thePlayer.rotationYaw);
            mc.thePlayer.motionX = -Math.sin(rad) * 1.6;
            mc.thePlayer.motionZ = Math.cos(rad) * 1.6;
        }
        if (target != null) {
            if (!target.isEntityAlive() || mc.thePlayer.getDistanceToEntity(target) > 40) target = null;
            else mc.thePlayer.rotationYaw += ClientProxy.wrap(yawTo(mc, target) - mc.thePlayer.rotationYaw) * 0.3F;
        }
    }

    /** Stops vanilla actions that share a key with a Mahoraga control. */
    private void drain() {
        if (!transformed()) return;
        GameSettings g = Minecraft.getMinecraft().gameSettings;
        List<KeyBinding> vanilla = new ArrayList<KeyBinding>();
        vanilla.add(g.keyBindInventory);
        vanilla.add(g.keyBindDrop);
        vanilla.add(g.keyBindChat);
        for (KeyBinding k : g.keyBindsHotbar) vanilla.add(k);
        for (KeyBinding v : vanilla) {
            for (KeyBinding own : OWN) {
                if (own.getKeyCode() == v.getKeyCode()) {
                    while (v.isPressed()) { }
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void keyInput(InputEvent.KeyInputEvent e) {
        drain();
    }

    @SubscribeEvent
    public void mouse(MouseEvent e) {
        if (transformed() && (e.button >= 0 || e.dwheel != 0)) e.setCanceled(true);
    }

    public static class Movement extends MovementInput {
        final MovementInput original;

        private int prep;
        private boolean wasDown;

        Movement(MovementInput original) {
            this.original = original;
        }

        @Override
        public void updatePlayerMoveState() {
            Minecraft mc = Minecraft.getMinecraft();
            GameSettings g = mc.gameSettings;
            State s = ClientProxy.local();
            moveForward = 0;
            moveStrafe = 0;
            jump = false;
            sneak = false;
            if (mc.currentScreen != null || s == null || s.phase != State.FORM) {
                prep = 0;
                return;
            }
            Attack a = s.current();
            if (a == Attack.WORLD || a == Attack.HURT || a == Attack.DEVASTATE) {
                prep = 0;
                return;
            }
            float factor = s.block ? 0.35F : a == Attack.HEAVY || a == Attack.SLAM || a == Attack.INFERNAL || a == Attack.SEISMIC ? 0.3F : 1F;
            if (down(g.keyBindForward)) moveForward += factor;
            if (down(g.keyBindBack)) moveForward -= factor;
            if (down(g.keyBindLeft)) moveStrafe += factor;
            if (down(g.keyBindRight)) moveStrafe -= factor;
            boolean key = !s.block && down(g.keyBindJump);
            EntityPlayer pl = mc.thePlayer;
            if (pl.isInWater() || pl.handleLavaMovement() || pl.isOnLadder() || pl.capabilities.isFlying) {
                prep = 0;
                jump = key;
            } else if (prep > 0) {
                if (--prep == 0) jump = pl.onGround;
            } else if (key && !wasDown && pl.onGround) {
                // Short crouch before take-off.
                prep = 4;
                ClientProxy.View v = ClientProxy.view(pl);
                if (v != null) v.prepTicks = 4;
                MahoragaMod.net.sendToServer(new Packets.Action(Packets.JUMP));
            }
            wasDown = key;
        }
    }
}
