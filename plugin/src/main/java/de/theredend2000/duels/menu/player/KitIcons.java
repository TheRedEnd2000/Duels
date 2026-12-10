package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.util.ItemBuilder;

public final class KitIcons {
    private KitIcons() {
    }

    public static ItemBuilder base(Main plugin, Kit kit) {
        ItemBuilder builder = kit.getIconItem() != null
                ? new ItemBuilder(kit.getIconItem())
                : ItemBuilder.of(kit.getIcon(), XMaterial.matchXMaterial(plugin.getConfig().getString("menus.default-kit-icon", "IRON_SWORD")).orElse(XMaterial.IRON_SWORD));
        return builder.name(kit.getDisplayName()).hideFlags();
    }

    public static ItemBuilder arena(Main plugin, Arena arena) {
        return ItemBuilder.of(arena.getIcon(), XMaterial.matchXMaterial(plugin.getConfig().getString("menus.default-arena-icon", "GRASS_BLOCK")).orElse(XMaterial.GRASS_BLOCK))
                .name(arena.getDisplayName()).hideFlags();
    }
}
