package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.PlacedBlocks;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 陷阱(rel 版): 在脚下放一个绊线陷阱, 敌人踩到就受伤 + 缓慢 + 失明.
 * 和"床旁边的隐形陷阱"不同, 这个是真的放在地上的方块, 谁都能看见.
 *
 * 可配置参数(items.trap.options):
 *   duration      - 陷阱存在多少秒, 默认 60
 *   radius        - 触发半径(格), 默认 2.0
 *   damage        - 触发伤害, 默认 6.0
 *   slow-seconds  - 缓慢持续秒数, 默认 6
 *   blind-seconds - 失明持续秒数, 默认 3
 *   block         - 陷阱方块, 默认 TRIPWIRE
 */
public class TrapItem extends AbstractItem {

    private static final long SCAN_PERIOD_TICKS = 10L;
    /** 陷阱列表: key = 世界:x:y:z */
    private static final Map<String, TrapData> TRAPS = new ConcurrentHashMap<>();
    private static boolean scanStarted;

    public TrapItem() {
        this("trap", "rel");
    }

    protected TrapItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.STRING;
    }

    /**
     * 决定陷阱方块放在哪一格.
     * target: 玩家正在看的那一格的上方(最多 5 格远), 找不到就退回脚下;
     * feet:   玩家自己脚下(站不住就往上挪一格).
     *
     * @return 可以放陷阱的格子, 放不下返回 null
     */
    private Block resolvePlaceBlock(Player player, String placeAt) {
        if ("target".equalsIgnoreCase(placeAt)) {
            try {
                Block looked = player.getTargetBlock((java.util.Set<Material>) null, 5);
                if (looked != null && looked.getType() != Material.AIR) {
                    Block above = looked.getRelative(org.bukkit.block.BlockFace.UP);
                    if (above.getType() == Material.AIR) {
                        return above;
                    }
                    if (looked.getType() == Material.AIR) {
                        return looked;
                    }
                }
            } catch (Throwable ignored) {
                // 取不到视线方块就用脚下
            }
        }
        Block feet = player.getLocation().getBlock();
        if (feet.getType() != Material.AIR) {
            feet = feet.getRelative(org.bukkit.block.BlockFace.UP);
        }
        return feet.getType() == Material.AIR ? feet : null;
    }

    @Override
    public boolean use(Player player, Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
            final int duration = Math.max(5, Config.optionInt(id, "duration", 60));
            final double radius = Math.max(0.5D, Config.optionDouble(id, "radius", 2.0D));
            final double damage = Math.max(0.0D, Config.optionDouble(id, "damage", 6.0D));
            final int slowSeconds = Math.max(0, Config.optionInt(id, "slow-seconds", 6));
            final int blindSeconds = Math.max(0, Config.optionInt(id, "blind-seconds", 3));
            final Material blockMaterial = Config.optionMaterial(id, "block", Material.TRIPWIRE);

            // 放置位置: target = 你正在看的那一格(默认), feet = 你自己脚下
            final String placeAt = Config.optionString(id, "place-at", "target");
            final Block block = resolvePlaceBlock(player, placeAt);
            if (block == null) {
                msg(player, "&c这里放不下陷阱");
                return false;
            }

            String teamName = teamNameOf(game, player);
            final String gameName = game.getName();
            final Location center = block.getLocation().clone().add(0.5D, 0.0D, 0.5D);
            final long expireAt = System.currentTimeMillis() + duration * 1000L;

            block.setType(blockMaterial);
            PlacedBlocks.add(block, false, true);

            TRAPS.put(key(block), new TrapData(gameName, teamName, block.getLocation().clone(), center,
                    expireAt, radius, damage, slowSeconds, blindSeconds));
            ensureScanner();

            msg(player, "&a已放置" + name() + " &7(" + duration + " 秒内敌人踩到就会触发)");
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

    private static String key(Block block) {
        return block.getWorld().getName() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }

    private static String teamNameOf(Game game, Player player) {
        try {
            if (game.getTeamOfPlayer(player) == null) {
                return null;
            }
            return game.getTeamOfPlayer(player).getName();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static synchronized void ensureScanner() {
        if (scanStarted) {
            return;
        }
        scanStarted = true;
        try {
            Bukkit.getScheduler().runTaskTimer(Main.getInstance(), () -> {
                try {
                    scan();
                } catch (Throwable throwable) {
                    Util.log("陷阱扫描出错: " + throwable);
                }
            }, SCAN_PERIOD_TICKS, SCAN_PERIOD_TICKS);
        } catch (Throwable throwable) {
            Util.log("启动陷阱扫描任务失败: " + throwable);
        }
    }


    private static void scan() {
        if (TRAPS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<String> expired = new ArrayList<>();
        for (Map.Entry<String, TrapData> entry : TRAPS.entrySet()) {
            if (entry.getValue().expireAt <= now) {
                expired.add(entry.getKey());
            }
        }
        for (String k : expired) {
            TrapData data = TRAPS.remove(k);
            if (data != null) {
                removeBlock(data.block);
            }
        }
        if (TRAPS.isEmpty()) {
            return;
        }

        List<String> triggered = new ArrayList<>();
        for (Map.Entry<String, TrapData> entry : TRAPS.entrySet()) {
            Player victim = findVictim(entry.getValue());
            if (victim != null) {
                triggered.add(entry.getKey());
                trigger(entry.getValue(), victim);
            }
        }
        for (String k : triggered) {
            TrapData data = TRAPS.remove(k);
            if (data != null) {
                removeBlock(data.block);
            }
        }
    }

    private static void removeBlock(Location location) {
        try {
            if (location == null || location.getWorld() == null) {
                return;
            }
            Block block = location.getBlock();
            if (block.getType() == Material.TRIPWIRE || block.getType() == Material.STRING) {
                block.setType(Material.AIR);
            }
            PlacedBlocks.remove(block);
        } catch (Throwable ignored) {
        }
    }

    private static Player findVictim(TrapData data) {
        if (data.center == null || data.center.getWorld() == null) {
            return null;
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online == null || !online.isOnline() || online.isDead()) {
                continue;
            }
            Location loc = online.getLocation();
            if (!data.center.getWorld().equals(loc.getWorld())) {
                continue;
            }
            if (Math.abs(loc.getY() - data.center.getY()) > 2.0D) {
                continue;
            }
            double dx = loc.getX() - data.center.getX();
            double dz = loc.getZ() - data.center.getZ();
            if (dx * dx + dz * dz > data.radius * data.radius) {
                continue;
            }
            Game current = Util.game(online);
            if (current == null || !data.gameName.equals(current.getName())) {
                continue;
            }
            try {
                if (current.isSpectator(online)) {
                    continue;
                }
            } catch (Throwable ignored) {
                // 忽略
            }
            String teamName = teamNameOf(current, online);
            if (data.teamName != null && teamName != null && teamName.equals(data.teamName)) {
                continue;
            }
            return online;
        }
        return null;
    }

    private static void trigger(TrapData data, Player victim) {
        try {
            if (data.damage > 0.0D) {
                victim.damage(data.damage);
            }
            if (data.slowSeconds > 0) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, data.slowSeconds * 20, 1));
            }
            if (data.blindSeconds > 0) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, data.blindSeconds * 20, 0));
            }
            victim.playSound(victim.getLocation(), Sound.ENTITY_ENDERMEN_TELEPORT, 1.0F, 1.0F);
            Util.msg(victim, "&c你踩中了敌人的陷阱!");
        } catch (Throwable throwable) {
            Util.log("陷阱触发失败: " + throwable);
        }
        if (data.teamName != null) {
            notifyOwners(data, victim);
        }
    }

    private static void notifyOwners(TrapData data, Player victim) {
        try {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online == null || !online.isOnline()) {
                    continue;
                }
                Game current = Util.game(online);
                if (current == null || !data.gameName.equals(current.getName())) {
                    continue;
                }
                String teamName = teamNameOf(current, online);
                if (teamName != null && teamName.equals(data.teamName)) {
                    Util.msg(online, "&a陷阱被触发! &f" + victim.getName() + " &a踩中了你们的陷阱");
                }
            }
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    /** 一个已布置的陷阱. */
    private static final class TrapData {
        private final String gameName;
        private final String teamName;
        private final Location block;
        private final Location center;
        private final long expireAt;
        private final double radius;
        private final double damage;
        private final int slowSeconds;
        private final int blindSeconds;

        private TrapData(String gameName, String teamName, Location block, Location center, long expireAt,
                         double radius, double damage, int slowSeconds, int blindSeconds) {
            this.gameName = gameName;
            this.teamName = teamName;
            this.block = block;
            this.center = center;
            this.expireAt = expireAt;
            this.radius = radius;
            this.damage = damage;
            this.slowSeconds = slowSeconds;
            this.blindSeconds = blindSeconds;
        }
    }
}
