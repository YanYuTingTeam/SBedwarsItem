package cn.mcyyt.sbedwarsitem.item;

import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 物品栈构造: 把道具 id 写进物品的 NBT 标签里(客户端看不到), 右键时靠它识别是哪个道具.
 *
 * 1.8 ~ 1.16 用 net.minecraft.server 的 NBT 实现; 反射失败时(例如 1.17+)
 * 退回到"名字末尾隐藏后缀"的老办法, 保证功能不丢.
 */
public final class ItemStackFactory {

    /** 老办法的隐藏后缀, 只在 NBT 不可用时使用. */
    public static final String ID_MARK = "\u00a7r\u00a78#";

    private static final String NBT_KEY = "SBedwarsItemId";

    private static Method asNMSCopy;
    private static Method asBukkitCopy;
    private static Method getTag;
    private static Method setTag;
    private static Method hasTag;
    private static Constructor<?> tagConstructor;
    private static Method tagSetString;
    private static Method tagGetString;
    private static boolean nbtReady;

    static {
        try {
            String version = Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3];
            Class<?> craftItem = Class.forName("org.bukkit.craftbukkit." + version + ".inventory.CraftItemStack");
            Class<?> nmsItem = Class.forName("net.minecraft.server." + version + ".ItemStack");
            Class<?> nbtTag = Class.forName("net.minecraft.server." + version + ".NBTTagCompound");

            asNMSCopy = craftItem.getMethod("asNMSCopy", ItemStack.class);
            asBukkitCopy = craftItem.getMethod("asBukkitCopy", nmsItem);
            getTag = nmsItem.getMethod("getTag");
            setTag = nmsItem.getMethod("setTag", nbtTag);
            hasTag = nmsItem.getMethod("hasTag");
            tagConstructor = nbtTag.getConstructor();
            tagSetString = nbtTag.getMethod("setString", String.class, String.class);
            tagGetString = nbtTag.getMethod("getString", String.class);
            nbtReady = true;
        } catch (Throwable ignored) {
            nbtReady = false;
        }
    }

    private ItemStackFactory() {
    }

    /**
     * NBT 方案是否可用.
     */
    public static boolean nbtReady() {
        return nbtReady;
    }

    public static ItemStack create(SpecialItem item, int amount) {
        String name = Util.color(item.name());
        List<String> lore = new ArrayList<>(Util.color(item.lore()));
        lore.add(Util.color("&7右键使用"));
        // 背包里显示什么由 items.<id>.item 决定, 放出来的是什么由 options.block 决定, 两者互不影响
        org.bukkit.Material icon = cn.mcyyt.sbedwarsitem.Config.itemMaterial(item.id(), item.material());
        int iconData = cn.mcyyt.sbedwarsitem.Config.itemData(item.id(), item.data());
        ItemStack stack = Util.item(icon, amount, iconData, name, lore);
        if (nbtReady) {
            return tag(stack, item.id());
        }
        // 退化方案: 名字后缀
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName((meta.hasDisplayName() ? meta.getDisplayName() : name) + ID_MARK + item.id());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static String readId(ItemStack stack) {
        if (stack == null || stack.getType() == org.bukkit.Material.AIR) {
            return null;
        }
        if (nbtReady) {
            String id = readTag(stack);
            if (id != null && !id.isEmpty()) {
                return id;
            }
        }
        if (!stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return null;
        }
        String name = meta.getDisplayName();
        int index = name.lastIndexOf('#');
        if (index < 0 || index + 1 >= name.length()) {
            return null;
        }
        return name.substring(index + 1).trim();
    }

    private static ItemStack tag(ItemStack stack, String id) {
        try {
            Object nms = asNMSCopy.invoke(null, stack);
            Object tag = Boolean.TRUE.equals(hasTag.invoke(nms)) ? getTag.invoke(nms) : tagConstructor.newInstance();
            if (tag == null) {
                tag = tagConstructor.newInstance();
            }
            tagSetString.invoke(tag, NBT_KEY, id);
            setTag.invoke(nms, tag);
            return (ItemStack) asBukkitCopy.invoke(null, nms);
        } catch (Throwable throwable) {
            nbtReady = false;
            Util.log("NBT 标记失败, 改用名字后缀方案: " + throwable);
            return stack;
        }
    }

    private static String readTag(ItemStack stack) {
        try {
            Object nms = asNMSCopy.invoke(null, stack);
            Object tag = getTag.invoke(nms);
            if (tag == null) {
                return null;
            }
            return (String) tagGetString.invoke(tag, NBT_KEY);
        } catch (Throwable throwable) {
            return null;
        }
    }
}
