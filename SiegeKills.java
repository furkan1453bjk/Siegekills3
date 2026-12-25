package de.siegekills;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class SiegeKills extends JavaPlugin implements TabExecutor {

    private WarManager warManager;
    private ChestManager chestManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.chestManager = new ChestManager(this);
        this.warManager = new WarManager(this, chestManager);

        getServer().getPluginManager().registerEvents(warManager, this);
        getServer().getPluginManager().registerEvents(chestManager, this);

        if (getCommand("siege") != null) {
            getCommand("siege").setExecutor(this);
            getCommand("siege").setTabCompleter(this);
        }

        getLogger().info("SiegeKills aktiviert (Paper 1.21.11 + Towny).");
    }

    @Override
    public void onDisable() {
        getLogger().info("SiegeKills deaktiviert.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Nur Spieler koennen diesen Befehl nutzen.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            player.sendMessage("§6[SiegeKills] §ePunkte: §f" + warManager.getPoints(player.getUniqueId())
                    + " §7| §eRevolte ab: §f" + getConfig().getInt("war.revolt-threshold", 100)
                    + " §7| §eAnnektierung ab: §f" + getConfig().getInt("war.annex-threshold", 250));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "revolt" -> warManager.tryStartRevolt(player);
            case "annex" -> warManager.tryAnnexTown(player, args.length > 1 ? args[1] : "");
            case "restock" -> {
                int page = 1;
                if (args.length > 1) {
                    try {
                        page = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {
                        page = 1;
                    }
                }
                chestManager.openRestockPage(player, page);
            }
            case "steak" -> chestManager.giveSteakBundle(player);
            case "potion" -> {
                String variant = args.length > 1 ? args[1] : "speed";
                chestManager.giveSplashPotion(player, variant);
            }
            default -> player.sendMessage("§cNutze: /siege <status|revolt|annex|restock|steak|potion>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("status", "revolt", "annex", "restock", "steak", "potion");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("potion")) {
            return List.of("speed", "strength", "fireresistance");
        }
        return List.of();
    }

    public WarManager getWarManager() {
        return warManager;
    }

    public ChestManager getChestManager() {
        return chestManager;
    }
}
