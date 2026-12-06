package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.List;

/**
 * 追踪器: 10 秒内每 10 tick 把罗盘指向最近的敌方玩家, 并在聊天栏显示名字与距离.
 */
public class TrackerItem extends AbstractItem {

    /** 持续时间(毫秒). */
    private static final long DURATION_MILLIS = 10_000L;
    /** 每 10 tick 刷新一次. */
    private static final long PERIOD_TICKS = 10L;

    public TrackerItem() {
        this("tracker", "rel");
    }

    protected TrackerItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.COMPASS;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
            List<Player> enemies = enemies(game, player);
            if (enemies.isEmpty()) {
                msg(player, "&c附近没有可以追踪的敌方玩家");
                return false;
            }

            final long expireAt = System.currentTimeMillis() + DURATION_MILLIS;
            final BukkitTask[] holder = new BukkitTask[1];
            holder[0] = Bukkit.getScheduler().runTaskTimer(Main.getInstance(), () -> {
                try {
                    if (holder[0] == null) {
                        return;
                    }
                    if (System.currentTimeMillis() >= expireAt || !player.isOnline() || player.isDead()) {
                        holder[0].cancel();
                        return;
                    }
                    Player target = nearest(game, player);
                    if (target == null) {
                        return;
                    }
                    player.setCompassTarget(target.getLocation());
                    Location from = player.getLocation();
                    Location to = target.getLocation();
                    double distance = from.getWorld() != null && from.getWorld().equals(to.getWorld())
                            ? from.distance(to) : -1.0D;
                    msg(player, "&b追踪: &f" + target.getName()
                            + " &7距离 &f" + (distance < 0.0D ? "?" : String.valueOf(Math.round(distance))) + " 格");
                } catch (Throwable throwable) {
                    if (holder[0] != null) {
                        holder[0].cancel();
                    }
                    Util.log("追踪器任务出错: " + throwable);
                }
            }, 1L, PERIOD_TICKS);

            msg(player, "&a追踪器已启动, &f10 &a秒内持续锁定最近的敌人");
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("道具 " + id() + " 使用失败: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    /**
     * 最近的敌方玩家.
     */
    private static Player nearest(Game game, Player player) {
        Player result = null;
        double best = Double.MAX_VALUE;
        Location from = player.getLocation();
        for (Player enemy : game.getConnectedPlayers()) {
            if (enemy == null || enemy.equals(player) || !enemy.isOnline()) {
                continue;
            }
            try {
                if (game.isSpectator(enemy)) {
                    continue;
                }
            } catch (Throwable ignored) {
                // 忽略
            }
            Location to = enemy.getLocation();
            if (from.getWorld() == null || to.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
                continue;
            }
            double distance = from.distanceSquared(to);
            if (distance < best) {
                best = distance;
                result = enemy;
            }
        }
        return result;
    }
}
