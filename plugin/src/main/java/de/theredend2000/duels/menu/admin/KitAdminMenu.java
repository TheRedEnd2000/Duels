package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.ConfirmMenu;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.menu.player.KitIcons;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class KitAdminMenu extends Menu {
    private Kit kit;

    public KitAdminMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-admin.title", "%kit%", kit.getName());
    }

    @Override
    public int getRows() {
        return 6;
    }

    private void save() {
        plugin.getKitManager().save(kit);
    }

    @Override
    protected void setItems() {
        List<String> info = new ArrayList<>(Text.color(kit.getDescription()));
        info.add("");
        info.add(msg().plain("gui.kit-admin.preview-mode", "%mode%", msg().plain("modes." + kit.getMode().getKey() + ".name")));
        info.addAll(Text.color(kit.summarize(10)));
        item(4, KitIcons.base(plugin, kit).lore(info).build());

        label(9, XMaterial.ORANGE_STAINED_GLASS_PANE, "contents");
        button(10, icon(XMaterial.CHEST, "gui.kit-admin.set-contents"), e -> {
            kit.setContents(player);
            save();
            msg().send(player, "kit.contents-set", "%kit%", kit.getName());
            refresh();
        });
        button(11, icon(XMaterial.ARMOR_STAND, "gui.kit-admin.load"), e -> {
            player.closeInventory();
            kit.apply(player, null);
            kit.applyEffects(player);
            msg().send(player, "kit.loaded", "%kit%", kit.getName());
        });
        List<String> effects = new ArrayList<>(msg().getList("gui.kit-admin.effects.lore-top"));
        for (String effect : kit.getEffects()) {
            de.theredend2000.duels.util.Effects.Entry entry = de.theredend2000.duels.util.Effects.Entry.parse(effect);
            if (entry == null) continue;
            effects.add(msg().plain("gui.kit-admin.effects.line",
                    "%effect%", de.theredend2000.duels.util.Effects.displayName(entry.key),
                    "%level%", String.valueOf(entry.amplifier + 1),
                    "%duration%", entry.seconds < 0 ? msg().plain("gui.kit-effects.whole-match") : Text.formatDuration(entry.seconds)));
        }
        if (kit.getEffects().isEmpty()) effects.add(msg().plain("gui.kit-admin.no-effects"));
        effects.addAll(msg().getList("gui.kit-admin.effects.lore"));
        button(12, new ItemBuilder(XMaterial.BREWING_STAND)
                        .name(msg().plain("gui.kit-admin.effects.name", "%count%", String.valueOf(kit.getEffects().size())))
                        .lore(effects).hideFlags().build(),
                e -> new KitEffectsMenu(player, plugin, kit).setPreviousMenu(this).open());

        label(18, XMaterial.LIGHT_BLUE_STAINED_GLASS_PANE, "appearance");
        button(19, icon(XMaterial.ITEM_FRAME, "gui.kit-admin.icon", "%icon%", Text.capitalize(kit.getIcon())), e ->
                new IconPickerMenu(player, plugin, kit.getName(), de.theredend2000.duels.util.Materials.match(kit.getIcon(), XMaterial.IRON_SWORD), item -> {
                    kit.setIcon(XMaterial.matchXMaterial(item).name());
                    kit.setIconItem(item.hasItemMeta() ? item : null);
                    save();
                    open();
                }).setPreviousMenu(this).open());
        button(20, icon(XMaterial.NAME_TAG, "gui.kit-admin.rename", "%name%", kit.getName()), e ->
                plugin.getChatInput().prompt(player, "kit.name-prompt", input -> {
                    String name = input.trim();
                    if (!Text.isValidName(name)) {
                        msg().send(player, "general.invalid-name");
                    } else if (!name.equalsIgnoreCase(kit.getName()) && plugin.getKitManager().get(name) != null) {
                        msg().send(player, "kit.exists", "%kit%", name);
                    } else if (!name.equals(kit.getName())) {
                        plugin.getQueueManager().clearKit(kit);
                        String old = kit.getName();
                        kit = plugin.getKitManager().rename(kit, name);
                        msg().send(player, "kit.renamed", "%old%", old, "%new%", name);
                    }
                    open();
                }, this::open));
        button(21, icon(XMaterial.WRITABLE_BOOK, "gui.kit-admin.description",
                "%lines%", String.valueOf(kit.getDescription().size())),
                e -> new KitDescriptionMenu(player, plugin, kit).setPreviousMenu(this).open());

        label(27, XMaterial.RED_STAINED_GLASS_PANE, "game");
        String modeName = msg().plain("modes." + kit.getMode().getKey() + ".name");
        button(28, new ItemBuilder(kit.getMode().getIcon())
                        .name(msg().plain("gui.kit-admin.mode.name", "%mode%", modeName))
                        .lore(msg().getList("gui.kit-admin.mode.lore", "%mode%", modeName,
                                "%description%", msg().plain("modes." + kit.getMode().getKey() + ".description")))
                        .hideFlags().build(),
                e -> new KitModeMenu(player, plugin, kit).setPreviousMenu(this).open());
        button(29, icon(XMaterial.REDSTONE_TORCH, "gui.kit-admin.rules"), e -> new KitRulesMenu(player, plugin, kit).setPreviousMenu(this).open());
        button(30, icon(XMaterial.GRASS_BLOCK, "gui.kit-admin.arenas",
                "%arenas%", kit.getArenas().isEmpty() ? msg().plain("gui.common.all") : String.join(", ", kit.getArenas())),
                e -> new KitArenasMenu(player, plugin, kit).setPreviousMenu(this).open());

        label(36, XMaterial.LIME_STAINED_GLASS_PANE, "queues");
        button(37, toggleIcon(XMaterial.DIAMOND_SWORD, kit.isRanked(), "gui.kit-admin.ranked"), e -> {
            kit.setRanked(!kit.isRanked());
            save();
            refresh();
        });
        button(38, toggleIcon(XMaterial.IRON_SWORD, kit.isUnranked(), "gui.kit-admin.unranked"), e -> {
            kit.setUnranked(!kit.isUnranked());
            save();
            refresh();
        });
        button(39, toggleIcon(XMaterial.BOOK, kit.isEditable(), "gui.kit-admin.editable"), e -> {
            kit.setEditable(!kit.isEditable());
            save();
            refresh();
        });
        final String suggested = "duels.kit." + kit.getName().toLowerCase(java.util.Locale.ROOT);
        boolean hasPermission = !kit.getPermission().isEmpty();
        button(40, icon(XMaterial.TRIPWIRE_HOOK, hasPermission ? "gui.kit-admin.permission" : "gui.kit-admin.permission-none",
                "%permission%", kit.getPermission(), "%suggested%", suggested, "%kit%", kit.getName()), e -> {
            if (e.isRightClick()) {
                kit.setPermission("");
                save();
                refresh();
                return;
            }
            if (e.isShiftClick()) {
                kit.setPermission(suggested);
                save();
                msg().send(player, "kit.permission-set", "%kit%", kit.getName(), "%permission%", suggested);
                refresh();
                return;
            }
            plugin.getChatInput().prompt(player, "kit.permission-prompt", input -> {
                kit.setPermission(input.trim().replace(" ", ""));
                save();
                msg().send(player, "kit.permission-set", "%kit%", kit.getName(), "%permission%", kit.getPermission());
                open();
            }, this::open, "%suggested%", suggested);
        });

        button(47, toggleIcon(XMaterial.LIME_DYE, kit.isEnabled(), "gui.kit-admin.enabled"), e -> {
            kit.setEnabled(!kit.isEnabled());
            if (!kit.isEnabled()) plugin.getQueueManager().clearKit(kit);
            save();
            refresh();
        });
        button(51, icon(XMaterial.BARRIER, "gui.kit-admin.delete"), e ->
                new ConfirmMenu(player, plugin, msg().plain("gui.kit-admin.delete-confirm", "%kit%", kit.getName()), () -> {
                    plugin.getQueueManager().clearKit(kit);
                    plugin.getKitManager().remove(kit);
                    if (plugin.getConfig().getBoolean("storage.delete-kit-stats-with-kit", false)) {
                        plugin.getDataRepository().deleteKitData(kit.getName());
                    }
                    msg().send(player, "kit.deleted", "%kit%", kit.getName());
                }).setPreviousMenu(previousMenu).open());
        fillBorder();
        fill();
    }

    private void label(int slot, XMaterial pane, String key) {
        item(slot, new ItemBuilder(pane)
                .name(msg().plain("gui.kit-admin.section." + key + ".name"))
                .lore(msg().getList("gui.kit-admin.section." + key + ".lore"))
                .hideFlags().build());
    }
}
