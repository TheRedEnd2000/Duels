package de.theredend2000.duels.menu.admin;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.kit.KitMode;
import de.theredend2000.duels.menu.ConfirmMenu;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;

public class KitModeMenu extends Menu {
    private static final int[] SLOTS = {11, 12, 13, 14, 15};

    private final Kit kit;

    public KitModeMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-mode.title", "%kit%", kit.getName());
    }

    @Override
    public int getRows() {
        return 3;
    }

    @Override
    protected void setItems() {
        KitMode[] modes = KitMode.values();
        for (int i = 0; i < modes.length && i < SLOTS.length; i++) {
            final KitMode mode = modes[i];
            boolean selected = kit.getMode() == mode;
            String base = "modes." + mode.getKey();
            button(SLOTS[i], new ItemBuilder(mode.getIcon())
                    .name((selected ? "&a" : "&e") + msg().plain(base + ".name"))
                    .lore(msg().getList(selected ? "gui.kit-mode.selected-lore" : "gui.kit-mode.entry-lore",
                            "%description%", msg().plain(base + ".description")))
                    .glow(selected)
                    .hideFlags().build(), e -> {
                if (kit.getMode() == mode) return;
                new ConfirmMenu(player, plugin, msg().plain("gui.kit-mode.confirm", "%mode%", msg().plain(base + ".name")), () -> {
                    kit.setMode(mode);
                    mode.applyPreset(kit);
                    plugin.getKitManager().save(kit);
                    msg().send(player, "kit.mode-set", "%kit%", kit.getName(), "%mode%", msg().plain(base + ".name"));
                }).setPreviousMenu(previousMenu != null ? previousMenu : this).open();
            });
        }
        fillBorder();
        fill();
    }
}
