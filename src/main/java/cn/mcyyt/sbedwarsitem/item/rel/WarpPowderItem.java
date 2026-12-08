package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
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
 * BedwarsRel 风格的传送粉 / 回城卷轴 (version: rel):
 * - 必须站在方块上(脚下不是空气)才能激活
 * - 右键激活后物品直接消耗消失
 * - 在玩家当前位置与队伍出生点同时生成由下往上 15 层粒子圆环(默认 FIREWORKS_SPARK)
 * - 移动或受到伤害直接打断传送(物品已销毁, 不退还)
 * - 保持不动则倒计时结束后正常传送回队伍出生点
 */
public class WarpPowderItem extends AbstractItem {

    private static final Map<UUID, RelSession> ACTIVE = new ConcurrentHashMap<UUID, RelSession>();

    public WarpPowderItem() {
        this("warp_powder", "rel");
    }

    protected WarpPowderItem(String id, String mode) {
        super(id, mode);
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

            final int fullTime = Math.max(1, Config.optionInt(id, "teleport-time", 6));
            final boolean showParticles = Config.optionBool(id, "show-particles", true);
            final Particle particle = resolveParticle(Config.optionString(id, "particle", "FIREWORKS_SPARK"));
            final boolean useXpBar = shouldUseXpBar(game);

            // 右键后物品直接消耗消失(支持主手/副手)
            consumeFromEitherHand(player);

            final RelSession session = new RelSession(
                    player.getUniqueId(), game.getName(), fullTime, useXpBar, player.getLevel());
            ACTIVE.put(player.getUniqueId(), session);

            msg(player, "&a正在传送, 请保持不动 &f" + fullTime + " &a秒");

            // BedwarsRel 15 层上升粒子圆环周期计算
            final int circles = 15;
            final double height = 2.0D;
            final long periodTicks = Math.max(1L, (long) Math.ceil((height / circles) * ((fullTime * 20.0D) / circles)));
            final double perStepSeconds = periodTicks / 20.0D;

            session.task = repeat(new Runnable() {
                private int step = 0;

                @Override
                public void run() {
                    if (session.cancelled) {
                        return;
                    }
                    if (!valid(player, session.gameName)) {
                        cancelSession(player.getUniqueId(), false);
                        return;
                    }

                    session.remainingTime -= perStepSeconds;
                    Game current = Util.game(player);
                    Location destination = current == null ? teamSpawn(game, player) : teamSpawn(current, player);
                    if (destination == null || destination.getWorld() == null) {
                        cancelSession(player.getUniqueId(), true);
                        return;
                    }

                    if (session.remainingTime <= 0.0D) {
                        completeSession(player, destination, session);
                        return;
                    }

                    int displaySec = Math.max(1, (int) Math.ceil(session.remainingTime));
                    if (session.useXpBar) {
                        player.setLevel(displaySec);
                    }
                    if (displaySec != session.lastAnnouncedSecond) {
                        session.lastAnnouncedSecond = displaySec;
                        player.sendTitle(Util.color("&e&l传送中"), Util.color("&f" + displaySec + " 秒后回到出生点"), 0, 25, 5);
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_PLING, 0.8F, 1.0F);
                    }

                    if (showParticles) {
                        double y = (1.5D / circles) * (step % (circles + 1));
                        spawnCircle(player.getLocation(), y, particle);
                        spawnCircle(destination, y, particle);
                    }
                    step++;
                }
            }, 0L, periodTicks);

            return true;
        } catch (Throwable throwable) {
            Util.log("道具 " + id() + " (rel) 使用失败: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    private void consumeFromEitherHand(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand != null && id.equalsIgnoreCase(cn.mcyyt.sbedwarsitem.item.ItemStackFactory.readId(mainHand))) {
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
        if (offHand != null && id.equalsIgnoreCase(cn.mcyyt.sbedwarsitem.item.ItemStackFactory.readId(offHand))) {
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

    private static void completeSession(Player player, Location destination, RelSession session) {
        if (session.cancelled) {
            return;
        }
        session.cancelled = true;
        ACTIVE.remove(session.playerId);
        if (session.task != null) {
            session.task.cancel();
        }
        if (session.useXpBar) {
            player.setLevel(session.previousLevel);
        }
        player.setFallDistance(0.0F);
        player.teleport(destination);
        player.playSound(destination, Sound.ENTITY_ENDERMEN_TELEPORT, 1.0F, 1.0F);
        Util.msg(player, "&a已传送回队伍出生点");
    }

    public static boolean hasActive(UUID playerId) {
        return playerId != null && ACTIVE.containsKey(playerId);
    }

    /**
     * 取消玩家的传送(物品已在激活时消耗销毁, 不退还).
     */
    public static boolean cancelSession(UUID playerId, boolean showMessage) {
        RelSession session = ACTIVE.remove(playerId);
        if (session == null || session.cancelled) {
            return false;
        }
        session.cancelled = true;
        if (session.task != null) {
            session.task.cancel();
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            if (session.useXpBar) {
                player.setLevel(session.previousLevel);
            }
            if (showMessage && player.isOnline()) {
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

    private static void spawnCircle(Location center, double yOffset, Particle particle) {
        if (center == null || center.getWorld() == null || particle == null) {
            return;
        }
        int circleElements = 20;
        double radius = 1.0D;
        for (int i = 0; i < circleElements; i++) {
            double alpha = (360.0D / circleElements) * i;
            double x = radius * Math.sin(Math.toRadians(alpha));
            double z = radius * Math.cos(Math.toRadians(alpha));
            try {
                center.getWorld().spawnParticle(
                        particle,
                        center.getX() + x,
                        center.getY() + yOffset,
                        center.getZ() + z,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            } catch (Throwable ignored) {
                return;
            }
        }
    }

    private static Particle resolveParticle(String name) {
        if (name == null || name.trim().isEmpty()) {
            return Particle.FIREWORKS_SPARK;
        }
        String normalized = name.trim().toUpperCase(java.util.Locale.ROOT);
        if ("FIREWORKSSPARK".equals(normalized)) {
            return Particle.FIREWORKS_SPARK;
        }
        try {
            return Particle.valueOf(normalized);
        } catch (Throwable ignored) {
            return Particle.FIREWORKS_SPARK;
        }
    }

    private boolean shouldUseXpBar(Game game) {
        String raw = Config.optionString(id, "use-xp-bar", "auto");
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        return Bukkit.getPluginManager().getPlugin("SBedwarsXP") == null;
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

    private static final class RelSession {
        final UUID playerId;
        final String gameName;
        final boolean useXpBar;
        final int previousLevel;
        double remainingTime;
        int lastAnnouncedSecond = -1;
        BukkitTask task;
        boolean cancelled = false;

        RelSession(UUID playerId, String gameName, int fullTime, boolean useXpBar, int previousLevel) {
            this.playerId = playerId;
            this.gameName = gameName;
            this.remainingTime = fullTime;
            this.useXpBar = useXpBar;
            this.previousLevel = previousLevel;
        }
    }
}
