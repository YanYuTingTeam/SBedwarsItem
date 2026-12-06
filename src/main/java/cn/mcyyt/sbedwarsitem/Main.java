package cn.mcyyt.sbedwarsitem;

import cn.mcyyt.sbedwarsitem.command.ItemCommand;
import cn.mcyyt.sbedwarsitem.item.Items;
import cn.mcyyt.sbedwarsitem.listener.ItemListener;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * SBedwarsItem: 把 BedwarsRel / ScreamingBedwars 的原生特殊道具整合到一起.
 */
public class Main extends JavaPlugin {

    private static Main instance;

    public static Main getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        Util.log("开始加载插件...");

        if (Bukkit.getPluginManager().getPlugin("BedWars") == null) {
            Util.log("未找到 ScreamingBedwars (插件名 BedWars), 禁用插件");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        Config.load();
        Items.init();
        Bukkit.getPluginManager().registerEvents(new ItemListener(), this);

        if (getCommand("sbwitem") != null) {
            getCommand("sbwitem").setExecutor(new ItemCommand());
        }
        // 兼容老 BedwarsItem 的刷怪指令
        if (getCommand("spawnzombies") != null) {
            getCommand("spawnzombies").setExecutor(new cn.mcyyt.sbedwarsitem.command.SpawnMobsCommand(false));
        }
        if (getCommand("spawnpigzombies") != null) {
            getCommand("spawnpigzombies").setExecutor(new cn.mcyyt.sbedwarsitem.command.SpawnMobsCommand(true));
        }

        Util.log("SBedwarsItem v" + getDescription().getVersion() + " 加载成功 | 作者: NanChi765 (原版道具: BedwarsRel / ScreamingBedwars, 老插件: LinMoyu)");
    }

    @Override
    public void onDisable() {
        cn.mcyyt.sbedwarsitem.item.rel.WarpPowderItem.cancelAll();
        cn.mcyyt.sbedwarsitem.item.screaming.ScreamingWarpPowderItem.cancelAll();
        Util.log("插件已卸载");
    }
}
