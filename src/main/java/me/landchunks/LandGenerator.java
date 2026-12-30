package me.landchunks;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.Random;

/**
 * 청크마다 테마를 정해서 그 테마의 지형으로 채우는 생성기.
 * 높이는 월드 좌표 기준 노이즈라서, 같은 테마가 이웃하면 자연스럽게 이어지고
 * 다른 테마끼리는 청크 경계에서 단차(절벽)가 생깁니다.
 */
public final class LandGenerator extends ChunkGenerator {
    public static final int SEA = 62;
    public static final int VILLAGE_Y = 65;

    private static final Material[] BANDS = {
            Material.TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.YELLOW_TERRACOTTA,
            Material.TERRACOTTA, Material.RED_TERRACOTTA, Material.WHITE_TERRACOTTA,
            Material.BROWN_TERRACOTTA, Material.TERRACOTTA
    };

    private final long seed;
    private final SimplexOctaveGenerator hills;
    private final SimplexOctaveGenerator fine;

    public LandGenerator(long seed) {
        this.seed = seed;
        this.hills = new SimplexOctaveGenerator(seed, 3);
        this.hills.setScale(1.0 / 48.0);
        this.fine = new SimplexOctaveGenerator(seed + 1, 2);
        this.fine.setScale(1.0 / 12.0);
    }

    private static double clamp(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }

    public double fineNoise(int wx, int wz) {
        return clamp(fine.noise(wx, wz, 0.5, 0.5, true));
    }

    /** 이 테마의 (wx, wz) 지점 지표면 높이 */
    public int heightAt(Theme t, int wx, int wz) {
        double n = clamp(hills.noise(wx, wz, 0.5, 0.5, true));
        double f = fineNoise(wx, wz);
        double h = switch (t) {
            case OCEAN -> 46 + n * 7 + f * 2;
            case DESERT -> 67 + n * 2.5 + f * 1.5;
            case SNOW -> 69 + n * 4 + f * 1.5;
            case FOREST -> 67 + n * 3 + f;
            case MOUNTAIN -> 86 + n * 16 + f * 3;
            case SWAMP -> 63.5 + n * 2.5 + f;
            case BADLANDS -> 72 + n * 5 + f * 2;
            case VILLAGE -> VILLAGE_Y;
            case PLAINS -> 65 + n * 1.5 + f * 0.5;
        };
        return (int) Math.round(h);
    }

    private static Material band(int y) {
        return BANDS[Math.floorMod(y / 2, BANDS.length)];
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        Theme t = Theme.pick(seed, cx, cz);
        int minY = info.getMinHeight();
        data.setRegion(0, minY, 0, 16, minY + 1, 16, Material.BEDROCK);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = (cx << 4) + x;
                int wz = (cz << 4) + z;
                int h = heightAt(t, wx, wz);
                double f = fineNoise(wx, wz);
                column(data, t, x, z, minY, h, f);
            }
        }
    }

    private void column(ChunkData d, Theme t, int x, int z, int minY, int h, double f) {
        Material top;
        Material fill;
        Material deep = Material.STONE;

        switch (t) {
            case OCEAN -> {
                Material m = f > 0.35 ? Material.GRAVEL : (f < -0.45 ? Material.CLAY : Material.SAND);
                top = m;
                fill = m;
            }
            case DESERT -> {
                top = Material.SAND;
                fill = Material.SAND;
                deep = Material.SANDSTONE;
            }
            case SNOW -> {
                top = Material.SNOW_BLOCK;
                fill = Material.DIRT;
            }
            case MOUNTAIN -> {
                if (h >= 100) {
                    top = Material.SNOW_BLOCK;
                    fill = Material.STONE;
                } else if (h >= 90) {
                    top = Material.STONE;
                    fill = Material.STONE;
                } else if (f > 0.25) {
                    top = Material.GRAVEL;
                    fill = Material.STONE;
                } else {
                    top = Material.GRASS_BLOCK;
                    fill = Material.DIRT;
                }
            }
            case SWAMP -> {
                if (h <= SEA) {
                    top = Material.MUD;
                    fill = Material.MUD;
                } else {
                    top = Material.GRASS_BLOCK;
                    fill = Material.DIRT;
                }
            }
            case BADLANDS -> {
                top = f > 0.3 ? Material.RED_SAND : band(h);
                fill = band(h - 1);
            }
            default -> {
                top = Material.GRASS_BLOCK;
                fill = Material.DIRT;
            }
        }

        int bottom = minY + 1;
        d.setRegion(x, bottom, z, x + 1, h - 3, z + 1, Material.STONE);
        if (deep != Material.STONE) {
            d.setRegion(x, Math.max(bottom, h - 8), z, x + 1, h - 3, z + 1, deep);
        }
        d.setRegion(x, h - 3, z, x + 1, h, z + 1, fill);
        d.setBlock(x, h, z, top);

        if (t == Theme.BADLANDS) {
            for (int y = Math.max(bottom, h - 14); y < h; y++) {
                d.setBlock(x, y, z, band(y));
            }
        }

        // 바다와 늪의 물웅덩이: 해수면(SEA)까지 물을 채움
        if (h < SEA && (t == Theme.OCEAN || t == Theme.SWAMP)) {
            d.setRegion(x, h + 1, z, x + 1, SEA + 1, z + 1, Material.WATER);
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return new LandBiomes(seed);
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new LandPopulator(this, seed));
    }
}
