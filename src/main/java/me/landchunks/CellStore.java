package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * 야생 월드에서 떼어온 900개 청크("칸")의 블록과 바이옴을 들고 있습니다.
 * 칸 하나는 블록 번호표(팔레트) 번호의 배열을 deflate 로 압축해서 보관하고,
 * cells.dat 파일로 저장해 두었다가 서버를 다시 켜도 같은 땅이 나오게 합니다.
 */
public final class CellStore {
    private static final int MAGIC = 0x4C434B31;
    private static final int SIZE = LandPlugin.SIZE;
    private static final int HALF = LandPlugin.HALF;

    /** 땅 한 칸 = 야생 청크 하나 */
    public static final class Cell {
        public final int srcCx;
        public final int srcCz;
        /** 4x4x(높이/4) 바이옴 번호 */
        public final byte[] biomes;
        private final byte[] packed;

        public Cell(int srcCx, int srcCz, byte[] biomes, byte[] packed) {
            this.srcCx = srcCx;
            this.srcCz = srcCz;
            this.biomes = biomes;
            this.packed = packed;
        }
    }

    public final int minY;
    public final int height;

    private final List<BlockData> blockPalette = new ArrayList<>();
    private final Map<BlockData, Integer> blockIds = new HashMap<>();
    private final List<Biome> biomePalette = new ArrayList<>();
    private final Map<Biome, Integer> biomeIds = new HashMap<>();
    private final Cell[] cells = new Cell[SIZE * SIZE];

    private BlockData[] blockArray;
    private Biome[] biomeArray;

    public CellStore(int minY, int height) {
        this.minY = minY;
        this.height = height;
        // 0번은 항상 공기 / 평원
        blockId(Material.AIR.createBlockData());
        biomeId(Biome.PLAINS);
    }

    // ------------------------------------------------------------ 칸 찾기

    public Cell cell(int cx, int cz) {
        int i = cx + HALF;
        int j = cz + HALF;
        if (i < 0 || j < 0 || i >= SIZE || j >= SIZE) {
            return null;
        }
        return cells[j * SIZE + i];
    }

    public void setCell(int index, Cell cell) {
        cells[index] = cell;
    }

    // ------------------------------------------------------------ 번호표

    public int blockId(BlockData data) {
        Integer id = blockIds.get(data);
        if (id != null) {
            return id;
        }
        int n = blockPalette.size();
        if (n >= Short.MAX_VALUE) {
            throw new IllegalStateException("블록 종류가 너무 많아요");
        }
        blockPalette.add(data);
        blockIds.put(data, n);
        return n;
    }

    public int biomeId(Biome biome) {
        Integer id = biomeIds.get(biome);
        if (id != null) {
            return id;
        }
        int n = biomePalette.size();
        if (n >= 255) {
            throw new IllegalStateException("바이옴 종류가 너무 많아요");
        }
        biomePalette.add(biome);
        biomeIds.put(biome, n);
        return n;
    }

    public int paletteSize() {
        return blockPalette.size();
    }

    /** 가져오기가 끝나면 한 번 불러서 읽기 전용 배열을 만듭니다 */
    public void freeze() {
        blockArray = blockPalette.toArray(new BlockData[0]);
        biomeArray = biomePalette.toArray(new Biome[0]);
    }

    public BlockData[] blockArray() {
        return blockArray;
    }

    public Biome[] biomeArray() {
        return biomeArray;
    }

    public List<Biome> biomeList() {
        return Collections.unmodifiableList(biomePalette);
    }

    /** 칸의 블록 번호들 (index = (y*16 + z)*16 + x, y 는 minY 부터 0) */
    public short[] blocks(Cell cell) {
        return unpack(cell.packed, 256 * height);
    }

    // ------------------------------------------------------------ 압축

    public static byte[] pack(short[] values) {
        ByteBuffer bb = ByteBuffer.allocate(values.length * 2);
        bb.asShortBuffer().put(values);
        Deflater d = new Deflater(Deflater.BEST_SPEED);
        d.setInput(bb.array());
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(values.length / 2 + 64);
        byte[] buf = new byte[8192];
        while (!d.finished()) {
            int n = d.deflate(buf);
            out.write(buf, 0, n);
        }
        d.end();
        return out.toByteArray();
    }

    private static short[] unpack(byte[] packed, int count) {
        byte[] raw = new byte[count * 2];
        Inflater inf = new Inflater();
        try {
            inf.setInput(packed);
            int off = 0;
            while (off < raw.length && !inf.finished()) {
                int n = inf.inflate(raw, off, raw.length - off);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) {
                    break;
                }
                off += n;
            }
        } catch (DataFormatException e) {
            throw new IllegalStateException("땅 자료가 깨졌어요", e);
        } finally {
            inf.end();
        }
        short[] out = new short[count];
        ByteBuffer.wrap(raw).asShortBuffer().get(out);
        return out;
    }

    // ------------------------------------------------------------ 저장/불러오기

    public void save(File file) throws IOException {
        File dir = file.getParentFile();
        if (dir != null) {
            dir.mkdirs();
        }
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
            out.writeInt(MAGIC);
            out.writeInt(minY);
            out.writeInt(height);
            out.writeInt(blockPalette.size());
            for (BlockData bd : blockPalette) {
                out.writeUTF(bd.getAsString());
            }
            out.writeInt(biomePalette.size());
            for (Biome b : biomePalette) {
                out.writeUTF(b.getKey().toString());
            }
            out.writeInt(cells.length);
            for (Cell c : cells) {
                out.writeInt(c.srcCx);
                out.writeInt(c.srcCz);
                out.writeInt(c.biomes.length);
                out.write(c.biomes);
                out.writeInt(c.packed.length);
                out.write(c.packed);
            }
        }
    }

    /** 실패하면 null */
    public static CellStore load(File file, Logger log) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            if (in.readInt() != MAGIC) {
                log.warning("cells.dat 형식이 달라요. 무시합니다.");
                return null;
            }
            int minY = in.readInt();
            int height = in.readInt();
            CellStore s = new CellStore(minY, height);
            s.blockPalette.clear();
            s.blockIds.clear();
            s.biomePalette.clear();
            s.biomeIds.clear();

            int nb = in.readInt();
            for (int i = 0; i < nb; i++) {
                BlockData bd = Bukkit.createBlockData(in.readUTF());
                s.blockIds.put(bd, s.blockPalette.size());
                s.blockPalette.add(bd);
            }
            int nbi = in.readInt();
            for (int i = 0; i < nbi; i++) {
                NamespacedKey key = NamespacedKey.fromString(in.readUTF());
                Biome b = key == null ? null : Registry.BIOME.get(key);
                if (b == null) {
                    b = Biome.PLAINS;
                }
                s.biomeIds.putIfAbsent(b, s.biomePalette.size());
                s.biomePalette.add(b);
            }
            int n = in.readInt();
            if (n != s.cells.length) {
                log.warning("cells.dat 의 칸 수가 달라요. 무시합니다.");
                return null;
            }
            for (int i = 0; i < n; i++) {
                int sx = in.readInt();
                int sz = in.readInt();
                byte[] biomes = new byte[in.readInt()];
                in.readFully(biomes);
                byte[] packed = new byte[in.readInt()];
                in.readFully(packed);
                s.cells[i] = new Cell(sx, sz, biomes, packed);
            }
            s.freeze();
            return s;
        } catch (IOException | RuntimeException e) {
            log.warning("cells.dat 를 읽지 못했어요: " + e);
            return null;
        }
    }
}
