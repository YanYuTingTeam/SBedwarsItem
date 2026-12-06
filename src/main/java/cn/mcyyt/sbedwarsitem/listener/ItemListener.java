package cn.mcyyt.sbedwarsitem.listener;

import cn.mcyyt.sbedwarsitem.Config;
import cn.mcyyt.sbedwarsitem.item.ItemStackFactory;
import cn.mcyyt.sbedwarsitem.item.Items;
import cn.mcyyt.sbedwarsitem.item.rel.WarpPowderItem;
import cn.mcyyt.sbedwarsitem.item.screaming.ScreamingWarpPowderItem;
import cn.mcyyt.sbedwarsitem.util.EntityTracker;
import cn.mcyyt.sbedwarsitem.util.PlacedBlocks;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.screamingsandals.bedwars.api.RunningTeam;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.Iterator;

/**
 * 右键使用道具 + 插件方块的挖掘/爆炸保护 + 自制 TNT/火球的伤害规则.
 */
public class ItemListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack stack = event.getItem();
        if (stack == null || stack.getType() == Material.AIR) {
            return;
        }
        // BedwarsRel 传送粉取消用荧石粉: 右键取消传送并归还物品
        if (WarpPowderItem.isCancelItem(stack)) {
            if (WarpPowderItem.cancelSession(event.getPlayer().getUniqueId(), false, true)) {
                event.setCancelled(true);
            }
            return;
        }
        if (ItemStackFactory.readId(stack) == null) {
            return;
        }
        event.setCancelled(true);
        Items.use(event.getPlayer(), stack);
    }

    /** 守卫墙等方块: can-break: false 时玩家挖不掉. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!PlacedBlocks.isPlaced(block)) {
            return;
        }
        if (!PlacedBlocks.canBreak(block)) {
            event.setCancelled(true);
        } else {
            PlacedBlocks.remove(block);
        }
    }

    /** 守卫墙/防爆玻璃: can-explode: false 时爆炸炸不掉(从爆炸列表里移除). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        Entity source = event.getEntity();
        EntityTracker.Info info = EntityTracker.get(source);

        // 道具 TNT / 火球配置了 block-breaking: false 时直接清空方块列表
        if (info != null && !info.blockDamage) {
            event.blockList().clear();
            EntityTracker.forget(source);
            return;
        }
        if (event.blockList().isEmpty()) {
            // 即便如此, 抗爆方块(守卫墙的砖头/砂岩)本来就不会进列表,
            // 这里补回来, 保证"能炸"的守卫墙真的会被炸掉
            forceBreakWalls(event, info == null ? 4.0D : Math.max(4.0D, 8.0D));
            EntityTracker.forget(source);
            return;
        }

        // 防爆玻璃: 所有玻璃都免疫爆炸(可在 config.yml 的 items.explosion_proof.options.all-glass 关掉)
        boolean allGlass = Config.optionBool("explosion_proof", "all-glass", true);

        Iterator<Block> iterator = event.blockList().iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            if (allGlass && (block.getType() == Material.GLASS || block.getType() == Material.STAINED_GLASS
                    || block.getType() == Material.THIN_GLASS || block.getType() == Material.STAINED_GLASS_PANE)) {
                iterator.remove();
                continue;
            }
            if (PlacedBlocks.isPlaced(block) && !PlacedBlocks.canExplode(block)) {
                iterator.remove();
            }
        }
        // 再把"能炸"的抗爆方块(守卫墙)补进列表, 否则原版爆炸算不动砖头/砂岩
        forceBreakWalls(event, 6.0D);
        EntityTracker.forget(source);
    }

    /** 把爆炸范围内"允许被炸"的插件方块强行加进爆炸列表. */
    private void forceBreakWalls(EntityExplodeEvent event, double radius) {
        for (Block block : PlacedBlocks.nearby(event.getLocation(), radius, true)) {
            if (block.getType() == Material.AIR) {
                continue;
            }
            if (!event.blockList().contains(block)) {
                event.blockList().add(block);
            }
        }
    }

    /** TNT 羊被打死时不掉羊肉/羊毛. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSheepDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        if (event.getEntity().hasMetadata("SBedwarsItemSheep")) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    /** TNT 羊伤害处理: 仅在 invulnerable=true 时免疫伤害, false 时允许被玩家击杀. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSheepDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (!event.getEntity().hasMetadata("SBedwarsItemSheep")) {
            return;
        }
        boolean invulnerable = true;
        if (event.getEntity().hasMetadata("SBedwarsItemSheepInvulnerable")) {
            for (org.bukkit.metadata.MetadataValue mv : event.getEntity().getMetadata("SBedwarsItemSheepInvulnerable")) {
                invulnerable = mv.asBoolean();
                break;
            }
        }
        if (invulnerable) {
            event.setCancelled(true);
            if (event.getEntity() instanceof org.bukkit.entity.LivingEntity) {
                org.bukkit.entity.LivingEntity living = (org.bukkit.entity.LivingEntity) event.getEntity();
                living.setNoDamageTicks(20);
            }
        }
    }

    /** 禁止右键剪毛/染色/喂食 TNT 羊. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSheepInteract(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        Entity clicked = event.getRightClicked();
        Entity vehicle = clicked.getVehicle();
        if (clicked.hasMetadata("SBedwarsItemSheep")
                || (vehicle != null && vehicle.hasMetadata("SBedwarsItemSheep"))) {
            event.setCancelled(true);
        }
    }

    /**
     * 自制 TNT / 火球的伤害规则:
     *  - damage-self: false 时不伤害放的人
     *  - same-team-damage: false 时不伤害队友
     *  - kill-distance: 这个距离内直接秒杀
     *  - damage: 固定伤害
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplosionDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Entity damager = event.getDamager();
        if (!(damager instanceof org.bukkit.entity.TNTPrimed) && !(damager instanceof Projectile)) {
            return;
        }
        EntityTracker.Info info = EntityTracker.get(damager);
        if (info == null) {
            return;
        }
        Player victim = (Player) event.getEntity();
        Game game = Util.game(victim);
        if (game == null) {
            return;
        }
        Player owner = info.ownerName == null ? null : Bukkit.getPlayerExact(info.ownerName);
        if (owner != null) {
            if (!info.damageSelf && owner.equals(victim)) {
                event.setCancelled(true);
                return;
            }
            if (!info.sameTeamDamage && sameTeam(game, owner, victim)) {
                event.setCancelled(true);
                return;
            }
        }
        double distance = victim.getLocation().distance(damager.getLocation());
        if (info.killDistance > 0.0D && distance <= info.killDistance) {
            event.setDamage(1000.0D);
        } else if (info.damage > 0.0D) {
            event.setDamage(info.damage);
        }
    }

    private boolean sameTeam(Game game, Player one, Player two) {
        RunningTeam first = Util.runningTeam(game, one);
        RunningTeam second = Util.runningTeam(game, two);
        return first != null && second != null && first.getName().equalsIgnoreCase(second.getName());
    }

    /* ------------------------------------------------------------------ */
    /* 传送粉 (rel / screaming) 打断与保护事件                              */
    /* ------------------------------------------------------------------ */

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarpMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        Player player = event.getPlayer();
        // rel 版: 跨方块移动才打断, 归还物品
        if (WarpPowderItem.hasActive(player.getUniqueId())) {
            if (!event.getFrom().getBlock().equals(event.getTo().getBlock())) {
                WarpPowderItem.cancelSession(player.getUniqueId(), false, true);
            }
            return;
        }
        // screaming 版: 任意坐标变化即打断(转视角不打断), 不消耗物品
        if (ScreamingWarpPowderItem.hasActive(player.getUniqueId())) {
            if (event.getFrom().getX() != event.getTo().getX()
                    || event.getFrom().getY() != event.getTo().getY()
                    || event.getFrom().getZ() != event.getTo().getZ()) {
                ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarpDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        // rel 版: 受伤取消传送且消耗 1 个传送粉(还原 BedwarsRel 原版)
        if (WarpPowderItem.hasActive(player.getUniqueId())) {
            WarpPowderItem.cancelSession(player.getUniqueId(), true, true);
        }
        // screaming 版: 受伤取消传送但不消耗物品
        if (ScreamingWarpPowderItem.hasActive(player.getUniqueId())) {
            ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWarpDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (WarpPowderItem.isCancelItem(dropped)) {
            event.setCancelled(true);
            return;
        }
        if (ScreamingWarpPowderItem.hasActive(player.getUniqueId())
                && "warp_powder".equalsIgnoreCase(ItemStackFactory.readId(dropped))) {
            ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWarpInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        if (WarpPowderItem.isCancelItem(current) || WarpPowderItem.isCancelItem(cursor)) {
            event.setCancelled(true);
            return;
        }
        if (ScreamingWarpPowderItem.hasActive(player.getUniqueId())
                && current != null
                && "warp_powder".equalsIgnoreCase(ItemStackFactory.readId(current))) {
            ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWarpInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        ItemStack oldCursor = event.getOldCursor();
        if (WarpPowderItem.isCancelItem(oldCursor)) {
            event.setCancelled(true);
            return;
        }
        if (ScreamingWarpPowderItem.hasActive(player.getUniqueId())
                && oldCursor != null
                && "warp_powder".equalsIgnoreCase(ItemStackFactory.readId(oldCursor))) {
            ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), true);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        WarpPowderItem.cancelSession(player.getUniqueId(), false, false);
        ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        WarpPowderItem.cancelSession(player.getUniqueId(), false, false);
        ScreamingWarpPowderItem.cancelSession(player.getUniqueId(), false);
        Items.clearCooldown(player);
        Util.debug("清理玩家冷却: " + player.getName());
    }
}
