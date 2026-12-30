package me.landchunks;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 누가 어느 팀인지 저장합니다 (teams.yml). 팀이 없는 사람은 침입 판정에서 빠집니다. */
public final class TeamManager {
    private final Map<UUID, Team> teams = new HashMap<>();
    private final File file;

    public TeamManager(File file) {
        this.file = file;
    }

    public Team get(UUID id) {
        return teams.get(id);
    }

    public Team get(Player p) {
        return teams.get(p.getUniqueId());
    }

    /** team 이 null 이면 팀에서 뺍니다 */
    public void set(UUID id, Team team) {
        if (team == null) {
            teams.remove(id);
        } else {
            teams.put(id, team);
        }
        save();
    }

    /** 온라인인 팀원들 */
    public List<Player> onlineMembers(Team team) {
        List<Player> list = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (teams.get(p.getUniqueId()) == team) {
                list.add(p);
            }
        }
        return list;
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yaml.getConfigurationSection("players");
        if (sec == null) {
            return;
        }
        for (String key : sec.getKeys(false)) {
            Team t = Team.parse(sec.getString(key, ""));
            if (t == null) {
                continue;
            }
            try {
                teams.put(UUID.fromString(key), t);
            } catch (IllegalArgumentException ignored) {
                // 잘못된 줄은 무시
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Team> e : teams.entrySet()) {
            yaml.set("players." + e.getKey(), e.getValue().name().toLowerCase());
        }
        try {
            File dir = file.getParentFile();
            if (dir != null) {
                dir.mkdirs();
            }
            yaml.save(file);
        } catch (IOException ex) {
            Bukkit.getLogger().warning("[LandChunks] 팀 저장 실패: " + ex.getMessage());
        }
    }
}
