package cn.mcyyt.sbedwarsitem.item.screaming;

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
import org.bukkit.entity.Egg;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.HashSet;
import java.util.Set;

/**
 * 搭桥蛋: 扔出鸡蛋, 鸡蛋一边飞一边在它下方铺十字形桥(中心 + 前后左右共 5 格).
 *
 * 算法照抄 mchytbelike 的 HuaYuTing 实现: 鸡蛋消失(摔碎/落地)就停止铺桥.
 *
 * 可配置参数(items.bridge_egg.options):
 *   block        - 桥的方块, 默认 SANDSTONE
 *   data         - 方块 data 值, 默认 0
 *   max-blocks   - 最多铺多少格, 默认 100
 *   min-distance - 离玩家太近时不铺(防止糊在脚下), 默认 2.0
 *   step         - 每前进多少格铺一次, 默认 2.0
 */
public class BridgeEggItem extends AbstractItem {

    private static final int[][] CROSS = {
            {-1, 0, 0}, {0, 0, 0}, {1, 0, 0},
            {0, 0, -1}, {0, 0, 1}
    };

    public BridgeEggItem() {
        this("bridge_egg", "screaming");
    }

    protected BridgeEggItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.EGG;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        try {
            final Material blockMaterial = Config.optionMaterial(id, "block", Material.SANDSTONE);
            final byte data = (byte) Math.max(0, Config.optionInt(id, "data", 0));
            final int maxBlocks = Math.max(1, Config.optionInt(id, "max-blocks", 100));
            final double minDistance = Math.max(0.0D, Config.optionDouble(id, "min-distance", 2.0D));
            final double stepDistance = Math.max(0.5D, Config.optionDouble(id, "step", 2.0D));

            final Egg egg = player.launchProjectile(Egg.class);
            if (egg == null) {
                return false;
            }
            egg.setShooter(player);
            try {
                egg.setBounce(false);
            } catch (Throwable ignored) {
                // 老版本没有这个方法
            }

            final Set<String> placedPositions = new HashSet<>();
            final int[] placedCount = {0};
            final Location[] lastLoc = {null};
            final BukkitTask[] task = new BukkitTask[1];

            task[0] = Bukkit.getScheduler().runTaskTimer(Main.getInstance(), () -> {
                try {
                    // 鸡蛋摔碎/消失就停止, 与 hyt 原版一致
                    if (egg.isDead() || !egg.isValid()) {
                        task[0].cancel();
                        return;
                    }
                    Location loc = egg.getLocation();

                    if (placedCount[0] >= maxBlocks) {
                        egg.remove();
                        task[0].cancel();
                        return;
                    }

                    if (player.isOnline() && player.getWorld() == loc.getWorld()
                            && player.getLocation().distance(loc) <= minDistance) {
                        return;
                    }

                    Location ground = loc.clone().subtract(0.0D, 2.0D, 0.0D);
                    if (lastLoc[0] != null && lastLoc[0].distance(ground) < stepDistance) {
                        return;
                    }
                    String key = ground.getBlockX() + "," + ground.getBlockZ();
                    if (!placedPositions.add(key)) {
                        return;
                    }
                    lastLoc[0] = ground.clone();
                    placedCount[0] += createCross(ground, game, blockMaterial, data, player);

                    if (placedCount[0] >= maxBlocks) {
                        egg.remove();
                        task[0].cancel();
                    }
                } catch (Throwable throwable) {
                    task[0].cancel();
                    Util.log("bridge_egg 铺桥时出错: " + throwable);
                }
            }, 0L, 1L);

            // 兜底: 15 秒还没结束就清掉实体
            later(() -> {
                try {
                    if (egg.isValid()) {
                        egg.remove();
                    }
                } catch (Throwable ignored) {
                    // ignore
                }
            }, 300L);

            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("bridge_egg 使用时出错: " + throwable);
            return false;
        }
    }

    private int createCross(Location center, Game game, Material material, byte data, Player player) {
        int placed = 0;
        for (int[] offset : CROSS) {
            Location blockLoc = center.clone().add(offset[0], offset[1], offset[2]);
            Block block = blockLoc.getBlock();
            if (!place(block, material, data)) {
                continue;
            }
            PlacedBlocks.add(block, true, true);
            try {
                if (game.getRegion() != null) {
                    game.getRegion().addBuiltDuringGame(block.getLocation());
                }
            } catch (Throwable ignored) {
                // 区域外调用会抛异常
            }
            placed++;
            if (player != null) {
                try {
                    player.playSound(blockLoc, Sound.BLOCK_STONE_BREAK, 1.0F, 1.0F);
                } catch (Throwable ignored) {
                    // 忽略音效异常
                }
            }
        }
        return placed;
    }
}
