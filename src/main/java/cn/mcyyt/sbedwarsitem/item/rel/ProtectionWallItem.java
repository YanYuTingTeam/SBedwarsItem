package cn.mcyyt.sbedwarsitem.item.rel;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.PlacedBlocks;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.Team;
import org.screamingsandals.bedwars.api.game.Game;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * protection_wall: 在面前立一堵墙, 挡住敌人/箭矢.
 *
 * 可配置参数(items.protection_wall.options):
 *   width               - 宽度(格), 默认 5(rel) / 4(hyt)
 *   height              - 高度(格), 默认 3(rel) / 4(hyt)
 *   distance            - 离玩家多少格, 默认 2
 *   block               - 方块材质, 默认 BRICK(rel) / SANDSTONE(hyt)
 *   data                - 方块 data 值, 默认 0
 *   duration            - 多少秒后消失, 0 = 不消失(默认 0)
 *   can-break           - 是否允许玩家挖掉, 默认 false
 *   can-explode         - 是否允许被爆炸破坏, 默认 true
 *   spawn-protect-range - 出生点保护半径(格), 默认 3.0; 0 = 关闭检测
 */
public class ProtectionWallItem extends AbstractItem {

    public ProtectionWallItem() {
        this("protection_wall", "rel");
    }

    protected ProtectionWallItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.BRICK;
    }

    // ---- 不同版本可以覆盖的默认值 ----

    protected int defaultWidth() {
        return 5;
    }

    protected int defaultHeight() {
        return 3;
    }

    protected int defaultDistance() {
        return 2;
    }

    protected Material defaultBlock() {
        return Material.BRICK;
    }

    protected boolean defaultCanBreak() {
        return false;
    }

    protected boolean defaultCanExplode() {
        return true;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        try {
            final int width = Math.max(1, Math.min(15, Config.optionInt(id, "width", defaultWidth())));
            final int height = Math.max(1, Math.min(10, Config.optionInt(id, "height", defaultHeight())));
            final int distance = Math.max(1, Math.min(8, Config.optionInt(id, "distance", defaultDistance())));
            final Material blockMaterial = Config.optionMaterial(id, "block", defaultBlock());
            final byte data = (byte) Math.max(0, Config.optionInt(id, "data", 0));
            final int duration = Math.max(0, Config.optionInt(id, "duration", 0));
            final boolean canBreak = Config.optionBool(id, "can-break", defaultCanBreak());
            final boolean canExplode = Config.optionBool(id, "can-explode", defaultCanExplode());
            final double spawnProtectRange = resolveSpawnProtectRange();

            final List<Location> spawns = collectTeamSpawns(game);
            if (spawnProtectRange > 0.0D && isNearAnySpawn(player.getLocation(), spawns, spawnProtectRange)) {
                msg(player, "&c不能在出生点保护范围内放置" + name());
                return false;
            }

            final BlockFace facing = yawToFace(player.getLocation().getYaw());
            final BlockFace side = rotate(facing);
            org.bukkit.util.Vector horizontal = player.getLocation().getDirection().setY(0);
            if (horizontal.lengthSquared() < 1.0E-6D) {
                horizontal = new org.bukkit.util.Vector(facing.getModX(), 0, facing.getModZ());
            } else {
                horizontal.normalize();
            }
            final Location center = player.getLocation().clone().add(horizontal.multiply(distance));

            // 先计算整面墙的所有方块位置, 只要有任意一格落在出生点保护范围内, 整面墙都不生成
            final List<Block> targets = new ArrayList<Block>(width * height);
            int start = -((width - 1) / 2);
            for (int w = 0; w < width; w++) {
                int offset = start + w;
                for (int h = 0; h < height; h++) {
                    Block target = center.clone()
                            .add(side.getModX() * offset, h, side.getModZ() * offset)
                            .getBlock();
                    if (spawnProtectRange > 0.0D
                            && isNearAnySpawn(target.getLocation().add(0.5D, 0.0D, 0.5D), spawns, spawnProtectRange)) {
                        msg(player, "&c墙体部分位于出生点保护范围内, 无法放置" + name());
                        return false;
                    }
                    targets.add(target);
                }
            }

            int placed = 0;
            for (Block target : targets) {
                if (!place(target, blockMaterial, data)) {
                    continue;
                }
                placed++;
                PlacedBlocks.add(target, canBreak, canExplode);
                try {
                    if (game != null && game.getRegion() != null) {
                        game.getRegion().addBuiltDuringGame(target.getLocation());
                    }
                } catch (Throwable ignored) {
                }
                if (duration > 0) {
                    clearLater(target, blockMaterial, duration * 20L);
                }
            }

            if (placed <= 0) {
                msg(player, "&c这里没有空间放置" + name());
                return false;
            }
            genMsg(player, "&a已生成" + name());
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("protection_wall 使用时出错: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    /**
     * 解析出生点保护半径:
     * 优先读 items.protection_wall.options.spawn-protect-range (默认 3.0, <= 0 表示关闭).
     * 若安装了 SBedwarsAddon 且开启了 spawn_no_build.spawn, 取两者较大值以保证不突破出生点保护.
     */
    protected double resolveSpawnProtectRange() {
        double configured = Config.optionDouble(id, "spawn-protect-range", 3.0D);
        if (configured <= 0.0D) {
            return 0.0D;
        }
        double addonRange = readAddonSpawnProtectRange();
        return Math.max(configured, addonRange);
    }

    private double readAddonSpawnProtectRange() {
        try {
            if (Bukkit.getPluginManager().getPlugin("SBedwarsAddon") == null) {
                return 0.0D;
            }
            Class<?> cfgClass = Class.forName("cn.mcyyt.sbedwarsaddon.config.Config");
            Field enabledField = cfgClass.getField("spawn_no_build_spawn_enabled");
            if (!enabledField.getBoolean(null)) {
                return 0.0D;
            }
            Field rangeField = cfgClass.getField("spawn_no_build_spawn_range");
            return rangeField.getInt(null);
        } catch (Throwable ignored) {
            return 0.0D;
        }
    }

    protected List<Location> collectTeamSpawns(Game game) {
        List<Location> spawns = new ArrayList<Location>();
        if (game == null) {
            return spawns;
        }
        try {
            List<RunningTeam> runningTeams = game.getRunningTeams();
            if (runningTeams != null) {
                for (RunningTeam team : runningTeams) {
                    if (team != null && team.getTeamSpawn() != null) {
                        spawns.add(team.getTeamSpawn());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (spawns.isEmpty()) {
            try {
                List<Team> availableTeams = game.getAvailableTeams();
                if (availableTeams != null) {
                    for (Team team : availableTeams) {
                        if (team != null && team.getTeamSpawn() != null) {
                            spawns.add(team.getTeamSpawn());
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return spawns;
    }

    protected boolean isNearAnySpawn(Location loc, List<Location> spawns, double range) {
        if (loc == null || loc.getWorld() == null || spawns == null || spawns.isEmpty() || range <= 0.0D) {
            return false;
        }
        double rangeSq = range * range;
        for (Location spawn : spawns) {
            if (spawn == null || spawn.getWorld() == null || !spawn.getWorld().equals(loc.getWorld())) {
                continue;
            }
            double dx = loc.getX() - spawn.getX();
            double dy = loc.getY() - spawn.getY();
            double dz = loc.getZ() - spawn.getZ();
            if (dx * dx + dy * dy + dz * dz <= rangeSq) {
                return true;
            }
        }
        return false;
    }

    /** 玩家朝向 -> 水平方向(墙的法线). */
    protected BlockFace yawToFace(float yaw) {
        double rotation = ((yaw % 360) + 360) % 360;
        if (rotation < 45 || rotation >= 315) {
            return BlockFace.SOUTH;
        }
        if (rotation < 135) {
            return BlockFace.WEST;
        }
        if (rotation < 225) {
            return BlockFace.NORTH;
        }
        return BlockFace.EAST;
    }

    /** 沿墙延伸的方向(垂直于法线). */
    protected BlockFace rotate(BlockFace facing) {
        switch (facing) {
            case NORTH:
                return BlockFace.EAST;
            case SOUTH:
                return BlockFace.WEST;
            case EAST:
                return BlockFace.SOUTH;
            case WEST:
                return BlockFace.NORTH;
            default:
                return BlockFace.EAST;
        }
    }
}
