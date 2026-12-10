package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.menu.Menu;
import org.bukkit.entity.Player;

public class SettingsMenu extends Menu {
    public SettingsMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.settings.title");
    }

    @Override
    public int getRows() {
        return 3;
    }

    @Override
    protected void setItems() {
        final PlayerData data = plugin.getPlayerDataManager().get(player);
        java.util.List<org.bukkit.inventory.ItemStack> icons = new java.util.ArrayList<>();
        java.util.List<Runnable> actions = new java.util.ArrayList<>();
        icons.add(toggleIcon(XMaterial.NAME_TAG, data.isAllowRequests(), "gui.settings.requests"));
        actions.add(() -> data.setAllowRequests(!data.isAllowRequests()));
        if (!plugin.getPartyManager().isExternal()) {
            icons.add(toggleIcon(XMaterial.CAKE, data.isAllowPartyInvites(), "gui.settings.party-invites"));
            actions.add(() -> data.setAllowPartyInvites(!data.isAllowPartyInvites()));
        }
        icons.add(toggleIcon(XMaterial.ENDER_EYE, data.isAllowSpectators(), "gui.settings.spectators"));
        actions.add(() -> data.setAllowSpectators(!data.isAllowSpectators()));
        if (plugin.getConfig().getBoolean("scoreboard.enabled", true)) {
            icons.add(toggleIcon(XMaterial.ITEM_FRAME, data.isShowScoreboard(), "gui.settings.scoreboard"));
            actions.add(() -> {
                data.setShowScoreboard(!data.isShowScoreboard());
                plugin.getScoreboardManager().refresh(player);
            });
        }
        int[][] layouts = {{13}, {11, 15}, {10, 13, 16}, {10, 12, 14, 16}};
        int[] layout = layouts[icons.size() - 1];
        for (int i = 0; i < icons.size(); i++) {
            final Runnable action = actions.get(i);
            button(layout[i], icons.get(i), e -> {
                action.run();
                refresh();
            });
        }
        fill();
    }
}
