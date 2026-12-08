package cn.mcyyt.sbedwarsitem.util;

import org.bukkit.Location;
import org.bukkit.block.Block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 记录插件放出来的方块, 用来控制"能不能被玩家挖"和"能不能被爆炸破坏".
 *
 * 每个方块记录:
 *   canBreak   - 玩家能不能挖掉(默认 false, 即挖不了)
 *   canExplode - TNT/苦力怕的爆炸能不能把它炸掉(默认 true, 即可炸)
 */
public final class PlacedBlocks {

    public static final class Entry {
        public final boolean canBreak;
        public final boolean canExplode;

        Entry(boolean canBreak, boolean canExplode) {
            this.canBreak = canBreak;
            this.canExplode = canExplode;
        }
    }

    private static final Map<String, Entry> BLOCKS = new ConcurrentHashMap<>();

    private PlacedBlocks() {
    }

    public static void add(Block block, boolean canBreak, boolean canExplode) {
        if (block == null) {
            return;
        }
        BLOCKS.put(key(block.getLocation()), new Entry(canBreak, canExplode));
    }

    public static boolean isPlaced(Block block) {
        return block != null && BLOCKS.containsKey(key(block.getLocation()));
    }

    public static boolean canBreak(Block block) {
        Entry entry = block == null ? null : BLOCKS.get(key(block.getLocation()));
        return entry == null || entry.canBreak;
    }

    public static boolean canExplode(Block block) {
        Entry entry = block == null ? null : BLOCKS.get(key(block.getLocation()));
        return entry == null || entry.canExplode;
    }

    public static void remove(Block block) {
        if (block != null) {
            BLOCKS.remove(key(block.getLocation()));
        }
    }

    public static void clear() {
        BLOCKS.clear();
    }

    /**
     * 对局结束时清理指定世界内由本插件放置的所有方块(守卫墙/救援平台/搭桥蛋/防爆玻璃/陷阱/弹出塔),
     * 防止在 bungee.serverRestart: false (单服多局不重启)模式下残留到下一局.
     */
    public static int clearWorld(org.bukkit.World world) {
        if (world == null) {
            return 0;
        }
        String prefix = world.getName() + ":";
        int cleared = 0;
        java.util.Iterator<Map.Entry<String, Entry>> it = BLOCKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Entry> entry = it.next();
            String key = entry.getKey();
            if (!key.startsWith(prefix)) {
                continue;
            }
            it.remove();
            String[] parts = key.split(":");
            if (parts.length != 4) {
                continue;
            }
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    world.loadChunk(x >> 4, z >> 4, false);
                }
                Block block = world.getBlockAt(x, y, z);
                if (block.getType() != org.bukkit.Material.AIR) {
                    block.setType(org.bukkit.Material.AIR, false);
                }
                cleared++;
            } catch (Throwable ignored) {
            }
        }
        return cleared;
    }

    /**
     * 取某个位置附近由本插件放置的方块.
     * 爆炸时用到: 砖头/砂岩抗爆值很高, 原版爆炸不会把它们算进 blockList,
     * 所以需要我们自己把它们补进去, 否则守卫墙永远炸不掉.
     */
    public static java.util.List<Block> nearby(Location center, double radius, boolean explodeOnly) {
        java.util.List<Block> result = new java.util.ArrayList<>();
        if (center == null || center.getWorld() == null) {
            return result;
        }
        String worldName = center.getWorld().getName();
        double radiusSquared = radius * radius;
        for (Map.Entry<String, Entry> mapEntry : BLOCKS.entrySet()) {
            if (explodeOnly && !mapEntry.getValue().canExplode) {
                continue;
            }
            String[] parts = mapEntry.getKey().split(":");
            if (parts.length != 4 || !parts[0].equals(worldName)) {
                continue;
            }
            int x;
            int y;
            int z;
            try {
                x = Integer.parseInt(parts[1]);
                y = Integer.parseInt(parts[2]);
                z = Integer.parseInt(parts[3]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            double distanceSquared = center.distanceSquared(new Location(center.getWorld(), x + 0.5D, y + 0.5D, z + 0.5D));
            if (distanceSquared <= radiusSquared) {
                result.add(center.getWorld().getBlockAt(x, y, z));
            }
        }
        return result;
    }

    private static String key(Location location) {
        return location.getWorld().getName() + ":" + location.getBlockX() + ":"
                + location.getBlockY() + ":" + location.getBlockZ();
    }
}
