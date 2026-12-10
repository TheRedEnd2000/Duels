package de.theredend2000.duels.kit;

import com.cryptomorin.xseries.XMaterial;

public enum KitRule {
    LEGACY_COMBAT("legacy-combat", Category.COMBAT, XMaterial.DIAMOND_SWORD, false, 0, 0, 0),
    FRIENDLY_FIRE("friendly-fire", Category.COMBAT, XMaterial.TNT, false, 0, 0, 0),
    MAX_HEALTH("max-health", Category.COMBAT, XMaterial.RED_DYE, false, 20, 2, 100),
    ENDERPEARL_COOLDOWN("enderpearl-cooldown", Category.COMBAT, XMaterial.ENDER_PEARL, false, 0, 0, 60),
    BOXING_HITS("boxing-hits", Category.COMBAT, XMaterial.LEATHER_CHESTPLATE, false, 100, 1, 1000),

    BUILD("build", Category.WORLD, XMaterial.BRICKS, true, 0, 0, 0),
    BREAK_ALL_BLOCKS("break-all-blocks", Category.WORLD, XMaterial.IRON_PICKAXE, false, 0, 0, 0),
    FALL_DAMAGE("fall-damage", Category.WORLD, XMaterial.FEATHER, true, 0, 0, 0),
    DEATH_IN_WATER("death-in-water", Category.WORLD, XMaterial.WATER_BUCKET, false, 0, 0, 0),

    HUNGER("hunger", Category.PLAYER, XMaterial.COOKED_BEEF, true, 0, 0, 0),
    NATURAL_REGEN("natural-regeneration", Category.PLAYER, XMaterial.GOLDEN_APPLE, true, 0, 0, 0),
    DROP_ITEMS("drop-items", Category.PLAYER, XMaterial.DROPPER, false, 0, 0, 0),
    PICKUP_ITEMS("pickup-items", Category.PLAYER, XMaterial.HOPPER, true, 0, 0, 0),

    COUNTDOWN("countdown", Category.FLOW, XMaterial.CLOCK, false, -1, -1, 30);

    public enum Category {
        COMBAT("combat", XMaterial.RED_STAINED_GLASS_PANE),
        WORLD("world", XMaterial.LIME_STAINED_GLASS_PANE),
        PLAYER("player", XMaterial.ORANGE_STAINED_GLASS_PANE),
        FLOW("flow", XMaterial.LIGHT_BLUE_STAINED_GLASS_PANE);

        private final String key;
        private final XMaterial label;

        Category(String key, XMaterial label) {
            this.key = key;
            this.label = label;
        }

        public String getKey() {
            return key;
        }

        public XMaterial getLabel() {
            return label;
        }
    }

    private final String key;
    private final Category category;
    private final XMaterial icon;
    private final boolean defaultEnabled;
    private final int defaultValue;
    private final int min;
    private final int max;

    KitRule(String key, Category category, XMaterial icon, boolean defaultEnabled, int defaultValue, int min, int max) {
        this.key = key;
        this.category = category;
        this.icon = icon;
        this.defaultEnabled = defaultEnabled;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
    }

    public String getKey() {
        return key;
    }

    public Category getCategory() {
        return category;
    }

    public XMaterial getIcon() {
        return icon;
    }

    public boolean isNumeric() {
        return min != max;
    }

    public boolean getDefaultEnabled() {
        return defaultEnabled;
    }

    public int getDefaultValue() {
        return defaultValue;
    }

    public int clamp(int value) {
        return Math.max(min, Math.min(max, value));
    }

    public int getMin() {
        return min;
    }

    public int getMax() {
        return max;
    }

    public boolean isVisibleIn(KitMode mode) {
        if (this == BOXING_HITS) return mode == KitMode.BOXING;
        if (this == DEATH_IN_WATER) return mode != KitMode.SUMO;
        return true;
    }

    public static KitRule fromKey(String key) {
        for (KitRule rule : values()) {
            if (rule.key.equalsIgnoreCase(key) || rule.name().equalsIgnoreCase(key)) return rule;
        }
        return null;
    }
}
