package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.PlacedBlocks;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * rescue_platform: 在脚下铺一个平台接住自己.
 *
 * 可配置参数(items.rescue_platform.options):
 *   width          - 宽度(格), 默认 5
 *   depth          - 深度(格), 默认 5
 *   shape          - 形状: cross(默认, 5x5 去掉四角与四边中点, 共 17 格) / corner(只去四角, 21 格) / full(整块)
 *   block          - 方块材质, 默认 SLIME_BLOCK(粘液块)
 *   data           - 方块 data 值, 默认 0
 *   team-color     - 羊毛/染色玻璃/染色粘土是否染成队伍颜色, 默认 true
 *   missing-corner - 兼容旧配置: shape 没写时用它决定是否只去四角
 *   duration       - 多少秒后消失, 0 = 不消失(默认 0)
 *   can-break      - 是否允许玩家挖掉, 默认 false
 *   can-explode    - 是否允许被爆炸破坏, 默认 true
 */
public class RescuePlatformItem extends AbstractItem {

    /** cross 形状: 5x5 去掉四角 + 四条边中点, 共 17 格(与 hyt 服务器截图一致). */
    private static final String[] CROSS_SHAPE = {
            ". # . # .",
            "# # # # #",
            ". # # # .",
            "# # # # #",
            ". # . # ."
    };

    public RescuePlatformItem() {
        this("rescue_platform", "rel");
    }

    protected RescuePlatformItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.BLAZE_ROD;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        try {
            final int width = Math.max(1, Math.min(15, Config.optionInt(id, "width", 5)));
            final int depth = Math.max(1, Math.min(15, Config.optionInt(id, "depth", 5)));
            final Material blockMaterial = Config.optionMaterial(id, "block", Material.SLIME_BLOCK);
            final boolean teamColor = Config.optionBool(id, "team-color", true);
            final boolean missingCorner = Config.optionBool(id, "missing-corner", true);
            final String shape = Config.optionString(id, "shape", "cross").toLowerCase();
            final int duration = Math.max(0, Config.optionInt(id, "duration", 0));
            final boolean canBreak = Config.optionBool(id, "can-break", false);
            final boolean canExplode = Config.optionBool(id, "can-explode", true);

            byte data = (byte) Math.max(0, Config.optionInt(id, "data", 0));
            if (teamColor && isColorable(blockMaterial)) {
                data = Util.teamDyeColor(game, player).getWoolData();
            }

            final Location center = player.getLocation().clone();
            final int halfWidth = width / 2;
            final int halfDepth = depth / 2;
            final int baseY = center.getBlockY() - 1;

            // 只有脚下(平台那一层)有空位时才允许放: 有一格空就算"悬空", 站在实地上不让放
            boolean voidBelow = false;
            for (int x = -halfWidth; x <= halfWidth && !voidBelow; x++) {
                for (int z = -halfDepth; z <= halfDepth; z++) {
                    if (!keep(shape, missingCorner, width, depth, x, z)) {
                        continue;
                    }
                    Block below = center.getWorld().getBlockAt(
                            center.getBlockX() + x, baseY, center.getBlockZ() + z);
                    if (below.getType() == Material.AIR || below.isLiquid()) {
                        voidBelow = true;
                        break;
                    }
                }
            }
            if (!voidBelow) {
                msg(player, "&c脚下没有空位, 无法使用" + name());
                return false;
            }

            int placed = 0;
            for (int x = -halfWidth; x <= halfWidth; x++) {
                for (int z = -halfDepth; z <= halfDepth; z++) {
                    if (!keep(shape, missingCorner, width, depth, x, z)) {
                        continue;
                    }
                    Block target = center.getWorld().getBlockAt(
                            center.getBlockX() + x, baseY, center.getBlockZ() + z);
                    if (!place(target, blockMaterial, data)) {
                        continue;
                    }
                    placed++;
                    PlacedBlocks.add(target, canBreak, canExplode);
                    if (duration > 0) {
                        clearLater(target, blockMaterial, duration * 20L);
                    }
                }
            }

            if (placed <= 0) {
                msg(player, "&c这里没有空间放置" + name());
                return false;
            }
            genMsg(player, "&a已生成" + name());
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("rescue_platform 使用时出错: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    /**
     * 判断某个相对坐标是否要放平台方块.
     *
     * @param shape         cross / corner / full
     * @param missingCorner 兼容旧配置, shape 没写时使用
     */
    private boolean keep(String shape, boolean missingCorner, int width, int depth, int x, int z) {
        boolean corner = (Math.abs(x) == width / 2) && (Math.abs(z) == depth / 2);
        if ("full".equals(shape)) {
            return true;
        }
        if ("corner".equals(shape) || (shape.isEmpty() && missingCorner)) {
            return !corner;
        }
        // cross: 5x5 时按固定图案, 其它尺寸退化为"去掉四角"
        if (width == 5 && depth == 5) {
            int row = z + 2;
            int col = x + 2;
            String line = CROSS_SHAPE[row];
            char c = col >= 0 && col < line.length() ? line.charAt(col) : '.';
            return c == '#';
        }
        return !corner;
    }

    private boolean isColorable(Material material) {
        String name = material.name();
        return name.equals("WOOL") || name.endsWith("_WOOL")
                || name.contains("STAINED_GLASS") || name.contains("STAINED_CLAY");
    }
}
