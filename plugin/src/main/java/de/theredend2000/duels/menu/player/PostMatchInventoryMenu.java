package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.MatchManager;
import de.theredend2000.duels.match.PostMatchInventory;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class PostMatchInventoryMenu extends Menu {
    private final PostMatchInventory inventoryData;

    public PostMatchInventoryMenu(Player player, Main plugin, PostMatchInventory inventoryData) {
        super(player, plugin);
        this.inventoryData = inventoryData;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.match-inventory.title", "%player%", inventoryData.getName());
    }

    @Override
    public int getRows() {
        return 6;
    }

    @Override
    protected void setItems() {
        ItemStack[] storage = inventoryData.getStorage();
        for (int i = 9; i < 36 && i < storage.length; i++) {
            if (!Materials.isAir(storage[i])) item(i - 9, storage[i]);
        }
        for (int i = 0; i < 9 && i < storage.length; i++) {
            if (!Materials.isAir(storage[i])) item(27 + i, storage[i]);
        }
        ItemStack[] armor = inventoryData.getArmor();
        for (int i = 0; i < 4 && i < armor.length; i++) {
            if (!Materials.isAir(armor[3 - i])) item(36 + i, armor[3 - i]);
        }
        if (inventoryData.getOffHand() != null) item(40, inventoryData.getOffHand());
        for (int i = 36; i < 45; i++) {
            if (buttons[i] == null) item(i, accentItem());
        }

        item(45, icon(XMaterial.GLISTERING_MELON_SLICE, "gui.match-inventory.health",
                "%health%", Text.hearts(inventoryData.getHealth()),
                "%max%", Text.hearts(inventoryData.getMaxHealth()),
                "%bar%", Text.heartBar(inventoryData.getHealth(), inventoryData.getMaxHealth())));
        item(46, icon(XMaterial.COOKED_BEEF, "gui.match-inventory.food", "%food%", String.valueOf(inventoryData.getFood())));
        List<String> effects = new ArrayList<>();
        for (String effect : inventoryData.getEffects()) {
            effects.add(msg().plain("gui.match-inventory.effect-line", "%effect%", effect));
        }
        if (effects.isEmpty()) effects.add(msg().plain("gui.match-inventory.no-effects"));
        item(47, new ItemBuilder(XMaterial.BREWING_STAND).name(msg().plain("gui.match-inventory.effects.name"))
                .lore(effects).hideFlags().build());
        int potions = inventoryData.countItems(MatchManager.POTION_TYPES);
        item(48, new ItemBuilder(XMaterial.SPLASH_POTION).amount(Math.max(1, potions))
                .name(msg().plain("gui.match-inventory.potions.name", "%amount%", String.valueOf(potions)))
                .lore(msg().getList("gui.match-inventory.potions.lore")).hideFlags().build());
        item(50, icon(XMaterial.DIAMOND_SWORD, "gui.match-inventory.stats",
                "%hits%", String.valueOf(inventoryData.getHits()),
                "%combo%", String.valueOf(inventoryData.getLongestCombo()),
                "%damage%", Text.hearts(inventoryData.getDamageDealt())));
        item(51, icon(inventoryData.isDead() ? XMaterial.SKELETON_SKULL : XMaterial.TOTEM_OF_UNDYING,
                inventoryData.isDead() ? "gui.match-inventory.dead" : "gui.match-inventory.alive"));
        for (int i = 45; i < 54; i++) {
            if (buttons[i] == null) item(i, fillerItem());
        }
    }
}
