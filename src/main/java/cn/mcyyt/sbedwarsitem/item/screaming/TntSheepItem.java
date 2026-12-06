package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.Main;
import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.EntityTracker;
import cn.mcyyt.sbedwarsitem.util.SheepAi;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.screamingsandals.bedwars.api.game.Game;

/**
 * tnt_sheep: 召唤一只队伍颜色的羊, 羊身上驮着 TNT, 追着最近的敌人跑, 引信到时爆炸.
 * 爆炸后羊直接消失, 不会掉羊肉/羊毛(和 ScreamingBedwars 的表现一致).
 *
 * 可配置参数(都在 config.yml 的 items.tnt_sheep.options 下):
 *   fuse-seconds      - 引信秒数, 默认 8
 *   damage            - 爆炸威力(等于 TNT 的 yield), 默认 4.0
 *   fixed-damage      - 固定爆炸伤害(0 = 使用原版爆炸伤害), 默认 0
 *   speed             - 追赶速度(<=1.0 按原版移速属性算; >1.0 按格/秒换算), 默认 6.0
 *   follow-range      - 索敌范围(格), 默认 32
 *   team-color        - 羊是否染成队伍颜色, 默认 true
 *   invulnerable      - 羊是否无敌, 默认 true
 *   use-ai            - 是否用原版寻路 AI 追人, 默认 true
 *   ai-retarget-ticks - 多少 tick 重新索敌一次, 默认 10
 *   fallback-teleport - AI 卡住超过 2 秒时是否轻推脱困, 默认 true
 */
public class TntSheepItem extends AbstractItem {

    public static final String META_SHEEP = "SBedwarsItemSheep";
    public static final String META_INVULNERABLE = "SBedwarsItemSheepInvulnerable";

    public TntSheepItem() {
        this("tnt_sheep", "screaming");
    }

    protected TntSheepItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.MONSTER_EGG;
    }

    @Override
    public int data() {
        return 91;
    }

    @Override
    public boolean use(final Player player, final Game game) {
        try {
            final int fuseSeconds = Math.max(1, Config.optionInt(id, "fuse-seconds", 8));
            final double power = Math.max(0.5D, Config.optionDouble(id, "damage", 4.0D));
            final double fixedDamage = Math.max(0.0D, Config.optionDouble(id, "fixed-damage", 0.0D));
            final double speed = Math.max(0.15D, Config.optionDouble(id, "speed", 6.0D));
            final double followRange = Math.max(4.0D, Config.optionDouble(id, "follow-range", 32.0D));
            final boolean teamColor = Config.optionBool(id, "team-color", true);
            final boolean invulnerable = Config.optionBool(id, "invulnerable", true);
            final boolean useAi = Config.optionBool(id, "use-ai", true);
            final int retargetTicks = Math.max(2, Config.optionInt(id, "ai-retarget-ticks", 10));
            final boolean fallbackUnstuck = Config.optionBool(id, "fallback-teleport", true);

            final Location spawn = lift(player.getLocation().clone());
            final Player initialTarget = nearestEnemy(game, player, spawn, followRange);
            if (initialTarget == null) {
                msg(player, Config.lang("message.no-target", "&c没有找到目标"));
                return false;
            }

            final Sheep sheep = player.getWorld().spawn(spawn, Sheep.class);
            if (sheep == null) {
                return false;
            }
            sheep.setAdult();
            sheep.setSilent(true);
            sheep.setInvulnerable(invulnerable);
            sheep.setRemoveWhenFarAway(false);
            sheep.setCustomNameVisible(false);
            sheep.setColor(teamColor ? Util.teamDyeColor(game, player) : org.bukkit.DyeColor.WHITE);
            sheep.setMetadata(META_SHEEP, new FixedMetadataValue(Main.getInstance(), id));
            sheep.setMetadata(META_INVULNERABLE, new FixedMetadataValue(Main.getInstance(), invulnerable));

            // 兼容 ScreamingBedwars 风格的小数移速(如 0.25)和 格/秒 风格(如 6.0 -> 0.33)
            final double movementSpeed = speed <= 1.0D
                    ? Math.max(0.15D, speed)
                    : Math.min(0.55D, Math.max(0.15D, speed * 0.055D));

            sheep.setAI(useAi);
            sheep.setGravity(true);
            applyAttribute(sheep, Attribute.GENERIC_FOLLOW_RANGE, followRange);
            applyAttribute(sheep, Attribute.GENERIC_MOVEMENT_SPEED, movementSpeed);
            final boolean goalReady = useAi && SheepAi.install(sheep, 1.2D);
            if (goalReady) {
                sheep.setTarget(initialTarget);
            } else if (useAi) {
                Util.log("tnt_sheep 无法注入寻路目标(服务端版本?), 退回速度推动模式");
            }

            if (Config.debug) {
                Util.debug("tnt_sheep 已生成于 " + format(spawn)
                        + ", 初始目标=" + initialTarget.getName()
                        + ", 队伍=" + (Util.runningTeam(game, player) == null ? "未知"
                        : Util.runningTeam(game, player).getName())
                        + ", movementSpeed=" + String.format("%.3f", movementSpeed)
                        + ", goalReady=" + goalReady);
            }

            final TNTPrimed tnt = player.getWorld().spawn(spawn, TNTPrimed.class);
            if (tnt != null) {
                tnt.setFuseTicks(fuseSeconds * 20);
                tnt.setYield((float) power);
                tnt.setIsIncendiary(false);
                tnt.setInvulnerable(true);
                sheep.addPassenger(tnt);
            }

            // 爆炸伤害规则: 默认不伤自己、不伤队友, fixedDamage=0 时走原版按威力计算的爆炸伤害
            final boolean damageSelf = Config.optionBool(id, "damage-self", false);
            final boolean sameTeamDamage = Config.optionBool(id, "same-team-damage", false);
            final double killDistance = Config.optionDouble(id, "kill-distance", 0.0D);
            final boolean blockBreaking = Config.optionBool(id, "block-breaking", true);
            if (tnt != null) {
                EntityTracker.tag(tnt, player, id, damageSelf, sameTeamDamage, fixedDamage, killDistance, blockBreaking);
            }

            final long fuseTicks = fuseSeconds * 20L;
            final boolean[] done = {false};
            final int[] tick = {0};
            final Location[] lastPos = {sheep.getLocation().clone()};
            final int[] stuckTicks = {0};
            final boolean debug = Config.debug;

            final BukkitTask[] moveTask = new BukkitTask[1];
            moveTask[0] = repeat(new Runnable() {
                @Override
                public void run() {
                    if (done[0]) {
                        if (moveTask[0] != null) {
                            moveTask[0].cancel();
                        }
                        return;
                    }
                    // 若羊被打死(invulnerable: false), 取消任务并拆除 TNT
                    if (!sheep.isValid() || sheep.isDead()) {
                        done[0] = true;
                        if (tnt != null && tnt.isValid()) {
                            tnt.remove();
                        }
                        if (moveTask[0] != null) {
                            moveTask[0].cancel();
                        }
                        return;
                    }
                    tick[0]++;
                    try {
                        // 确保 TNT 一直骑在羊身上
                        if (tnt != null && tnt.isValid() && !sheep.getPassengers().contains(tnt)) {
                            sheep.addPassenger(tnt);
                        }

                        Player target = nearestEnemy(game, player, sheep.getLocation(), followRange);
                        if (target == null) {
                            if (goalReady) {
                                sheep.setTarget(null);
                            }
                            return;
                        }

                        if (goalReady) {
                            if (tick[0] % retargetTicks == 0 || sheep.getTarget() == null || !sheep.getTarget().equals(target)) {
                                sheep.setTarget(target);
                            }
                            // 卡住兜底: 连续 30 tick 几乎没移动且离目标 > 2.5 格, 给一个朝目标的小跳跃脱困
                            if (fallbackUnstuck && tick[0] % 10 == 0) {
                                Location now = sheep.getLocation();
                                if (now.getWorld() == lastPos[0].getWorld() && now.distanceSquared(lastPos[0]) < 0.16D) {
                                    stuckTicks[0] += 10;
                                    if (stuckTicks[0] >= 30 && now.distanceSquared(target.getLocation()) > 6.25D) {
                                        Vector dir = target.getLocation().toVector().subtract(now.toVector());
                                        dir.setY(0);
                                        if (dir.lengthSquared() > 0.01D) {
                                            dir.normalize().multiply(0.35D).setY(0.42D);
                                            sheep.setVelocity(dir);
                                        }
                                        stuckTicks[0] = 0;
                                    }
                                } else {
                                    stuckTicks[0] = 0;
                                }
                                lastPos[0] = now.clone();
                            }
                        } else {
                            // 兜底: 服务端不支持注入寻路时, 用速度推动(每 2 tick 一次)
                            if (tick[0] % 2 == 0) {
                                Location now = sheep.getLocation();
                                Vector dir = target.getLocation().toVector().subtract(now.toVector());
                                dir.setY(0);
                                if (dir.lengthSquared() > 0.01D) {
                                    double push = Math.min(0.6D, Math.max(0.25D, movementSpeed * 1.2D));
                                    Vector vel = dir.normalize().multiply(push);
                                    vel.setY(sheep.getVelocity().getY());
                                    if (sheep.isOnGround() && isBlockedAhead(now, dir)) {
                                        vel.setY(0.42D);
                                    }
                                    sheep.setVelocity(vel);
                                }
                            }
                        }

                        if (debug && tick[0] % 20 == 0) {
                            Util.debug("tnt_sheep 追踪 " + target.getName()
                                    + " 羊在 " + format(sheep.getLocation())
                                    + " 距离 " + String.format("%.1f", sheep.getLocation().distance(target.getLocation()))
                                    + (goalReady ? " (原版寻路)" : " (速度推动)"));
                        }
                    } catch (Throwable throwable) {
                        Util.log("tnt_sheep 移动时出错: " + throwable);
                        if (Config.debug) {
                            throwable.printStackTrace();
                        }
                    }
                }
            }, 1L, 1L);

            // 引信结束前一 tick: 先把羊拿走(不掉落), TNT 随后自然爆炸
            later(new Runnable() {
                @Override
                public void run() {
                    done[0] = true;
                    if (moveTask[0] != null) {
                        moveTask[0].cancel();
                    }
                    if (sheep.isValid()) {
                        sheep.eject();
                        sheep.remove();
                    }
                }
            }, Math.max(1L, fuseTicks - 1L));

            // 兜底: 若干 tick 后把残留实体清掉
            later(new Runnable() {
                @Override
                public void run() {
                    if (sheep.isValid()) {
                        sheep.remove();
                    }
                    if (tnt != null && tnt.isValid()) {
                        tnt.remove();
                    }
                }
            }, fuseTicks + 40L);

            genMsg(player, "&c" + name() + " &7已放出, &e" + fuseSeconds + " &7秒后爆炸");
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("tnt_sheep 使用时出错: " + throwable);
            if (Config.debug) {
                throwable.printStackTrace();
            }
            return false;
        }
    }

    private boolean isBlockedAhead(Location now, Vector horizontalDir) {
        Vector step = horizontalDir.clone().normalize().multiply(0.8D);
        Material ahead = now.clone().add(step.getX(), 0.2D, step.getZ()).getBlock().getType();
        return ahead.isSolid();
    }

    private void applyAttribute(Sheep sheep, Attribute attribute, double value) {
        try {
            AttributeInstance instance = sheep.getAttribute(attribute);
            if (instance != null) {
                instance.setBaseValue(value);
            }
        } catch (Throwable ignored) {
        }
    }

    private String format(Location location) {
        return location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ();
    }

    private Player nearestEnemy(Game game, Player owner, Location origin, double range) {
        Player best = null;
        double bestDistance = range * range;
        for (Player enemy : enemies(game, owner)) {
            if (enemy == null || enemy.getWorld() != origin.getWorld()) {
                continue;
            }
            double distance = enemy.getLocation().distanceSquared(origin);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = enemy;
            }
        }
        return best;
    }

    /** 出生点如果卡在方块里, 往上抬到能站的位置. */
    private Location lift(Location location) {
        Location result = location.clone();
        for (int i = 0; i < 4; i++) {
            if (passable(result)) {
                return result;
            }
            result.add(0, 1, 0);
        }
        return location.clone();
    }

    private boolean passable(Location location) {
        if (!location.getChunk().isLoaded()) {
            location.getChunk().load();
        }
        Material feet = location.getBlock().getType();
        Material head = location.clone().add(0, 1, 0).getBlock().getType();
        return !feet.isSolid() && !head.isSolid();
    }
}
