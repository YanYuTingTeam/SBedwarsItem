package cn.mcyyt.sbedwarsitem.command;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.screamingsandals.bedwars.api.BedwarsAPI;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * 兼容老 BedwarsItem 插件的两个刷怪指令:
 *   /spawnzombies [地图]       -> 每队出生点附近刷僵尸(默认 2 只)
 *   /spawnpigzombies [地图]    -> 地图中心刷僵尸猪人(默认 3 只)
 *
 * 数量与是否带装备都可以在 config.yml 的 mobs 段配置.
 */
public class SpawnMobsCommand implements CommandExecutor {

    private final boolean pigZombie;

    public SpawnMobsCommand(boolean pigZombie) {
        this.pigZombie = pigZombie;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("sbedwarsitem.admin")) {
            Util.msg(sender, "&c你没有权限使用这个指令");
            return true;
        }

        Game game = resolveGame(sender, args);
        if (game == null) {
            Util.msg(sender, "&c找不到地图, 用法: /" + label + " [地图名]");
            return true;
        }

        if (pigZombie) {
            return spawnPigZombies(sender, game);
        }
        return spawnZombies(sender, game);
    }

    private Game resolveGame(CommandSender sender, String[] args) {
        BedwarsAPI api = BedwarsAPI.getInstance();
        if (args.length > 0) {
            return api.getGameByName(args[0]);
        }
        if (sender instanceof Player) {
            return api.getGameOfPlayer((Player) sender);
        }
        return null;
    }

    private boolean spawnZombies(CommandSender sender, Game game) {
        int count = Math.max(1, Config.getInt("mobs.zombie-count", 2));
        int spawned = 0;
        for (RunningTeam team : game.getRunningTeams()) {
            Location spawn = team.getTeamSpawn();
            if (spawn == null || spawn.getWorld() == null) {
                continue;
            }
            Location base = towardCenter(game, spawn.clone(), 3.0D);
            for (int i = 0; i < count; i++) {
                Location at = offset(base, i);
                Zombie zombie = (Zombie) at.getWorld().spawnEntity(at, EntityType.ZOMBIE);
                if (zombie != null) {
                    zombie.setCustomName(Util.color("&2" + team.getName() + " 僵尸"));
                    zombie.setCustomNameVisible(false);
                    spawned++;
                }
            }
        }
        Util.msg(sender, "&a已在地图 &e" + game.getName() + " &a的各队出生点刷出 &e" + spawned + " &a只僵尸");
        return true;
    }

    private boolean spawnPigZombies(CommandSender sender, Game game) {
        int count = Math.max(1, Config.getInt("mobs.pig-zombie-count", 3));
        Location center = gameCenter(game);
        if (center == null) {
            Util.msg(sender, "&c这张地图没有设置区域, 无法计算中心点");
            return true;
        }
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            Location at = offset(center, i);
            PigZombie pig = (PigZombie) at.getWorld().spawnEntity(at, EntityType.PIG_ZOMBIE);
            if (pig != null) {
                pig.setCustomName(Util.color("&c僵尸猪人"));
                pig.setCustomNameVisible(false);
                spawned++;
            }
        }
        Util.msg(sender, "&a已在地图 &e" + game.getName() + " &a的中心刷出 &e" + spawned + " &a只僵尸猪人");
        return true;
    }

    private Location gameCenter(Game game) {
        Location pos1 = game.getPos1();
        Location pos2 = game.getPos2();
        if (pos1 == null || pos2 == null) {
            return null;
        }
        World world = pos1.getWorld();
        if (world == null) {
            return null;
        }
        return new Location(world,
                (pos1.getX() + pos2.getX()) / 2.0D,
                (pos1.getY() + pos2.getY()) / 2.0D + 1.0D,
                (pos1.getZ() + pos2.getZ()) / 2.0D);
    }

    private Location towardCenter(Game game, Location from, double distance) {
        Location center = gameCenter(game);
        if (center == null || center.getWorld() != from.getWorld()) {
            return from;
        }
        double dx = center.getX() - from.getX();
        double dz = center.getZ() - from.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            return from;
        }
        return from.add(dx / length * distance, 0, dz / length * distance);
    }

    private Location offset(Location base, int index) {
        double angle = index * 1.2D;
        return new Location(base.getWorld(),
                base.getX() + Math.cos(angle) * 1.5D,
                base.getY(),
                base.getZ() + Math.sin(angle) * 1.5D);
    }
}
