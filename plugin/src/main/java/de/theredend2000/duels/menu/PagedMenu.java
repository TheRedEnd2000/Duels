package de.theredend2000.duels.menu;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public abstract class PagedMenu<T> extends Menu {
    private static final int PER_PAGE = 28;
    protected int page;

    protected PagedMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    protected abstract List<T> getEntries();

    protected abstract ItemStack render(T entry);

    protected abstract void click(T entry, InventoryClickEvent event);

    protected void setStaticItems() {
    }

    protected ItemStack emptyIcon() {
        return icon(XMaterial.BARRIER, "gui.common.empty");
    }

    @Override
    public int getRows() {
        return 6;
    }

    @Override
    protected void setItems() {
        setStaticItems();
        List<T> entries = getEntries();
        int pages = Math.max(1, (int) Math.ceil(entries.size() / (double) PER_PAGE));
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;

        if (entries.isEmpty()) {
            item(22, emptyIcon());
        }
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= entries.size()) break;
            final T entry = entries.get(index);
            button(slotFor(i), render(entry), e -> click(entry, e));
        }

        if (page > 0) {
            button(48, new ItemBuilder(XMaterial.PLAYER_HEAD).skullTexture(Heads.PREVIOUS)
                    .name(msg().plain("gui.common.previous-page", "%page%", String.valueOf(page), "%pages%", String.valueOf(pages)))
                    .lore(msg().getList("gui.common.page-lore", "%page%", String.valueOf(page + 1), "%pages%", String.valueOf(pages)))
                    .build(), e -> {
                page = e.isShiftClick() ? Math.max(0, page - 10) : page - 1;
                refresh();
            });
        }
        if (page < pages - 1) {
            button(50, new ItemBuilder(XMaterial.PLAYER_HEAD).skullTexture(Heads.NEXT)
                    .name(msg().plain("gui.common.next-page", "%page%", String.valueOf(page + 2), "%pages%", String.valueOf(pages)))
                    .lore(msg().getList("gui.common.page-lore", "%page%", String.valueOf(page + 1), "%pages%", String.valueOf(pages)))
                    .build(), e -> {
                page = e.isShiftClick() ? Math.min(pages - 1, page + 10) : page + 1;
                refresh();
            });
        }
        fillBorder();
    }

    protected static int slotFor(int index) {
        return 10 + (index / 7) * 9 + index % 7;
    }
}
