package cn.mcyyt.sbedwarsitem.item.hyt;

import cn.mcyyt.sbedwarsitem.item.rel.ProtectionWallItem;
import org.bukkit.Material;

/**
 * hyt 版守卫墙: 默认 4x4、砂岩、可以被挖、可以被炸(和 BedWarsItem-mchytbelike 的配置一致).
 * 所有参数仍然可以在 config.yml 的 items.protection_wall.options 里覆盖.
 */
public class HytProtectionWallItem extends ProtectionWallItem {

    public HytProtectionWallItem() {
        this("protection_wall", "hyt");
    }

    protected HytProtectionWallItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    protected int defaultWidth() {
        return 4;
    }

    @Override
    protected int defaultHeight() {
        return 4;
    }

    @Override
    protected int defaultDistance() {
        return 2;
    }

    @Override
    protected Material defaultBlock() {
        return Material.SANDSTONE;
    }

    @Override
    protected boolean defaultCanBreak() {
        return true;
    }

    @Override
    protected boolean defaultCanExplode() {
        return true;
    }
}
