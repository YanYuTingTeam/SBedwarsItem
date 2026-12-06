package cn.mcyyt.sbedwarsitem.item;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 道具注册表.
 *
 * 每个道具单独读取 items.&lt;id&gt;.version 决定用 rel 还是 screaming 版本,
 * 冷却也按道具读取 items.&lt;id&gt;.cooldown, 没写就用全局 cooldown.
 */
public final class Items {

    /** 支持的全部道具 id(rel 与 screaming 两套的并集). */
    public static final List<String> IDS = Arrays.asList(
            "arrow_blocker", "magnet_shoe", "protection_wall", "rescue_platform",
            "tracker", "trap", "warp_powder",
            "auto_tnt", "bridge_egg", "golem", "lucky_block",
            "popup_tower", "tnt_sheep", "throwable_fireball", "explosion_proof");

    private static final Map<String, SpecialItem> BY_ID = new LinkedHashMap<>();
    /** 最后一次使用时间(毫秒) */
    private static final Map<String, Long> LAST_USE = new HashMap<>();

    private Items() {
    }

    public static void init() {
        BY_ID.clear();
        LAST_USE.clear();

        int relCount = 0;
        int screamingCount = 0;
        int hytCount = 0;
        for (String id : IDS) {
            if (!Config.isEnabled(id)) {
                continue;
            }
            String version = Config.version(id);
            SpecialItem item = create(id, version);
            if (item == null) {
                // 该 id 在这个版本没有实现, 依次回退到其它版本
                for (String other : new String[]{"screaming", "rel", "hyt"}) {
                    if (other.equals(version)) {
                        continue;
                    }
                    item = create(id, other);
                    if (item != null) {
                        Util.log("道具 " + id + " 没有 " + version + " 版本, 已回退到 " + other);
                        break;
                    }
                }
            }
            if (item == null) {
                Util.log("道具 " + id + " 没有可用实现, 已跳过");
                continue;
            }
            BY_ID.put(id, item);
            if ("screaming".equals(item.mode())) {
                screamingCount++;
            } else if ("hyt".equals(item.mode())) {
                hytCount++;
            } else {
                relCount++;
            }
        }
        Util.log("已注册 " + BY_ID.size() + " 个道具 (rel: " + relCount + ", screaming: " + screamingCount + ", hyt: " + hytCount + ")");
        Util.log("道具 id 存储方式: " + (ItemStackFactory.nbtReady() ? "NBT(玩家看不到)" : "名字后缀(兼容模式)"));
    }

    /**
     * 依据 id + 版本创建实现, 没有该版本实现时返回 null.
     */
    private static SpecialItem create(String id, String version) {
        boolean hyt = "hyt".equals(version);
        boolean rel = !"screaming".equals(version) && !hyt;
        switch (id) {
            case "explosion_proof":
                return hyt ? new cn.mcyyt.sbedwarsitem.item.hyt.ExplosionProofItem() : null;
            case "arrow_blocker":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.ArrowBlockerItem()
                        : new cn.mcyyt.sbedwarsitem.item.screaming.ScreamingArrowBlockerItem();
            case "magnet_shoe":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.MagnetShoeItem() : null;
            case "protection_wall":
                if (hyt) {
                    return new cn.mcyyt.sbedwarsitem.item.hyt.HytProtectionWallItem();
                }
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.ProtectionWallItem()
                        : new cn.mcyyt.sbedwarsitem.item.screaming.ScreamingProtectionWallItem();
            case "rescue_platform":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.RescuePlatformItem()
                        : new cn.mcyyt.sbedwarsitem.item.screaming.ScreamingRescuePlatformItem();
            case "tracker":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.TrackerItem() : null;
            case "trap":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.TrapItem()
                        : new cn.mcyyt.sbedwarsitem.item.screaming.ScreamingTrapItem();
            case "warp_powder":
                return rel ? new cn.mcyyt.sbedwarsitem.item.rel.WarpPowderItem()
                        : new cn.mcyyt.sbedwarsitem.item.screaming.ScreamingWarpPowderItem();
            case "auto_tnt":
                if (hyt) {
                    return new cn.mcyyt.sbedwarsitem.item.hyt.HytTntItem();
                }
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.AutoTntItem();
            case "bridge_egg":
                if (hyt) {
                    return new cn.mcyyt.sbedwarsitem.item.hyt.HytBridgeEggItem();
                }
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.BridgeEggItem();
            case "golem":
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.GolemItem();
            case "lucky_block":
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.LuckyBlockItem();
            case "popup_tower":
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.PopupTowerItem();
            case "tnt_sheep":
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.TntSheepItem();
            case "throwable_fireball":
                if (hyt) {
                    return new cn.mcyyt.sbedwarsitem.item.hyt.HytFireballItem();
                }
                return rel ? null : new cn.mcyyt.sbedwarsitem.item.screaming.ThrowableFireballItem();
            default:
                return null;
        }
    }

    public static SpecialItem get(String id) {
        return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    public static Collection<SpecialItem> all() {
        return BY_ID.values();
    }

    public static List<String> ids() {
        return new ArrayList<>(BY_ID.keySet());
    }

    /**
     * 给玩家发放道具.
     */
    public static boolean give(Player player, String id, int amount) {
        SpecialItem item = get(id);
        if (item == null) {
            return false;
        }
        ItemStack stack = item.createItem(Math.max(1, amount));
        Map<Integer, ItemStack> left = player.getInventory().addItem(stack);
        for (ItemStack drop : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
        player.updateInventory();
        return true;
    }

    /**
     * 右键使用道具.
     */
    public static boolean use(Player player, ItemStack stack) {
        String id = ItemStackFactory.readId(stack);
        SpecialItem item = get(id);
        if (item == null) {
            return false;
        }
        Game game = Util.game(player);
        if (game == null) {
            Util.msg(player, Config.lang("message.not-in-game", "&c你必须在游戏中才能使用这个道具"));
            return false;
        }
        long now = System.currentTimeMillis();
        String key = player.getUniqueId() + ":" + id;
        Long last = LAST_USE.get(key);
        long wait = Config.cooldownOf(id) * 1000L;
        if (last != null && now - last < wait) {
            long remain = (wait - (now - last) + 999L) / 1000L;
            if (Config.messageEnabled("cooldown"))
            Util.msg(player, Config.lang("message.cooldown", "&c道具冷却中, 请 &e{seconds} &c秒后再用")
                    .replace("{seconds}", String.valueOf(remain)));
            return false;
        }
        boolean consumed;
        try {
            consumed = item.use(player, game);
        } catch (Throwable throwable) {
            Util.log("道具 " + id + " 使用时出错: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
        if (consumed) {
            LAST_USE.put(key, now);
        }
        return consumed;
    }

    public static void clearCooldown(Player player) {
        LAST_USE.keySet().removeIf(key -> key.startsWith(player.getUniqueId().toString()));
    }
}
