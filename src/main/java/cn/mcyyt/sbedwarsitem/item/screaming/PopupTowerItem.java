package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * popup_tower: 在脚下瞬间立起一座 3x3x5 的砂岩塔, 中间一列留空防止埋人, 30 秒后拆除.
 */
public class PopupTowerItem extends AbstractItem {

    private static final int LAYERS = 5;
    private static final long TOWER_LIFE = 600L;

    public PopupTowerItem() {
        this("popup_tower", "screaming");
    }

    protected PopupTowerItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.SANDSTONE;
    }

    @Override
    public boolean use(Player player, Game game) {
        if (player == null || game == null) {
            return false;
        }
        try {
            Location origin = player.getLocation();
            Location base = origin.getBlock().getLocation();
            // 塔内其他玩家所在的三格也不能放方块, 否则会把人闷死在墙里
            Set<String> protectedBlocks = protectedBlocks(origin);

            final List<Block> placed = new ArrayList<>();

            for (int layer = 0; layer < LAYERS; layer++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        // 玩家所在的中间一列整列留空, 保证不会被埋
                        if (x == 0 && z == 0) {
                            continue;
                        }
                        Block block = base.clone().add(x, layer, z).getBlock();
                        if (protectedBlocks.contains(key(block))) {
                            continue;
                        }
                        if (place(block, Material.SANDSTONE)) {
                            placed.add(block);
                            cn.mcyyt.sbedwarsitem.util.PlacedBlocks.add(block, true, true);
                            try {
                                if (game.getRegion() != null) {
                                    game.getRegion().addBuiltDuringGame(block.getLocation());
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            }

            if (placed.isEmpty()) {
                msg(player, "&c周围没有空间展开塔");
                return false;
            }

            later(() -> {
                for (Block block : placed) {
                    try {
                        if (block.getType() == Material.SANDSTONE) {
                            block.setType(Material.AIR);
                        }
                    } catch (Throwable ignored) {
                        // ignore
                    }
                }
            }, TOWER_LIFE);

            msg(player, "&a砂岩塔已展开, 30 秒后消失");
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("popup_tower 使用时出错: " + throwable);
            return false;
        }
    }

    /**
     * 塔附近玩家所在的脚部及以上三格.
     */
    private Set<String> protectedBlocks(Location origin) {
        Set<String> result = new HashSet<>();
        for (Player other : origin.getWorld().getPlayers()) {
            if (other == null || other.getWorld() != origin.getWorld()) {
                continue;
            }
            if (other.getLocation().distanceSquared(origin) > 36.0) {
                continue;
            }
            Block feet = other.getLocation().getBlock();
            for (int dy = 0; dy <= 2; dy++) {
                result.add(key(feet.getRelative(0, dy, 0)));
            }
        }
        return result;
    }

    private static String key(Block block) {
        return block.getWorld().getName() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }
}
