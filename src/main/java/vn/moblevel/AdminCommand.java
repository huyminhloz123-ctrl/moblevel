package vn.moblevel;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.enchantments.Enchantment;

final class AdminCommand implements TabExecutor {
    private static final List<String> KEYS = List.of(
            "mob.days-per-level", "mob.max-level", "mob.health-per-level", "mob.damage-per-level",
            "mob.speed-per-level", "mob.max-speed-bonus", "mob.armor-per-level", "mob.show-name",
            "mob.announce", "enchant.enabled", "enchant.default-max", "enchant.table-bonus-chance",
            "enchant.anvil-max-cost");
    private final MobLevelPlugin plugin;

    AdminCommand(MobLevelPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        var c = plugin.getConfig();
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        try {
            switch (sub) {
                case "info" -> {
                    sender.sendMessage("Level quái: " + plugin.level() + "/" + c.getInt("mob.max-level"));
                    for (String k : KEYS) sender.sendMessage(" " + k + " = " + c.get(k));
                    sender.sendMessage(" enchant riêng = "
                            + c.getConfigurationSection("enchant.overrides").getValues(false));
                }
                case "set" -> {
                    if (a.length != 3 || !KEYS.contains(a[1])) return fail(sender, "/ml set <key> <giá trị>");
                    Object old = c.get(a[1]);
                    Object value;
                    if (old instanceof Boolean) {
                        if (!a[2].equals("true") && !a[2].equals("false")) return fail(sender, "Nhập true/false");
                        value = Boolean.parseBoolean(a[2]);
                    } else {
                        double number = Double.parseDouble(a[2]);
                        if (!Double.isFinite(number) || number < 0) return fail(sender, "Số phải >= 0");
                        value = number == Math.rint(number) && number <= 100000 ? (Object) (int) number : number;
                    }
                    c.set(a[1], value);
                    done(sender, a[1] + " = " + value);
                }
                case "setlevel" -> {
                    if (a.length != 2) return fail(sender, "/ml setlevel <level>");
                    int level = Math.max(0, Integer.parseInt(a[1]));
                    c.set("data.level-offset", level - plugin.timeLevel());
                    done(sender, "Level quái hiện tại: " + plugin.level());
                }
                case "reset" -> {
                    c.set("data.start-day", plugin.today());
                    c.set("data.level-offset", 0);
                    done(sender, "Đã đặt lại level về 0");
                }
                case "enchant" -> {
                    if (a.length != 3) return fail(sender, "/ml enchant <tên> <max | default>");
                    String name = a[1].toLowerCase();
                    if (Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name)) == null)
                        return fail(sender, "Không có enchant: " + name);
                    Integer max = a[2].equalsIgnoreCase("default") ? null
                            : Math.clamp(Integer.parseInt(a[2]), 1, 255);
                    c.set("enchant.overrides." + name, max);
                    done(sender, name + " max = " + (max == null ? "mặc định" : max));
                }
                case "reload" -> {
                    plugin.reloadConfig();
                    sender.sendMessage("Đã tải lại config.");
                }
                default -> sender.sendMessage("/ml <info | set | setlevel | reset | enchant | reload>");
            }
        } catch (IllegalArgumentException ex) {
            sender.sendMessage("Giá trị không hợp lệ.");
        }
        return true;
    }

    private void done(CommandSender sender, String message) {
        plugin.saveConfig();
        sender.sendMessage(message);
    }

    private boolean fail(CommandSender sender, String message) {
        sender.sendMessage(message);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] a) {
        List<String> options = new ArrayList<>();
        if (a.length == 1) options.addAll(List.of("info", "set", "setlevel", "reset", "enchant", "reload"));
        else if (a.length == 2 && a[0].equals("set")) options.addAll(KEYS);
        else if (a.length == 2 && a[0].equals("enchant"))
            for (Enchantment e : Registry.ENCHANTMENT) options.add(e.getKey().getKey());
        options.removeIf(o -> !o.startsWith(a[a.length - 1].toLowerCase()));
        return options;
    }
}
