package me.landchunks;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 청크 테마에 맞춰 바이옴을 지정 (풀/물/하늘 색이 청크마다 달라집니다) */
public final class LandBiomes extends BiomeProvider {
    private final long seed;

    public LandBiomes(long seed) {
        this.seed = seed;
    }

    @Override
    public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
        return Theme.pick(seed, x >> 4, z >> 4).biome;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo worldInfo) {
        Set<Biome> set = new LinkedHashSet<>();
        for (Theme t : Theme.values()) {
            set.add(t.biome);
        }
        return new ArrayList<>(set);
    }
}
