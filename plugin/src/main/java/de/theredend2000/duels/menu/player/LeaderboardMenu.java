package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.StatType;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

public class LeaderboardMenu extends Menu {
    private static final int[] RANK_SLOTS = {13, 21, 23, 29, 30, 31, 32, 33, 39, 41};
    private static final StatType[] CATEGORIES = {StatType.ELO, StatType.WINS, StatType.KILLS, StatType.WINSTREAK,
            StatType.BEST_WINSTREAK, StatType.MATCHES};
    private static final XMaterial[] CATEGORY_ICONS = {XMaterial.NETHER_STAR, XMaterial.EMERALD, XMaterial.IRON_SWORD,
            XMaterial.BLAZE_POWDER, XMaterial.GOLD_INGOT, XMaterial.BOOK};

    private final StatType stat;
    private final Kit kit;

    public LeaderboardMenu(Player player, Main plugin, StatType stat, Kit kit) {
        super(player, plugin);
        this.stat = kit == null && stat == null ? StatType.ELO : stat;
        this.kit = kit;
    }

    private String categoryName() {
        if (kit != null) return msg().plain("gui.leaderboard.kit-category", "%kit%", Text.color(kit.getDisplayName()));
        return msg().plain("stats." + stat.getKey());
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.leaderboard.title", "%category%", Text.strip(categoryName()));
    }

    @Override
    public int getRows() {
        return 6;
    }

    @Override
    protected void setItems() {
        for (int i = 0; i < CATEGORIES.length; i++) {
            final StatType type = CATEGORIES[i];
            boolean selected = kit == null && stat == type;
            button(1 + i, new ItemBuilder(CATEGORY_ICONS[i])
                    .name(msg().plain("gui.leaderboard.category.name", "%category%", msg().plain("stats." + type.getKey())))
                    .lore(msg().getList(selected ? "gui.leaderboard.category.lore-selected" : "gui.leaderboard.category.lore"))
                    .glow(selected).hideFlags().build(),
                    e -> new LeaderboardMenu(player, plugin, type, null).setPreviousMenu(previousMenu).open());
        }
        button(7, kit == null ? icon(XMaterial.DIAMOND_SWORD, "gui.leaderboard.kits")
                        : KitIcons.base(plugin, kit).lore(msg().getList("gui.leaderboard.kits.lore")).glow(true).build(),
                e -> new KitSelectMenu(player, plugin,
                        selected -> new LeaderboardMenu(player, plugin, null, selected).setPreviousMenu(previousMenu).open(),
                        Kit::isRanked).title("gui.leaderboard.kits-title").setPreviousMenu(this).open());

        List<LeaderboardEntry> entries = kit != null
                ? plugin.getLeaderboardManager().getKit(kit.getName())
                : plugin.getLeaderboardManager().get(stat);
        for (int i = 0; i < RANK_SLOTS.length; i++) {
            if (i >= entries.size()) {
                item(RANK_SLOTS[i], icon(XMaterial.SKELETON_SKULL, "gui.leaderboard.empty-rank", "%rank%", String.valueOf(i + 1)));
                continue;
            }
            LeaderboardEntry entry = entries.get(i);
            String color = i == 0 ? "&6" : i == 1 ? "&f" : i == 2 ? "&c" : "&7";
            button(RANK_SLOTS[i], new ItemBuilder(XMaterial.PLAYER_HEAD)
                    .skullOwner(Bukkit.getOfflinePlayer(entry.getUuid()))
                    .amount(i + 1)
                    .name(msg().plain("gui.leaderboard.entry.name", "%color%", Text.color(color),
                            "%rank%", String.valueOf(i + 1), "%player%", entry.getName() == null ? "?" : entry.getName()))
                    .lore(msg().getList("gui.leaderboard.entry.lore",
                            "%category%", categoryName(), "%value%", String.valueOf(entry.getValue())))
                    .build(), e -> StatsMenu.open(player, plugin, entry.getUuid(), this));
        }
        item(49, icon(XMaterial.CLOCK, "gui.leaderboard.info",
                "%minutes%", String.valueOf(Math.max(1, plugin.getConfig().getLong("leaderboards.refresh-seconds", 300) / 60))));
        fillBorder();
        fill();
    }

    @Override
    protected int closeSlot() {
        return 45;
    }
}
