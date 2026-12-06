package cn.mcyyt.sbedwarsitem.api;

import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.Items;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 给其它插件用的接口 (SBedwarsAddon / SBedwarsShop / SBedwarsKillXP 等)。
 *
 * <p>最主要的是队伍信息注入: 有些服务端的 ScreamingBedwars 队伍识别不稳定, 拿不到玩家属于哪支队,
 * 导致 TNT 羊、陷阱这类"区分敌我"的道具失效。其它插件如果自己能拿到队伍信息(例如 addon 的
 * 兼容层 Arena 里有完整的队伍列表), 只要注册一个 {@link TeamProvider}, 本插件就会优先用它。</p>
 *
 * <pre>
 * SBItemAPI.registerTeamProvider(player -&gt; {
 *     Team team = arenaOf(player);          // 你们自己的队伍查询
 *     return team == null ? null : team.getName();
 * });
 * </pre>
 */
public final class SBItemAPI {

    /**
     * 队伍名提供者: 返回玩家所在队伍的名字, 认不出来就返回 null。
     */
    public interface TeamProvider {
        String teamNameOf(Player player);
    }

    private static final List<TeamProvider> PROVIDERS = new CopyOnWriteArrayList<TeamProvider>();

    private SBItemAPI() {
    }

    /**
     * 注册队伍信息提供者, 先注册的优先。
     */
    public static void registerTeamProvider(TeamProvider provider) {
        if (provider != null && !PROVIDERS.contains(provider)) {
            PROVIDERS.add(provider);
            Util.log("已注册外部队伍信息提供者: " + provider.getClass().getName());
        }
    }

    public static void unregisterTeamProvider(TeamProvider provider) {
        PROVIDERS.remove(provider);
    }

    /**
     * 内部使用: 依次询问所有提供者, 返回第一个非空结果。
     */
    public static String teamNameOf(Player player) {
        if (player == null) {
            return null;
        }
        for (TeamProvider provider : PROVIDERS) {
            try {
                String name = provider.teamNameOf(player);
                if (name != null && !name.isEmpty()) {
                    return name;
                }
            } catch (Throwable ignored) {
                // 外部插件出错不能影响本插件
            }
        }
        return null;
    }

    /**
     * 给玩家发一个道具(相当于 sbwitem give)。
     *
     * @return 是否成功
     */
    public static boolean give(Player player, String itemId) {
        if (player == null || itemId == null || Main.getInstance() == null) {
            return false;
        }
        try {
            return Items.give(player, itemId.toLowerCase(java.util.Locale.ROOT), 1);
        } catch (Throwable throwable) {
            Util.log("API 发放道具 " + itemId + " 失败: " + throwable);
            return false;
        }
    }

    /**
     * 这个道具 id 是否已启用(其它插件判断要不要引用它)。
     */
    public static boolean isEnabled(String itemId) {
        try {
            return Items.get(itemId.toLowerCase(java.util.Locale.ROOT)) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
