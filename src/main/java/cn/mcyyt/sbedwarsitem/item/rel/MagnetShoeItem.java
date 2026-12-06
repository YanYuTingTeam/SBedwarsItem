package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * 磁铁鞋: 15 秒内每 5 tick 把半径 8 格内的掉落物吸向玩家.
 */
public class MagnetShoeItem extends AbstractItem {

    /** 持续时间(毫秒). */
    private static final long DURATION_MILLIS = 15_000L;
    /** 吸引半径. */
    private static final double RADIUS = 8.0D;
    /** 每 5 tick 吸引一次. */
    private static final long PERIOD_TICKS = 5L;

    public MagnetShoeItem() {
        this("magnet_shoe", "rel");
    }

    protected MagnetShoeItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.LEATHER_BOOTS;
    }

    @Override
    public boolean use(final Player player, Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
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
                    pull(player);
                } catch (Throwable throwable) {
                    if (holder[0] != null) {
                        holder[0].cancel();
                    }
                    Util.log("磁铁鞋任务出错: " + throwable);
                }
            }, 1L, PERIOD_TICKS);

            msg(player, "&a已穿上磁铁鞋, &f15 &a秒内自动吸引附近掉落物");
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
     * 把附近掉落物拉向玩家.
     */
    private static void pull(Player player) {
        Location target = player.getLocation();
        for (Entity entity : player.getNearbyEntities(RADIUS, RADIUS, RADIUS)) {
            if (!(entity instanceof Item) || entity.isDead()) {
                continue;
            }
            Item item = (Item) entity;
            Location itemLocation = item.getLocation();
            if (itemLocation.getWorld() == null || !itemLocation.getWorld().equals(target.getWorld())) {
                continue;
            }
            if (itemLocation.distanceSquared(target) <= 2.25D) {
                // 已经很近了, 直接允许拾取
                if (item.getPickupDelay() > 0) {
                    item.setPickupDelay(0);
                }
                continue;
            }
            Vector direction = target.clone().add(0.0D, 0.8D, 0.0D).toVector()
                    .subtract(itemLocation.toVector());
            if (direction.lengthSquared() <= 0.0D) {
                continue;
            }
            item.setVelocity(direction.normalize().multiply(0.45D));
        }
    }
}
