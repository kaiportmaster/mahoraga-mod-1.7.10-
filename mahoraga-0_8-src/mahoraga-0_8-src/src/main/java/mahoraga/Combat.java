package mahoraga;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashMap;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.Vec3;

public class Combat {
    /** Entities already hit by the current execution of a sweeping or charging attack. */
    private static final Map<UUID, Set<Integer>> HITS = new HashMap<UUID, Set<Integer>>();
    private static final Map<UUID, Entity> GRABBED = new HashMap<UUID, Entity>();

    /** Tick of Devastating Charge at which the dash stops. */
    public static final int DASH_END = 36;

    public static void start(EntityPlayerMP p, State s, Attack a) {
        if (s.max && a != Attack.COUNTER && Special.attackCategory(a) == null) return;
        if (s.phase != State.FORM || s.attack >= 0 || s.block || a == Attack.HURT || a == Attack.COUNTER_HIT) return;
        if (s.cooldowns[a.ordinal()] > 0) return;
        Damage need = a == Attack.INFERNAL ? Damage.FIRE : a == Attack.SEISMIC ? Damage.EXPLOSION
                : a == Attack.DEVASTATE ? Damage.FALL : null;
        if (need != null && Special.stacks(s, need) == 0) return;
        boolean swordMove = a == Attack.SLASH_H || a == Attack.SLASH_V || a == Attack.THRUST || a == Attack.COMBO;
        // Each mode has its own attacks. Counter and World Slash work in both.
        if (need == null && swordMove != s.sword && a != Attack.WORLD && a != Attack.COUNTER) return;
        if (a == Attack.THROW && ammo(p) == null) return;
        s.attack = a.ordinal();
        s.attackTicks = 0;
        // World Slash starts its cooldown when the cut is actually released.
        if (a != Attack.WORLD) s.cooldowns[a.ordinal()] = a.cooldown;
        HITS.put(p.getUniqueID(), new HashSet<Integer>());
        GRABBED.remove(p.getUniqueID());
        if (a == Attack.WORLD) p.worldObj.playSoundAtEntity(p, "mob.wither.idle", 1F, 0.5F);
        if (a == Attack.WORLD) p.worldObj.playSoundAtEntity(p, "random.anvil_land", 0.6F, 0.5F);
        Transformation.sync(p, s);
    }

    public static void tick(EntityPlayerMP p, State s) {
        for (int i = 0; i < s.cooldowns.length; i++) if (s.cooldowns[i] > 0) s.cooldowns[i]--;
        if (s.comboTicks > 0 && --s.comboTicks == 0) s.combo = 0;
        if (s.surge > 0) s.surge--;
        fly(p);
        collide(p, s);
        Attack a = s.current();
        if (a == null) return;
        int t = ++s.attackTicks;
        switch (a) {
            case WORLD:
                if (t == a.hit) {
                    s.cooldowns[a.ordinal()] = a.cooldown;
                    WorldSlash.execute(p);
                    Transformation.sync(p, s);
                }
                break;
            case DOUBLE:
                if (t == 6 || t == 15) strike(p, s, a, true);
                break;
            case COMBO:
                if (t == 6 || t == 18 || t == 30) strike(p, s, a, true);
                break;
            case CHARGE:
                if (t >= a.hit && t <= 24) strike(p, s, a, false);
                break;
            case GRAB:
                if (t == a.hit) grab(p);
                if (t == 20) release(p, s, a);
                else if (t > a.hit && t < 20) hold(p, t);
                break;
            case COUNTER:
            case HURT:
            case COUNTER_HIT:
                break;
            case INFERNAL:
                if (t == 8) p.worldObj.playSoundAtEntity(p, "fire.ignite", 2F, 0.5F);
                if (t == 14) p.worldObj.playSoundAtEntity(p, "mob.blaze.breathe", 2F, 0.5F);
                if (t == a.hit) infernal(p, s);
                break;
            case SEISMIC:
                if (t == 6) p.worldObj.playSoundAtEntity(p, "mob.enderdragon.growl", 0.8F, 0.6F);
                // Three waves, each reaching further; every enemy is hit once.
                if (t == a.hit) seismic(p, s, 0);
                if (t == a.hit + 4) seismic(p, s, 1);
                if (t == a.hit + 8) seismic(p, s, 2);
                break;
            case DEVASTATE:
                if (t == 4) p.worldObj.playSoundAtEntity(p, "mob.wither.spawn", 0.4F, 1.6F);
                if (t == a.hit) p.worldObj.playSoundAtEntity(p, "random.explode", 1.5F, 1.4F);
                if (t >= a.hit && t < DASH_END) strike(p, s, a, false);
                if (t == DASH_END) crash(p, s);
                break;
            case THROW:
                if (t == a.hit) launch(p);
                break;
            default:
                if (t == a.hit) strike(p, s, a, true);
        }
        if (t >= a.total) {
            s.attack = -1;
            Transformation.sync(p, s);
        }
    }

    public static boolean valid(EntityPlayer p, Entity e) {
        if (e == p || !e.isEntityAlive()) return false;
        if (!(e instanceof EntityLivingBase || e instanceof EntityDragonPart)) return false;
        if (!MahoragaConfig.friendlyFire) {
            if (e instanceof EntityPlayer) return false;
            if (e instanceof IEntityOwnable && ((IEntityOwnable) e).getOwner() == p) return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static List<Entity> nearby(EntityPlayerMP p, double range) {
        return p.worldObj.getEntitiesWithinAABBExcludingEntity(p, p.boundingBox.expand(range, range, range));
    }

    private static boolean inCone(EntityPlayerMP p, Entity e, float range, int halfAngle) {
        double dx = e.posX - p.posX, dz = e.posZ - p.posZ;
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist - e.width / 2 > range || e.boundingBox.minY > p.posY + 5 || e.boundingBox.maxY < p.posY - 2) return false;
        if (halfAngle >= 180 || dist < 1.2) return true;
        Vec3 look = p.getLookVec();
        double len = Math.sqrt(look.xCoord * look.xCoord + look.zCoord * look.zCoord);
        if (len < 0.001) return true;
        double dot = (dx * look.xCoord + dz * look.zCoord) / (dist * len);
        return dot >= Math.cos(Math.toRadians(halfAngle));
    }

    public static boolean hurt(EntityPlayerMP p, Entity target, float damage) {
        if (target instanceof EntityLivingBase) ((EntityLivingBase) target).hurtResistantTime = 0;
        DamageSource src = new EntityDamageSource("player", p);
        return target.attackEntityFrom(src, boosted(p, damage));
    }

    /** Every physical and sword hit goes through here, so the bonus applies exactly once. */
    private static float boosted(EntityPlayerMP p, float damage) {
        PotionEffect power = p.getActivePotionEffect(Potion.damageBoost);
        State s = Transformation.get(p);
        float surge = s.empowered() ? (float) MahoragaConfig.maxDamageMultiplier : 1F;
        return damage * surge * Special.strength(s) + (power == null ? 0 : 3 * (power.getAmplifier() + 1));
    }

    private static class Flame extends EntityDamageSource {
        Flame(Entity p) {
            super("player", p);
            setFireDamage();
        }
    }

    private static void infernal(EntityPlayerMP p, State s) {
        Attack a = Attack.INFERNAL;
        float extra = a.damage * 0.1F * Special.stacks(s, Damage.FIRE);
        for (Entity e : nearby(p, a.range + 2)) {
            if (!valid(p, e) || !inCone(p, e, a.range, a.halfAngle)) continue;
            hurt(p, e, a.damage);
            // The fire part is not boosted by Evolving Strength and never sets blocks alight.
            if (e instanceof EntityLivingBase) ((EntityLivingBase) e).hurtResistantTime = 0;
            if (extra > 0) e.attackEntityFrom(new Flame(p), extra);
            e.setFire(4);
            double dx = e.posX - p.posX, dz = e.posZ - p.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            e.addVelocity(dx / d * 2.0, 0.7, dz / d * 2.0);
            e.velocityChanged = true;
            particles(p, "flame", e.posX, e.posY + e.height / 2, e.posZ, 60);
            particles(p, "lava", e.posX, e.posY + e.height / 2, e.posZ, 15);
        }
        Vec3 l = p.getLookVec();
        for (int i = 2; i <= 6; i += 2)
            particles(p, "largeexplode", p.posX + l.xCoord * i, p.posY + 1.2, p.posZ + l.zCoord * i, 2);
        p.worldObj.playSoundAtEntity(p, "mob.ghast.fireball", 2F, 0.4F);
        p.worldObj.playSoundAtEntity(p, "random.explode", 2F, 0.7F);
        MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
    }

    /** One of the three rings of Seismic Impact. */
    private static void seismic(EntityPlayerMP p, State s, int wave) {
        Attack a = Attack.SEISMIC;
        Set<Integer> done = HITS.get(p.getUniqueID());
        if (done == null) return;
        double radius = a.range * (1 + 0.1 * Special.stacks(s, Damage.EXPLOSION)) * (wave + 1) / 3;
        for (Entity e : nearby(p, radius + 1)) {
            double dx = e.posX - p.posX, dz = e.posZ - p.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            if (!valid(p, e) || done.contains(e.getEntityId()) || d - e.width / 2 > radius
                    || Math.abs(e.posY - p.boundingBox.minY) > 4) continue;
            done.add(e.getEntityId());
            if (!hurt(p, e, a.damage)) continue;
            e.addVelocity(dx / d * 1.3, 1.0, dz / d * 1.3);
            e.velocityChanged = true;
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12 + wave * 0.13;
            double x = p.posX + Math.cos(angle) * radius, z = p.posZ + Math.sin(angle) * radius;
            particles(p, "explode", x, p.boundingBox.minY + 0.2, z, 3);
        }
        particles(p, "hugeexplosion", p.posX, p.boundingBox.minY + 0.5, p.posZ, 1);
        p.worldObj.playSoundAtEntity(p, "random.explode", 2F, 0.4F + wave * 0.15F);
        MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
    }

    /** Devastating Charge ends in a burst; enemies already rammed are not hit again. */
    private static void crash(EntityPlayerMP p, State s) {
        Attack a = Attack.DEVASTATE;
        Set<Integer> done = HITS.get(p.getUniqueID());
        if (done == null) return;
        for (Entity e : nearby(p, 7)) {
            double dx = e.posX - p.posX, dz = e.posZ - p.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            if (!valid(p, e) || done.contains(e.getEntityId()) || d - e.width / 2 > 5
                    || Math.abs(e.posY - p.boundingBox.minY) > 4) continue;
            done.add(e.getEntityId());
            if (!hurt(p, e, a.damage * (1 + 0.1F * Special.stacks(s, Damage.FALL)))) continue;
            e.addVelocity(dx / d * 1.8, 0.9, dz / d * 1.8);
            e.velocityChanged = true;
        }
        particles(p, "hugeexplosion", p.posX, p.posY + 1, p.posZ, 2);
        particles(p, "largesmoke", p.posX, p.posY + 0.5, p.posZ, 60);
        p.worldObj.playSoundAtEntity(p, "random.explode", 2F, 0.5F);
        p.worldObj.playSoundAtEntity(p, "random.anvil_land", 1.5F, 0.5F);
        MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
    }

    /** A damage source that ignores armour and sword blocking. Immunities still apply. */
    private static class Spatial extends EntityDamageSource {
        Spatial(Entity p) {
            super("player", p);
            setDamageBypassesArmor();
        }
    }

    public static boolean hurtSpatial(EntityPlayerMP p, Entity target, float damage) {
        if (target instanceof EntityLivingBase) ((EntityLivingBase) target).hurtResistantTime = 0;
        return target.attackEntityFrom(new Spatial(p), boosted(p, damage));
    }

    private static final Map<UUID, double[]> LAST_POS = new HashMap<UUID, double[]>();
    private static final Map<UUID, Map<Integer, Long>> BUMPED = new HashMap<UUID, Map<Integer, Long>>();

    /** Running into an enemy hurts it, at most once every 10 ticks per enemy. */
    private static void collide(EntityPlayerMP p, State s) {
        double[] last = LAST_POS.put(p.getUniqueID(), new double[] {p.posX, p.posZ});
        if (last == null || s.gait != 2 || s.block) return;
        double dx = p.posX - last[0], dz = p.posZ - last[1], d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.1 || d > 3) return;
        Map<Integer, Long> hits = BUMPED.get(p.getUniqueID());
        if (hits == null) BUMPED.put(p.getUniqueID(), hits = new HashMap<Integer, Long>());
        long now = p.worldObj.getTotalWorldTime();
        AxisAlignedBB body = p.boundingBox.expand(0.4, 0, 0.4).addCoord(dx, 1.2, dz);
        for (Object o : p.worldObj.getEntitiesWithinAABBExcludingEntity(p, body)) {
            Entity e = (Entity) o;
            if (!valid(p, e) || (e.posX - p.posX + dx) * dx + (e.posZ - p.posZ + dz) * dz <= 0) continue;
            Long at = hits.get(e.getEntityId());
            if (at != null && now >= at && now - at < 10) continue;
            hits.put(e.getEntityId(), now);
            if (!hurt(p, e, (float) MahoragaConfig.runCollisionDamage)) continue;
            e.addVelocity(dx / d * 0.9, 0.3, dz / d * 0.9);
            e.velocityChanged = true;
        }
    }

    /** Horizontal and upward push of each attack. */
    private static double[] knockback(Attack a, int tick) {
        switch (a) {
            case PUNCH: return new double[] {0.4, 0.15};
            case HEAVY: return new double[] {1.8, 0.35};
            case UPPERCUT: return new double[] {0.15, 1.1};
            case DOUBLE: return new double[] {0.35, 0.1};
            case KICK: return new double[] {1.2, 0.3};
            case SWEEP: return new double[] {0.6, 0.45};
            case CHARGE: return new double[] {1.4, 0.4};
            case SLAM: return new double[] {1.2, 0.6};
            case DEVASTATE: return new double[] {2.0, 0.5};
            case SLASH_H: return new double[] {0.5, 0.2};
            case THRUST: return new double[] {0.9, 0.2};
            case COMBO: return tick >= 30 ? new double[] {1.4, 0.4} : new double[] {0.3, 0.1};
            default: return new double[] {0.4, 0.1};
        }
    }

    private static void interrupt(EntityLiving e, Attack a) {
        e.getNavigator().clearPathEntity();
        e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, a == Attack.SWEEP ? 40 : 15, 5));
    }

    private static void strike(EntityPlayerMP p, State s, Attack a, boolean repeatable) {
        Set<Integer> done = HITS.get(p.getUniqueID());
        if (done == null) return;
        if (repeatable) done.clear();
        boolean any = false;
        for (Entity e : nearby(p, a.range + 2)) {
            if (!valid(p, e) || done.contains(e.getEntityId()) || !inCone(p, e, a.range, a.halfAngle)) continue;
            done.add(e.getEntityId());
            float dmg = a.damage * (s.combo >= 6 ? 1.25F : 1F);
            if (a == Attack.DEVASTATE) dmg *= 1 + 0.1F * Special.stacks(s, Damage.FALL);
            if (!hurt(p, e, dmg)) continue;
            any = true;
            double dx = e.posX - p.posX, dz = e.posZ - p.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            double[] k = knockback(a, s.attackTicks);
            e.addVelocity(dx / d * k[0], k[1], dz / d * k[0]);
            if (e instanceof EntityLiving && a != Attack.PUNCH && a != Attack.DOUBLE) interrupt((EntityLiving) e, a);
            e.velocityChanged = true;
        }
        if (any) {
            s.combo = s.combo >= 6 ? 1 : s.combo + 1;
            s.comboTicks = 60;
            p.worldObj.playSoundAtEntity(p, "mob.zombie.metal", 1F, 0.6F);
            Transformation.sync(p, s);
        }
        if (a == Attack.SLAM) {
            p.worldObj.playSoundAtEntity(p, "random.explode", 1F, 0.8F);
            MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
            for (int i = 0; i < 48; i++) {
                double r = i * Math.PI / 24;
                particles(p, "explode", p.posX + Math.cos(r) * 4, p.posY + 0.2, p.posZ + Math.sin(r) * 4, 2);
            }
        }
        if (any && (a == Attack.DEVASTATE || a == Attack.HEAVY || a == Attack.UPPERCUT || a == Attack.SLASH_V)) MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
    }

    private static class Rock {
        double x, y, z, dx, dy, dz;
        int life = 30;
        String particle;
    }

    private static final Map<UUID, Rock> ROCKS = new HashMap<UUID, Rock>();

    /** The solid block at Mahoraga's feet, used as material for the throw. Null if there is none. */
    private static Block ammo(EntityPlayerMP p) {
        int x = MathHelper.floor_double(p.posX), z = MathHelper.floor_double(p.posZ);
        int y = MathHelper.floor_double(p.posY - 0.5);
        Block b = p.worldObj.getBlock(x, y, z);
        return b.getMaterial().isSolid() ? b : null;
    }

    private static void launch(EntityPlayerMP p) {
        Block b = ammo(p);
        if (b == null) return;
        Vec3 l = p.getLookVec();
        Rock r = new Rock();
        r.x = p.posX;
        r.y = p.posY + 2.2;
        r.z = p.posZ;
        r.dx = l.xCoord * 1.4;
        r.dy = l.yCoord * 1.4;
        r.dz = l.zCoord * 1.4;
        // The block is only copied; the world is not damaged.
        int meta = p.worldObj.getBlockMetadata(MathHelper.floor_double(p.posX), MathHelper.floor_double(p.posY - 0.5),
                MathHelper.floor_double(p.posZ));
        r.particle = "blockcrack_" + Block.getIdFromBlock(b) + "_" + meta;
        ROCKS.put(p.getUniqueID(), r);
        p.worldObj.playSoundAtEntity(p, "random.bow", 1F, 0.4F);
    }

    private static void fly(EntityPlayerMP p) {
        Rock r = ROCKS.get(p.getUniqueID());
        if (r == null) return;
        r.x += r.dx;
        r.y += r.dy;
        r.z += r.dz;
        r.dy -= 0.02;
        particles(p, r.particle, r.x, r.y, r.z, 25);
        boolean stop = --r.life <= 0 || p.worldObj.getBlock(MathHelper.floor_double(r.x), MathHelper.floor_double(r.y),
                MathHelper.floor_double(r.z)).getMaterial().isSolid();
        for (Entity e : nearby(p, 48)) {
            if (valid(p, e) && e.boundingBox.expand(1, 1, 1).isVecInside(Vec3.createVectorHelper(r.x, r.y, r.z))) {
                hurt(p, e, Attack.THROW.damage);
                e.addVelocity(r.dx * 0.6, 0.3, r.dz * 0.6);
                e.velocityChanged = true;
                stop = true;
                break;
            }
        }
        if (stop) {
            ROCKS.remove(p.getUniqueID());
            p.worldObj.playSoundEffect(r.x, r.y, r.z, "dig.stone", 2F, 0.6F);
        }
    }

    private static void particles(EntityPlayerMP p, String name, double x, double y, double z, int count) {
        ((WorldServer) p.worldObj).func_147487_a(name, x, y, z, count, 0.3, 0.3, 0.3, 0.02);
    }

    private static void grab(EntityPlayerMP p) {
        for (Entity e : nearby(p, 6)) {
            // Bosses cannot be picked up.
            if (e instanceof EntityLivingBase && valid(p, e) && e.width < 2.5F && inCone(p, e, Attack.GRAB.range, 50)) {
                GRABBED.put(p.getUniqueID(), e);
                e.mountEntity(null);
                e.addVelocity(0, 0.9, 0);
                e.velocityChanged = true;
                return;
            }
        }
    }

    /** Keeps the grabbed target in Mahoraga's hands, so it never vanishes or floats away. */
    private static void hold(EntityPlayerMP p, int t) {
        Entity e = GRABBED.get(p.getUniqueID());
        if (e == null || !e.isEntityAlive()) return;
        // Ticks, distance ahead and height in model units: chest, hip, over the shoulder, throw.
        float[][] path = {{10, 1.7F, 3.3F}, {13, 1.2F, 2.6F}, {16, 0.2F, 5.2F}, {18, -0.5F, 5.3F}, {19, 1.0F, 4.6F}};
        int i = 0;
        while (i < path.length - 2 && t > path[i + 1][0]) i++;
        float k = Math.max(0, Math.min(1, (t - path[i][0]) / (path[i + 1][0] - path[i][0])));
        double scale = MahoragaConfig.modelScale;
        double ahead = (path[i][1] + (path[i + 1][1] - path[i][1]) * k) * scale;
        double up = (path[i][2] + (path[i + 1][2] - path[i][2]) * k) * scale;
        double rad = Math.toRadians(p.rotationYaw);
        double x = p.posX - Math.sin(rad) * ahead, z = p.posZ + Math.cos(rad) * ahead;
        double y = p.boundingBox.minY + up - e.height / 2;
        e.motionX = e.motionY = e.motionZ = 0;
        e.fallDistance = 0;
        if (e instanceof EntityLivingBase) ((EntityLivingBase) e).setPositionAndUpdate(x, y, z);
        else e.setPosition(x, y, z);
        e.velocityChanged = true;
    }

    private static void release(EntityPlayerMP p, State s, Attack a) {
        Entity e = GRABBED.remove(p.getUniqueID());
        if (e == null || !e.isEntityAlive()) return;
        hurt(p, e, a.damage);
        Vec3 l = p.getLookVec();
        e.addVelocity(l.xCoord * 2, 0.5, l.zCoord * 2);
        e.velocityChanged = true;
    }
}
