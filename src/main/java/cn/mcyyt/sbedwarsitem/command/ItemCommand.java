package cn.mcyyt.sbedwarsitem.command;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.Items;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * /sbwitem reload|list|give <player> <id> [amount]
 */
public class ItemCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("sbedwarsitem.admin")) {
            Util.raw(sender instanceof Player ? (Player) sender : null, Config.lang("command.no-permission", "&c你没有权限使用这个指令"));
            if (!(sender instanceof Player)) {
                sender.sendMessage(Util.color(Config.lang("command.no-permission", "&c你没有权限使用这个指令")));
            }
            return true;
        }
        if (args.length == 0) {
            for (String line : Config.langList("command.usage", java.util.Arrays.asList(
                    "&f/sbwitem reload", "&f/sbwitem list", "&f/sbwitem give <玩家> <道具id>"))) {
                sender.sendMessage(Util.color(line));
            }
            return true;
        }
        String sub = args[0].toLowerCase(java.util.Locale.ROOT);
        if (sub.equals("reload")) {
            Config.load();
            Items.init();
            sender.sendMessage(Util.color(Config.prefix + Config.lang("command.reloaded", "&a配置已重新加载")));
            return true;
        }
        if (sub.equals("list")) {
            sender.sendMessage(Util.color(Config.lang("command.list-header", "&b当前可用道具:")));
            for (String id : Items.ids()) {
                sender.sendMessage(Util.color("&f- &b" + id));
            }
            return true;
        }
        if (sub.equals("give")) {
            if (args.length < 3) {
                sender.sendMessage(Util.color("&c用法: /sbwitem give <玩家> <道具id> [数量]"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(Util.color(Config.prefix + Util.replace(
                        Config.lang("command.player-not-found", "&c找不到玩家: {player}"), "{player}", args[1])));
                return true;
            }
            int amount = 1;
            if (args.length >= 4) {
                try {
                    amount = Math.max(1, Integer.parseInt(args[3]));
                } catch (NumberFormatException ignored) {
                    amount = 1;
                }
            }
            if (!Items.give(target, args[2], amount)) {
                sender.sendMessage(Util.color(Config.prefix + Util.replace(
                        Config.lang("command.unknown-item", "&c没有这个道具: {item}"), "{item}", args[2])));
                return true;
            }
            // 由商店 buy-cmds 用控制台调用时不要刷屏(只在你开了 debug 时打印)
            if (sender instanceof Player || Config.debug) {
                sender.sendMessage(Util.color(Config.prefix + Util.replace(
                        Config.lang("command.given", "&a已给予 &f{player} &a道具 &f{item}"),
                        "{player}", target.getName(), "{item}", args[2])));
            }
            return true;
        }
        for (String line : Config.langList("command.usage", java.util.Arrays.asList(
                "&f/sbwitem reload", "&f/sbwitem list", "&f/sbwitem give <玩家> <道具id>"))) {
            sender.sendMessage(Util.color(line));
        }
        return true;
    }
}
