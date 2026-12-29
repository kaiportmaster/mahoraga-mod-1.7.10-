package mahoraga;

import net.minecraftforge.event.entity.living.LivingHurtEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public class ServerEvents {
    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        State s = Transformation.get(p);
        // A released cut finishes even if the form ends.
        WorldSlash.tick(p);
        if (s.phase == State.NONE) return;
        Transformation.tick(p, s);
        if (s.phase == State.FORM) {
            p.fallDistance = Math.min(p.fallDistance, 40);
            Combat.tick(p, s);
            Special.tick(p, s);
            if (p.ticksExisted % 20 == 0) s.hp = Math.min(s.maxHp(), s.hp + MahoragaConfig.regenPerSecond * (s.empowered() ? MahoragaConfig.maxRegenMultiplier : 1));
            if (s.hp < s.maxHp() * 0.25 && p.ticksExisted % 60 == 0)
                p.worldObj.playSoundAtEntity(p, "mob.enderdragon.growl", 0.3F, 0.5F);
        }
        if (p.ticksExisted % 10 == 0 && s.phase != State.NONE) {
            Transformation.sync(p, s);
            s.save(p);
        }
    }

    /** Mahoraga has a separate health pool, so the player's own health is never touched. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void attacked(LivingAttackEvent e) {
        if (!(e.entityLiving instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.entityLiving;
        State s = Transformation.get(p);
        DamageSource src = e.source;
        if (s.phase == State.NONE || src == DamageSource.outOfWorld) return;
        e.setCanceled(true);
        if (s.phase != State.FORM || p.capabilities.disableDamage || e.ammount <= 0) return;
        if (src.getEntity() == p) return;
        // Small falls, such as landing from his own high jump, do no damage.
        if (src == DamageSource.fall && e.ammount <= Math.ceil(1.25 * MahoragaConfig.jumpHeight) - 1) return;
        // EntityPlayer fires this event twice per hit; hurtResistantTime also provides invulnerability frames.
        if (p.hurtResistantTime > 0) return;
        p.hurtResistantTime = 10;

        Attack current = s.current();
        Entity attacker = src.getEntity();
        if (current == Attack.COUNTER && attacker instanceof EntityLivingBase && Combat.valid(p, attacker)
                && p.getDistanceToEntity(attacker) < 6) {
            Combat.hurt(p, attacker, Attack.COUNTER.damage);
            double dx = attacker.posX - p.posX, dz = attacker.posZ - p.posZ, d = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            attacker.addVelocity(dx / d * 1.2, 0.35, dz / d * 1.2);
            attacker.velocityChanged = true;
            s.attack = Attack.COUNTER_HIT.ordinal();
            s.attackTicks = 0;
            p.worldObj.playSoundAtEntity(p, "mob.zombie.metal", 1F, 0.5F);
            MahoragaMod.net.sendTo(Packets.Fx.shake(), p);
            Transformation.sync(p, s);
            return;
        }
        double amount = e.ammount;
        if (src == DamageSource.fall) amount *= 1 - MahoragaConfig.fallResistance;
        Damage type = Damage.of(src);
        amount = Adaptation.apply(p, s, type, amount, attacker != null);
        if (type == Damage.OTHER) amount *= 1 - Math.min(1, 0.15 * Special.stacks(s, Damage.OTHER));
        // Breathing: drowning still counts towards adaptation but does no harm.
        if (type == Damage.WATER && Special.stacks(s, Damage.WATER) > 0) amount = 0;
        if (amount <= 0) {
            Transformation.sync(p, s);
            return;
        }
        if (s.empowered()) amount *= 1 - MahoragaConfig.maxResistance;
        if (s.block) amount *= 1 - MahoragaConfig.blockReduction;
        s.hp = Math.max(0, s.hp - amount);
        p.worldObj.playSoundAtEntity(p, "mob.irongolem.hit", 0.8F, 0.6F);
        if (s.hp <= 0) {
            s.dying = true;
            s.setPhase(State.DESUMMON);
        } else if (amount >= 30 && current == null) {
            s.attack = Attack.HURT.ordinal();
            s.attackTicks = 0;
        }
        Transformation.sync(p, s);
    }

    @SubscribeEvent
    public void reflected(LivingHurtEvent e) {
        e.ammount *= Special.reflectedBonus(e.source.getSourceOfDamage());
    }

    @SubscribeEvent
    public void death(LivingDeathEvent e) {
        if (!(e.entityLiving instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.entityLiving;
        State s = Transformation.get(p);
        s.setPhase(State.NONE);
        s.forget();
        s.save(p);
        Transformation.sync(p, s);
    }

    private boolean transformed(EntityPlayer p) {
        return p instanceof EntityPlayerMP && Transformation.get(p).phase != State.NONE;
    }

    @SubscribeEvent
    public void interact(PlayerInteractEvent e) {
        if (transformed(e.entityPlayer)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void vanillaAttack(AttackEntityEvent e) {
        if (transformed(e.entityPlayer)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void toss(ItemTossEvent e) {
        // Cancelling would delete the item, so give it back.
        if (transformed(e.player) && e.player.inventory.addItemStackToInventory(e.entityItem.getEntityItem())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        reset(e.player);
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        reset(e.player);
    }

    @SubscribeEvent
    public void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.player instanceof EntityPlayerMP)
            Transformation.sync((EntityPlayerMP) e.player, Transformation.get(e.player));
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        Transformation.get(e.player).save(e.player);
        Transformation.STATES.remove(e.player.getUniqueID());
    }

    private void reset(EntityPlayer p) {
        Transformation.STATES.remove(p.getUniqueID());
        if (p instanceof EntityPlayerMP) Transformation.sync((EntityPlayerMP) p, Transformation.get(p));
    }
}
