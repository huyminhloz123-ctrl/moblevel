package vn.moblevel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;

final class MobListener implements Listener {
    private final MobLevelPlugin plugin;
    private final NamespacedKey key;

    MobListener(MobLevelPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "level");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        apply(e.getEntity());
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity entity : e.getEntities()) {
            if (entity instanceof LivingEntity living) apply(living);
        }
    }

    private void apply(LivingEntity mob) {
        if (!(mob instanceof Enemy)) return;
        var data = mob.getPersistentDataContainer();
        int level = plugin.level();
        if (level <= 0 || data.has(key)) return;
        data.set(key, PersistentDataType.INTEGER, level);

        var c = plugin.getConfig();
        boolean full = mob.getHealth() >= mob.getAttribute(Attribute.MAX_HEALTH).getValue();
        modify(mob, Attribute.MAX_HEALTH, level * c.getDouble("mob.health-per-level"),
                AttributeModifier.Operation.ADD_SCALAR);
        modify(mob, Attribute.MOVEMENT_SPEED,
                Math.min(level * c.getDouble("mob.speed-per-level"), c.getDouble("mob.max-speed-bonus")),
                AttributeModifier.Operation.ADD_SCALAR);
        modify(mob, Attribute.ARMOR, level * c.getDouble("mob.armor-per-level"),
                AttributeModifier.Operation.ADD_NUMBER);
        if (full) mob.setHealth(mob.getAttribute(Attribute.MAX_HEALTH).getValue());

        if (c.getBoolean("mob.show-name") && mob.customName() == null) {
            mob.customName(Component.translatable(mob.getType().translationKey())
                    .append(Component.text(" [Lv." + level + "]", NamedTextColor.RED)));
        }
    }

    private void modify(LivingEntity mob, Attribute attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null && amount > 0) instance.addModifier(new AttributeModifier(key, amount, op));
    }

    // Tính ở đây để áp dụng cho cả đánh gần, mũi tên, cầu lửa và nổ creeper
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Entity source = e.getDamager();
        if (source instanceof Projectile p && p.getShooter() instanceof Entity shooter) source = shooter;
        Integer level = source.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (level == null) return;
        e.setDamage(e.getDamage() * (1 + level * plugin.getConfig().getDouble("mob.damage-per-level")));
    }
}
