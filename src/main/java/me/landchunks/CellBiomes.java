package me.landchunks;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.List;

/** 가져온 야생 청크의 바이옴을 그대로 쓰므로, 풀/물/하늘 색도 원래 야생과 같습니다. */
public final class CellBiomes extends BiomeProvider {
    private final CellStore store;

    public CellBiomes(CellStore store) {
        this.store = store;
    }

    @Override
    public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
        CellStore.Cell cell = store.cell(x >> 4, z >> 4);
        if (cell == null) {
            return Biome.PLAINS;
        }
        int by = Math.max(0, Math.min(store.height / 4 - 1, (y - store.minY) >> 2));
        int idx = (by * 4 + ((z & 15) >> 2)) * 4 + ((x & 15) >> 2);
        return store.biomeArray()[cell.biomes[idx] & 0xFF];
    }

    @Override
    public List<Biome> getBiomes(WorldInfo worldInfo) {
        return store.biomeList();
    }
}
