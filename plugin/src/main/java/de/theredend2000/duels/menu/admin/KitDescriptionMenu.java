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
import java.util.Collections;
import java.util.List;

public class KitDescriptionMenu extends Menu {
    private static final int MAX_LINES = 14;
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    private final Kit kit;

    public KitDescriptionMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-description.title", "%kit%", kit.getName());
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected void setItems() {
        List<String> lines = kit.getDescription();
        List<String> preview = new ArrayList<>(lines);
        if (preview.isEmpty()) preview.add(msg().plain("gui.kit-description.empty"));
        item(4, KitIcons.base(plugin, kit).lore(preview).build());

        for (int i = 0; i < lines.size() && i < MAX_LINES; i++) {
            final int index = i;
            button(SLOTS[i], new ItemBuilder(XMaterial.PAPER)
                    .name(msg().plain("gui.kit-description.line.name", "%number%", String.valueOf(i + 1)))
                    .lore(msg().getList("gui.kit-description.line.lore", "%text%", Text.color(lines.get(i))))
                    .amount(i + 1)
                    .hideFlags().build(), e -> {
                if (e.isShiftClick()) {
                    int target = e.isRightClick() ? index + 1 : index - 1;
                    if (target >= 0 && target < lines.size()) {
                        Collections.swap(lines, index, target);
                        save();
                    }
                    return;
                }
                if (e.isRightClick()) {
                    lines.remove(index);
                    save();
                    return;
                }
                plugin.getChatInput().prompt(player, "kit.description-line-prompt", input -> {
                    if (index < lines.size()) lines.set(index, withColor(input));
                    plugin.getKitManager().save(kit);
                    open();
                }, this::open, "%number%", String.valueOf(index + 1));
            });
        }

        if (lines.size() < MAX_LINES) {
            button(39, icon(XMaterial.LIME_DYE, "gui.kit-description.add"), e ->
                    plugin.getChatInput().prompt(player, "kit.description-line-prompt", input -> {
                        lines.add(withColor(input));
                        plugin.getKitManager().save(kit);
                        open();
                    }, this::open, "%number%", String.valueOf(lines.size() + 1)));
        }
        if (!lines.isEmpty()) {
            button(41, icon(XMaterial.LAVA_BUCKET, "gui.kit-description.clear"), e ->
                    new ConfirmMenu(player, plugin, msg().plain("gui.kit-description.clear-confirm"), () -> {
                        lines.clear();
                        plugin.getKitManager().save(kit);
                    }).setPreviousMenu(this).open());
        }
        fillBorder();
        fill();
    }

    private static String withColor(String input) {
        String trimmed = input.trim();
        return trimmed.startsWith("&") || trimmed.startsWith("§") || trimmed.startsWith("#") ? trimmed : "&7" + trimmed;
    }

    private void save() {
        plugin.getKitManager().save(kit);
        refresh();
    }
}
