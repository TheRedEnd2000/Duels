package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.party.Party;
import de.theredend2000.duels.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class PartyListMenu extends PagedMenu<Party> {
    public PartyListMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.party-list.title");
    }

    @Override
    protected List<Party> getEntries() {
        List<Party> list = new ArrayList<>();
        for (Party party : plugin.getPartyManager().getParties()) {
            if (party.isOpen() && party.getLeaderPlayer() != null) list.add(party);
        }
        return list;
    }

    @Override
    protected ItemStack render(Party party) {
        StringBuilder members = new StringBuilder();
        for (Player member : party.getOnlineMembers()) {
            if (members.length() > 0) members.append(", ");
            members.append(member.getName());
        }
        return new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(party.getLeaderPlayer())
                .name(msg().plain("gui.party-list.entry.name", "%leader%", party.getLeaderName()))
                .lore(msg().getList("gui.party-list.entry.lore", "%size%", String.valueOf(party.size()), "%members%", members.toString()))
                .build();
    }

    @Override
    protected void click(Party party, InventoryClickEvent event) {
        plugin.getPartyManager().join(player, party.getLeaderPlayer());
        new PartyMenu(player, plugin).open();
    }
}
