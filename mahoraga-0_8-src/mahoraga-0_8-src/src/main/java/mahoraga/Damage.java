package mahoraga;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemSword;
import net.minecraft.util.DamageSource;

public enum Damage {
    FIRE, EXPLOSION, PHYSICAL, SWORD, PROJECTILE, MAGIC, FALL, WATER, OTHER;

    public static Damage of(DamageSource s) {
        if (s.isFireDamage()) return FIRE;
        if (s.isExplosion()) return EXPLOSION;
        if (s == DamageSource.fall) return FALL;
        if (s == DamageSource.drown) return WATER;
        if (s.isProjectile()) return PROJECTILE;
        if (s.isMagicDamage() || s == DamageSource.wither) return MAGIC;
        if (s.getEntity() instanceof EntityLivingBase) {
            EntityLivingBase e = (EntityLivingBase) s.getEntity();
            boolean sword = e.getHeldItem() != null && e.getHeldItem().getItem() instanceof ItemSword;
            return sword ? SWORD : PHYSICAL;
        }
        return OTHER;
    }
}
