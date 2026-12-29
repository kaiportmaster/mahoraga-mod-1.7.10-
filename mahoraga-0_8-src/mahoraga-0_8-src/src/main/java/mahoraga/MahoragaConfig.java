package mahoraga;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraftforge.common.config.Configuration;

public class MahoragaConfig {
    public static double maxHp = 900, regenPerSecond = 2, blockReduction = 0.7, fallResistance = 0.8;
        /** 1 in this many overworld chunks tries to place a shrine; empty biome list means any biome. */
    public static int shrineRarity = 500;
    public static String[] shrineBiomes = new String[0];
    /** HUD: 0 compact, 1 detailed, 2 hidden. Corner: 0 bottom left, 1 bottom right, 2 top right. */
    public static int hudMode, hudCorner;
    private static File source;
    public static double runSpeed = 2.0, fastWalkSpeed = 1.5, jumpHeight = 2.75, runCollisionDamage = 2.5;
    public static double maxDamageMultiplier = 1.35, maxResistance = 0.3, maxRegenMultiplier = 2.5, maxSpeedMultiplier = 1.2,
            songVolume = 0.6, wheelVolume = 1.0, worldSlashWidth = 2.5;
    public static boolean impactFrames = true;
    public static float modelScale = 0.6F, cameraDistance = 8F;
    public static boolean friendlyFire = false, destroyBlocks = false;
    public static Set<String> breakable = new HashSet<String>();

    public static void load(File file) {
        Configuration c = new Configuration(file);
        c.load();
        maxHp = c.get("health", "maxHp", maxHp).getDouble(maxHp);
        regenPerSecond = c.get("health", "regenPerSecond", regenPerSecond).getDouble(regenPerSecond);
        blockReduction = c.get("combat", "blockReduction", blockReduction).getDouble(blockReduction);
        fallResistance = c.get("combat", "fallResistance", fallResistance).getDouble(fallResistance);
        maxDamageMultiplier = c.get("maximumAdaptation", "damageMultiplier", maxDamageMultiplier).getDouble(maxDamageMultiplier);
        maxResistance = c.get("maximumAdaptation", "damageReduction", maxResistance).getDouble(maxResistance);
        maxRegenMultiplier = c.get("maximumAdaptation", "regenMultiplier", maxRegenMultiplier).getDouble(maxRegenMultiplier);
        maxSpeedMultiplier = c.get("maximumAdaptation", "speedMultiplier", maxSpeedMultiplier).getDouble(maxSpeedMultiplier);
        songVolume = c.get("sound", "songVolume", songVolume).getDouble(songVolume);
        wheelVolume = c.get("sound", "wheelVolume", wheelVolume).getDouble(wheelVolume);
        worldSlashWidth = c.get("combat", "worldSlashHalfWidth", worldSlashWidth).getDouble(worldSlashWidth);
        impactFrames = c.get("visual", "worldSlashImpactFrames", impactFrames).getBoolean(impactFrames);
        friendlyFire = c.get("combat", "friendlyFire", friendlyFire).getBoolean(friendlyFire);
        shrineRarity = c.get("world", "shrineRarity", shrineRarity).getInt();
        shrineBiomes = c.get("world", "shrineBiomes", shrineBiomes).getStringList();
        hudMode = c.get("visual", "hudMode", 0).getInt();
        hudCorner = c.get("visual", "hudCorner", 0).getInt();
        source = file;
        modelScale = (float) c.get("visual", "modelScale", modelScale).getDouble(modelScale);
        cameraDistance = (float) c.get("visual", "cameraDistance", cameraDistance).getDouble(cameraDistance);
        destroyBlocks = c.get("world", "worldSlashDestroysBlocks", destroyBlocks).getBoolean(destroyBlocks);
        breakable = new HashSet<String>(Arrays.asList(c.get("world", "breakableBlocks",
                new String[] {"minecraft:leaves", "minecraft:tallgrass"}).getStringList()));
        for (Attack a : Attack.values()) {
            if (a == Attack.HURT || a == Attack.COUNTER_HIT) continue;
            a.damage = (float) c.get("damage", a.name(), a.damage).getDouble(a.damage);
            a.cooldown = c.get("cooldownTicks", a.name(), a.cooldown).getInt();
        }
        runSpeed = c.get("movement", "runSpeedMultiplier", runSpeed).getDouble(runSpeed);
        fastWalkSpeed = c.get("movement", "fastWalkSpeedMultiplier", fastWalkSpeed).getDouble(fastWalkSpeed);
        jumpHeight = c.get("movement", "jumpHeightMultiplier", jumpHeight).getDouble(jumpHeight);
        runCollisionDamage = c.get("damage", "RUN_COLLISION", runCollisionDamage).getDouble(runCollisionDamage);
        c.save();
    }

    public static void saveHud() {
        Configuration c = new Configuration(source);
        c.load();
        c.get("visual", "hudMode", 0).set(hudMode);
        c.get("visual", "hudCorner", 0).set(hudCorner);
        c.save();
    }
}
