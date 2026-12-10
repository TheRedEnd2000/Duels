package de.theredend2000.duels.menu;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

public abstract class Menu implements InventoryHolder {
    protected final Player player;
    protected final Main plugin;
    protected Inventory inventory;
    protected Button[] buttons;
    protected Menu previousMenu;
    private volatile boolean closing;
    private boolean reopening;
    private org.bukkit.scheduler.BukkitTask refreshTask;

    protected Menu(Player player, Main plugin) {
        this.player = player;
        this.plugin = plugin;
    }

    public abstract String getTitle();

    public abstract int getRows();

    protected abstract void setItems();

    public boolean allowPlayerInventory() {
        return false;
    }

    public void handleClick(InventoryClickEvent event) {
    }

    public void onClose(InventoryCloseEvent event) {
    }

    protected int autoRefreshTicks() {
        return 0;
    }

    public final void handleClose(InventoryCloseEvent event) {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        onClose(event);
    }

    protected MessageManager msg() {
        return plugin.getMessageManager();
    }

    public void open() {
        Inventory old = inventory;
        boolean replacing = old != null && old.getViewers().contains(player);
        String title = Text.color(getTitle());
        if (title.length() > 32 && de.theredend2000.duels.platform.MinecraftVersion.get().isLessThan(1, 9, 0)) {
            title = title.substring(0, 32);
        }
        inventory = Bukkit.createInventory(this, getRows() * 9, title);
        buttons = new Button[getRows() * 9];
        setItems();
        addCloseOrBack();
        reopening = replacing;
        try {
            player.openInventory(inventory);
        } finally {
            reopening = false;
        }
        closing = false;
        if (autoRefreshTicks() > 0 && refreshTask == null) {
            refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                if (closing || !player.isOnline()) return;
                if (inventory.getViewers().contains(player)) refresh();
            }, autoRefreshTicks(), autoRefreshTicks());
        }
    }

    public void refresh() {
        if (inventory == null) {
            open();
            return;
        }
        inventory.clear();
        buttons = new Button[getRows() * 9];
        setItems();
        addCloseOrBack();
        player.updateInventory();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public Player getPlayer() {
        return player;
    }

    public Menu setPreviousMenu(Menu previousMenu) {
        this.previousMenu = previousMenu;
        return this;
    }

    public void back() {
        if (previousMenu != null) {
            previousMenu.open();
        } else {
            player.closeInventory();
        }
    }

    public void setButton(int slot, Button button) {
        if (slot < 0 || slot >= buttons.length) return;
        buttons[slot] = button;
        inventory.setItem(slot, button.getIcon());
    }

    protected static int[] centered(int center, int count) {
        int[] slots = new int[count];
        for (int i = 0; i < count; i++) {
            slots[i] = center - (count - 1) + i * 2;
        }
        return slots;
    }

    public void button(int slot, ItemStack icon, Consumer<InventoryClickEvent> action) {
        setButton(slot, new Button(icon, action));
    }

    public void item(int slot, ItemStack icon) {
        setButton(slot, new Button(icon, null));
    }

    public void updateSlot(int slot, ItemStack icon) {
        if (slot >= 0 && slot < buttons.length && buttons[slot] != null) {
            buttons[slot].setIcon(icon);
            inventory.setItem(slot, icon);
        }
    }

    protected int closeSlot() {
        return getRows() * 9 - 5;
    }

    protected void addCloseOrBack() {
        if (closeSlot() < 0) return;
        Button existing = buttons[closeSlot()];
        if (existing != null && !isFiller(existing.getIcon())) {
            return;
        }
        ItemStack icon = previousMenu == null
                ? new ItemBuilder(XMaterial.PLAYER_HEAD).skullTexture(Heads.CLOSE).name(msg().plain("gui.common.close")).build()
                : new ItemBuilder(XMaterial.PLAYER_HEAD).skullTexture(Heads.BACK)
                .name(msg().plain("gui.common.back", "%menu%", Text.color(previousMenu.getTitle()))).build();
        button(closeSlot(), icon, e -> back());
    }

    private static ItemStack filler;
    private static ItemStack accent;

    public static ItemStack fillerItem() {
        if (filler == null) {
            filler = new ItemBuilder(XMaterial.GRAY_STAINED_GLASS_PANE).hideTooltip().build();
        }
        return filler;
    }

    public static ItemStack accentItem() {
        if (accent == null) {
            accent = new ItemBuilder(XMaterial.BLACK_STAINED_GLASS_PANE).hideTooltip().build();
        }
        return accent;
    }

    private static boolean isFiller(ItemStack item) {
        return item != null && (item.isSimilar(fillerItem()) || item.isSimilar(accentItem()));
    }

    public void fill() {
        for (int i = 0; i < buttons.length; i++) {
            if (buttons[i] == null) item(i, fillerItem());
        }
    }

    public void fillBorder() {
        int size = buttons.length;
        int rows = size / 9;
        for (int i = 0; i < 9; i++) {
            if (buttons[i] == null) item(i, accentItem());
            if (buttons[size - 9 + i] == null) item(size - 9 + i, accentItem());
        }
        for (int r = 1; r < rows - 1; r++) {
            if (buttons[r * 9] == null) item(r * 9, accentItem());
            if (buttons[r * 9 + 8] == null) item(r * 9 + 8, accentItem());
        }
    }

    protected ItemStack icon(XMaterial material, String base, String... placeholders) {
        return new ItemBuilder(material)
                .name(msg().plain(base + ".name", placeholders))
                .lore(msg().getList(base + ".lore", placeholders))
                .hideFlags()
                .build();
    }

    protected ItemStack toggleIcon(XMaterial material, boolean enabled, String base, String... placeholders) {
        String state = msg().plain(enabled ? "gui.common.enabled" : "gui.common.disabled");
        String[] all = new String[placeholders.length + 2];
        System.arraycopy(placeholders, 0, all, 0, placeholders.length);
        all[placeholders.length] = "%state%";
        all[placeholders.length + 1] = state;
        return new ItemBuilder(enabled ? material : XMaterial.GRAY_DYE)
                .name(msg().plain(base + ".name", all))
                .lore(msg().getList(base + ".lore", all))
                .glow(enabled)
                .hideFlags()
                .build();
    }

    public void performClick(InventoryClickEvent event) {
        if (event.getClickedInventory() != null && event.getClickedInventory().equals(inventory)) {
            int slot = event.getSlot();
            if (slot >= 0 && slot < buttons.length && buttons[slot] != null) {
                buttons[slot].onClick(event);
            }
        }
        handleClick(event);
    }

    public void handleDrag(InventoryDragEvent event) {
        int topSize = event.getInventory().getSize();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
        if (!allowPlayerInventory()) event.setCancelled(true);
    }

    public boolean isReopening() {
        return reopening;
    }

    public boolean isClosing() {
        return closing;
    }

    public void markClosing() {
        closing = true;
    }

    protected void closeThen(Runnable runnable) {
        player.closeInventory();
        Bukkit.getScheduler().runTask(plugin, runnable);
    }
}
