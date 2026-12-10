package de.theredend2000.duels.kit;

import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.Materials;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Kit {
    private static String nameColor = "&b";

    private final String name;
    private KitMode mode = KitMode.CLASSIC;
    private String icon = "IRON_SWORD";
    private ItemStack iconItem;
    private List<String> description = new ArrayList<>();

    private ItemStack[] storage = new ItemStack[36];
    private ItemStack[] armor = new ItemStack[4];
    private ItemStack offHand;

    private final List<String> effects = new ArrayList<>();

    private final Map<KitRule, Boolean> toggles = new EnumMap<>(KitRule.class);
    private final Map<KitRule, Integer> values = new EnumMap<>(KitRule.class);

    private boolean ranked = true;
    private boolean unranked = true;
    private boolean editable = true;
    private boolean enabled = true;
    private String permission = "";
    private final List<String> arenas = new ArrayList<>();
    private final java.util.Set<InteractCategory> interactions = java.util.EnumSet.noneOf(InteractCategory.class);
    private final List<String> winCommands = new ArrayList<>();
    private final List<String> lossCommands = new ArrayList<>();

    public Kit(String name) {
        this.name = name;
        for (KitRule rule : KitRule.values()) {
            toggles.put(rule, rule.getDefaultEnabled());
            values.put(rule, rule.getDefaultValue());
        }
    }

    public void setContents(Player player) {
        PlatformAdapter adapter = PlatformAccess.get();
        PlayerInventory inventory = player.getInventory();
        storage = cloneAll(adapter.getStorageContents(inventory), 36);
        armor = cloneAll(inventory.getArmorContents(), 4);
        ItemStack off = adapter.getOffHand(inventory);
        offHand = Materials.isAir(off) ? null : off.clone();
    }

    public void apply(Player player, ItemStack[] layout) {
        PlatformAdapter adapter = PlatformAccess.get();
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        inventory.setArmorContents(cloneAll(armor, 4));
        adapter.setStorageContents(inventory, cloneAll(layout != null ? layout : storage, 36));
        if (offHand != null) adapter.setOffHand(inventory, offHand.clone());
        player.updateInventory();
    }

    public void applyEffects(Player player) {
        for (String raw : effects) {
            PotionEffect effect = parseEffect(raw);
            if (effect != null) player.addPotionEffect(effect, true);
        }
    }

    public static PotionEffect parseEffect(String raw) {
        de.theredend2000.duels.util.Effects.Entry entry = de.theredend2000.duels.util.Effects.Entry.parse(raw);
        return entry == null ? null : entry.toEffect();
    }

    public boolean isValidLayout(ItemStack[] layout) {
        if (layout == null) return false;
        return countItems(layout).equals(countItems(storage));
    }

    private static Map<String, Integer> countItems(ItemStack[] items) {
        Map<String, Integer> counts = new java.util.HashMap<>();
        for (ItemStack item : items) {
            if (Materials.isAir(item)) continue;
            ItemStack single = item.clone();
            single.setAmount(1);
            String key = ItemSerializer.itemToBase64(single);
            Integer current = counts.get(key);
            counts.put(key, (current == null ? 0 : current) + item.getAmount());
        }
        return counts;
    }

    private static ItemStack[] cloneAll(ItemStack[] items, int size) {
        ItemStack[] result = new ItemStack[size];
        if (items == null) return result;
        for (int i = 0; i < Math.min(size, items.length); i++) {
            result[i] = Materials.isAir(items[i]) ? null : items[i].clone();
        }
        return result;
    }

    public boolean isEmpty() {
        for (ItemStack item : storage) {
            if (!Materials.isAir(item)) return false;
        }
        for (ItemStack item : armor) {
            if (!Materials.isAir(item)) return false;
        }
        return offHand == null;
    }

    public List<String> summarize(int maxLines) {
        Map<String, Integer> amounts = new java.util.LinkedHashMap<>();
        List<ItemStack> all = new ArrayList<>();
        for (ItemStack item : armor) if (!Materials.isAir(item)) all.add(item);
        for (ItemStack item : storage) if (!Materials.isAir(item)) all.add(item);
        if (offHand != null) all.add(offHand);
        for (ItemStack item : all) {
            String itemName = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                    ? item.getItemMeta().getDisplayName() : Materials.prettyName(item.getType());
            Integer current = amounts.get(itemName);
            amounts.put(itemName, (current == null ? 0 : current) + item.getAmount());
        }
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : amounts.entrySet()) {
            if (lines.size() >= maxLines) {
                lines.add("&8...");
                break;
            }
            lines.add("&8▸ &7" + entry.getKey() + (entry.getValue() > 1 ? " &8x" + entry.getValue() : ""));
        }
        return lines;
    }

    public boolean is(KitRule rule) {
        Boolean value = toggles.get(rule);
        return value == null ? rule.getDefaultEnabled() : value;
    }

    public void set(KitRule rule, boolean enabled) {
        toggles.put(rule, enabled);
    }

    public int value(KitRule rule) {
        Integer value = values.get(rule);
        return value == null ? rule.getDefaultValue() : value;
    }

    public void setValue(KitRule rule, int value) {
        values.put(rule, rule.clamp(value));
    }

    public java.util.Set<InteractCategory> getInteractions() {
        return interactions;
    }

    public boolean allowsInteraction(InteractCategory category) {
        return interactions.contains(category);
    }

    public boolean allowsArena(Arena arena) {
        return arenas.isEmpty() || arenas.contains(arena.getName().toLowerCase(Locale.ROOT));
    }

    public boolean canUse(Player player) {
        return permission == null || permission.isEmpty() || player.hasPermission(permission);
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return nameColor + name;
    }

    public static void setNameColor(String color) {
        nameColor = color == null ? "" : color;
    }

    public KitMode getMode() {
        return mode;
    }

    public void setMode(KitMode mode) {
        this.mode = mode == null ? KitMode.CLASSIC : mode;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public ItemStack getIconItem() {
        return iconItem == null ? null : iconItem.clone();
    }

    public void setIconItem(ItemStack iconItem) {
        this.iconItem = iconItem == null ? null : iconItem.clone();
        if (this.iconItem != null) this.iconItem.setAmount(1);
    }

    public List<String> getDescription() {
        return description;
    }

    public void setDescription(List<String> description) {
        this.description = description == null ? new ArrayList<String>() : new ArrayList<>(description);
    }

    public ItemStack[] getStorage() {
        return storage;
    }

    public void setStorage(ItemStack[] storage) {
        this.storage = cloneAll(storage, 36);
    }

    public ItemStack[] getArmor() {
        return armor;
    }

    public void setArmor(ItemStack[] armor) {
        this.armor = cloneAll(armor, 4);
    }

    public ItemStack getOffHand() {
        return offHand;
    }

    public void setOffHand(ItemStack offHand) {
        this.offHand = Materials.isAir(offHand) ? null : offHand.clone();
    }

    public List<String> getEffects() {
        return effects;
    }

    public boolean isRanked() {
        return ranked;
    }

    public void setRanked(boolean ranked) {
        this.ranked = ranked;
    }

    public boolean isUnranked() {
        return unranked;
    }

    public void setUnranked(boolean unranked) {
        this.unranked = unranked;
    }

    public boolean isEditable() {
        return editable;
    }

    public void setEditable(boolean editable) {
        this.editable = editable;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = permission == null ? "" : permission;
    }

    public List<String> getArenas() {
        return arenas;
    }

    public List<String> getWinCommands() {
        return winCommands;
    }

    public List<String> getLossCommands() {
        return lossCommands;
    }
}
