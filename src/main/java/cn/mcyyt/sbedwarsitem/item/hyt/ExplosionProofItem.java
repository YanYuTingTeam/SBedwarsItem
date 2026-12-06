package cn.mcyyt.sbedwarsitem.item.hyt;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.PlacedBlocks;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * hyt 版防爆玻璃: 右键放置一块玻璃, 这块玻璃不会被任何爆炸破坏, 但玩家可以正常敲掉.
 *
 * 可配置参数(items.explosion_proof.options):
 *   block      - 放出来的方块, 默认 GLASS
 *   data       - 方块 data 值, 默认 0
 *   distance   - 最远放置距离, 默认 5
 *   all-glass  - 是否所有玻璃(含染色玻璃)都免疫爆炸, 默认 true
 */
public class ExplosionProofItem extends AbstractItem {

    public ExplosionProofItem() {
        this("explosion_proof", "hyt");
    }

    protected ExplosionProofItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.GLASS;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            int distance = Math.max(1, Math.min(10, Config.optionInt(id, "distance", 5)));
            Block target = player.getTargetBlock((java.util.Set<Material>) null, distance);
            if (target == null || target.getType() == Material.AIR) {
                msg(player, "&c请对着要放置的位置右键");
                return false;
            }
            Block placeAt = target.getRelative(0, 1, 0);
            if (placeAt.getType() != Material.AIR) {
                msg(player, "&c这个位置放不下" + name());
                return false;
            }
            Material material = Config.optionMaterial(id, "block", Material.GLASS);
            byte data = (byte) Math.max(0, Config.optionInt(id, "data", 0));
            if (!place(placeAt, material, data)) {
                return false;
            }
            // 爆炸炸不掉, 但玩家可以挖
            PlacedBlocks.add(placeAt, true, false);
            try {
                if (game.getRegion() != null) {
                    game.getRegion().addBuiltDuringGame(placeAt.getLocation());
                }
            } catch (Throwable ignored) {
                // 区域外忽略
            }
            msg(player, "&a已放置" + name());
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("explosion_proof(hyt) 使用时出错: " + throwable);
            return false;
        }
    }
}
