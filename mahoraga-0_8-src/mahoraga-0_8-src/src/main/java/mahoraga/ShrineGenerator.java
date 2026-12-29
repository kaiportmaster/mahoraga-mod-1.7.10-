package mahoraga;

import java.util.Arrays;
import java.util.Random;
import cpw.mods.fml.common.IWorldGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

/** The Ten Shadows Shrine: a rare dark temple, 11x11, with the altar in the middle. */
public class ShrineGenerator implements IWorldGenerator {
    public void generate(Random r, int chunkX, int chunkZ, World world, IChunkProvider generator, IChunkProvider provider) {
        if (world.provider.dimensionId != 0 || MahoragaConfig.shrineRarity <= 0 || r.nextInt(MahoragaConfig.shrineRarity) != 0) return;
        // The +8 offset keeps the building inside chunks that already exist.
        int x0 = chunkX * 16 + 8, z0 = chunkZ * 16 + 8;
        String biome = world.getBiomeGenForCoords(x0 + 5, z0 + 5).biomeName;
        if (MahoragaConfig.shrineBiomes.length > 0 && !Arrays.asList(MahoragaConfig.shrineBiomes).contains(biome)) return;

        int low = 255, high = 0;
        for (int x = 0; x < 11; x++)
            for (int z = 0; z < 11; z++) {
                int y = ground(world, x0 + x, z0 + z);
                if (y < 0) return;
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        if (high - low > 3 || high + 8 > 250) return;
        // Anything that is not natural terrain might be somebody's building.
        for (int x = 0; x < 11; x++)
            for (int z = 0; z < 11; z++)
                for (int y = low; y <= high + 7; y++)
                    if (!natural(world.getBlock(x0 + x, y, z0 + z))) return;

        int f = high;
        for (int x = 0; x < 11; x++)
            for (int z = 0; z < 11; z++) {
                boolean edge = x == 0 || x == 10 || z == 0 || z == 10;
                boolean corner = (x == 0 || x == 10) && (z == 0 || z == 10);
                for (int y = low; y < f; y++) set(world, x0 + x, y, z0 + z, Blocks.stonebrick, 0);
                set(world, x0 + x, f, z0 + z, (x + z) % 2 == 0 ? Blocks.obsidian : Blocks.nether_brick, 0);
                for (int y = 1; y <= 5; y++) {
                    Block b = corner ? Blocks.obsidian : edge ? Blocks.stonebrick : Blocks.air;
                    // Weathered walls: mossy and cracked bricks, and a band of red runes.
                    int meta = b == Blocks.stonebrick ? r.nextInt(3) : 0;
                    if (b == Blocks.stonebrick && y == 3 && (x + z) % 3 == 0) {
                        b = Blocks.redstone_block;
                        meta = 0;
                    }
                    if (z == 0 && x >= 4 && x <= 6 && y <= 3) b = Blocks.air;
                    set(world, x0 + x, f + y, z0 + z, b, meta);
                }
                set(world, x0 + x, f + 6, z0 + z, Blocks.obsidian, 0);
            }
        for (int x = 4; x <= 6; x++)
            for (int z = 4; z <= 6; z++) set(world, x0 + x, f + 1, z0 + z, Blocks.obsidian, 0);
        set(world, x0 + 5, f + 2, z0 + 5, MahoragaMod.altar, 0);
        int[][] lights = {{2, 2}, {8, 2}, {2, 8}, {8, 8}};
        for (int[] l : lights) set(world, x0 + l[0], f + 1, z0 + l[1], Blocks.redstone_torch, 5);
    }

    private static void set(World w, int x, int y, int z, Block b, int meta) {
        w.setBlock(x, y, z, b, meta, 2);
    }

    /** Height of the solid ground, or -1 over water and lava. */
    private static int ground(World w, int x, int z) {
        for (int y = w.getHeightValue(x, z); y > 40; y--) {
            Block b = w.getBlock(x, y, z);
            Material m = b.getMaterial();
            if (m.isLiquid()) return -1;
            if (m == Material.grass || m == Material.ground || m == Material.rock || m == Material.sand) return y;
        }
        return -1;
    }

    private static boolean natural(Block b) {
        Material m = b.getMaterial();
        return m == Material.air || m == Material.leaves || m == Material.plants || m == Material.vine || m == Material.snow
                || b == Blocks.grass || b == Blocks.dirt || b == Blocks.stone || b == Blocks.sand || b == Blocks.sandstone
                || b == Blocks.gravel || b == Blocks.clay || b == Blocks.log || b == Blocks.log2 || b == Blocks.mycelium
                || b == Blocks.coal_ore || b == Blocks.iron_ore;
    }
}
