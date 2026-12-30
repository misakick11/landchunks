package me.landchunks;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /landmap : 땅 지도 받기 (들고 있으면 실시간으로 바뀝니다)
 * /landset <red|yellow|blue|green|none> : 지금 서 있는 청크의 주인을 바꿈 (점령 규칙을 정하기 전 테스트용)
 */
public final class LandCommands implements CommandExecutor {
    private final LandData data;
    private final LandMap map;
    private final TeamManager teams;

    public LandCommands(LandData data, LandMap map, TeamManager teams) {
        this.data = data;
        this.map = map;
        this.teams = teams;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("landteam")) {
            landTeam(sender, args);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("플레이어만 쓸 수 있어요.");
            return true;
        }

        switch (command.getName().toLowerCase()) {
            case "landmap" -> {
                player.getInventory().addItem(map.createItem());
                player.sendMessage("땅 지도를 줬어요. 손에 들고 있으면 실시간으로 바뀌어요.");
            }
            case "landset" -> landSet(player, args);
            default -> {
            }
        }
        return true;
    }

    /** /landteam <닉네임> <red|yellow|blue|green|none> 으로 팀 배정, /landteam list 로 확인 */
    private void landTeam(CommandSender sender, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("list")) {
            for (Team t : Team.values()) {
                StringBuilder sb = new StringBuilder(t.label + "팀:");
                for (Player p : teams.onlineMembers(t)) {
                    sb.append(' ').append(p.getName());
                }
                sender.sendMessage(sb.toString());
            }
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("사용법: /landteam <닉네임> <red|yellow|blue|green|none>  (목록: /landteam list)");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(args[0] + " 님은 지금 접속해 있지 않아요.");
            return;
        }
        boolean clear = args[1].equalsIgnoreCase("none") || args[1].equals("없음");
        Team team = clear ? null : Team.parse(args[1]);
        if (!clear && team == null) {
            sender.sendMessage("팀 이름을 모르겠어요. red / yellow / blue / green / none 중에서 골라 주세요.");
            return;
        }
        teams.set(target.getUniqueId(), team);
        sender.sendMessage(target.getName() + " 님을 " + (team == null ? "팀 없음" : team.label + "팀") + "으로 바꿨어요.");
    }

    private void landSet(Player player, String[] args) {
        if (args.length < 1) {
            player.sendMessage("사용법: /landset <red|yellow|blue|green|none>");
            return;
        }
        boolean clear = args[0].equalsIgnoreCase("none") || args[0].equals("없음");
        Team team = clear ? null : Team.parse(args[0]);
        if (!clear && team == null) {
            player.sendMessage("팀 이름을 모르겠어요. red / yellow / blue / green / none 중에서 골라 주세요.");
            return;
        }

        int cx = player.getLocation().getBlockX() >> 4;
        int cz = player.getLocation().getBlockZ() >> 4;
        if (!data.set(cx, cz, team)) {
            player.sendMessage("이 위치는 땅 범위(30x30 청크) 밖이에요.");
            return;
        }

        Component who = team == null
                ? Component.text("주인 없음")
                : Component.text(team.label + "팀", team.chatColor);
        player.sendMessage(Component.text("청크 (" + cx + ", " + cz + ") 를 ").append(who).append(Component.text("으로 바꿨어요.")));

        StringBuilder sb = new StringBuilder("현재 땅 수:");
        for (Team t : Team.values()) {
            sb.append(' ').append(t.label).append(' ').append(data.count(t));
        }
        player.sendMessage(sb.toString());
    }
}
