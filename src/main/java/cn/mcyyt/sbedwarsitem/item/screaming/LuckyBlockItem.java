package cn.mcyyt.sbedwarsitem.item.screaming;

import cn.mcyyt.sbedwarsitem.item.AbstractItem;
import cn.mcyyt.sbedwarsitem.util.Util;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;
import org.screamingsandals.bedwars.api.game.Game;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * lucky_block: 随机开出一份资源或一瓶治疗药水.
 */
public class LuckyBlockItem extends AbstractItem {

    private static final Random RANDOM = new Random();

    public LuckyBlockItem() {
        this("lucky_block", "screaming");
    }

    protected LuckyBlockItem(String id, String mode) {
        super(id, mode);
    }

    @Override
    public Material material() {
        return Material.SPONGE;
    }

    @Override
    public boolean use(Player player, Game game) {
        try {
            List<Reward> rewards = new ArrayList<>();
            rewards.add(new Reward(new ItemStack(Material.IRON_INGOT, 8), "铁锭 x8"));
            rewards.add(new Reward(new ItemStack(Material.GOLD_INGOT, 4), "金锭 x4"));
            rewards.add(new Reward(new ItemStack(Material.DIAMOND, 2), "钻石 x2"));
            rewards.add(new Reward(new ItemStack(Material.EMERALD, 1), "绿宝石 x1"));
            rewards.add(new Reward(new ItemStack(Material.GOLDEN_APPLE, 1), "金苹果 x1"));
            rewards.add(new Reward(healPotion(), "治疗药水 x1"));

            Reward reward = rewards.get(RANDOM.nextInt(rewards.size()));
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(reward.stack);
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
            player.updateInventory();

            msg(player, "&a你开出了 &e" + reward.label);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
            consume(player);
            return true;
        } catch (Throwable throwable) {
            Util.log("lucky_block 使用时出错: " + throwable);
            return false;
        }
    }

    private ItemStack healPotion() {
        ItemStack potion = new ItemStack(Material.POTION);
        if (potion.getItemMeta() instanceof PotionMeta) {
            PotionMeta meta = (PotionMeta) potion.getItemMeta();
            meta.setBasePotionData(new PotionData(PotionType.INSTANT_HEAL, false, false));
            potion.setItemMeta(meta);
        }
        return potion;
    }

    private static final class Reward {
        private final ItemStack stack;
        private final String label;

        private Reward(ItemStack stack, String label) {
            this.stack = stack;
            this.label = label;
        }
    }
}
