package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.concurrent.CompletableFuture;

/**
 * /landgen        : "land" 월드를 만들고 30x30(900개) 청크를 랜덤 테마로 채웁니다.
 * /landgen tp     : 땅 월드로 이동
 * /landgen info   : 지금 서 있는 청크의 테마 확인
 */
public final class LandPlugin extends JavaPlugin implements CommandExecutor {
    public static final String WORLD = "land";
    /** 청크 -15 ~ 14, 즉 한 변 30청크 (블록으로 480) */
    public static final int HALF = 15;
    public static final int SIZE = HALF * 2;

    private long seed;
    private boolean busy;
    private LandData data;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        seed = getConfig().getLong("seed", 20261229L);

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

        // 이전에 만든 월드가 있으면 서버가 켜진 뒤 다시 불러옵니다
        if (getConfig().getBoolean("created", false)) {
            getServer().getScheduler().runTask(this, this::buildWorld);
        }
    }

    private World buildWorld() {
        WorldCreator creator = new WorldCreator(WORLD);
        creator.generator(new LandGenerator(seed));
        creator.biomeProvider(new LandBiomes(seed));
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
                    sender.sendMessage("청크 (" + cx + ", " + cz + "): " + Theme.pick(seed, cx, cz).label);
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
        World world = Bukkit.getWorld(WORLD);
        if (world == null) {
            world = buildWorld();
        }
        if (world == null) {
            sender.sendMessage("월드를 만들지 못했어요. 서버 콘솔 로그를 확인해 주세요.");
            return;
        }

        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(SIZE * 16);

        busy = true;
        sender.sendMessage("땅 " + (SIZE * SIZE) + "개 생성을 시작해요...");
        genRow(world, -HALF, sender);
    }

    /** 한 줄(30청크)씩 순서대로 생성해서 서버가 멈추지 않게 합니다 */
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
                        busy = false;
                        sender.sendMessage("생성 중 오류가 났어요: " + err.getMessage());
                        return;
                    }
                    int done = cz + HALF + 1;
                    if (done % 5 == 0) {
                        sender.sendMessage("생성 중... " + done + " / " + SIZE + " 줄");
                    }
                    genRow(world, cz + 1, sender);
                }));
    }

    private void finish(World world, CommandSender sender) {
        // 중앙 근처에서 바다/산이 아닌 청크를 찾아 스폰으로 지정
        int sx = 8;
        int sz = 8;
        search:
        for (int r = 0; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    Theme t = Theme.pick(seed, dx, dz);
                    if (t != Theme.OCEAN && t != Theme.MOUNTAIN) {
                        sx = dx * 16 + 8;
                        sz = dz * 16 + 8;
                        break search;
                    }
                }
            }
        }
        world.setSpawnLocation(sx, world.getHighestBlockYAt(sx, sz) + 1, sz);
        world.save();

        getConfig().set("created", true);
        saveConfig();
        busy = false;
        sender.sendMessage("완료! 땅 " + (SIZE * SIZE) + "개가 만들어졌어요. /landgen tp 로 이동해 보세요.");
    }
}
