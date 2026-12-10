package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.menu.player.KitIcons;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class KitListMenu extends PagedMenu<Kit> {
    public KitListMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-list.title");
    }

    @Override
    protected List<Kit> getEntries() {
        return new ArrayList<>(plugin.getKitManager().getSorted(false));
    }

    @Override
    protected void setStaticItems() {
        button(4, icon(XMaterial.EMERALD, "gui.kit-list.create"), e ->
                plugin.getChatInput().prompt(player, "kit.name-prompt", name -> {
                    if (!Text.isValidName(name)) {
                        msg().send(player, "general.invalid-name");
                    } else if (plugin.getKitManager().get(name) != null) {
                        msg().send(player, "kit.exists", "%kit%", name);
                    } else {
                        Kit kit = plugin.getKitManager().create(name, player);
                        msg().send(player, "kit.created", "%kit%", name);
                        new KitAdminMenu(player, plugin, kit).setPreviousMenu(this).open();
                        return;
                    }
                    open();
                }, this::open));
    }

    @Override
    protected ItemStack render(Kit kit) {
        List<String> lore = new ArrayList<>(msg().getList("gui.kit-list.lore",
                "%enabled%", msg().plain(kit.isEnabled() ? "gui.common.text-yes" : "gui.common.text-no"),
                "%mode%", msg().plain("modes." + kit.getMode().getKey() + ".name"),
                "%ranked%", msg().plain(kit.isRanked() ? "gui.common.text-yes" : "gui.common.text-no"),
                "%unranked%", msg().plain(kit.isUnranked() ? "gui.common.text-yes" : "gui.common.text-no")));
        lore.addAll(Text.color(kit.summarize(8)));
        lore.addAll(msg().getList("gui.kit-list.click"));
        return KitIcons.base(plugin, kit).lore(lore).build();
    }

    @Override
    protected void click(Kit kit, InventoryClickEvent event) {
        new KitAdminMenu(player, plugin, kit).setPreviousMenu(this).open();
    }
}
