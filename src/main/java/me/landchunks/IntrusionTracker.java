package me.landchunks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 남의 땅에 들어온 사람을 0.5초마다 확인해서
 * 1) 땅 주인 팀에게 채팅으로 알리고
 * 2) 그 땅에 있는 동안 느려지는 디버프를 걸고
 * 3) 지도 렌더러가 침입자 위치를 그릴 수 있게 "누가 누구 땅에 있는지"를 들고 있습니다.
 */
public final class IntrusionTracker implements Runnable {
    private static final long PERIOD_TICKS = 10L;

    private final LandPlugin plugin;
    private final LandData data;
    private final TeamManager teams;

    /** 지금 남의 땅에 있는 사람 -> 그 땅의 주인 팀 */
    private final Map<UUID, Team> intruders = new HashMap<>();
    /** 사람별 마지막 알림 시각 (칸을 왔다 갔다 해도 채팅이 도배되지 않게) */
    private final Map<UUID, Long> lastAlert = new HashMap<>();

    public IntrusionTracker(LandPlugin plugin, LandData data, TeamManager teams) {
        this.plugin = plugin;
        this.data = data;
        this.teams = teams;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this, PERIOD_TICKS, PERIOD_TICKS);
    }

    /** viewer 팀의 땅에 지금 들어와 있는 침입자들 (지도에 표시할 사람) */
    public Map<UUID, Team> intruders() {
        return intruders;
    }

    @Override
    public void run() {
        int slowLevel = plugin.getConfig().getInt("intrusion.slow-level", 0);
        long cooldownMs = plugin.getConfig().getLong("intrusion.alert-cooldown-seconds", 10L) * 1000L;
        long now = System.currentTimeMillis();

        // 나갔거나 월드를 떠난 사람 정리
        Iterator<UUID> it = intruders.keySet().iterator();
        while (it.hasNext()) {
            Player p = Bukkit.getPlayer(it.next());
            if (p == null || !p.isOnline() || !p.getWorld().getName().equals(LandPlugin.WORLD)) {
                it.remove();
            }
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getWorld().getName().equals(LandPlugin.WORLD)) {
                continue;
            }
            Team mine = teams.get(p);
            if (mine == null) {
                continue;
            }
            Location loc = p.getLocation();
            Team owner = data.get(loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
            boolean intruding = owner != null && owner != mine;

            if (!intruding) {
                intruders.remove(p.getUniqueId());
                continue;
            }

            // 디버프: 짧게 계속 갱신해서, 땅을 벗어나면 곧 풀립니다
            if (slowLevel >= 0) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, slowLevel, true, false, true));
            }

            Team before = intruders.put(p.getUniqueId(), owner);
            if (before != owner) {
                Long last = lastAlert.get(p.getUniqueId());
                if (last == null || now - last >= cooldownMs) {
                    lastAlert.put(p.getUniqueId(), now);
                    alert(p, mine, owner, loc);
                }
            }
        }
    }

    private void alert(Player intruder, Team intruderTeam, Team owner, Location loc) {
        int cx = loc.getBlockX() >> 4;
        int cz = loc.getBlockZ() >> 4;
        Component msg = Component.text("[침입] ", NamedTextColor.RED)
                .append(Component.text(intruderTeam.label + "팀 " + intruder.getName(), intruderTeam.chatColor))
                .append(Component.text("님이 우리 땅 (" + cx + ", " + cz + ") 에 들어왔어요! 지도에서 위치를 확인하세요.",
                        NamedTextColor.WHITE));
        for (Player member : teams.onlineMembers(owner)) {
            member.sendMessage(msg);
            member.playSound(member.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
        }
        intruder.sendActionBar(Component.text(owner.label + "팀 땅이에요. 몸이 무거워져요!", owner.chatColor));
    }
}
