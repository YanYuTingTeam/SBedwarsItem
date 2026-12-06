package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 剑气立场(原名弓箭格挡): 使用后一段时间内免疫箭矢伤害.
 *
 * 可配置参数(items.arrow_blocker.options):
 *   duration - 保护多少秒, 默认 10
 */
public class ArrowBlockerItem extends AbstractItem {

    /** 默保护时长(秒). */
    private static final int DEFAULT_DURATION_SECONDS = 10;
    /** 保护到期时间: 玩家 uuid -> 到期毫秒. 用集合 + 过期时间实现, 过期即失效. */
    private static final Map<UUID, Long> PROTECTED_PLAYERS = new HashMap<>();

    private static boolean registered;
    private static boolean cleanerStarted;

    public ArrowBlockerItem() {
        this("arrow_blocker", "rel");
    }

    protected ArrowBlockerItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.PRISMARINE_SHARD;
    }

    @Override
    public boolean use(Player player, Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
            final UUID uuid = player.getUniqueId();
            final int seconds = Math.max(1, Math.min(120,
                    Config.optionInt(id, "duration", DEFAULT_DURATION_SECONDS)));
            final Long expireAt = System.currentTimeMillis() + seconds * 1000L;
            PROTECTED_PLAYERS.put(uuid, expireAt);
            ensureListener();
            ensureCleaner();
            msg(player, "&b已开启" + name() + ", &f" + seconds + " &b秒内免疫箭矢伤害");
            // 到点必须真正结束: 主动移除保护并发一条结束提示, 不依赖清理任务的时序
            Bukkit.getScheduler().runTaskLater(Main.getInstance(), () -> {
                try {
                    Long now = PROTECTED_PLAYERS.get(uuid);
                    // 只有"这次使用登记的那条记录"才撤销; 期间又用了一次就交给新的计时器
                    if (now != null && now.equals(expireAt)) {
                        PROTECTED_PLAYERS.remove(uuid);
                    }
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null && online.isOnline()) {
                        msg(online, "&b" + name() + " &7的箭矢伤害保护时间已结束");
                    }
                } catch (Throwable ignored) {
                    // 结束提示失败不影响功能
                }
            }, seconds * 20L);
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

    private static synchronized void ensureListener() {
        if (registered) {
            return;
        }
        registered = true;
        try {
            Bukkit.getPluginManager().registerEvents(new ListenerImpl(), Main.getInstance());
        } catch (Throwable throwable) {
            Util.log("注册弓箭格挡监听器失败: " + throwable);
        }
    }

    /**
     * 每秒清理一次已过期的记录, 避免集合无限增长.
     */
    private static synchronized void ensureCleaner() {
        if (cleanerStarted) {
            return;
        }
        cleanerStarted = true;
        try {
            Bukkit.getScheduler().runTaskTimer(Main.getInstance(), () -> {
                try {
                    long now = System.currentTimeMillis();
                    Iterator<Map.Entry<UUID, Long>> iterator = PROTECTED_PLAYERS.entrySet().iterator();
                    while (iterator.hasNext()) {
                        Map.Entry<UUID, Long> entry = iterator.next();
                        if (entry.getValue() == null || entry.getValue() <= now) {
                            iterator.remove();
                        }
                    }
                } catch (Throwable ignored) {
                    // 清理任务永远不能把异常抛给服务器
                }
            }, 20L, 20L);
        } catch (Throwable throwable) {
            Util.log("启动弓箭格挡清理任务失败: " + throwable);
        }
    }

    /**
     * 箭矢伤害监听.
     */
    public static class ListenerImpl implements Listener {

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
        public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
            try {
                if (!(event.getEntity() instanceof Player)) {
                    return;
                }
                Player victim = (Player) event.getEntity();
                Long expireAt = PROTECTED_PLAYERS.get(victim.getUniqueId());
                if (expireAt == null) {
                    return;
                }
                long now = System.currentTimeMillis();
                if (expireAt <= now) {
                    // 过期了就把记录清掉, 避免"提示已结束但还能挡箭"
                    PROTECTED_PLAYERS.remove(victim.getUniqueId());
                    return;
                }
                if (!(event.getDamager() instanceof Arrow)) {
                    return;
                }
                if (Config.debug) {
                    Util.debug("剑气立场拦截了 " + victim.getName() + " 受到的箭矢伤害, 剩余 "
                            + ((expireAt - now) / 1000L) + " 秒");
                }
                event.setCancelled(true);
            } catch (Throwable ignored) {
                // 忽略
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
            PROTECTED_PLAYERS.remove(event.getPlayer().getUniqueId());
        }
    }
}
