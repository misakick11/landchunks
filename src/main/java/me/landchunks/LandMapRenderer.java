package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 맵(128x128 픽셀) 위에 30x30 청크를 한 칸 4픽셀로 그립니다.
 * 위쪽이 북쪽(-z), 오른쪽이 동쪽(+x). 주인 없는 땅은 흰색, 팀 땅은 팀 색.
 * 땅 주인이 바뀌면 다음 갱신 때 바로 다시 그리고, 내 위치는 화살표로 표시됩니다.
 */
public final class LandMapRenderer extends MapRenderer {
    private static final int CELL = 4;
    private static final int OFFSET = 4;
    private static final int GRID_PX = CELL * LandPlugin.SIZE;

    private static final byte BACKGROUND = MapPalette.matchColor(new Color(70, 70, 70));
    private static final byte EMPTY = MapPalette.matchColor(new Color(255, 255, 255));
    private static final byte[] TEAM_COLORS = new byte[Team.values().length];

    static {
        for (Team t : Team.values()) {
            TEAM_COLORS[t.ordinal()] = MapPalette.matchColor(t.color);
        }
    }

    private final LandData data;
    private final TeamManager teams;
    private final IntrusionTracker tracker;
    /** 플레이어마다 마지막으로 그린 데이터 버전 (플레이어마다 캔버스가 따로라서 필요) */
    private final Map<UUID, Integer> drawn = new HashMap<>();

    public LandMapRenderer(LandData data, TeamManager teams, IntrusionTracker tracker) {
        super(true);
        this.data = data;
        this.teams = teams;
        this.tracker = tracker;
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        int version = data.version();
        Integer last = drawn.get(player.getUniqueId());
        if (last == null || last != version) {
            drawGrid(canvas);
            drawn.put(player.getUniqueId(), version);
        }
        MapCursorCollection cursors = cursorFor(player);
        addIntruders(cursors, player);
        canvas.setCursors(cursors);
    }

    /** 보는 사람의 팀 땅에 들어와 있는 침입자를 빨간 표시로 그립니다 (같은 팀 사람에게만 보임) */
    private void addIntruders(MapCursorCollection cursors, Player viewer) {
        Team viewerTeam = teams.get(viewer);
        if (viewerTeam == null) {
            return;
        }
        for (Map.Entry<UUID, Team> e : tracker.intruders().entrySet()) {
            if (e.getValue() != viewerTeam) {
                continue;
            }
            Player intruder = Bukkit.getPlayer(e.getKey());
            if (intruder == null) {
                continue;
            }
            MapCursor c = cursorAt(intruder.getLocation(), (byte) 8, MapCursor.Type.RED_MARKER);
            if (c != null) {
                cursors.addCursor(c);
            }
        }
    }

    /** 월드 좌표를 지도 위 커서로 바꿉니다. 땅 범위 밖이면 null */
    private MapCursor cursorAt(Location loc, byte dir, MapCursor.Type type) {
        double half = LandPlugin.HALF * 16.0;
        double fx = (loc.getX() + half) / (half * 2);
        double fz = (loc.getZ() + half) / (half * 2);
        if (fx < 0 || fx > 1 || fz < 0 || fz > 1) {
            return null;
        }
        int px = OFFSET + (int) (fx * GRID_PX);
        int py = OFFSET + (int) (fz * GRID_PX);
        int cx = Math.max(-128, Math.min(127, px * 2 - 128));
        int cy = Math.max(-128, Math.min(127, py * 2 - 128));
        return new MapCursor((byte) cx, (byte) cy, dir, type, true);
    }

    private void drawGrid(MapCanvas canvas) {
        for (int x = 0; x < 128; x++) {
            for (int y = 0; y < 128; y++) {
                canvas.setPixel(x, y, BACKGROUND);
            }
        }
        for (int i = 0; i < LandPlugin.SIZE; i++) {
            for (int j = 0; j < LandPlugin.SIZE; j++) {
                Team owner = data.get(i - LandPlugin.HALF, j - LandPlugin.HALF);
                byte color = owner == null ? EMPTY : TEAM_COLORS[owner.ordinal()];
                int px = OFFSET + i * CELL;
                int py = OFFSET + j * CELL;
                // 4칸 중 3칸만 칠하고 1칸은 배경색으로 남겨서 청크 경계선을 만듭니다
                for (int dx = 0; dx < CELL - 1; dx++) {
                    for (int dy = 0; dy < CELL - 1; dy++) {
                        canvas.setPixel(px + dx, py + dy, color);
                    }
                }
            }
        }
    }

    private MapCursorCollection cursorFor(Player player) {
        MapCursorCollection cursors = new MapCursorCollection();
        World w = player.getWorld();
        if (!w.getName().equals(LandPlugin.WORLD)) {
            return cursors;
        }
        float yaw = player.getLocation().getYaw();
        double d = yaw < 0 ? yaw - 8 : yaw + 8;
        byte dir = (byte) (((int) (d * 16.0 / 360.0)) & 15);

        MapCursor me = cursorAt(player.getLocation(), dir, MapCursor.Type.PLAYER);
        if (me != null) {
            cursors.addCursor(me);
        }
        return cursors;
    }
}
