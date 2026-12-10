package de.theredend2000.duels.arena;

import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SelectionManager {
    private final Map<UUID, LazyLocation[]> selections = new HashMap<>();

    public void setPos(Player player, int index, LazyLocation location) {
        LazyLocation[] selection = selections.get(player.getUniqueId());
        if (selection == null) {
            selection = new LazyLocation[2];
            selections.put(player.getUniqueId(), selection);
        }
        selection[index] = location;
    }

    public LazyLocation getPos(Player player, int index) {
        LazyLocation[] selection = selections.get(player.getUniqueId());
        return selection == null ? null : selection[index];
    }

    public boolean hasSelection(Player player) {
        return getPos(player, 0) != null && getPos(player, 1) != null;
    }

    public void clear(Player player) {
        selections.remove(player.getUniqueId());
    }
}
