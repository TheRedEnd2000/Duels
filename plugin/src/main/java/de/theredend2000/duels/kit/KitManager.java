package de.theredend2000.duels.kit;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ItemSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

public class KitManager {
    private final Main plugin;
    private final File folder;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitManager(Main plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "kits");
    }

    public void load() {
        Kit.setNameColor(plugin.getConfig().getString("menus.kit-name-color", "&b"));
        kits.clear();
        if (!folder.exists()) folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        for (File file : files) {
            String fallbackName = file.getName().substring(0, file.getName().length() - 4);
            try {
                Kit kit = read(YamlConfiguration.loadConfiguration(file), fallbackName);
                kits.put(kit.getName().toLowerCase(Locale.ROOT), kit);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Could not load kit file " + file.getName()
                        + " (items saved on a newer Minecraft version cannot be loaded on an older one)", e);
            }
        }
        plugin.getLogger().info("Loaded " + kits.size() + " kit(s).");
    }

    private Kit read(YamlConfiguration yaml, String fallbackName) {
        Kit kit = new Kit(yaml.getString("name", fallbackName));
        if (yaml.contains("inv")) {
            readLegacy(kit, yaml);
            return kit;
        }
        for (String raw : yaml.getStringList("interact")) {
            InteractCategory category = InteractCategory.parse(raw);
            if (category != null) kit.getInteractions().add(category);
        }
        kit.setMode(KitMode.parse(yaml.getString("mode", "CLASSIC")));
        kit.setIcon(yaml.getString("icon", "IRON_SWORD"));
        String iconItem = yaml.getString("icon-item");
        if (iconItem != null && !iconItem.isEmpty()) kit.setIconItem(ItemSerializer.itemFromBase64(iconItem));
        kit.setDescription(yaml.getStringList("description"));
        kit.setStorage(ItemSerializer.fromBase64(yaml.getString("contents.storage")));
        kit.setArmor(ItemSerializer.fromBase64(yaml.getString("contents.armor")));
        String off = yaml.getString("contents.offhand");
        kit.setOffHand(off == null || off.isEmpty() ? null : ItemSerializer.itemFromBase64(off));
        kit.getEffects().addAll(yaml.getStringList("effects"));
        kit.setRanked(yaml.getBoolean("queues.ranked", true));
        kit.setUnranked(yaml.getBoolean("queues.unranked", true));
        kit.setEditable(yaml.getBoolean("editable", true));
        kit.setEnabled(yaml.getBoolean("enabled", true));
        kit.setPermission(yaml.getString("permission", ""));
        for (String arena : yaml.getStringList("arenas")) {
            kit.getArenas().add(arena.toLowerCase(Locale.ROOT));
        }
        kit.getWinCommands().addAll(yaml.getStringList("rewards.win"));
        kit.getLossCommands().addAll(yaml.getStringList("rewards.loss"));
        ConfigurationSection rules = yaml.getConfigurationSection("rules");
        if (rules != null) {
            if (!yaml.contains("mode")) {
                if (rules.getBoolean("sumo", false)) kit.setMode(KitMode.SUMO);
                else if (rules.getBoolean("boxing", false)) kit.setMode(KitMode.BOXING);
                else if (rules.getBoolean("combo", false)) kit.setMode(KitMode.COMBO);
            }
            for (String key : rules.getKeys(false)) {
                KitRule rule = KitRule.fromKey(key);
                if (rule == null) continue;
                if (rule.isNumeric()) {
                    kit.setValue(rule, rules.getInt(key, rule.getDefaultValue()));
                } else {
                    kit.set(rule, rules.getBoolean(key, rule.getDefaultEnabled()));
                }
            }
        }
        return kit;
    }

    public static void readLegacy(Kit kit, YamlConfiguration yaml) {
        ItemStack[] contents = ItemSerializer.fromBase64(yaml.getString("inv"));
        ItemStack[] armor = ItemSerializer.fromBase64(yaml.getString("armor"));
        kit.setStorage(ItemSerializer.resize(contents, 36));
        kit.setArmor(armor);
        if (contents.length >= 41) {
            kit.setOffHand(contents[40]);
        }
        String icon = yaml.getString("Icon");
        if (icon != null) kit.setIcon(icon);
    }

    public void save(Kit kit) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().header("Duels kit file. Edit it in-game with /duels kit edit " + kit.getName()
                + "\nItems are stored Base64 encoded, use the editor to change them.");
        yaml.set("name", kit.getName());
        yaml.set("mode", kit.getMode().name());
        yaml.set("icon", kit.getIcon());
        yaml.set("icon-item", kit.getIconItem() == null ? null : ItemSerializer.itemToBase64(kit.getIconItem()));
        yaml.set("description", kit.getDescription());
        yaml.set("enabled", kit.isEnabled());
        yaml.set("queues.ranked", kit.isRanked());
        yaml.set("queues.unranked", kit.isUnranked());
        yaml.set("editable", kit.isEditable());
        yaml.set("permission", kit.getPermission());
        yaml.set("arenas", new ArrayList<>(kit.getArenas()));
        List<String> interact = new ArrayList<>();
        for (InteractCategory category : kit.getInteractions()) interact.add(category.name());
        yaml.set("interact", interact);
        yaml.set("effects", new ArrayList<>(kit.getEffects()));
        for (KitRule rule : KitRule.values()) {
            yaml.set("rules." + rule.getKey(), rule.isNumeric() ? (Object) kit.value(rule) : (Object) kit.is(rule));
        }
        yaml.set("rewards.win", new ArrayList<>(kit.getWinCommands()));
        yaml.set("rewards.loss", new ArrayList<>(kit.getLossCommands()));
        yaml.set("contents.storage", ItemSerializer.toBase64(kit.getStorage()));
        yaml.set("contents.armor", ItemSerializer.toBase64(kit.getArmor()));
        yaml.set("contents.offhand", kit.getOffHand() == null ? null : ItemSerializer.itemToBase64(kit.getOffHand()));
        try {
            if (!folder.exists()) folder.mkdirs();
            yaml.save(new File(folder, kit.getName().toLowerCase(Locale.ROOT) + ".yml"));
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save kit " + kit.getName(), e);
        }
    }

    public Kit create(String name, Player source) {
        Kit kit = new Kit(name);
        if (source != null) kit.setContents(source);
        kits.put(name.toLowerCase(Locale.ROOT), kit);
        save(kit);
        return kit;
    }

    public void delete(Kit kit) {
        kits.remove(kit.getName().toLowerCase(Locale.ROOT));
        File file = new File(folder, kit.getName().toLowerCase(Locale.ROOT) + ".yml");
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete " + file.getName());
        }
    }

    public void remove(Kit kit) {
        delete(kit);
        plugin.getArenaManager().unlinkKit(kit.getName());
    }

    public void unlinkArena(String arenaName) {
        String key = arenaName.toLowerCase(Locale.ROOT);
        for (Kit kit : kits.values()) {
            if (kit.getArenas().remove(key)) save(kit);
        }
    }

    public Kit rename(Kit kit, String newName) {
        Kit renamed = new Kit(newName);
        copy(kit, renamed);
        delete(kit);
        kits.put(newName.toLowerCase(Locale.ROOT), renamed);
        save(renamed);
        plugin.getArenaManager().relinkKit(kit.getName(), newName);
        return renamed;
    }

    private static void copy(Kit from, Kit to) {
        to.setMode(from.getMode());
        to.setIcon(from.getIcon());
        to.setIconItem(from.getIconItem());
        to.setDescription(from.getDescription());
        to.setStorage(from.getStorage());
        to.setArmor(from.getArmor());
        to.setOffHand(from.getOffHand());
        to.getEffects().addAll(from.getEffects());
        to.setRanked(from.isRanked());
        to.setUnranked(from.isUnranked());
        to.setEditable(from.isEditable());
        to.setEnabled(from.isEnabled());
        to.setPermission(from.getPermission());
        to.getArenas().addAll(from.getArenas());
        to.getInteractions().addAll(from.getInteractions());
        to.getWinCommands().addAll(from.getWinCommands());
        to.getLossCommands().addAll(from.getLossCommands());
        for (KitRule rule : KitRule.values()) {
            to.set(rule, from.is(rule));
            to.setValue(rule, from.value(rule));
        }
    }

    public Kit get(String name) {
        return name == null ? null : kits.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Kit> getKits() {
        return Collections.unmodifiableCollection(kits.values());
    }

    public List<Kit> getSorted(boolean onlyEnabled) {
        List<Kit> list = new ArrayList<>();
        for (Kit kit : kits.values()) {
            if (!onlyEnabled || kit.isEnabled()) list.add(kit);
        }
        list.sort(Comparator.comparing(Kit::getName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public List<String> getNames() {
        List<String> names = new ArrayList<>();
        for (Kit kit : kits.values()) {
            names.add(kit.getName());
        }
        return names;
    }
}
