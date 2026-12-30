package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;

/**
 * /landgen        : 야생 월드에서 랜덤 좌표 청크 900개를 떼어와 "land" 월드(30x30칸)를 만듭니다.
 * /landgen tp     : 땅 월드로 이동
 * /landgen info   : 지금 서 있는 칸이 야생 어디에서 왔는지 확인
 */
public final class LandPlugin extends JavaPlugin implements CommandExecutor {
    public static final String WORLD = "land";
    public static final String SOURCE_WORLD = "land_source";
    /** 청크 -15 ~ 14, 즉 한 변 30청크 (블록으로 480) */
    public static final int HALF = 15;
    public static final int SIZE = HALF * 2;

    private long seed;
    private boolean busy;
    private LandData data;
    private CellStore store;
    private File cellFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        seed = getConfig().getLong("seed", 20261229L);
        cellFile = new File(getDataFolder(), "cells.dat");

        getServer().getPluginManager().registerEvents(new IsolationListener(WORLD), this);
        if (getCommand("landgen") != null) {
            getCommand("landgen").setExecutor(this);
        }

        // 땅 주인 데이터와 실시간 땅 지도
        data = new LandData(new File(getDataFolder(), "owners.yml"));
        data.load();
        TeamManager teams = new TeamManager(new File(getDataFolder(), "teams.yml"));
        teams.load();
        IntrusionTracker tracker = new IntrusionTracker(this, data, teams);
        tracker.start();
        LandMap landMap = new LandMap(this, data, teams, tracker);
        getServer().getPluginManager().registerEvents(landMap, this);
        LandCommands landCommands = new LandCommands(data, landMap, teams);
        for (String name : new String[]{"landmap", "landset", "landteam"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(landCommands);
            }
        }

        // 저장해 둔 야생 청크 자료가 있으면 불러오고, 이미 만든 땅이면 서버가 켜진 뒤 월드를 다시 불러옵니다
        if (cellFile.exists()) {
            store = CellStore.load(cellFile, getLogger());
        }
        if (getConfig().getBoolean("created", false)) {
            if (store == null) {
                getLogger().warning("땅이 만들어졌다고 되어 있는데 cells.dat 가 없거나 읽을 수 없어요. 땅 월드를 불러오지 않습니다.");
            } else {
                getServer().getScheduler().runTask(this, this::buildWorld);
            }
        }
    }

    private World buildWorld() {
        if (store == null) {
            return null;
        }
        WorldCreator creator = new WorldCreator(WORLD);
        creator.generator(new CellGenerator(store));
        creator.biomeProvider(new CellBiomes(store));
        creator.generateStructures(false);
        creator.seed(seed);
        return creator.createWorld();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase() : "";

        switch (sub) {
            case "tp" -> {
                World w = Bukkit.getWorld(WORLD);
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("플레이어만 쓸 수 있어요.");
                } else if (w == null) {
                    sender.sendMessage("아직 땅 월드가 없어요. 먼저 /landgen 을 쳐 주세요.");
                } else {
                    p.teleport(w.getSpawnLocation());
                }
            }
            case "info" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("플레이어만 쓸 수 있어요.");
                } else {
                    int cx = p.getLocation().getBlockX() >> 4;
                    int cz = p.getLocation().getBlockZ() >> 4;
                    CellStore.Cell cell = store == null ? null : store.cell(cx, cz);
                    if (cell == null) {
                        sender.sendMessage("이 위치는 땅 범위 밖이거나 아직 만들어지지 않았어요.");
                    } else {
                        String biome = p.getLocation().getBlock().getBiome().getKey().getKey();
                        sender.sendMessage("땅 (" + cx + ", " + cz + ") 은 야생 청크 (" + cell.srcCx + ", " + cell.srcCz
                                + ") 에서 왔어요. 야생 블록 좌표 약 (" + (cell.srcCx * 16) + ", " + (cell.srcCz * 16)
                                + "), 바이옴: " + biome);
                    }
                }
            }
            default -> generate(sender);
        }
        return true;
    }

    private void generate(CommandSender sender) {
        if (busy) {
            sender.sendMessage("이미 생성 중이에요. 잠깐만 기다려 주세요.");
            return;
        }
        if (getConfig().getBoolean("created", false)) {
            sender.sendMessage("땅은 이미 만들어졌어요. 다시 만들려면 서버를 끄고 land, land_source 폴더와 "
                    + "plugins/LandChunks/cells.dat 를 지운 뒤 config.yml 의 created 를 false 로 바꾸세요.");
            return;
        }
        busy = true;

        // 야생 자료가 이미 저장되어 있으면(중간에 꺼졌던 경우) 가져오기는 건너뜁니다
        if (store != null) {
            sender.sendMessage("저장된 야생 청크 자료(cells.dat)가 있어서 가져오기는 건너뛰고 땅 월드만 만들게요.");
            fillWorld(sender);
            return;
        }

        World source = new WorldCreator(SOURCE_WORLD).seed(seed).generateStructures(true).createWorld();
        if (source == null) {
            busy = false;
            sender.sendMessage("야생 월드를 만들지 못했어요. 서버 콘솔 로그를 확인해 주세요.");
            return;
        }
        CellStore fresh = new CellStore(source.getMinHeight(), source.getMaxHeight() - source.getMinHeight());
        int range = getConfig().getInt("source-range-chunks", 2000);

        sender.sendMessage("야생 월드에서 랜덤한 청크 " + (SIZE * SIZE) + "개를 가져와요. "
                + "처음 한 번만 하면 되고, 10~20분 이상 걸릴 수 있어요. 서버가 조금 버벅일 수 있어요.");
        new Capture(this, source, fresh, seed, range, sender,
                () -> afterCapture(source, fresh, sender),
                err -> fail(sender, err)).start();
    }

    private void afterCapture(World source, CellStore fresh, CommandSender sender) {
        fresh.freeze();
        try {
            fresh.save(cellFile);
        } catch (IOException e) {
            fail(sender, e);
            return;
        }
        store = fresh;
        Bukkit.unloadWorld(source, true);
        sender.sendMessage("가져오기 끝! 이제 땅 월드를 만들어요.");
        fillWorld(sender);
    }

    private void fail(CommandSender sender, Throwable err) {
        busy = false;
        getLogger().warning("땅 생성 중 오류: " + err);
        sender.sendMessage("생성 중 오류가 났어요: " + err.getMessage());
    }

    private void fillWorld(CommandSender sender) {
        World world = Bukkit.getWorld(WORLD);
        if (world == null) {
            world = buildWorld();
        }
        if (world == null) {
            busy = false;
            sender.sendMessage("땅 월드를 만들지 못했어요. 서버 콘솔 로그를 확인해 주세요.");
            return;
        }
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(SIZE * 16);
        genRow(world, -HALF, sender);
    }

    /** 한 줄(30청크)씩 순서대로 만들어서 서버가 멈추지 않게 합니다 */
    private void genRow(World world, int cz, CommandSender sender) {
        if (cz >= HALF) {
            finish(world, sender);
            return;
        }
        CompletableFuture<?>[] row = new CompletableFuture<?>[SIZE];
        for (int i = 0; i < SIZE; i++) {
            row[i] = world.getChunkAtAsync(-HALF + i, cz, true);
        }
        CompletableFuture.allOf(row).whenComplete((ok, err) ->
                Bukkit.getScheduler().runTask(this, () -> {
                    if (err != null) {
                        fail(sender, err);
                        return;
                    }
                    int done = cz + HALF + 1;
                    if (done % 10 == 0) {
                        sender.sendMessage("땅 만드는 중... " + done + " / " + SIZE + " 줄");
                    }
                    genRow(world, cz + 1, sender);
                }));
    }

    private void finish(World world, CommandSender sender) {
        // 중앙 근처에서 물/용암 위가 아닌 땅을 찾아 스폰으로 지정
        int sx = 8;
        int sz = 8;
        search:
        for (int r = 0; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int bx = dx * 16 + 8;
                    int bz = dz * 16 + 8;
                    int y = world.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                    Material m = world.getBlockAt(bx, y, bz).getType();
                    if (m != Material.WATER && m != Material.LAVA && m != Material.BEDROCK) {
                        sx = bx;
                        sz = bz;
                        break search;
                    }
                }
            }
        }
        int y = world.getHighestBlockYAt(sx, sz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
        world.setSpawnLocation(sx, y, sz);
        world.save();

        getConfig().set("created", true);
        saveConfig();
        busy = false;
        sender.sendMessage("완료! 땅 " + (SIZE * SIZE) + "개가 만들어졌어요. /landgen tp 로 이동해 보세요.");
    }
}
