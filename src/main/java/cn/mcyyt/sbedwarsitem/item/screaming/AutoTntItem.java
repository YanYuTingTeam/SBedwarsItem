package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * auto_tnt: 在玩家前方两格立刻点燃一个 TNT, 短线引信 (10 tick).
 */
public class AutoTntItem extends AbstractItem {

    public AutoTntItem() {
        this("auto_tnt", "screaming");
    }

    protected AutoTntItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.TNT;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            Location eye = player.getLocation();
            Vector direction = eye.getDirection().clone();
            direction.setY(0);
            if (direction.lengthSquared() < 1.0E-4) {
                direction = new Vector(0, 0, 1);
            }
            Vector offset = direction.normalize().multiply(2.0);
            Location target = eye.clone().add(offset);
            Block block = target.getBlock();

            if (block.getType() != Material.AIR && block.getType() != Material.LONG_GRASS) {
                msg(player, "&c前方没有空间放置 TNT");
                return false;
            }

            // 先放方块再立刻清掉, 让客户端看到方块, 同时避免残留
            block.setType(Material.TNT);
            block.setType(Material.AIR);

            Location spawn = block.getLocation().add(0.5, 0, 0.5);
            TNTPrimed tnt = (TNTPrimed) block.getWorld().spawn(spawn, TNTPrimed.class);
            // 引信 / 爆炸威力(范围) / 是否炸掉方块 都可以在 config.yml 里调
            int fuseTicks = Math.max(1, cn.mcyyt.sbedwarsitem.Config.optionInt(id, "fuse-ticks", 10));
            float power = (float) Math.max(0.1D, cn.mcyyt.sbedwarsitem.Config.optionDouble(id, "power", 4.0D));
            boolean breakBlocks = cn.mcyyt.sbedwarsitem.Config.optionBool(id, "block-breaking", true);
            tnt.setFuseTicks(fuseTicks);
            tnt.setYield(power);
            tnt.setIsIncendiary(false);
            if (!breakBlocks) {
                // 不破坏地形: 爆炸前把周围方块的爆炸列表清掉
                final TNTPrimed tracked = tnt;
                later(new Runnable() {
                    @Override
                    public void run() {
                        if (tracked.isValid() && tracked.getTicksLived() >= tracked.getFuseTicks() - 1) {
                            tracked.setYield(0.0f);
                        }
                    }
                }, Math.max(1, fuseTicks - 1));
            }

            msg(player, "&a已点燃自动 TNT");
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("auto_tnt 使用时出错: " + throwable);
            return false;
        }
    }
}
