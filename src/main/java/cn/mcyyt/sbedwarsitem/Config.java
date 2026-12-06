package cn.mcyyt.sbedwarsitem;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配置读取.
 */
public final class Config {

    public static String prefix = "";
    public static String mode = "rel";
    public static int cooldown = 1;
    public static boolean debug = false;

    private static final Map<String, Boolean> ENABLED = new LinkedHashMap<>();
    private static final Map<String, String> VERSION = new LinkedHashMap<>();
    private static final Map<String, Integer> COOLDOWNS = new LinkedHashMap<>();
    private static FileConfiguration langYml = new YamlConfiguration();

    private Config() {
    }

    /** 道具在背包里显示的材质(items.<id>.item), 没写就用代码里的默认图标. */
    public static org.bukkit.Material itemMaterial(String id, org.bukkit.Material fallback) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return fallback;
        }
        String raw = plugin.getConfig().getString("items." + id + ".item", null);
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        org.bukkit.Material material = org.bukkit.Material.matchMaterial(raw.trim().toUpperCase(java.util.Locale.ROOT));
        if (material == null) {
            try {
                material = org.bukkit.Material.getMaterial(Integer.parseInt(raw.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return material == null ? fallback : material;
    }

    /** 道具在背包里的 data 值(items.<id>.item-data). */
    public static int itemData(String id, int fallback) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return fallback;
        }
        return plugin.getConfig().getInt("items." + id + ".item-data", fallback);
    }

    /** 某类提示是否允许发送, 例: messageEnabled("use"), messageEnabled("cooldown"). */
    public static boolean messageEnabled(String key) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return true;
        }
        return plugin.getConfig().getBoolean("messages." + key, true);
    }

    /**
     * 道具"已生成 / 已放出"类提示的总开关, 默认关闭.
     */
    public static boolean generateMessageEnabled() {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return false;
        }
        return plugin.getConfig().getBoolean("messages.generate", false);
    }
    public static int getInt(String path, int fallback) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return fallback;
        }
        return plugin.getConfig().getInt(path, fallback);
    }

    public static String getString(String path, String fallback) {
        Main plugin = Main.getInstance();
        if (plugin == null) {
            return fallback;
        }
        String value = plugin.getConfig().getString(path, fallback);
        return value == null ? fallback : value;
    }
    public static void load() {
        Main plugin = Main.getInstance();
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();

        prefix = config.getString("prefix", config.getString("Prefix", ""));
        if (prefix == null) {
            prefix = "";
        }
        mode = normalizeMode(config.getString("mode", "rel"));
        cooldown = Math.max(0, config.getInt("cooldown", 1));
        debug = config.getBoolean("debug", false);

        ENABLED.clear();
        VERSION.clear();
        COOLDOWNS.clear();
        if (config.isConfigurationSection("items")) {
            for (String key : config.getConfigurationSection("items").getKeys(false)) {
                String id = key.toLowerCase(java.util.Locale.ROOT);
                ENABLED.put(id, config.getBoolean("items." + key + ".enabled", true));
                VERSION.put(id, normalizeMode(config.getString("items." + key + ".version", mode)));
                COOLDOWNS.put(id, Math.max(0, config.getInt("items." + key + ".cooldown", 0)));
            }
        }

        File langFile = new File(plugin.getDataFolder(), "language.yml");
        if (!langFile.exists()) {
            plugin.saveResource("language.yml", false);
        }
        langYml = YamlConfiguration.loadConfiguration(langFile);
    }

    public static String normalizeMode(String raw) {
        if (raw == null) {
            return "rel";
        }
        String value = raw.trim().toLowerCase(java.util.Locale.ROOT).replace("-", "").replace("_", "");
        if (value.equals("screaming") || value.equals("sbw") || value.equals("screamingbedwars")) {
            return "screaming";
        }
        if (value.equals("hyt") || value.equals("huayuting") || value.equals("hytbelike") || value.equals("bedwarsitem")) {
            return "hyt";
        }
        return "rel";
    }

    public static boolean isRel() {
        return !"screaming".equals(mode);
    }

    public static boolean isEnabled(String id) {
        Boolean value = ENABLED.get(id.toLowerCase(java.util.Locale.ROOT));
        return value == null || value;
    }

    /**
     * 该道具使用哪个版本: rel 或 screaming. 没配置时用全局 mode.
     */
    public static String version(String id) {
        String value = VERSION.get(id.toLowerCase(java.util.Locale.ROOT));
        return value == null ? mode : value;
    }

    /**
     * 该道具的冷却秒数, 只认 items.&lt;id&gt;.cooldown, 没配置就不冷却(不再套用全局 cooldown).
     */
    public static int cooldownOf(String id) {
        Integer value = COOLDOWNS.get(id.toLowerCase(java.util.Locale.ROOT));
        return value == null ? 0 : value;
    }

    /**
     * 道具显示名字: config.yml 的 items.<id>.name 优先, 没写才用 language.yml.
     */
    public static String name(String id) {
        String value = Main.getInstance().getConfig().getString("items." + id + ".name");
        if (value == null || value.trim().isEmpty()) {
            return lang("item." + id + ".name", "&e" + id);
        }
        return value;
    }

    /**
     * 道具介绍: config.yml 的 items.<id>.lore 优先, 没写才用 language.yml.
     */
    public static List<String> lore(String id) {
        List<String> list = Main.getInstance().getConfig().getStringList("items." + id + ".lore");
        if (list != null && !list.isEmpty()) {
            return list;
        }
        return langList("item." + id + ".lore", new ArrayList<>());
    }
    public static String lang(String path, String fallback) {
        String value = langYml.getString(path);
        return value == null || value.isEmpty() ? fallback : value;
    }

    /* ------------------------------------------------------------------
     * 单个道具的自定义参数: items.<id>.options.<key>
     * 每个道具的可选项写在自己的类里, 这里只负责按类型取值.
     * ------------------------------------------------------------------ */

    public static String optionString(String id, String key, String fallback) {
        String value = Main.getInstance().getConfig().getString("items." + id + ".options." + key);
        return value == null || value.isEmpty() ? fallback : value;
    }

    public static int optionInt(String id, String key, int fallback) {
        return Main.getInstance().getConfig().getInt("items." + id + ".options." + key, fallback);
    }

    public static double optionDouble(String id, String key, double fallback) {
        return Main.getInstance().getConfig().getDouble("items." + id + ".options." + key, fallback);
    }

    public static boolean optionBool(String id, String key, boolean fallback) {
        return Main.getInstance().getConfig().getBoolean("items." + id + ".options." + key, fallback);
    }

    /**
     * 读取方块类型, 支持 Material 名与 1.12 的数值 id.
     */
    public static org.bukkit.Material optionMaterial(String id, String key, org.bukkit.Material fallback) {
        String raw = optionString(id, key, null);
        if (raw == null) {
            return fallback;
        }
        org.bukkit.Material material = org.bukkit.Material.matchMaterial(raw.trim());
        if (material != null) {
            return material;
        }
        try {
            material = org.bukkit.Material.getMaterial(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException ignored) {
            material = null;
        }
        return material == null ? fallback : material;
    }

    public static List<String> langList(String path, List<String> fallback) {
        List<String> list = langYml.getStringList(path);
        if (list == null || list.isEmpty()) {
            return fallback == null ? new ArrayList<>() : fallback;
        }
        return list;
    }
}
