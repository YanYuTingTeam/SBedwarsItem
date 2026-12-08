package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.item.ItemStackFactory;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ScreamingBedwars 风格的传送粉 / 回城卷轴 (version: screaming):
 * - 必须站在方块上(脚下不是空气)才能激活
 * - 右键激活后物品直接消耗消失
 * - 每秒(20 tick)在玩家位置播放粒子效果并倒计时
 * - 任意坐标移动或受到伤害直接打断传送(物品已销毁, 不退还)
 * - 保持不动则倒计时结束后正常传送回队伍出生点
 */
public class ScreamingWarpPowderItem extends AbstractItem {

    private static final Map<UUID, ScreamingSession> ACTIVE = new ConcurrentHashMap<UUID, ScreamingSession>();

    public ScreamingWarpPowderItem() {
        super("warp_powder", "screaming");
    }

    @Override
    public Material material() {
        return Material.SULPHUR;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
            if (ACTIVE.containsKey(player.getUniqueId())) {
                msg(player, "&c你已经在传送中了!");
                return false;
            }
            if (player.getLocation().getBlock().getRelative(BlockFace.DOWN).getType() == Material.AIR) {
                msg(player, "&c你必须站在方块上才能使用" + name());
                return false;
            }
            Location spawnCheck = teamSpawn(game, player);
            if (spawnCheck == null || spawnCheck.getWorld() == null) {
                msg(player, "&c传送失败: 找不到队伍出生点");
                return false;
            }

            final int teleportTime = Math.max(1, Config.optionInt(id, "teleport-time", 6));
            final boolean showParticles = Config.optionBool(id, "show-particles", true);

            // 右键后物品直接消耗消失
            consumeFromEitherHand(player);

            final ScreamingSession session = new ScreamingSession(player.getUniqueId(), game.getName(), teleportTime);
            ACTIVE.put(player.getUniqueId(), session);

            msg(player, "&a传送已启动, 请原地等待 &f" + teleportTime + " &a秒");

            session.task = repeat(new Runnable() {
                @Override
                public void run() {
                    if (session.cancelled) {
                        return;
                    }
                    if (!valid(player, session.gameName)) {
                        cancelSession(player.getUniqueId(), false);
                        return;
                    }
                    if (session.remainingSeconds <= 0) {
                        completeSession(player, game, session);
                        return;
                    }

                    player.sendTitle(Util.color("&e&l传送"), Util.color("&f" + session.remainingSeconds + " 秒后传送回出生点"), 0, 25, 5);
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_PLING, 0.8F, 1.2F);
                    if (showParticles) {
                        try {
                            player.getWorld().spawnParticle(
                                    Particle.PORTAL,
                                    player.getLocation().add(0.0D, 1.0D, 0.0D),
                                    25, 0.4D, 0.6D, 0.4D, 0.1D);
                        } catch (Throwable ignored) {
                        }
                    }
                    session.remainingSeconds--;
                }
            }, 0L, 20L);

            return true;
        } catch (Throwable throwable) {
            Util.log("道具 " + id() + " (screaming) 使用失败: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    private void consumeFromEitherHand(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand != null && id.equalsIgnoreCase(ItemStackFactory.readId(mainHand))) {
            int next = mainHand.getAmount() - 1;
            if (next <= 0) {
                player.getInventory().setItemInMainHand(null);
            } else {
                mainHand.setAmount(next);
                player.getInventory().setItemInMainHand(mainHand);
            }
            player.updateInventory();
            return;
        }
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand != null && id.equalsIgnoreCase(ItemStackFactory.readId(offHand))) {
            int next = offHand.getAmount() - 1;
            if (next <= 0) {
                player.getInventory().setItemInOffHand(null);
            } else {
                offHand.setAmount(next);
                player.getInventory().setItemInOffHand(offHand);
            }
            player.updateInventory();
            return;
        }
        consume(player);
    }

    private void completeSession(Player player, Game game, ScreamingSession session) {
        if (session.cancelled) {
            return;
        }
        session.cancelled = true;
        ACTIVE.remove(session.playerId);
        if (session.task != null) {
            session.task.cancel();
        }
        Game current = Util.game(player);
        Location destination = current == null ? teamSpawn(game, player) : teamSpawn(current, player);
        if (destination == null || destination.getWorld() == null) {
            Util.msg(player, "&c传送失败: 找不到队伍出生点");
            return;
        }
        player.setFallDistance(0.0F);
        player.teleport(destination);
        player.playSound(destination, Sound.ENTITY_ENDERMEN_TELEPORT, 1.0F, 1.0F);
        Util.msg(player, "&a已传送回队伍出生点");
    }

    public static boolean hasActive(UUID playerId) {
        return playerId != null && ACTIVE.containsKey(playerId);
    }

    public static boolean cancelSession(UUID playerId, boolean showMessage) {
        ScreamingSession session = ACTIVE.remove(playerId);
        if (session == null || session.cancelled) {
            return false;
        }
        session.cancelled = true;
        if (session.task != null) {
            session.task.cancel();
        }
        if (showMessage) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                Util.msg(player, "&c传送已取消");
            }
        }
        return true;
    }

    public static void cancelAll() {
        for (UUID id : ACTIVE.keySet().toArray(new UUID[0])) {
            cancelSession(id, false);
        }
    }

    private static boolean valid(Player player, String gameName) {
        try {
            if (player == null || !player.isOnline() || player.isDead()) {
                return false;
            }
            Game current = Util.game(player);
            return current != null && gameName.equals(current.getName());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final class ScreamingSession {
        final UUID playerId;
        final String gameName;
        int remainingSeconds;
        BukkitTask task;
        boolean cancelled = false;

        ScreamingSession(UUID playerId, String gameName, int remainingSeconds) {
            this.playerId = playerId;
            this.gameName = gameName;
            this.remainingSeconds = remainingSeconds;
        }
    }
}
