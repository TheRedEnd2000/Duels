package de.theredend2000.duels.menu.player;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.PagedMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class KitSelectMenu extends PagedMenu<Kit> {
    private final Consumer<Kit> callback;
    private final Predicate<Kit> filter;
    private String titleKey = "gui.kit-select.title";
    private String loreKey = "gui.kit-select.lore";

    public KitSelectMenu(Player player, Main plugin, Consumer<Kit> callback, Predicate<Kit> filter) {
        super(player, plugin);
        this.callback = callback;
        this.filter = filter == null ? k -> true : filter;
    }

    public static KitSelectMenu forEditor(Player player, Main plugin) {
        KitSelectMenu menu = new KitSelectMenu(player, plugin,
                kit -> plugin.getKitEditorManager().start(player, kit),
                kit -> kit.isEditable() && !kit.isEmpty() && kit.canUse(player));
        menu.titleKey = "gui.kit-select.title-editor";
        menu.loreKey = "gui.kit-select.lore-editor";
        return menu;
    }

    public KitSelectMenu title(String key) {
        this.titleKey = key;
        return this;
    }

    @Override
    public String getTitle() {
        return msg().plain(titleKey);
    }

    @Override
    protected List<Kit> getEntries() {
        List<Kit> list = new ArrayList<>();
        for (Kit kit : plugin.getKitManager().getSorted(true)) {
            if (filter.test(kit)) list.add(kit);
        }
        return list;
    }

    @Override
    protected ItemStack render(Kit kit) {
        List<String> lore = new ArrayList<>(kit.getDescription());
        boolean hasLayout = plugin.getPlayerDataManager().get(player).getLayout(kit.getName()) != null;
        lore.addAll(msg().getList(loreKey, "%layout%", msg().plain(hasLayout ? "gui.kit-select.layout-custom" : "gui.kit-select.layout-default")));
        return KitIcons.base(plugin, kit).lore(lore).build();
    }

    @Override
    protected void click(Kit kit, InventoryClickEvent event) {
        callback.accept(kit);
    }
}
