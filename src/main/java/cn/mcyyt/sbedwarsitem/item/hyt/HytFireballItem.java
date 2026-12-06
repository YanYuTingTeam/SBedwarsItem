package cn.mcyyt.sbedwarsitem.item.hyt;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.EntityTracker;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Material;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * hyt 版火球: 右键发射一颗火球, 速度/威力/伤害可配, 默认不破坏地形、不带火.
 *
 * 可配置参数(items.throwable_fireball.options):
 *   yield          - 爆炸威力, 默认 2.0
 *   velocity       - 飞行速度倍率, 默认 1.5
 *   damage         - 固定伤害, 默认 0 = 原版
 *   damage-self    - 是否伤害自己, 默认 false
 *   same-team-damage - 是否伤害队友, 默认 false
 *   block-breaking - 是否破坏地形, 默认 false
 *   incendiary     - 是否带火, 默认 false
 */
public class HytFireballItem extends AbstractItem {

    public HytFireballItem() {
        this("throwable_fireball", "hyt");
    }

    protected HytFireballItem(String id, String mode) {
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
            float yield = (float) Math.max(0.0D, Config.optionDouble(id, "yield", 2.0D));
            double velocity = Math.max(0.1D, Config.optionDouble(id, "velocity", 1.5D));
            double damage = Math.max(0.0D, Config.optionDouble(id, "damage", 0.0D));
            boolean damageSelf = Config.optionBool(id, "damage-self", false);
            boolean sameTeam = Config.optionBool(id, "same-team-damage", false);
            boolean blockDamage = Config.optionBool(id, "block-breaking", false);
            boolean incendiary = Config.optionBool(id, "incendiary", false);

            fireball.setYield(blockDamage ? yield : 0.0f);
            fireball.setIsIncendiary(incendiary);
            fireball.setBounce(false);
            Vector direction = player.getLocation().getDirection().normalize().multiply(velocity);
            fireball.setVelocity(direction);
            EntityTracker.tag(fireball, player, id, damageSelf, sameTeam, damage, 0.0D, blockDamage);

            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("throwable_fireball(hyt) 使用时出错: " + throwable);
            return false;
        }
    }
}
