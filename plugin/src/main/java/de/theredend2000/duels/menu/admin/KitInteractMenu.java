package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.InteractCategory;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;

public class KitInteractMenu extends Menu {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    private final Kit kit;

    public KitInteractMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-interact.title", "%kit%", kit.getName());
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected void setItems() {
        item(4, icon(XMaterial.OAK_TRAPDOOR, "gui.kit-interact.info",
                "%count%", String.valueOf(kit.getInteractions().size()),
                "%total%", String.valueOf(InteractCategory.values().length)));
        InteractCategory[] categories = InteractCategory.values();
        for (int i = 0; i < categories.length && i < SLOTS.length; i++) {
            final InteractCategory category = categories[i];
            boolean allowed = kit.allowsInteraction(category);
            String base = "interact." + category.getKey();
            button(SLOTS[i], new ItemBuilder(category.getIcon())
                    .name((allowed ? "&a" : "&c") + msg().plain(base + ".name"))
                    .lore(msg().getList("gui.kit-interact.entry-lore",
                            "%blocks%", msg().plain(base + ".blocks"),
                            "%state%", msg().plain(allowed ? "gui.kit-interact.allowed" : "gui.kit-interact.blocked")))
                    .glow(allowed)
                    .hideFlags().build(), e -> {
                if (!kit.getInteractions().remove(category)) kit.getInteractions().add(category);
                save();
            });
        }
        button(38, icon(XMaterial.LIME_DYE, "gui.kit-interact.allow-all"), e -> {
            java.util.Collections.addAll(kit.getInteractions(), InteractCategory.values());
            save();
        });
        button(42, icon(XMaterial.RED_DYE, "gui.kit-interact.block-all"), e -> {
            kit.getInteractions().clear();
            save();
        });
        fillBorder();
        fill();
    }

    private void save() {
        plugin.getKitManager().save(kit);
        refresh();
    }
}
