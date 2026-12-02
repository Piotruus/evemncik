package pl.event2026;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ItemManager {

    public static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final EventPlugin plugin;
    private final NamespacedKey idKey;
    private final Map<String, ItemStack> items = new LinkedHashMap<>();

    public ItemManager(EventPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "event_item");
    }

    public static Component text(String legacy) {
        return LEGACY.deserialize(legacy).decoration(TextDecoration.ITALIC, false);
    }

    public void load() {
        items.clear();
        File file = new File(plugin.getDataFolder(), "items.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("items");
        if (root == null) {
            plugin.getLogger().warning("Brak sekcji 'items' w items.yml");
            return;
        }

        String label = plugin.getConfig().getString("event-label", "wydarzenia świątecznego (2026)");

        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;

            Material material = Material.matchMaterial(s.getString("material", "STONE"));
            if (material == null) {
                plugin.getLogger().warning("Nieznany material dla " + id);
                continue;
            }

            ItemStack item = new ItemStack(material, Math.max(1, s.getInt("amount", 1)));
            ItemMeta meta = item.getItemMeta();

            meta.displayName(text(s.getString("name", id)));

            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.add(text("&8» &7Jest to przedmiot z:"));
            lore.add(text("&8» &f" + label));
            lore.add(Component.empty());
            for (String line : s.getStringList("lore")) {
                lore.add(text(line));
            }
            meta.lore(lore);

            String model = s.getString("model");
            if (model != null) {
                NamespacedKey key = NamespacedKey.fromString(model);
                if (key != null) meta.setItemModel(key);
            }

            ConfigurationSection ench = s.getConfigurationSection("enchants");
            if (ench != null) {
                for (String name : ench.getKeys(false)) {
                    Enchantment e = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name));
                    if (e == null) {
                        plugin.getLogger().warning("Nieznany enchant '" + name + "' w " + id);
                        continue;
                    }
                    meta.addEnchant(e, ench.getInt(name), true);
                }
            }

            ConfigurationSection attrs = s.getConfigurationSection("attributes");
            if (attrs != null) {
                EquipmentSlotGroup group = EquipmentSlotGroup.getByName(s.getString("attribute-slot", "any"));
                if (group == null) group = EquipmentSlotGroup.ANY;
                for (String name : attrs.getKeys(false)) {
                    Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
                    if (attribute == null) {
                        plugin.getLogger().warning("Nieznany atrybut '" + name + "' w " + id);
                        continue;
                    }
                    meta.addAttributeModifier(attribute, new AttributeModifier(
                            new NamespacedKey(plugin, id + "_" + name),
                            attrs.getDouble(name),
                            AttributeModifier.Operation.ADD_NUMBER,
                            group));
                }
            }

            if (meta instanceof LeatherArmorMeta leather && s.contains("color")) {
                try {
                    String hex = s.getString("color", "#FFFFFF").replace("#", "");
                    leather.setColor(Color.fromRGB(Integer.parseInt(hex, 16)));
                } catch (NumberFormatException ex) {
                    plugin.getLogger().warning("Zly kolor w " + id);
                }
            }

            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_DYE);
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);

            item.setItemMeta(meta);
            items.put(id, item);
        }
    }

    public Set<String> ids() {
        return items.keySet();
    }

    public ItemStack create(String id) {
        ItemStack base = items.get(id);
        return base == null ? null : base.clone();
    }

    public String idOf(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }
}
