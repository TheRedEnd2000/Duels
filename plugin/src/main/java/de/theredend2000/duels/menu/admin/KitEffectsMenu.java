package de.theredend2000.duels.menu.admin;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.util.Effects;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class KitEffectsMenu extends PagedMenu<PotionEffectType> {
    private static final int[] DURATIONS = {-1, 10, 30, 60, 120, 300};
    private static final int MAX_LEVEL = 5;

    private final Kit kit;
    private String search = "";
    private boolean onlyActive;

    public KitEffectsMenu(Player player, Main plugin, Kit kit) {
        super(player, plugin);
        this.kit = kit;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.kit-effects.title", "%kit%", kit.getName());
    }

    @Override
    protected List<PotionEffectType> getEntries() {
        List<PotionEffectType> result = new ArrayList<>();
        String query = search.toLowerCase(Locale.ROOT).replace('_', ' ');
        for (PotionEffectType type : Effects.all()) {
            if (onlyActive && find(type) < 0) continue;
            if (!query.isEmpty() && !Effects.displayName(type).toLowerCase(Locale.ROOT).contains(query)
                    && !Effects.key(type).toLowerCase(Locale.ROOT).replace('_', ' ').contains(query)) continue;
            result.add(type);
        }
        return result;
    }

    @Override
    protected ItemStack render(PotionEffectType type) {
        int index = find(type);
        String name = Effects.displayName(type);
        if (index < 0) {
            return new ItemBuilder(XMaterial.GLASS_BOTTLE)
                    .name(msg().plain("gui.kit-effects.inactive.name", "%effect%", name))
                    .lore(msg().getList("gui.kit-effects.inactive.lore", "%effect%", name))
                    .hideFlags()
                    .build();
        }
        Effects.Entry entry = Effects.Entry.parse(kit.getEffects().get(index));
        String duration = entry.seconds < 0 ? msg().plain("gui.kit-effects.whole-match") : Text.formatDuration(entry.seconds);
        return new ItemBuilder(XMaterial.POTION)
                .name(msg().plain("gui.kit-effects.active.name", "%effect%", name, "%level%", roman(entry.amplifier + 1)))
                .lore(msg().getList("gui.kit-effects.active.lore", "%effect%", name,
                        "%level%", roman(entry.amplifier + 1), "%max_level%", roman(MAX_LEVEL), "%duration%", duration))
                .glow(true)
                .hideFlags()
                .build();
    }

    @Override
    protected void click(PotionEffectType type, InventoryClickEvent event) {
        int index = find(type);
        if (index < 0) {
            kit.getEffects().add(new Effects.Entry(Effects.key(type), 0, -1).serialize());
        } else {
            Effects.Entry entry = Effects.Entry.parse(kit.getEffects().get(index));
            if (event.isShiftClick()) {
                entry = entry.withSeconds(nextDuration(entry.seconds));
            } else if (event.isRightClick()) {
                entry = entry.withAmplifier((entry.amplifier + 1) % MAX_LEVEL);
            } else {
                kit.getEffects().remove(index);
                save();
                return;
            }
            kit.getEffects().set(index, entry.serialize());
        }
        save();
    }

    @Override
    protected void setStaticItems() {
        button(2, new ItemBuilder(XMaterial.OAK_SIGN)
                .name(msg().plain("gui.kit-effects.search.name"))
                .lore(msg().getList("gui.kit-effects.search.lore", "%search%", search.isEmpty() ? "-" : search))
                .glow(!search.isEmpty()).hideFlags().build(), e -> {
            if (e.isRightClick()) {
                search = "";
                page = 0;
                refresh();
                return;
            }
            plugin.getChatInput().prompt(player, "general.search-prompt", input -> {
                search = input.trim();
                page = 0;
                open();
            }, this::open);
        });
        item(4, new ItemBuilder(XMaterial.BREWING_STAND)
                .name(msg().plain("gui.kit-effects.info.name"))
                .lore(msg().getList("gui.kit-effects.info.lore", "%count%", String.valueOf(kit.getEffects().size())))
                .hideFlags().build());
        button(6, toggleIcon(XMaterial.HOPPER, onlyActive, "gui.kit-effects.only-active"), e -> {
            onlyActive = !onlyActive;
            page = 0;
            refresh();
        });
        if (!kit.getEffects().isEmpty()) {
            button(53, icon(XMaterial.LAVA_BUCKET, "gui.kit-effects.clear"), e -> {
                kit.getEffects().clear();
                save();
            });
        }
    }

    private void save() {
        plugin.getKitManager().save(kit);
        refresh();
    }

    private int find(PotionEffectType type) {
        String key = Effects.key(type);
        List<String> effects = kit.getEffects();
        for (int i = 0; i < effects.size(); i++) {
            Effects.Entry entry = Effects.Entry.parse(effects.get(i));
            if (entry == null) continue;
            if (entry.key.equals(key)) return i;
            PotionEffectType stored = entry.type();
            if (stored != null && stored.equals(type)) return i;
        }
        return -1;
    }

    private static int nextDuration(int current) {
        for (int i = 0; i < DURATIONS.length; i++) {
            if (DURATIONS[i] == current) return DURATIONS[(i + 1) % DURATIONS.length];
        }
        return -1;
    }

    private static String roman(int level) {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        return level >= 1 && level <= numerals.length ? numerals[level - 1] : String.valueOf(level);
    }
}
