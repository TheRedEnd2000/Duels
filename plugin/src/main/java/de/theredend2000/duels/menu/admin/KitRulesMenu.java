package de.theredend2000.duels.menu.admin;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.kit.InteractCategory;
import de.theredend2000.duels.kit.KitRule;
import java.util.ArrayList;
import java.util.List;
import de.theredend2000.duels.menu.ConfirmMenu;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public class KitRulesMenu extends Menu {
    private final Kit kit;

    public KitRulesMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-rules.title", "%kit%", kit.getName());
    }

    @Override
    public int getRows() {
        return 6;
    }

    @Override
    protected void setItems() {
        String modeName = msg().plain("modes." + kit.getMode().getKey() + ".name");
        button(4, new ItemBuilder(kit.getMode().getIcon())
                .name(msg().plain("gui.kit-rules.mode.name", "%mode%", modeName))
                .lore(msg().getList("gui.kit-rules.mode.lore", "%mode%", modeName,
                        "%description%", msg().plain("modes." + kit.getMode().getKey() + ".description")))
                .hideFlags().build(), e -> new KitModeMenu(player, plugin, kit).setPreviousMenu(this).open());

        KitRule.Category[] categories = KitRule.Category.values();
        for (int row = 0; row < categories.length; row++) {
            KitRule.Category category = categories[row];
            int start = (row + 1) * 9;
            item(start, new ItemBuilder(category.getLabel())
                    .name(msg().plain("gui.kit-rules.category." + category.getKey() + ".name"))
                    .lore(msg().getList("gui.kit-rules.category." + category.getKey() + ".lore"))
                    .hideFlags().build());
            int column = 1;
            for (final KitRule rule : KitRule.values()) {
                if (rule.getCategory() != category || !rule.isVisibleIn(kit.getMode())) continue;
                if (column > 7) break;
                button(start + column++, render(rule), e -> click(rule, e));
            }
            if (category == KitRule.Category.WORLD && column <= 7) {
                List<String> allowed = new ArrayList<>();
                for (InteractCategory interaction : kit.getInteractions()) {
                    allowed.add(msg().plain("interact." + interaction.getKey() + ".name"));
                }
                button(start + column, new ItemBuilder(XMaterial.OAK_TRAPDOOR)
                        .name(msg().plain("gui.kit-rules.interact.name", "%count%", String.valueOf(kit.getInteractions().size())))
                        .lore(msg().getList("gui.kit-rules.interact.lore",
                                "%allowed%", allowed.isEmpty() ? msg().plain("gui.kit-rules.interact.none") : String.join(", ", allowed)))
                        .hideFlags().build(), e -> new KitInteractMenu(player, plugin, kit).setPreviousMenu(this).open());
            }
        }

        button(50, icon(com.cryptomorin.xseries.XMaterial.MILK_BUCKET,
                "gui.kit-rules.reset", "%mode%", modeName), e ->
                new ConfirmMenu(player, plugin, msg().plain("gui.kit-rules.reset-confirm", "%mode%", modeName), () -> {
                    kit.getMode().applyPreset(kit);
                    plugin.getKitManager().save(kit);
                }).setPreviousMenu(this).open());
        fillBorder();
        fill();
    }

    private ItemStack render(KitRule rule) {
        String base = "rules." + rule.getKey();
        if (rule.isNumeric()) {
            int value = effectiveValue(rule);
            String display = String.valueOf(value);
            return new ItemBuilder(rule.getIcon())
                    .name("&e" + msg().plain(base + ".name") + " &8» &f" + display)
                    .lore(msg().getList("gui.kit-rules.numeric-lore",
                            "%description%", msg().plain(base + ".description"),
                            "%value%", display, "%min%", String.valueOf(rule.getMin()), "%max%", String.valueOf(rule.getMax())))
                    .amount(Math.max(1, Math.min(64, value)))
                    .hideFlags().build();
        }
        boolean enabled = kit.is(rule);
        return new ItemBuilder(rule.getIcon())
                .name((enabled ? "&a" : "&c") + msg().plain(base + ".name"))
                .lore(msg().getList("gui.kit-rules.toggle-lore",
                        "%description%", msg().plain(base + ".description"),
                        "%state%", msg().plain(enabled ? "gui.common.enabled" : "gui.common.disabled")))
                .glow(enabled)
                .hideFlags().build();
    }

    private int effectiveValue(KitRule rule) {
        int value = kit.value(rule);
        if (rule == KitRule.COUNTDOWN && value < 0) return plugin.getConfig().getInt("match.countdown.seconds", 5);
        return value;
    }

    private void click(KitRule rule, InventoryClickEvent event) {
        if (rule.isNumeric()) {
            int step = event.isShiftClick() ? 10 : 1;
            int next = effectiveValue(rule) + (event.isRightClick() ? -step : step);
            kit.setValue(rule, rule == KitRule.COUNTDOWN ? Math.max(0, next) : next);
        } else {
            kit.set(rule, !kit.is(rule));
        }
        plugin.getKitManager().save(kit);
        refresh();
    }
}
