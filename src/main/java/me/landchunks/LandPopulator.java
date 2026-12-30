package me.landchunks;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/**
 * 나무, 꽃, 선인장, 마을 건물 같은 장식.
 * 모든 장식은 자기 청크 안쪽(가장자리에서 2칸 이상 안쪽)에만 놓아서 이웃 청크로 넘어가지 않습니다.
 */
public final class LandPopulator extends BlockPopulator {
    private static final Material[] FLOWERS = {
            Material.DANDELION, Material.POPPY, Material.CORNFLOWER,
            Material.OXEYE_DAISY, Material.AZURE_BLUET
    };

    private final LandGenerator gen;
    private final long seed;

    public LandPopulator(LandGenerator gen, long seed) {
        this.gen = gen;
        this.seed = seed;
    }

    @Override
    public void populate(WorldInfo info, Random random, int cx, int cz, LimitedRegion region) {
        Theme t = Theme.pick(seed, cx, cz);
        Random r = new Random(Theme.mix(seed, cx, cz) ^ 0x2545F4914F6CDD1DL);
        int bx = cx << 4;
        int bz = cz << 4;

        switch (t) {
            case FOREST -> {
                trees(region, r, bx, bz, t, 10, false);
                grass(region, r, bx, bz, t, 25, false);
            }
            case PLAINS -> {
                trees(region, r, bx, bz, t, 1, false);
                grass(region, r, bx, bz, t, 40, true);
            }
            case SNOW -> trees(region, r, bx, bz, t, 7, true);
            case DESERT -> desert(region, r, bx, bz, t);
            case SWAMP -> swamp(region, r, bx, bz, t);
            case VILLAGE -> village(region, bx, bz);
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- 나무

    private void trees(LimitedRegion region, Random r, int bx, int bz, Theme t, int attempts, boolean conifer) {
        for (int i = 0; i < attempts; i++) {
            int x = bx + 4 + r.nextInt(8);
            int z = bz + 4 + r.nextInt(8);
            int y = gen.heightAt(t, x, z) + 1;
            if (y <= LandGenerator.SEA + 1) {
                continue;
            }
            if (conifer) {
                spruce(region, r, x, y, z);
            } else if (t == Theme.FOREST && r.nextInt(3) == 0) {
                blobTree(region, r, x, y, z, Material.BIRCH_LOG, Material.BIRCH_LEAVES);
            } else {
                blobTree(region, r, x, y, z, Material.OAK_LOG, Material.OAK_LEAVES);
            }
        }
    }

    private void leaf(LimitedRegion region, int x, int y, int z, Material leaves) {
        if (region.getType(x, y, z).isAir()) {
            Leaves data = (Leaves) leaves.createBlockData();
            data.setPersistent(true);
            region.setBlockData(x, y, z, data);
        }
    }

    private void blobTree(LimitedRegion region, Random r, int x, int y, int z, Material log, Material leaves) {
        int h = 4 + r.nextInt(2);
        for (int dy = h - 3; dy <= h; dy++) {
            int rad = dy >= h - 1 ? 1 : 2;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (rad == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2 && r.nextBoolean()) {
                        continue;
                    }
                    if (dx == 0 && dz == 0 && dy < h) {
                        continue;
                    }
                    leaf(region, x + dx, y + dy, z + dz, leaves);
                }
            }
        }
        for (int dy = 0; dy < h; dy++) {
            region.setType(x, y + dy, z, log);
        }
    }

    private void spruce(LimitedRegion region, Random r, int x, int y, int z) {
        int h = 6 + r.nextInt(3);
        for (int i = 0; i <= h; i++) {
            int dy = h - i;
            if (dy < 2) {
                break;
            }
            int rad = Math.min(2, (i + 1) / 2);
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (rad > 0 && Math.abs(dx) == rad && Math.abs(dz) == rad) {
                        continue;
                    }
                    if (dx == 0 && dz == 0 && dy < h) {
                        continue;
                    }
                    leaf(region, x + dx, y + dy, z + dz, Material.SPRUCE_LEAVES);
                }
            }
        }
        for (int dy = 0; dy < h; dy++) {
            region.setType(x, y + dy, z, Material.SPRUCE_LOG);
        }
    }

    // ---------------------------------------------------------------- 풀/꽃

    private void grass(LimitedRegion region, Random r, int bx, int bz, Theme t, int n, boolean flowers) {
        for (int i = 0; i < n; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = gen.heightAt(t, x, z) + 1;
            if (!region.getType(x, y, z).isAir()) {
                continue;
            }
            Material m = (flowers && r.nextInt(4) == 0)
                    ? FLOWERS[r.nextInt(FLOWERS.length)]
                    : Material.SHORT_GRASS;
            region.setType(x, y, z, m);
        }
    }

    // ---------------------------------------------------------------- 사막

    private void desert(LimitedRegion region, Random r, int bx, int bz, Theme t) {
        for (int i = 0; i < 4; i++) {
            int x = bx + 2 + r.nextInt(12);
            int z = bz + 2 + r.nextInt(12);
            int y = gen.heightAt(t, x, z) + 1;
            boolean clear = region.getType(x, y, z).isAir()
                    && region.getType(x + 1, y, z).isAir()
                    && region.getType(x - 1, y, z).isAir()
                    && region.getType(x, y, z + 1).isAir()
                    && region.getType(x, y, z - 1).isAir();
            if (!clear) {
                continue;
            }
            int h = 1 + r.nextInt(3);
            for (int dy = 0; dy < h; dy++) {
                region.setType(x, y + dy, z, Material.CACTUS);
            }
        }
        for (int i = 0; i < 5; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = gen.heightAt(t, x, z) + 1;
            if (region.getType(x, y, z).isAir()) {
                region.setType(x, y, z, Material.DEAD_BUSH);
            }
        }
    }

    // ---------------------------------------------------------------- 늪

    private void swamp(LimitedRegion region, Random r, int bx, int bz, Theme t) {
        trees(region, r, bx, bz, t, 4, false);
        for (int i = 0; i < 14; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            if (region.getType(x, LandGenerator.SEA, z) == Material.WATER
                    && region.getType(x, LandGenerator.SEA + 1, z).isAir()) {
                region.setType(x, LandGenerator.SEA + 1, z, Material.LILY_PAD);
            }
        }
    }

    // ---------------------------------------------------------------- 마을

    private void village(LimitedRegion r, int bx, int bz) {
        int y = LandGenerator.VILLAGE_Y;

        // 우물 (청크 중앙)
        int wx = bx + 7;
        int wz = bz + 7;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                r.setType(wx + dx, y, wz + dz, Material.COBBLESTONE);
                r.setType(wx + dx, y + 3, wz + dz, Material.COBBLESTONE_SLAB);
            }
        }
        r.setType(wx, y, wz, Material.WATER);
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                r.setType(wx + dx, y + 1, wz + dz, Material.OAK_FENCE);
                r.setType(wx + dx, y + 2, wz + dz, Material.OAK_FENCE);
            }
        }

        // 집 두 채
        house(r, bx + 1, bz + 1, y, BlockFace.SOUTH);
        house(r, bx + 10, bz + 10, y, BlockFace.NORTH);
    }

    /** 5x5 작은 집. doorFace 가 SOUTH 면 +z 쪽 벽, NORTH 면 -z 쪽 벽에 문이 달립니다. */
    private void house(LimitedRegion r, int x0, int z0, int y, BlockFace doorFace) {
        for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                boolean edge = dx == 0 || dx == 4 || dz == 0 || dz == 4;
                boolean corner = (dx == 0 || dx == 4) && (dz == 0 || dz == 4);
                r.setType(x0 + dx, y, z0 + dz, Material.OAK_PLANKS);
                for (int dy = 1; dy <= 3; dy++) {
                    Material m = Material.AIR;
                    if (corner) {
                        m = Material.OAK_LOG;
                    } else if (edge) {
                        m = Material.OAK_PLANKS;
                    }
                    r.setType(x0 + dx, y + dy, z0 + dz, m);
                }
                r.setType(x0 + dx, y + 4, z0 + dz, Material.OAK_PLANKS);
            }
        }

        // 창문
        r.setType(x0, y + 2, z0 + 2, Material.GLASS_PANE);
        r.setType(x0 + 4, y + 2, z0 + 2, Material.GLASS_PANE);

        // 문
        int dz = doorFace == BlockFace.SOUTH ? z0 + 4 : z0;
        Door bottom = (Door) Material.OAK_DOOR.createBlockData();
        bottom.setFacing(doorFace);
        bottom.setHalf(Bisected.Half.BOTTOM);
        r.setBlockData(x0 + 2, y + 1, dz, bottom);
        Door topHalf = (Door) bottom.clone();
        topHalf.setHalf(Bisected.Half.TOP);
        r.setBlockData(x0 + 2, y + 2, dz, topHalf);

        // 내부 소품
        r.setType(x0 + 1, y + 1, z0 + 1, Material.CRAFTING_TABLE);
        r.setType(x0 + 1, y + 2, z0 + 1, Material.LANTERN);
    }
}
