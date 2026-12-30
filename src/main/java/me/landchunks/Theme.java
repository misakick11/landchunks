package me.landchunks;

import org.bukkit.block.Biome;

import java.util.Arrays;

/** 청크 하나가 가질 수 있는 테마. weight 가 클수록 자주 나옵니다. */
public enum Theme {
    PLAINS("평원", Biome.PLAINS, 3),
    FOREST("숲", Biome.FOREST, 3),
    OCEAN("바다", Biome.OCEAN, 3),
    DESERT("사막", Biome.DESERT, 2),
    SNOW("설원", Biome.SNOWY_PLAINS, 2),
    MOUNTAIN("산", Biome.WINDSWEPT_HILLS, 2),
    SWAMP("늪", Biome.SWAMP, 2),
    BADLANDS("황무지", Biome.BADLANDS, 1),
    VILLAGE("마을", Biome.PLAINS, 2);

    public final String label;
    public final Biome biome;
    private final int weight;

    Theme(String label, Biome biome, int weight) {
        this.label = label;
        this.biome = biome;
        this.weight = weight;
    }

    private static final int TOTAL = Arrays.stream(values()).mapToInt(t -> t.weight).sum();

    /** 시드와 청크 좌표로 만드는 결정적 해시 */
    public static long mix(long seed, int cx, int cz) {
        long h = seed ^ (cx * 0x9E3779B97F4A7C15L) ^ (cz * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    /** 이 청크의 테마 (항상 같은 좌표면 같은 결과) */
    public static Theme pick(long seed, int cx, int cz) {
        int r = (int) Math.floorMod(mix(seed, cx, cz), (long) TOTAL);
        for (Theme t : values()) {
            r -= t.weight;
            if (r < 0) {
                return t;
            }
        }
        return PLAINS;
    }
}
