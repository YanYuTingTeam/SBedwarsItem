package cn.mcyyt.sbedwarsitem.util;

import cn.mcyyt.sbedwarsitem.Config;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.screamingsandals.bedwars.api.BedwarsAPI;
import org.screamingsandals.bedwars.api.TeamColor;
import org.screamingsandals.bedwars.api.game.Game;
import org.screamingsandals.bedwars.api.Team;
import org.screamingsandals.bedwars.api.RunningTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 通用工具方法.
 */
public final class Util {

    private Util() {
    }

    public static String color(String text) {
        return text == null ? "" : ChatColor.translateAlternateColorCodes('&', text);
    }

    public static List<String> color(List<String> list) {
        List<String> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (String line : list) {
            result.add(color(line));
        }
        return result;
    }

    public static String replace(String text, String... pairs) {
        if (text == null) {
            return "";
        }
        String result = text;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result = result.replace(pairs[i], pairs[i + 1] == null ? "" : pairs[i + 1]);
        }
        return result;
    }

    public static void msg(org.bukkit.command.CommandSender sender, String text) {
        if (sender == null) {
            return;
        }
        sender.sendMessage(color(Config.prefix + text));
    }
    public static void msg(Player player, String text) {
        if (player == null) {
            return;
        }
        player.sendMessage(color(Config.prefix + text));
    }

    public static void raw(Player player, String text) {
        if (player != null) {
            player.sendMessage(color(text));
        }
    }

    public static Material material(String name, Material fallback) {
        if (name == null || name.trim().isEmpty()) {
            return fallback;
        }
        String value = name.trim().toUpperCase(Locale.ROOT);
        try {
            Material material = Material.matchMaterial(value);
            return material == null ? fallback : material;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static ItemStack item(Material material, int amount, int data, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material, Math.max(1, amount), (short) data);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (name != null && !name.isEmpty()) {
                meta.setDisplayName(color(name));
            }
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(color(lore));
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * 玩家所在的游戏 (不在游戏里返回 null).
     */
    public static Game game(Player player) {
        if (player == null) {
            return null;
        }
        try {
            return BedwarsAPI.getInstance().getGameOfPlayer(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Team team(Game game, Player player) {
        if (game == null || player == null) {
            return null;
        }
        try {
            return game.getTeamOfPlayer(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static RunningTeam runningTeam(Game game, Player player) {
        if (game == null || player == null) {
            return null;
        }
        // 其它插件(如 SBedwarsAddon)可以通过 API 注入队伍信息, 优先使用
        String provided = cn.mcyyt.sbedwarsitem.api.SBItemAPI.teamNameOf(player);
        if (provided != null) {
            try {
                for (RunningTeam running : game.getRunningTeams()) {
                    if (running.getName().equalsIgnoreCase(provided)) {
                        return running;
                    }
                }
            } catch (Throwable ignored) {
                // 继续往下走内置判断
            }
        }
        // 1) 官方判断: 这个玩家是否在这支队伍里
        try {
            for (RunningTeam running : game.getRunningTeams()) {
                if (running.isPlayerInTeam(player)) {
                    return running;
                }
            }
        } catch (Throwable ignored) {
            // 继续
        }
        // 2) 队伍成员列表
        try {
            for (RunningTeam running : game.getRunningTeams()) {
                java.util.List<Player> members = running.getConnectedPlayers();
                if (members != null && members.contains(player)) {
                    return running;
                }
            }
        } catch (Throwable ignored) {
            // 继续
        }
        // 3) 配置队伍名匹配
        Team team = team(game, player);
        if (team == null) {
            return null;
        }
        try {
            for (RunningTeam running : game.getRunningTeams()) {
                if (running.getName().equalsIgnoreCase(team.getName())) {
                    return running;
                }
            }
        } catch (Throwable ignored) {
            // ignore
        }
        return null;
    }

    public static ChatColor teamColor(Game game, Player player) {
        Team team = team(game, player);
        TeamColor color = team == null ? null : team.getColor();
        if (color == null) {
            return ChatColor.WHITE;
        }
        switch (color) {
            case RED:
                return ChatColor.RED;
            case BLUE:
                return ChatColor.BLUE;
            case GREEN:
                return ChatColor.DARK_GREEN;
            case YELLOW:
                return ChatColor.YELLOW;
            case ORANGE:
                return ChatColor.GOLD;
            case MAGENTA:
                return ChatColor.DARK_PURPLE;
            case LIGHT_BLUE:
                return ChatColor.AQUA;
            case LIME:
                return ChatColor.GREEN;
            case PINK:
                return ChatColor.LIGHT_PURPLE;
            case GRAY:
                return ChatColor.DARK_GRAY;
            case LIGHT_GRAY:
                return ChatColor.GRAY;
            case CYAN:
                return ChatColor.DARK_AQUA;
            case BROWN:
                return ChatColor.DARK_RED;
            case BLACK:
                return ChatColor.BLACK;
            default:
                return ChatColor.WHITE;
        }
    }

    public static void log(String message) {
        Bukkit.getLogger().info("[SBedwarsItem] " + message);
    }

    /**
     * 玩家所在队伍对应的羊毛/染料颜色, 取不到就用白色.
     */
    public static org.bukkit.DyeColor teamDyeColor(Game game, Player player) {
        Team team = team(game, player);
        TeamColor color = team == null ? null : team.getColor();
        if (color == null) {
            return org.bukkit.DyeColor.WHITE;
        }
        try {
            return org.bukkit.DyeColor.valueOf(color.name());
        } catch (Throwable ignored) {
            return org.bukkit.DyeColor.WHITE;
        }
    }

    public static void debug(String message) {
        if (Config.debug) {
            Bukkit.getLogger().info("[SBedwarsItem][debug] " + message);
        }
    }

    public static Location center(Location location) {
        if (location == null) {
            return null;
        }
        Location result = location.clone();
        result.setX(result.getBlockX() + 0.5);
        result.setZ(result.getBlockZ() + 0.5);
        return result;
    }
}
