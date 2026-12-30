package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/** 땅 월드의 청크를 만들 때, 저장해 둔 야생 청크를 그대로 붙여 넣습니다. 그 밖의 구역은 빈 공간입니다. */
public final class CellGenerator extends ChunkGenerator {
    private final CellStore store;
    /** 콘솔에 확인용 기록을 처음 몇 번만 남기기 위한 카운터 */
    private final AtomicInteger logged = new AtomicInteger();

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

        // 서버가 먼저 깔아 둔 지형이 있더라도 남지 않도록 칸 전체를 공기로 비우고 시작합니다
        data.setRegion(0, minY, 0, 16, minY + h, 16, Material.AIR);

        short[] blocks = store.blocks(cell);
        BlockData[] palette = store.blockArray();
        int written = 0;

        for (int y = 0; y < h; y++) {
            int worldY = minY + y;
            int base = y * 256;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int id = blocks[base + z * 16 + x];
                    if (id != 0) {
                        data.setBlock(x, worldY, z, palette[id]);
                        written++;
                    }
                }
            }
        }

        if (logged.getAndIncrement() < 5) {
            Bukkit.getLogger().info("[LandChunks] 칸 (" + cx + ", " + cz + ") 에 야생 청크 (" + cell.srcCx + ", "
                    + cell.srcCz + ") 를 붙였어요. 블록 " + written + "개");
        }
    }

    // 서버가 자체 지형/표면/동굴/장식/구조물을 만들지 못하게 명시적으로 끕니다
    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return new CellBiomes(store);
    }
}
