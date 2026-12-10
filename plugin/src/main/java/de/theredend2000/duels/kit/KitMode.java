package de.theredend2000.duels.kit;

import com.cryptomorin.xseries.XMaterial;

public enum KitMode {
    CLASSIC("classic", XMaterial.IRON_SWORD),
    SUMO("sumo", XMaterial.SLIME_BALL),
    BOXING("boxing", XMaterial.LEATHER_CHESTPLATE),
    COMBO("combo", XMaterial.FISHING_ROD),
    BUILD_UHC("build-uhc", XMaterial.LAVA_BUCKET);

    private final String key;
    private final XMaterial icon;

    KitMode(String key, XMaterial icon) {
        this.key = key;
        this.icon = icon;
    }

    public String getKey() {
        return key;
    }

    public XMaterial getIcon() {
        return icon;
    }

    public boolean isDamageless() {
        return this == SUMO || this == BOXING;
    }

    public void applyPreset(Kit kit) {
        for (KitRule rule : KitRule.values()) {
            kit.set(rule, rule.getDefaultEnabled());
            kit.setValue(rule, rule.getDefaultValue());
        }
        switch (this) {
            case SUMO:
                kit.set(KitRule.HUNGER, false);
                kit.set(KitRule.FALL_DAMAGE, false);
                kit.set(KitRule.DROP_ITEMS, false);
                kit.set(KitRule.PICKUP_ITEMS, false);
                break;
            case BOXING:
                kit.set(KitRule.HUNGER, false);
                kit.set(KitRule.FALL_DAMAGE, false);
                kit.setValue(KitRule.BOXING_HITS, 100);
                break;
            case COMBO:
                kit.set(KitRule.HUNGER, false);
                kit.set(KitRule.FALL_DAMAGE, false);
                break;
            case BUILD_UHC:
                kit.set(KitRule.BUILD, true);
                kit.set(KitRule.NATURAL_REGEN, false);
                kit.set(KitRule.DROP_ITEMS, true);
                kit.setValue(KitRule.ENDERPEARL_COOLDOWN, 0);
                break;
            default:
                break;
        }
    }

    public static KitMode parse(String raw) {
        if (raw != null) {
            for (KitMode mode : values()) {
                if (mode.name().equalsIgnoreCase(raw.trim()) || mode.key.equalsIgnoreCase(raw.trim())) return mode;
            }
        }
        return CLASSIC;
    }
}
