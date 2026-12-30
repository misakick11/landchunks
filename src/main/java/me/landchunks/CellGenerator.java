package me.landchunks;

import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/** 땅 월드의 청크를 만들 때, 저장해 둔 야생 청크를 그대로 붙여 넣습니다. 그 밖의 구역은 빈 공간입니다. */
public final class CellGenerator extends ChunkGenerator {
    private final CellStore store;

    public CellGenerator(CellStore store) {
        this.store = store;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        CellStore.Cell cell = store.cell(cx, cz);
        if (cell == null) {
            return;
        }
        int minY = info.getMinHeight();
        int h = Math.min(store.height, info.getMaxHeight() - minY);
        short[] blocks = store.blocks(cell);
        BlockData[] palette = store.blockArray();

        for (int y = 0; y < h; y++) {
            int worldY = minY + y;
            int base = y * 256;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int id = blocks[base + z * 16 + x];
                    if (id != 0) {
                        data.setBlock(x, worldY, z, palette[id]);
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return new CellBiomes(store);
    }
}
