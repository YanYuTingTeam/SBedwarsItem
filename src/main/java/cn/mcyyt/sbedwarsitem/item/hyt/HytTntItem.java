package cn.mcyyt.sbedwarsitem.item.hyt;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.EntityTracker;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * hyt 版 TNT (LightTNT):
 * 右键把背包里的 TNT 直接变成一颗已点燃的 TNT, 引信/威力/伤害都能配.
 *
 * 可配置参数(items.auto_tnt.options):
 *   fuse-ticks         - 引信 tick, 默认 80 (4 秒)
 *   power              - 爆炸威力(范围), 默认 4.0
 *   damage             - 固定伤害, 默认 0 = 用原版伤害
 *   kill-distance      - 该距离内直接秒杀, 默认 0 = 关闭
 *   damage-self        - 是否伤害自己, 默认 false
 *   same-team-damage   - 是否伤害队友, 默认 false
 *   block-breaking     - 是否炸掉方块, 默认 true
 */
public class HytTntItem extends AbstractItem {

    public HytTntItem() {
        this("auto_tnt", "hyt");
    }

    protected HytTntItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.TNT;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            Vector direction = player.getLocation().getDirection().clone();
            direction.setY(0);
            if (direction.lengthSquared() < 1.0E-4) {
                direction = new Vector(0, 0, 1);
            }
            Location target = player.getLocation().clone().add(direction.normalize().multiply(1.5D));
            Block block = target.getBlock();
            if (block.getType() != Material.AIR && block.getType() != Material.LONG_GRASS) {
                msg(player, "&c前方没有空间放置 TNT");
                return false;
            }

            final int fuseTicks = Math.max(1, Config.optionInt(id, "fuse-ticks", 80));
            final float power = (float) Math.max(0.1D, Config.optionDouble(id, "power", 4.0D));
            final double damage = Math.max(0.0D, Config.optionDouble(id, "damage", 0.0D));
            final double killDistance = Math.max(0.0D, Config.optionDouble(id, "kill-distance", 0.0D));
            final boolean damageSelf = Config.optionBool(id, "damage-self", false);
            final boolean sameTeam = Config.optionBool(id, "same-team-damage", false);
            final boolean breakBlocks = Config.optionBool(id, "block-breaking", true);

            Location spawn = block.getLocation().add(0.5, 0, 0.5);
            TNTPrimed tnt = (TNTPrimed) block.getWorld().spawn(spawn, TNTPrimed.class);
            if (tnt == null) {
                return false;
            }
            tnt.setFuseTicks(fuseTicks);
            tnt.setYield(power);
            tnt.setIsIncendiary(false);
            EntityTracker.tag(tnt, player, id, damageSelf, sameTeam, damage, killDistance, breakBlocks);

            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("auto_tnt(hyt) 使用时出错: " + throwable);
            return false;
        }
    }
}
