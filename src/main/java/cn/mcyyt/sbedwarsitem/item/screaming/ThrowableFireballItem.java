package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Material;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * throwable_fireball: 朝视线方向发射一颗大火球, 威力 3, 带火.
 */
public class ThrowableFireballItem extends AbstractItem {

    public ThrowableFireballItem() {
        this("throwable_fireball", "screaming");
    }

    protected ThrowableFireballItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.FIREBALL;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            Fireball fireball = player.launchProjectile(Fireball.class);
            if (fireball == null) {
                return false;
            }
            fireball.setYield(3.0f);
            fireball.setIsIncendiary(true);
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("throwable_fireball 使用时出错: " + throwable);
            return false;
        }
    }
}
