package de.theredend2000.duels.kit;

import com.cryptomorin.xseries.XMaterial;
import org.bukkit.Material;

import java.lang.reflect.Method;
import java.util.Locale;

public enum InteractCategory {
    DOORS("doors", XMaterial.OAK_DOOR),
    TRAPDOORS("trapdoors", XMaterial.OAK_TRAPDOOR),
    FENCE_GATES("fence-gates", XMaterial.OAK_FENCE_GATE),
    BUTTONS("buttons", XMaterial.STONE_BUTTON),
    LEVERS("levers", XMaterial.LEVER),
    PRESSURE_PLATES("pressure-plates", XMaterial.STONE_PRESSURE_PLATE),
    CONTAINERS("containers", XMaterial.CHEST),
    WORKSTATIONS("workstations", XMaterial.CRAFTING_TABLE),
    BEDS("beds", XMaterial.RED_BED),
    REDSTONE("redstone", XMaterial.REPEATER),
    OTHER("other", XMaterial.FLOWER_POT);

    private static Method isInteractable;

    static {
        try {
            isInteractable = Material.class.getMethod("isInteractable");
        } catch (NoSuchMethodException ignored) {
        }
    }

    private final String key;
    private final XMaterial icon;

    InteractCategory(String key, XMaterial icon) {
        this.key = key;
        this.icon = icon;
    }

    public String getKey() {
        return key;
    }

    public XMaterial getIcon() {
        return icon;
    }

    public static InteractCategory parse(String raw) {
        for (InteractCategory category : values()) {
            if (category.name().equalsIgnoreCase(raw) || category.key.equalsIgnoreCase(raw)) return category;
        }
        return null;
    }

    public static InteractCategory of(Material material) {
        if (material == null) return null;
        String name = material.name().toUpperCase(Locale.ROOT);
        if (name.startsWith("LEGACY_")) name = name.substring(7);
        if (name.contains("TRAPDOOR") || name.contains("TRAP_DOOR")) return TRAPDOORS;
        if (name.contains("FENCE_GATE")) return FENCE_GATES;
        if (name.endsWith("_DOOR") || name.equals("WOODEN_DOOR") || name.equals("IRON_DOOR_BLOCK")) return DOORS;
        if (name.endsWith("BUTTON")) return BUTTONS;
        if (name.equals("LEVER")) return LEVERS;
        if (name.contains("PRESSURE_PLATE") || name.endsWith("_PLATE") || name.contains("TRIPWIRE")) return PRESSURE_PLATES;
        if ((name.endsWith("_BED") || name.equals("BED") || name.equals("BED_BLOCK"))) return BEDS;
        if (name.contains("CHEST") || name.contains("SHULKER_BOX") || name.equals("BARREL") || name.equals("HOPPER")
                || name.equals("DISPENSER") || name.equals("DROPPER") || name.contains("FURNACE") || name.equals("SMOKER")
                || name.contains("BREWING_STAND") || name.equals("BEACON") || name.equals("JUKEBOX")
                || name.equals("CHISELED_BOOKSHELF") || name.equals("DECORATED_POT") || name.equals("CRAFTER")) return CONTAINERS;
        if (name.equals("CRAFTING_TABLE") || name.equals("WORKBENCH") || name.contains("ANVIL") || name.startsWith("ENCHANT")
                || name.equals("SMITHING_TABLE") || name.equals("GRINDSTONE") || name.equals("LOOM")
                || name.equals("CARTOGRAPHY_TABLE") || name.equals("STONECUTTER") || name.equals("LECTERN")
                || name.equals("BELL") || name.equals("COMPOSTER")) return WORKSTATIONS;
        if (name.contains("REPEATER") || name.startsWith("DIODE") || name.contains("COMPARATOR")
                || name.contains("DAYLIGHT_DETECTOR") || name.equals("NOTE_BLOCK")) return REDSTONE;
        if (name.contains("CAKE") || name.contains("FLOWER_POT") || name.contains("SIGN") || name.contains("CANDLE")
                || name.equals("RESPAWN_ANCHOR") || name.contains("CAULDRON") || name.equals("BEEHIVE") || name.equals("BEE_NEST")
                || name.contains("CAMPFIRE") || name.equals("DRAGON_EGG") || name.equals("SWEET_BERRY_BUSH")
                || name.equals("LODESTONE") || name.equals("VAULT") || name.equals("TRIAL_SPAWNER")) return OTHER;
        if (isInteractable != null) {
            try {
                if ((Boolean) isInteractable.invoke(material)) return OTHER;
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
