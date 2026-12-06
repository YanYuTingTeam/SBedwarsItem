package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.screamingsandals.bedwars.api.game.Game;
import org.screamingsandals.bedwars.api.Team;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * golem: 在玩家位置召唤一只友方铁傀儡, 60 秒后消失, 同队玩家打不到它.
 */
public class GolemItem extends AbstractItem {

    private static final long GOLEM_LIFE = 1200L;

    private static final Map<UUID, String> GOLEM_TEAM = new HashMap<>();
    private static boolean registered;

    public GolemItem() {
        this("golem", "screaming");
    }

    protected GolemItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.IRON_BLOCK;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            registerListener();

            IronGolem golem = player.getWorld().spawn(player.getLocation(), IronGolem.class);
            if (golem == null) {
                return false;
            }
            golem.setPlayerCreated(true);
            golem.setCustomName("§b队友傀儡");
            golem.setCustomNameVisible(true);

            String teamName = null;
            try {
                Team team = game.getTeamOfPlayer(player);
                if (team != null) {
                    teamName = team.getName();
                }
            } catch (Throwable ignored) {
                // ignore
            }
            if (teamName != null) {
                GOLEM_TEAM.put(golem.getUniqueId(), teamName);
            }

            try {
                Player target = nearestEnemy(game, player, golem);
                if (target != null) {
                    golem.setTarget(target);
                }
            } catch (Throwable ignored) {
                // 找不到目标就算了
            }

            final UUID golemId = golem.getUniqueId();
            later(() -> {
                try {
                    GOLEM_TEAM.remove(golemId);
                    if (golem.isValid()) {
                        golem.remove();
                    }
                } catch (Throwable ignored) {
                    // ignore
                }
            }, GOLEM_LIFE);

            msg(player, "&a铁傀儡已出动, 持续 60 秒");
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("golem 使用时出错: " + throwable);
            return false;
        }
    }

    private Player nearestEnemy(Game game, Player player, IronGolem golem) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player enemy : enemies(game, player)) {
            double distance = enemy.getLocation().distanceSquared(golem.getLocation());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = enemy;
            }
        }
        return best;
    }

    private static void registerListener() {
        if (registered) {
            return;
        }
        registered = true;
        try {
            Bukkit.getPluginManager().registerEvents(new ListenerImpl(), Main.getInstance());
        } catch (Throwable throwable) {
            registered = false;
            Util.log("golem 监听器注册失败: " + throwable);
        }
    }

    /**
     * 同队玩家不能伤害自己队伍的傀儡.
     */
    public static class ListenerImpl implements Listener {

        @EventHandler(ignoreCancelled = true)
        public void onDamage(EntityDamageByEntityEvent event) {
            try {
                if (!(event.getEntity() instanceof IronGolem)) {
                    return;
                }
                String teamName = GOLEM_TEAM.get(event.getEntity().getUniqueId());
                if (teamName == null || !(event.getDamager() instanceof Player)) {
                    return;
                }
                Player damager = (Player) event.getDamager();
                Game game = Util.game(damager);
                if (game == null) {
                    return;
                }
                Team team = game.getTeamOfPlayer(damager);
                if (team != null && teamName.equalsIgnoreCase(team.getName())) {
                    event.setCancelled(true);
                }
            } catch (Throwable ignored) {
                // ignore
            }
        }

        @EventHandler
        public void onDeath(EntityDeathEvent event) {
            try {
                if (event.getEntity() instanceof IronGolem) {
                    GOLEM_TEAM.remove(event.getEntity().getUniqueId());
                }
            } catch (Throwable ignored) {
                // ignore
            }
        }
    }
}
