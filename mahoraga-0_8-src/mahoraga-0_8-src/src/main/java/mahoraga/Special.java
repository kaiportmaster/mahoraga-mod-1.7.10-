package mahoraga;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.item.EntityExpBottle;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/** The nine special adaptations. Their index is the ordinal of the damage category. */
public class Special {
    public static final int MAX = 8;
    public static final String[] NAMES = {"Infernal Fist", "Seismic Impact", "Evolving Strength", "Adaptive Vitality",
            "Evolving Reflection", "Effect Transmutation", "Devastating Charge", "Adaptive Breathing", "Absolute Survival"};
    public static final String[] SHORT = {"Fist", "Seismic", "Strength", "Vitality", "Reflect", "Transmute", "Charge",
            "Breathing", "Survival"};

    public static String effect(Damage d, int n) {
        switch (d) {
            case FIRE: return "+" + n * 10 + "% fire damage";
            case EXPLOSION: return "+" + n * 10 + "% radius";
            case PHYSICAL: return "+" + n * 15 + "% damage (sword too)";
            case SWORD: return "+" + n * 15 + "% max health";
            case PROJECTILE: return n >= 6 ? "all, +" + (n - 5) * 15 + "% damage"
                    : new String[] {"", "arrows", "+snowballs, eggs", "+pearls, potions", "+fireballs, xp", "+skulls, hooks"}[n];
            case MAGIC: return n >= 8 ? "effects converted" : "-" + Math.min(100, n * 20) + "% effect time";
            case FALL: return "+" + n * 10 + "% damage";
            case WATER: return "+" + n * 10 + "% swim speed";
            default: return "-" + Math.min(100, n * 15) + "% other damage";
        }
    }

    public static int stacks(State s, Damage d) {
        return s.stacks[d.ordinal()];
    }

    /** Multiplier of all physical and sword attacks. */
    public static float strength(State s) {
        return 1F + 0.15F * stacks(s, Damage.PHYSICAL);
    }

    private static void gain(EntityPlayerMP p, State s, int i) {
        double before = s.maxHp();
        s.stacks[i] = Math.min(MAX, s.stacks[i] + 1);
        // Only the added health is healed.
        s.hp = Math.min(s.maxHp(), s.hp + s.maxHp() - before);
        // Buffs have the wheel animation; attacks only show their own.
        if (attack(Damage.values()[i]) != null) return;
        MahoragaMod.net.sendToAllAround(Packets.Fx.stack(p.getEntityId(), i, s.stacks[i]),
                new TargetPoint(p.dimension, p.posX, p.posY, p.posZ, 128));
        p.worldObj.playSoundAtEntity(p, "random.click", 1F, 0.5F);
    }

    /** The active attack of a category, or null if that category gives a buff. */
    public static Attack attack(Damage d) {
        return d == Damage.FIRE ? Attack.INFERNAL : d == Damage.EXPLOSION ? Attack.SEISMIC
                : d == Damage.FALL ? Attack.DEVASTATE : null;
    }

    public static Damage attackCategory(Attack a) {
        for (Damage d : Damage.values()) if (attack(d) == a) return d;
        return null;
    }

    /** Spends the full bar of one category: one more use, and its normal adaptation starts again. */
    public static void use(EntityPlayerMP p, State s, int i) {
        if (!s.max || s.attack >= 0 || s.block || i < 0 || i >= s.stacks.length || !s.ready(i)) return;
        Attack attack = attack(Damage.values()[i]);
        // Buffs stop at 8; attacks can still be used, without getting stronger.
        if (attack == null ? s.stacks[i] >= MAX : s.cooldowns[attack.ordinal()] > 0) return;
        s.exposures[i] = 0;
        s.lastExposure[i] = 0;
        s.surge = State.SURGE_TICKS;
        MahoragaMod.wheelSound(p);
        gain(p, s, i);
        if (attack != null) Combat.start(p, s, attack);
        if (!s.anyReady()) s.max = false;
        Transformation.sync(p, s);
    }

    // Projectiles sent back, with the damage multiplier they carry.
    private static final Map<Entity, Float> REFLECTED = new WeakHashMap<Entity, Float>();

    public static float reflectedBonus(Entity projectile) {
        Float f = projectile == null ? null : REFLECTED.get(projectile);
        return f == null ? 1F : f;
    }

    private static int level(Entity e) {
        if (e instanceof EntityArrow) return 1;
        if (e instanceof EntitySnowball || e instanceof EntityEgg) return 2;
        if (e instanceof EntityEnderPearl || e instanceof EntityPotion) return 3;
        if (e instanceof EntityLargeFireball || e instanceof EntitySmallFireball || e instanceof EntityExpBottle) return 4;
        if (e instanceof EntityWitherSkull || e instanceof EntityFishHook) return 5;
        return 99;
    }

    private static Entity owner(Entity e) {
        if (e instanceof EntityArrow) return ((EntityArrow) e).shootingEntity;
        if (e instanceof EntityFireball) return ((EntityFireball) e).shootingEntity;
        if (e instanceof EntityThrowable) return ((EntityThrowable) e).getThrower();
        return null;
    }

    @SuppressWarnings("unchecked")
    private static void reflect(EntityPlayerMP p, State s) {
        int n = stacks(s, Damage.PROJECTILE);
        if (n == 0) return;
        for (Entity e : (List<Entity>) p.worldObj.getEntitiesWithinAABBExcludingEntity(p, p.boundingBox.expand(6, 4, 6))) {
            if (level(e) > n || e.isDead || REFLECTED.containsKey(e)) continue;
            Entity from = owner(e);
            if (from == p) continue;
            double v2 = e.motionX * e.motionX + e.motionY * e.motionY + e.motionZ * e.motionZ;
            if (v2 < 0.04) continue;
            double cy = (p.boundingBox.minY + p.boundingBox.maxY) / 2 + 0.3;
            double dx = p.posX - e.posX, dy = cy - e.posY, dz = p.posZ - e.posZ;
            // Ticks until the closest approach: only react if it is about to hit.
            double t = (dx * e.motionX + dy * e.motionY + dz * e.motionZ) / v2;
            if (t <= 0 || t > 3) continue;
            double mx = dx - e.motionX * t, my = dy - e.motionY * t, mz = dz - e.motionZ * t;
            if (mx * mx + my * my + mz * mz > 4) continue;

            double speed = Math.sqrt(v2), tx = -e.motionX, ty = -e.motionY, tz = -e.motionZ;
            if (from != null && from.isEntityAlive()) {
                tx = from.posX - e.posX;
                ty = (from.boundingBox.minY + from.boundingBox.maxY) / 2 - e.posY;
                tz = from.posZ - e.posZ;
            }
            double len = Math.max(0.1, Math.sqrt(tx * tx + ty * ty + tz * tz));
            e.motionX = tx / len * speed;
            e.motionY = ty / len * speed;
            e.motionZ = tz / len * speed;
            if (e instanceof EntityArrow) ((EntityArrow) e).shootingEntity = p;
            if (e instanceof EntityFireball) {
                EntityFireball f = (EntityFireball) e;
                f.shootingEntity = p;
                f.accelerationX = tx / len * 0.1;
                f.accelerationY = ty / len * 0.1;
                f.accelerationZ = tz / len * 0.1;
            }
            e.velocityChanged = true;
            REFLECTED.put(e, 1F + 0.15F * Math.max(0, n - 5));
            p.worldObj.playSoundAtEntity(p, "random.anvil_land", 0.5F, 2F);
            MahoragaMod.net.sendToAllAround(Packets.Fx.reflect(p.getEntityId(), e.posX, e.posY, e.posZ),
                    new TargetPoint(p.dimension, p.posX, p.posY, p.posZ, 128));
            Adaptation.apply(p, s, Damage.PROJECTILE, 0, true);
        }
    }

    // Negative potion effects and what they turn into at 8/8.
    private static final int[][] EFFECTS = {
        {Potion.poison.id, Potion.regeneration.id}, {Potion.wither.id, Potion.damageBoost.id},
        {Potion.moveSlowdown.id, Potion.moveSpeed.id}, {Potion.weakness.id, Potion.damageBoost.id},
        {Potion.blindness.id, Potion.nightVision.id}, {Potion.hunger.id, 23 /* saturation */},
        {Potion.digSlowdown.id, Potion.digSpeed.id}, {Potion.confusion.id, -1}};

    /** Durations already shortened, so each application is reduced only once. */
    private static final Map<UUID, Map<Integer, Integer>> SEEN = new HashMap<UUID, Map<Integer, Integer>>();

    private static void transmute(EntityPlayerMP p, State s) {
        int n = stacks(s, Damage.MAGIC);
        Map<Integer, Integer> seen = SEEN.get(p.getUniqueID());
        if (seen == null) SEEN.put(p.getUniqueID(), seen = new HashMap<Integer, Integer>());
        List<PotionEffect> active = new ArrayList<PotionEffect>();
        for (Object o : p.getActivePotionEffects()) active.add((PotionEffect) o);
        for (int[] pair : EFFECTS) {
            PotionEffect found = null;
            for (PotionEffect e : active) if (e.getPotionID() == pair[0]) found = e;
            if (found == null) {
                seen.remove(pair[0]);
                continue;
            }
            Integer last = seen.get(pair[0]);
            seen.put(pair[0], found.getDuration());
            if (n == 0 || (last != null && found.getDuration() <= last)) continue;
            int duration = found.getDuration();
            p.removePotionEffect(pair[0]);
            seen.remove(pair[0]);
            if (n >= MAX && pair[1] >= 0) {
                p.addPotionEffect(new PotionEffect(pair[1], Math.min(600, duration), 0));
            } else {
                int left = duration * Math.max(0, 5 - n) / 5;
                if (left > 0) {
                    p.addPotionEffect(new PotionEffect(pair[0], left, found.getAmplifier()));
                    seen.put(pair[0], left);
                }
            }
            // A cleansed effect still counts, or magic could never progress further.
            Adaptation.apply(p, s, Damage.MAGIC, 0, false);
        }
    }

    public static void tick(EntityPlayerMP p, State s) {
        reflect(p, s);
        transmute(p, s);
        PotionEffect regen = p.getActivePotionEffect(Potion.regeneration);
        if (regen != null && p.ticksExisted % 20 == 0)
            s.hp = Math.min(s.maxHp(), s.hp + 5 * (regen.getAmplifier() + 1));
    }

    /** Voluntary unsummon: progress resets and every special counter loses one use. */
    public static String unsummon(State s) {
        StringBuilder lost = new StringBuilder();
        for (int i = 0; i < s.stacks.length; i++) {
            s.exposures[i] = 0;
            if (s.stacks[i] == 0) continue;
            if (lost.length() > 0) lost.append(", ");
            lost.append(SHORT[i]).append(' ').append(s.stacks[i]).append(" -> ").append(s.stacks[i] - 1).append("/8");
            s.stacks[i]--;
        }
        s.hp = Math.min(s.hp, s.maxHp());
        return lost.toString();
    }
}
