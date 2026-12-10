package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.arena.ArenaState;
import de.theredend2000.duels.arena.Cuboid;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.menu.ConfirmMenu;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.menu.player.KitIcons;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.LazyLocation;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Particles;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class ArenaEditorMenu extends Menu {
    private Arena arena;

    public ArenaEditorMenu(Player player, Main plugin, Arena arena) {
        super(player, plugin);
        this.arena = arena;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.arena-editor.title", "%arena%", arena.getName());
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected int autoRefreshTicks() {
        return 40;
    }

    private boolean editable() {
        ArenaState state = arena.getState();
        if (state == ArenaState.IN_USE || state == ArenaState.RESETTING) {
            msg().send(player, "arena.in-use");
            return false;
        }
        return true;
    }

    @Override
    protected void setItems() {
        item(4, KitIcons.arena(plugin, arena).lore(checklist()).build());

        label(9, XMaterial.LIGHT_BLUE_STAINED_GLASS_PANE, "spawns");
        location(11, XMaterial.BLUE_WOOL, 1, "spawn-a", arena.getSpawnA(), false,
                loc -> arena.setSpawnA(loc == null ? null : LazyLocation.centered(loc)));
        location(12, XMaterial.RED_WOOL, 2, "spawn-b", arena.getSpawnB(), false,
                loc -> arena.setSpawnB(loc == null ? null : LazyLocation.centered(loc)));
        location(14, XMaterial.ENDER_EYE, 1, "spectator", arena.getSpectatorSpawn(), true,
                loc -> arena.setSpectatorSpawn(loc == null ? null : LazyLocation.of(loc)));
        location(15, XMaterial.OAK_DOOR, 1, "lobby", arena.getLobby(), true,
                loc -> arena.setLobby(loc == null ? null : LazyLocation.of(loc)));

        label(18, XMaterial.LIME_STAINED_GLASS_PANE, "region");
        location(20, XMaterial.STONE_AXE, 1, "pos1", arena.getPos1(), false,
                loc -> arena.setPos1(loc == null ? null : LazyLocation.of(loc.getBlock().getLocation())));
        location(21, XMaterial.IRON_AXE, 2, "pos2", arena.getPos2(), false,
                loc -> arena.setPos2(loc == null ? null : LazyLocation.of(loc.getBlock().getLocation())));
        button(22, icon(XMaterial.GLOWSTONE_DUST, "gui.arena-editor.show-region"), e -> {
            Cuboid shown = arena.getRegion();
            if (shown == null) {
                msg().send(player, "arena.no-region");
                return;
            }
            player.closeInventory();
            showRegion(shown);
            msg().send(player, "arena.region-shown");
        });
        button(23, icon(XMaterial.STICK, "gui.arena-editor.wand"), e -> {
            plugin.getItemManager().give(player, ItemManager.WAND);
            msg().send(player, "arena.wand-received");
        });
        boolean hasSelection = plugin.getSelectionManager().hasSelection(player);
        button(24, icon(XMaterial.BLAZE_ROD, "gui.arena-editor.from-wand",
                "%selection%", msg().plain(hasSelection ? "gui.common.text-yes" : "gui.common.text-no")), e -> {
            if (!editable()) return;
            if (!plugin.getSelectionManager().hasSelection(player)) {
                msg().send(player, "arena.no-selection");
                return;
            }
            arena.setPos1(plugin.getSelectionManager().getPos(player, 0));
            arena.setPos2(plugin.getSelectionManager().getPos(player, 1));
            save();
            msg().send(player, "arena.region-set", "%arena%", arena.getName(), "%size%", arena.getRegion() == null ? "-" : arena.getRegion().toDisplay());
            refresh();
        });

        label(27, XMaterial.ORANGE_STAINED_GLASS_PANE, "general");
        button(29, icon(XMaterial.ITEM_FRAME, "gui.arena-editor.icon", "%icon%", Text.capitalize(arena.getIcon())), e ->
                new IconPickerMenu(player, plugin, arena.getName(), Materials.match(arena.getIcon(), XMaterial.GRASS_BLOCK), item -> {
                    arena.setIcon(XMaterial.matchXMaterial(item).name());
                    save();
                    open();
                }).setPreviousMenu(this).open());
        button(30, icon(XMaterial.NAME_TAG, "gui.arena-editor.rename", "%name%", arena.getName()), e -> {
            if (!editable()) return;
            plugin.getChatInput().prompt(player, "arena.name-prompt", input -> {
                String name = input.trim();
                if (!Text.isValidName(name)) {
                    msg().send(player, "general.invalid-name");
                } else if (!name.equalsIgnoreCase(arena.getName()) && plugin.getArenaManager().get(name) != null) {
                    msg().send(player, "arena.exists", "%arena%", name);
                } else if (!name.equals(arena.getName()) && editable()) {
                    String old = arena.getName();
                    arena = plugin.getArenaManager().rename(arena, name);
                    msg().send(player, "arena.renamed", "%old%", old, "%new%", name);
                }
                open();
            }, this::open);
        });
        button(32, icon(XMaterial.DIAMOND_SWORD, "gui.arena-editor.kits",
                "%kits%", arena.getKits().isEmpty() ? msg().plain("gui.common.all") : String.join(", ", arena.getKits())),
                e -> new ArenaKitsMenu(player, plugin, arena).setPreviousMenu(this).open());
        button(33, toggleIcon(XMaterial.LIME_DYE, arena.isEnabled(), "gui.arena-editor.enabled"), e -> {
            arena.setEnabled(!arena.isEnabled());
            save();
            refresh();
        });

        button(38, icon(XMaterial.ENDER_PEARL, "gui.arena-editor.teleport"), e -> {
            Location target = arena.getSpectatorLocation();
            if (target == null) {
                msg().send(player, "arena.no-location");
                return;
            }
            player.closeInventory();
            player.teleport(target);
        });
        button(42, icon(XMaterial.BARRIER, "gui.arena-editor.delete"), e -> {
            if (!editable()) return;
            new ConfirmMenu(player, plugin, msg().plain("gui.arena-editor.delete-confirm", "%arena%", arena.getName()), () -> {
                plugin.getArenaManager().remove(arena);
                msg().send(player, "arena.deleted", "%arena%", arena.getName());
            }).setPreviousMenu(previousMenu).open();
        });
        fillBorder();
        fill();
    }

    private List<String> checklist() {
        List<String> lore = new ArrayList<>(msg().getList("gui.arena-editor.info.lore",
                "%status%", msg().plain("gui.arena-status." + arena.getState().name().toLowerCase(Locale.ROOT))));
        lore.add(step(arena.getSpawnA() != null, "gui.arena-editor.spawn-a.name"));
        lore.add(step(arena.getSpawnB() != null, "gui.arena-editor.spawn-b.name"));
        lore.add(step(arena.hasRegion(), "gui.arena-editor.region-step"));
        lore.add(optional(arena.getSpectatorSpawn() != null, "gui.arena-editor.spectator.name"));
        lore.add(optional(arena.getLobby() != null, "gui.arena-editor.lobby.name"));
        lore.add("");
        lore.add(msg().plain(arena.getMissingSetup().isEmpty() ? "gui.arena-editor.info.complete" : "gui.arena-editor.info.incomplete"));
        return lore;
    }

    private String step(boolean done, String nameKey) {
        return msg().plain(done ? "gui.arena-editor.step-done" : "gui.arena-editor.step-missing", "%step%", Text.strip(msg().plain(nameKey)));
    }

    private String optional(boolean done, String nameKey) {
        return msg().plain(done ? "gui.arena-editor.step-done" : "gui.arena-editor.step-optional", "%step%", Text.strip(msg().plain(nameKey)));
    }

    private void location(int slot, XMaterial material, int amount, String key, LazyLocation current, boolean optional, Consumer<Location> setter) {
        List<String> lore = new ArrayList<>();
        lore.add(current == null ? msg().plain(optional ? "gui.arena-editor.not-set-optional" : "gui.arena-editor.not-set")
                : msg().plain("gui.arena-editor.set-at", "%location%", current.toDisplay()));
        lore.add("");
        lore.addAll(msg().getList(current == null ? "gui.arena-editor.location-actions-unset"
                : optional ? "gui.arena-editor.location-actions-optional" : "gui.arena-editor.location-actions"));
        ItemStack icon = new ItemBuilder(material)
                .name((current == null ? (optional ? "&7" : "&c") : "&a") + Text.strip(msg().plain("gui.arena-editor." + key + ".name")))
                .lore(lore)
                .amount(amount)
                .glow(current != null)
                .hideFlags()
                .build();
        button(slot, icon, (InventoryClickEvent e) -> {
            if (e.isRightClick() && e.isShiftClick()) {
                if (!optional || current == null || !editable()) return;
                setter.accept(null);
                save();
                msg().send(player, "arena.location-removed", "%location%", Text.strip(msg().plain("gui.arena-editor." + key + ".name")), "%arena%", arena.getName());
                refresh();
                return;
            }
            if (e.isRightClick()) {
                Location target = current == null ? null : current.toLocation();
                if (target == null) {
                    msg().send(player, "arena.no-location");
                    return;
                }
                player.closeInventory();
                player.teleport(target);
                return;
            }
            if (!editable()) return;
            setter.accept(player.getLocation());
            save();
            msg().send(player, "arena.location-set", "%location%", Text.strip(msg().plain("gui.arena-editor." + key + ".name")), "%arena%", arena.getName());
            refresh();
        });
    }

    private void showRegion(final Cuboid region) {
        final World world = Bukkit.getWorld(region.getWorld());
        if (world == null) return;
        final java.util.List<Location> points = new java.util.ArrayList<>();
        int x1 = region.getMinX(), y1 = region.getMinY(), z1 = region.getMinZ();
        int x2 = region.getMaxX() + 1, y2 = Math.min(region.getMaxY() + 1, region.getMinY() + 80), z2 = region.getMaxZ() + 1;
        long edges = 4L * ((x2 - x1) + (y2 - y1) + (z2 - z1));
        double step = Math.max(1, edges / 600.0);
        for (double x = x1; x <= x2; x += step) {
            for (int y : new int[]{y1, y2}) {
                points.add(new Location(world, x, y, z1));
                points.add(new Location(world, x, y, z2));
            }
        }
        for (double z = z1; z <= z2; z += step) {
            for (int y : new int[]{y1, y2}) {
                points.add(new Location(world, x1, y, z));
                points.add(new Location(world, x2, y, z));
            }
        }
        for (double y = y1; y <= y2; y += step) {
            points.add(new Location(world, x1, y, z1));
            points.add(new Location(world, x2, y, z1));
            points.add(new Location(world, x1, y, z2));
            points.add(new Location(world, x2, y, z2));
        }
        final int[] runs = {0};
        final org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || runs[0]++ >= 20) {
                task[0].cancel();
                return;
            }
            for (Location point : points) Particles.show(player, point);
        }, 0L, 10L);
    }

    private void label(int slot, XMaterial pane, String key) {
        item(slot, new ItemBuilder(pane)
                .name(msg().plain("gui.arena-editor.section." + key + ".name"))
                .lore(msg().getList("gui.arena-editor.section." + key + ".lore"))
                .hideFlags().build());
    }

    private void save() {
        plugin.getArenaManager().save(arena);
    }
}
