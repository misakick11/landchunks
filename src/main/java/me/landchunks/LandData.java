package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

/**
 * 30x30 청크 각각의 주인(팀)을 저장합니다. null 이면 주인 없는 땅(흰색).
 * 청크 좌표는 -15 ~ 14 를 그대로 씁니다.
 */
public final class LandData {
    private static final int SIZE = LandPlugin.SIZE;
    private static final int HALF = LandPlugin.HALF;

    private final Team[] owners = new Team[SIZE * SIZE];
    private final File file;
    /** 주인이 바뀔 때마다 올라가는 번호. 지도가 다시 그려야 하는지 판단하는 데 씁니다. */
    private int version = 1;

    public LandData(File file) {
        this.file = file;
    }

    public boolean inGrid(int cx, int cz) {
        int i = cx + HALF;
        int j = cz + HALF;
        return i >= 0 && j >= 0 && i < SIZE && j < SIZE;
    }

    /** 청크 (cx, cz) 의 주인. 주인이 없거나 범위 밖이면 null */
    public Team get(int cx, int cz) {
        if (!inGrid(cx, cz)) {
            return null;
        }
        return owners[(cz + HALF) * SIZE + (cx + HALF)];
    }

    /** 주인을 바꾸고 저장합니다. 범위 밖이면 false */
    public boolean set(int cx, int cz, Team team) {
        if (!inGrid(cx, cz)) {
            return false;
        }
        owners[(cz + HALF) * SIZE + (cx + HALF)] = team;
        version++;
        save();
        return true;
    }

    public int count(Team team) {
        int n = 0;
        for (Team t : owners) {
            if (t == team) {
                n++;
            }
        }
        return n;
    }

    public int version() {
        return version;
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String s = yaml.getString("owners", "");
        for (int k = 0; k < owners.length && k < s.length(); k++) {
            owners[k] = Team.fromCode(s.charAt(k));
        }
        version++;
    }

    public void save() {
        StringBuilder sb = new StringBuilder(owners.length);
        for (Team t : owners) {
            sb.append(t == null ? '.' : t.code);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("owners", sb.toString());
        try {
            File dir = file.getParentFile();
            if (dir != null) {
                dir.mkdirs();
            }
            yaml.save(file);
        } catch (IOException e) {
            Bukkit.getLogger().warning("[LandChunks] 땅 주인 저장 실패: " + e.getMessage());
        }
    }
}
