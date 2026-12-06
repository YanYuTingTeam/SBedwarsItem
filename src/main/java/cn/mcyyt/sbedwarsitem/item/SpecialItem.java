package cn.mcyyt.sbedwarsitem.item;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.List;

/**
 * 一个特殊道具. 每种道具对应自己的一份实现.
 */
public interface SpecialItem {

    /**
     * 道具 id, 用于配置与指令.
     */
    String id();

    /**
     * 所属模式: rel 或 screaming.
     */
    String mode();

    /**
     * 显示名(原始颜色代码, 带 &amp;).
     */
    String name();

    /**
     * 说明文本.
     */
    List<String> lore();

    /**
     * 物品材质.
     */
    Material material();

    /**
     * 物品 data 值(羊毛颜色之类), 一般为 0.
     */
    default int data() {
        return 0;
    }

    /**
     * 生成一个可用的道具物品.
     */
    default ItemStack createItem(int amount) {
        return ItemStackFactory.create(this, amount);
    }

    /**
     * 右键使用. 返回 true 表示消耗掉一个道具.
     */
    boolean use(Player player, Game game);
}
