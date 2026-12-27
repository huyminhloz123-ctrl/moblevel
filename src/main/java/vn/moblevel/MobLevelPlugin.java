package vn.moblevel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.plugin.java.JavaPlugin;

public final class MobLevelPlugin extends JavaPlugin {
    private int lastLevel;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getConfig().getLong("data.start-day") < 0) {
            getConfig().set("data.start-day", today());
            saveConfig();
        }
        getServer().getPluginManager().registerEvents(new MobListener(this), this);
        getServer().getPluginManager().registerEvents(new EnchantListener(this), this);
        AdminCommand cmd = new AdminCommand(this);
        getCommand("moblevel").setExecutor(cmd);
        getCommand("moblevel").setTabCompleter(cmd);

        lastLevel = level();
        getServer().getScheduler().runTaskTimer(this, () -> {
            int now = level();
            if (now > lastLevel && getConfig().getBoolean("mob.announce")) {
                getServer().broadcast(Component.text("⚠ Quái vật đã đạt Level " + now + "!", NamedTextColor.RED));
            }
            lastLevel = now;
        }, 100L, 100L);
    }

    long today() {
        return getServer().getWorlds().getFirst().getFullTime() / 24000L;
    }

    /** Level tính theo thời gian, chưa cộng offset của admin. */
    long timeLevel() {
        long passed = Math.max(0, today() - getConfig().getLong("data.start-day"));
        return passed / Math.max(1, getConfig().getInt("mob.days-per-level"));
    }

    int level() {
        long lv = timeLevel() + getConfig().getLong("data.level-offset");
        return (int) Math.clamp(lv, 0L, Math.max(0, getConfig().getInt("mob.max-level")));
    }

    int maxEnchant(Enchantment e) {
        if (e.getMaxLevel() <= 1) return e.getMaxLevel(); // Mending, Silk Touch...
        String path = "enchant.overrides." + e.getKey().getKey();
        int max = getConfig().getInt(path, getConfig().getInt("enchant.default-max"));
        return Math.clamp(max, 1, 255);
    }
}
