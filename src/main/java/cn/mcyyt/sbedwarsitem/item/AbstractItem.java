package cn.mcyyt.sbedwarsitem.item;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.Team;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.ArrayList;
import java.util.List;

/**
 * 道具实现的公共部分.
 */
public abstract class AbstractItem implements SpecialItem {

    protected final String id;
    protected final String mode;

    protected AbstractItem(String id, String mode) {
        this.id = id;
        this.mode = mode;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String mode() {
        return mode;
    }

    @Override
    public String name() {
        return Config.name(id);
    }

    @Override
    public List<String> lore() {
        return Config.lore(id);
    }

    @Override
    public int data() {
        return 0;
    }

    /* ------------------------------------------------------------------ */
    /* 辅助方法                                                            */
    /* ------------------------------------------------------------------ */

    protected void msg(Player player, String text) {
        // config.yml 的 messages.use: false 可以关掉所有道具提示
        if (!Config.messageEnabled("use")) {
            return;
        }
        Util.msg(player, text);
    }

    protected void raw(Player player, String text) {
        Util.raw(player, text);
    }

    /**
     * "已生成 / 已放出" 这类道具效果提示, 由 messages.generate 总开关控制(默认关闭).
     */
    protected void genMsg(Player player, String text) {
        if (!Config.generateMessageEnabled()) {
            return;
        }
        Util.msg(player, text);
    }

    protected void debug(String text) {
        Util.debug(text);
    }

    /**
     * 下一个 tick 执行.
     */
    protected void later(Runnable runnable) {
        later(runnable, 1L);
    }

    protected void later(Runnable runnable, long delay) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, runnable, Math.max(0L, delay));
    }

    protected BukkitTask repeat(Runnable runnable, long delay, long period) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return null;
        }
        return Bukkit.getScheduler().runTaskTimer(plugin, runnable, Math.max(0L, delay), Math.max(1L, period));
    }

    /**
     * 在空位上放置一个方块. 位置已有方块时返回 false.
     */
    protected boolean place(Block block, Material material) {
        return place(block, material, (byte) 0);
    }

    /**
     * 在空位上放置一个带 data 值的方块(羊毛/染色玻璃之类).
     */
    @SuppressWarnings("deprecation")
    protected boolean place(Block block, Material material, byte data) {
        if (block == null || material == null) {
            return false;
        }
        Material type = block.getType();
        if (type != Material.AIR && type != Material.WATER && type != Material.STATIONARY_WATER) {
            return false;
        }
        if (data != 0) {
            block.setTypeIdAndData(material.getId(), data, false);
        } else {
            block.setType(material);
        }
        return true;
    }

    /**
     * 指定 tick 后把方块清掉(仅当它还是我们放的那种材质时).
     */
    protected void clearLater(final Block block, final Material material, long ticks) {
        if (block == null) {
            return;
        }
        later(new Runnable() {
            @Override
            public void run() {
                if (material == null || block.getType() == material) {
                    block.setType(Material.AIR);
                }
            }
        }, ticks);
    }

    /**
     * 同队玩家(不含自己).
     */
    protected List<Player> teammates(Game game, Player player) {
        List<Player> result = new ArrayList<>();
        if (game == null || player == null) {
            return result;
        }
        RunningTeam own = Util.runningTeam(game, player);
        for (Player online : game.getConnectedPlayers()) {
            if (online == null || online.equals(player) || !online.isOnline()) {
                continue;
            }
            RunningTeam other = Util.runningTeam(game, online);
            if (own != null && other != null && own.getName().equalsIgnoreCase(other.getName())) {
                result.add(online);
            }
        }
        return result;
    }

    /**
     * 敌方玩家(还活着的).
     */
    protected List<Player> enemies(Game game, Player player) {
        List<Player> result = new ArrayList<>();
        if (game == null || player == null) {
            return result;
        }
        RunningTeam own = Util.runningTeam(game, player);
        // 有些服务端队伍识别不出来, 打开 ignore-team 就"除了自己以外都当敌人"
        final boolean ignoreTeam = Config.optionBool(id, "ignore-team", false);
        for (Player online : game.getConnectedPlayers()) {
            if (online == null || online.equals(player) || !online.isOnline() || online.isDead()) {
                continue;
            }
            if (online.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
                continue;
            }
            try {
                if (game.isSpectator(online)) {
                    continue;
                }
            } catch (Throwable ignored) {
            }
            if (ignoreTeam) {
                result.add(online);
                continue;
            }
            RunningTeam other = Util.runningTeam(game, online);
            // 队伍识别不出来时不排除(宁可当成敌人, 也不能让 TNT 羊站着不动)
            if (own != null && other != null && own.getName().equalsIgnoreCase(other.getName())) {
                continue;
            }
            result.add(online);
        }
        return result;
    }

    /**
     * 队伍出生点.
     */
    protected Location teamSpawn(Game game, Player player) {
        if (game == null || player == null) {
            return null;
        }
        RunningTeam running = Util.runningTeam(game, player);
        if (running != null) {
            Location spawn = running.getTeamSpawn();
            if (spawn != null) {
                return spawn;
            }
        }
        Team team = Util.team(game, player);
        if (team != null) {
            return team.getTeamSpawn();
        }
        return null;
    }

    /**
     * 玩家是否就在自己队伍的出生点附近.
     */
    protected boolean inOwnBase(Game game, Player player) {
        Location spawn = teamSpawn(game, player);
        if (spawn == null || player.getWorld() != spawn.getWorld()) {
            return false;
        }
        return player.getLocation().distanceSquared(spawn) <= 64.0D;
    }

    /**
     * 消耗一个当前手上的道具(右键成功时由各实现自行调用).
     */
    protected void consume(Player player) {
        if (player == null) {
            return;
        }
        ItemStack hand = player.getItemInHand();
        if (hand == null) {
            return;
        }
        String handId = ItemStackFactory.readId(hand);
        if (handId == null || !handId.equalsIgnoreCase(id)) {
            return;
        }
        int amount = hand.getAmount();
        if (amount <= 1) {
            player.setItemInHand(null);
        } else {
            hand.setAmount(amount - 1);
            player.setItemInHand(hand);
        }
        player.updateInventory();
    }
}
