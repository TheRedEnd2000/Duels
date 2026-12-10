package de.theredend2000.duels.menu;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;

public class ConfirmMenu extends Menu {
    private final String question;
    private final Runnable onConfirm;

    public ConfirmMenu(Player player, Main plugin, String question, Runnable onConfirm) {
        super(player, plugin);
        this.question = question;
        this.onConfirm = onConfirm;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.confirm.title");
    }

    @Override
    public int getRows() {
        return 3;
    }

    @Override
    protected int closeSlot() {
        return -1;
    }

    @Override
    protected void setItems() {
        item(13, new ItemBuilder(XMaterial.PLAYER_HEAD).skullTexture(Heads.WARNING).name(question)
                .lore(msg().getList("gui.confirm.info.lore")).build());
        button(11, icon(XMaterial.LIME_STAINED_GLASS_PANE, "gui.confirm.accept"), e -> {
            onConfirm.run();
            if (previousMenu != null) {
                previousMenu.open();
            } else {
                player.closeInventory();
            }
        });
        button(15, icon(XMaterial.RED_STAINED_GLASS_PANE, "gui.confirm.decline"), e -> back());
        fill();
    }
}
