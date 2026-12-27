package vn.moblevel;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.inventory.view.AnvilView;

final class EnchantListener implements Listener {
    private final MobLevelPlugin plugin;

    EnchantListener(MobLevelPlugin plugin) { this.plugin = plugin; }

    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        if (!plugin.getConfig().getBoolean("enchant.enabled") || e.getExpLevelCost() < 30) return;
        double chance = plugin.getConfig().getDouble("enchant.table-bonus-chance");
        e.getEnchantsToAdd().replaceAll((ench, level) -> {
            int max = plugin.maxEnchant(ench);
            int result = level;
            while (result < max && ThreadLocalRandom.current().nextDouble() < chance) result++;
            return Math.min(result, max);
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent e) {
        if (!plugin.getConfig().getBoolean("enchant.enabled")) return;
        AnvilView view = e.getView();
        ItemStack left = view.getTopInventory().getItem(0);
        ItemStack right = view.getTopInventory().getItem(1);
        if (left == null || right == null || left.getAmount() != 1) return;

        boolean book = right.getType() == Material.ENCHANTED_BOOK;
        if (!book && left.getType() != right.getType()) return;
        Map<Enchantment, Integer> incoming = enchants(right.getItemMeta());
        if (incoming.isEmpty()) return;

        ItemStack result = left.clone();
        ItemMeta meta = result.getItemMeta();
        boolean leftIsBook = meta instanceof EnchantmentStorageMeta;
        int cost = 0;
        boolean changed = false;

        for (var entry : incoming.entrySet()) {
            Enchantment ench = entry.getKey();
            int add = entry.getValue();
            Map<Enchantment, Integer> current = enchants(meta);
            int old = current.getOrDefault(ench, 0);
            if (!leftIsBook && !ench.canEnchantItem(left)) continue;
            if (current.keySet().stream().anyMatch(o -> !o.equals(ench) && ench.conflictsWith(o))) continue;

            int level = old == add ? old + 1 : Math.max(old, add);
            level = Math.max(old, Math.min(level, plugin.maxEnchant(ench))); // không làm giảm level cũ
            if (level == old) continue;

            if (meta instanceof EnchantmentStorageMeta storage) storage.addStoredEnchant(ench, level, true);
            else meta.addEnchant(ench, level, true);
            cost += level * Math.max(1, book ? ench.getAnvilCost() / 2 : ench.getAnvilCost());
            changed = true;
        }
        if (!changed) {
            // Chặn vanilla hạ cấp enchant đã vượt mức gốc
            Map<Enchantment, Integer> current = enchants(left.getItemMeta());
            if (incoming.keySet().stream().anyMatch(x -> current.getOrDefault(x, 0) > x.getMaxLevel())) {
                e.setResult(null);
            }
            return;
        }

        // Sửa độ bền khi ghép 2 đồ cùng loại
        if (!book && meta instanceof org.bukkit.inventory.meta.Damageable d && d.hasDamage()
                && right.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable other) {
            int max = left.getType().getMaxDurability();
            int restored = max - other.getDamage() + max * 12 / 100;
            d.setDamage(Math.max(0, d.getDamage() - restored));
            cost += 2;
        }

        // Giữ tên mà vanilla đã tính (đổi tên trong đe)
        ItemStack vanilla = e.getResult();
        if (vanilla != null && !vanilla.isEmpty()) meta.customName(vanilla.getItemMeta().customName());

        int leftPenalty = penalty(left);
        int rightPenalty = penalty(right);
        if (meta instanceof Repairable r) r.setRepairCost(Math.max(leftPenalty, rightPenalty) * 2 + 1);
        result.setItemMeta(meta);

        int limit = plugin.getConfig().getInt("enchant.anvil-max-cost");
        cost = Math.clamp((long) cost + leftPenalty + rightPenalty, 1, Math.max(1, limit));
        view.setMaximumRepairCost(limit + 1);
        view.setRepairCost(cost);
        e.setResult(result);
    }

    private static Map<Enchantment, Integer> enchants(ItemMeta meta) {
        return meta instanceof EnchantmentStorageMeta s ? s.getStoredEnchants() : meta.getEnchants();
    }

    private static int penalty(ItemStack item) {
        return item.getItemMeta() instanceof Repairable r ? r.getRepairCost() : 0;
    }
}
