package cn.mcyyt.sbedwarsitem.util;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 记录"这个 TNT / 火球是谁放的、能炸谁、炸多少伤害".
 *
 * 对应 config.yml:
 *   damage-self        - 是否会伤到自己(默认 false)
 *   same-team-damage   - 是否会伤到队友(默认 false)
 *   damage             - 固定伤害(默认 0 = 用原版爆炸伤害)
 *   kill-distance      - 这个距离内直接秒杀(默认 0 = 关闭)
 *   block-damage       - 爆炸是否破坏方块(默认 true)
 */
public final class EntityTracker {

    public static final String META = "SBedwarsItemOwner";

    private static final Map<UUID, Info> INFO = new ConcurrentHashMap<>();

    private EntityTracker() {
    }

    public static final class Info {

        public final String ownerName;
        public final String itemId;
        public final boolean damageSelf;
        public final boolean sameTeamDamage;
        public final double damage;
        public final double killDistance;
        public final boolean blockDamage;

        Info(String ownerName, String itemId, boolean damageSelf, boolean sameTeamDamage,
             double damage, double killDistance, boolean blockDamage) {
            this.ownerName = ownerName;
            this.itemId = itemId;
            this.damageSelf = damageSelf;
            this.sameTeamDamage = sameTeamDamage;
            this.damage = damage;
            this.killDistance = killDistance;
            this.blockDamage = blockDamage;
        }
    }

    public static void tag(Entity entity, Player owner, String itemId, boolean damageSelf,
                           boolean sameTeamDamage, double damage, double killDistance, boolean blockDamage) {
        if (entity == null || owner == null) {
            return;
        }
        entity.setMetadata(META, new FixedMetadataValue(cn.mcyyt.sbedwarsitem.Main.getInstance(), owner.getName()));
        INFO.put(entity.getUniqueId(), new Info(owner.getName(), itemId, damageSelf,
                sameTeamDamage, damage, killDistance, blockDamage));
    }

    public static Info get(Entity entity) {
        if (entity == null) {
            return null;
        }
        return INFO.get(entity.getUniqueId());
    }

    public static void forget(Entity entity) {
        if (entity != null) {
            INFO.remove(entity.getUniqueId());
        }
    }

    /**
     * 清理已经不在世界里的实体记录, 防止 map 越积越大.
     */
    public static void cleanup() {
        java.util.Set<UUID> alive = new java.util.HashSet<>();
        for (org.bukkit.World world : org.bukkit.Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                alive.add(entity.getUniqueId());
            }
        }
        INFO.keySet().retainAll(alive);
    }
}
