package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class IconPickerMenu extends PagedMenu<XMaterial> {
    private enum Filter {ALL, BLOCKS, ITEMS}

    private static List<XMaterial> allMaterials;

    private final String subject;
    private final XMaterial current;
    private final Consumer<ItemStack> onPick;
    private String search = "";
    private Filter filter = Filter.ALL;

    public IconPickerMenu(Player player, Main plugin, String subject, XMaterial current, Consumer<ItemStack> onPick) {
        super(player, plugin);
        this.subject = subject;
        this.current = current;
        this.onPick = onPick;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.icon-picker.title", "%name%", subject);
    }

    @Override
    protected List<XMaterial> getEntries() {
        List<XMaterial> result = new ArrayList<>();
        String query = search.toLowerCase(Locale.ROOT).replace(' ', '_');
        for (XMaterial material : materials()) {
            boolean block = material.parseMaterial().isBlock();
            if (filter == Filter.BLOCKS && !block) continue;
            if (filter == Filter.ITEMS && block) continue;
            if (!query.isEmpty() && !material.name().toLowerCase(Locale.ROOT).contains(query)) continue;
            result.add(material);
        }
        return result;
    }

    @Override
    protected ItemStack render(XMaterial material) {
        boolean selected = material == current;
        return new ItemBuilder(material)
                .name((selected ? "&a" : "&f") + Text.capitalize(material.name()))
                .lore(msg().getList(selected ? "gui.icon-picker.selected-lore" : "gui.icon-picker.entry-lore"))
                .glow(selected)
                .hideFlags()
                .build();
    }

    @Override
    protected void click(XMaterial material, InventoryClickEvent event) {
        ItemStack item = material.parseItem();
        if (item == null) return;
        item.setAmount(1);
        onPick.accept(item);
    }

    @Override
    protected void setStaticItems() {
        button(2, new ItemBuilder(XMaterial.OAK_SIGN)
                .name(msg().plain("gui.icon-picker.search.name"))
                .lore(msg().getList("gui.icon-picker.search.lore", "%search%", search.isEmpty() ? "-" : search))
                .glow(!search.isEmpty()).hideFlags().build(), e -> {
            if (e.isRightClick()) {
                search = "";
                page = 0;
                refresh();
                return;
            }
            plugin.getChatInput().prompt(player, "general.search-prompt", input -> {
                search = input.trim();
                page = 0;
                open();
            }, this::open);
        });
        button(4, icon(XMaterial.CHEST, "gui.icon-picker.from-inventory"), e -> {
        });
        String filterName = msg().plain("gui.icon-picker.filter." + filter.name().toLowerCase(Locale.ROOT));
        button(6, new ItemBuilder(filter == Filter.ITEMS ? XMaterial.STICK : filter == Filter.BLOCKS ? XMaterial.STONE : XMaterial.HOPPER)
                .name(msg().plain("gui.icon-picker.filter.name", "%filter%", filterName))
                .lore(msg().getList("gui.icon-picker.filter.lore", "%filter%", filterName))
                .hideFlags().build(), e -> {
            filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
            page = 0;
            refresh();
        });
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (event.getClickedInventory() == null || event.getClickedInventory().equals(inventory)) return;
        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (Materials.isAir(clicked)) return;
        ItemStack copy = clicked.clone();
        copy.setAmount(1);
        onPick.accept(copy);
    }

    private static synchronized List<XMaterial> materials() {
        if (allMaterials != null) return allMaterials;
        Method isItem = null;
        try {
            isItem = Material.class.getMethod("isItem");
        } catch (NoSuchMethodException ignored) {
        }
        List<XMaterial> list = new ArrayList<>();
        for (XMaterial xMaterial : XMaterial.values()) {
            if (!xMaterial.isSupported()) continue;
            Material material = xMaterial.parseMaterial();
            if (material == null || Materials.isAir(material)) continue;
            if (material.name().startsWith("LEGACY_")) continue;
            if (isItem != null) {
                try {
                    if (!(Boolean) isItem.invoke(material)) continue;
                } catch (Exception ignored) {
                }
            }
            if (xMaterial.parseItem() == null) continue;
            list.add(xMaterial);
        }
        allMaterials = Collections.unmodifiableList(list);
        return allMaterials;
    }
}
