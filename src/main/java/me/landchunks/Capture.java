package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * 야생 월드(source)의 랜덤 좌표 청크 900개를 골라서 하나씩 생성시킨 뒤,
 * 그 블록과 바이옴을 CellStore 에 복사합니다. 한 줄(30칸)씩 순서대로 처리합니다.
 */
final class Capture {
    private static final int SIZE = LandPlugin.SIZE;

    private final LandPlugin plugin;
    private final World source;
    private final CellStore store;
    private final CommandSender sender;
    private final Runnable onDone;
    private final Consumer<Throwable> onFail;
    private final int[] srcX = new int[SIZE * SIZE];
    private final int[] srcZ = new int[SIZE * SIZE];

    Capture(LandPlugin plugin, World source, CellStore store, long seed, int range,
            CommandSender sender, Runnable onDone, Consumer<Throwable> onFail) {
        this.plugin = plugin;
        this.source = source;
        this.store = store;
        this.sender = sender;
        this.onDone = onDone;
        this.onFail = onFail;

        // 시드로 정한 랜덤 좌표 (같은 시드면 같은 땅). 같은 청크를 두 번 뽑지 않습니다.
        Random r = new Random(seed ^ 0x5DEECE66DL);
        Set<Long> used = new HashSet<>();
        for (int i = 0; i < srcX.length; i++) {
            int x;
            int z;
            do {
                x = r.nextInt(range * 2 + 1) - range;
                z = r.nextInt(range * 2 + 1) - range;
            } while (!used.add(((long) x << 32) ^ (z & 0xffffffffL)));
            srcX[i] = x;
            srcZ[i] = z;
        }
    }

    void start() {
        row(0);
    }

    private void row(int row) {
        if (row >= SIZE) {
            onDone.run();
            return;
        }
        List<CompletableFuture<Chunk>> futures = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            int idx = row * SIZE + i;
            futures.add(source.getChunkAtAsync(srcX[idx], srcZ[idx], true));
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).whenComplete((ok, err) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (err != null) {
                        onFail.accept(err);
                        return;
                    }
                    try {
                        for (int i = 0; i < SIZE; i++) {
                            capture(row * SIZE + i, futures.get(i).join());
                        }
                    } catch (RuntimeException e) {
                        onFail.accept(e);
                        return;
                    }
                    int done = row + 1;
                    if (done % 3 == 0 || done == SIZE) {
                        sender.sendMessage("야생에서 가져오는 중... " + done + " / " + SIZE + " 줄");
                    }
                    row(row + 1);
                }));
    }

    private void capture(int idx, Chunk chunk) {
        ChunkSnapshot snap = chunk.getChunkSnapshot(true, true, false);
        int minY = store.minY;
        int height = store.height;

        // 높이 정보(heightmap)에 기대지 않고 칸 전체를 맨 아래부터 맨 위까지 훑습니다.
        // 공기는 건너뛰고(빈 칸은 0번=공기로 남음) 공기가 아닌 블록만 번호표에 넣어요.
        short[] blocks = new short[256 * height];
        int nonAir = 0;
        int highest = minY;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                for (int y = minY; y < minY + height; y++) {
                    if (snap.getBlockType(x, y, z).isAir()) {
                        continue;
                    }
                    BlockData bd = snap.getBlockData(x, y, z);
                    blocks[((y - minY) * 16 + z) * 16 + x] = (short) store.blockId(bd);
                    nonAir++;
                    if (y > highest) {
                        highest = y;
                    }
                }
            }
        }
        if (idx % 100 == 0) {
            Material center = Material.AIR;
            for (int y = minY + height - 1; y >= minY; y--) {
                Material t = snap.getBlockType(8, y, 8);
                if (!t.isAir()) {
                    center = t;
                    break;
                }
            }
            plugin.getLogger().info("[가져오기] 칸 " + idx + " <- 야생 청크 (" + srcX[idx] + ", " + srcZ[idx]
                    + "): 블록 " + nonAir + "개, 가장 높은 블록 y=" + highest
                    + ", 중앙 맨 위 블록=" + center + ", 번호표 " + store.paletteSize() + "종");
        }

        byte[] biomes = new byte[16 * (height / 4)];
        for (int by = 0; by < height / 4; by++) {
            for (int bz = 0; bz < 4; bz++) {
                for (int bx = 0; bx < 4; bx++) {
                    Biome b = snap.getBiome(bx * 4, minY + by * 4, bz * 4);
                    biomes[(by * 4 + bz) * 4 + bx] = (byte) store.biomeId(b);
                }
            }
        }

        store.setCell(idx, new CellStore.Cell(srcX[idx], srcZ[idx], biomes, CellStore.pack(blocks)));
    }
}
