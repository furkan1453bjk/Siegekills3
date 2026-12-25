package de.siegekills;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChestManager implements Listener {

    private static final String TITLE_PREFIX = "Siege Restock ";

    private final SiegeKills plugin;
    private final int totalSlots;
    private final int pageSize;
    private final int steakDefaultAmount;
    private final Map<Integer, ItemStack[]> pages = new HashMap<>();

    public ChestManager(SiegeKills plugin) {
        this.plugin = plugin;
        this.totalSlots = Math.max(45, plugin.getConfig().getInt("restock.chest-slots", 150));
        this.pageSize = Math.max(9, Math.min(45, plugin.getConfig().getInt("restock.page-size", 45)));
        this.steakDefaultAmount = Math.max(1, plugin.getConfig().getInt("restock.steak-default-amount", 128));
    }

    public int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) totalSlots / pageSize));
    }

    public void openRestockPage(Player player, int page) {
        int totalPages = getTotalPages();
        int safePage = Math.max(1, Math.min(page, totalPages));

        Inventory inv = Bukkit.createInventory(null, 54, TITLE_PREFIX + "(" + safePage + "/" + totalPages + ")");
        ItemStack[] stored = pages.computeIfAbsent(safePage, k -> new ItemStack[pageSize]);

        for (int i = 0; i < Math.min(pageSize, stored.length); i++) {
            if (stored[i] != null) {
                inv.setItem(i, stored[i].clone());
            }
        }

        ItemStack prev = button(Material.ARROW, "§eVorherige Seite");
        ItemStack info = button(Material.PAPER, "§6Seite " + safePage + " / " + totalPages);
        ItemStack next = button(Material.ARROW, "§eNaechste Seite");
        ItemStack steakBtn = button(Material.COOKED_BEEF, "§aSteak-Restock (" + steakDefaultAmount + ")");

        inv.setItem(45, prev);
        inv.setItem(49, info);
        inv.setItem(50, steakBtn);
        inv.setItem(53, next);

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        String title = event.getView().getTitle();
        if (!title.startsWith(TITLE_PREFIX)) {
            return;
        }

        int currentPage = parsePage(title);
        int slot = event.getRawSlot();
        Inventory top = event.getView().getTopInventory();

        if (slot >= 45 && slot < 54) {
            event.setCancelled(true);
            if (slot == 45) {
                openRestockPage(player, currentPage - 1);
            } else if (slot == 53) {
                openRestockPage(player, currentPage + 1);
            } else if (slot == 50) {
                giveSteakBundle(player);
            }
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack[] pageContents = pages.computeIfAbsent(currentPage, k -> new ItemStack[pageSize]);
            for (int i = 0; i < pageSize; i++) {
                ItemStack item = top.getItem(i);
                pageContents[i] = item != null ? item.clone() : null;
            }
        });
    }

    public void giveSteakBundle(Player player) {
        int remaining = steakDefaultAmount;
        while (remaining > 0) {
            int give = Math.min(64, remaining);
            player.getInventory().addItem(new ItemStack(Material.COOKED_BEEF, give));
            remaining -= give;
        }
        player.sendMessage("§aDu hast " + steakDefaultAmount + "x Steak erhalten.");
    }

    public void giveSplashPotion(Player player, String variant) {
        ItemStack stack = createSplashPotion(variant);
        player.getInventory().addItem(stack);
        player.sendMessage("§aSplash-Trank (" + variant.toLowerCase() + ") erhalten.");
    }

    public ItemStack createSplashPotion(String variant) {
        ItemStack stack = new ItemStack(Material.SPLASH_POTION, 1);
        PotionMeta meta = (PotionMeta) stack.getItemMeta();
        if (meta != null) {
            switch (variant.toLowerCase()) {
                case "speed" -> meta.setBasePotionType(PotionType.STRONG_SWIFTNESS);
                case "strength" -> meta.setBasePotionType(PotionType.STRONG_STRENGTH);
                case "fireresistance" -> meta.setBasePotionType(PotionType.LONG_FIRE_RESISTANCE);
                default -> meta.setBasePotionType(PotionType.WATER);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack button(Material material, String name) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(List.of("§7SiegeKills Restock-GUI"));
            item.setItemMeta(meta);
        }
        return item;
    }

    private int parsePage(String title) {
        try {
            int start = title.indexOf('(') + 1;
            int slash = title.indexOf('/', start);
            return Integer.parseInt(title.substring(start, slash).trim());
        } catch (Exception ignored) {
            return 1;
        }
    }
}
