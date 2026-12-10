package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.replay.ReplaySession;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class ReplayPlayersMenu extends PagedMenu<ReplaySession.Fake> {
    private final ReplaySession session;

    public ReplayPlayersMenu(Player player, Main plugin, ReplaySession session) {
        super(player, plugin);
        this.session = session;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.replay-players.title");
    }

    @Override
    protected List<ReplaySession.Fake> getEntries() {
        return session.getFakes();
    }

    @Override
    protected ItemStack render(ReplaySession.Fake fake) {
        String color = fake.participant.team == 0 ? "&9" : "&c";
        if (fake.eliminated) {
            return new ItemBuilder(XMaterial.SKELETON_SKULL)
                    .name(color + fake.participant.name)
                    .lore(msg().getList("gui.replay-players.eliminated"))
                    .build();
        }
        return new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(Bukkit.getOfflinePlayer(fake.participant.uuid))
                .name(color + fake.participant.name)
                .lore(msg().getList("gui.replay-players.lore",
                        "%health%", Text.hearts(fake.health), "%max%", Text.hearts(fake.maxHealth)))
                .build();
    }

    @Override
    protected void click(ReplaySession.Fake fake, InventoryClickEvent event) {
        if (fake.eliminated) return;
        player.closeInventory();
        session.teleportTo(fake);
    }
}
