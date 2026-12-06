package cn.mcyyt.sbedwarsitem.item.hyt;

import cn.mcyyt.sbedwarsitem.item.screaming.BridgeEggItem;

/**
 * hyt 版搭桥蛋: 与 screaming 版共用同一套"鸡蛋飞行途中铺十字桥"算法
 * (算法来自 mchytbelike 的 HuaYuTing), 只是 id 相同、mode 记为 hyt.
 */
public class HytBridgeEggItem extends BridgeEggItem {

    public HytBridgeEggItem() {
        this("bridge_egg", "hyt");
    }

    protected HytBridgeEggItem(String id, String mode) {
        super(id, mode);
    }
}
