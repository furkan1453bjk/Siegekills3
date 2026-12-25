package de.siegekills;

import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WarManager implements Listener {

    private final SiegeKills plugin;
    private final ChestManager chestManager;
    private final Map<UUID, Integer> warPoints = new HashMap<>();
    private final Map<String, Set<String>> annexedTownsByNationOrTown = new HashMap<>();
    private final Set<String> activeRevolts = new HashSet<>();
    private final Map<UUID, CombatHit> lastCombatHits = new ConcurrentHashMap<>();

    private record CombatHit(UUID attackerId, long timestamp) {}

    public WarManager(SiegeKills plugin, ChestManager chestManager) {
        this.plugin = plugin;
        this.chestManager = chestManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        Player attacker = resolveDirectPlayerAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }

        lastCombatHits.put(
                victim.getUniqueId(),
                new CombatHit(attacker.getUniqueId(), System.currentTimeMillis())
        );
    }

    private Player resolveDirectPlayerAttacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        UUID victimId = victim.getUniqueId();

        boolean blockMinecarts = plugin.getConfig().getBoolean("war.block-minecart-kills", true);
        EntityDamageEvent lastDamage = victim.getLastDamageCause();

        if (blockMinecarts && isMinecartOrExploitDeath(lastDamage)) {
            lastCombatHits.remove(victimId);
            return;
        }

        Player killer = victim.getKiller();
        long combatTagMillis = plugin.getConfig().getInt("war.combat-tag-seconds", 12) * 1000L;
        if (killer == null) {
            CombatHit hit = lastCombatHits.get(victimId);
            if (hit != null && (System.currentTimeMillis() - hit.timestamp()) <= combatTagMillis) {
                killer = Bukkit.getPlayer(hit.attackerId());
            }
        }

        lastCombatHits.remove(victimId);

        if (killer == null || killer.equals(victim)) {
            return;
        }

        if (isSameTown(killer, victim)) {
            return;
        }

        int points = plugin.getConfig().getInt("war.points-per-kill", 10);
        int updated = warPoints.merge(killer.getUniqueId(), points, Integer::sum);
        killer.sendMessage("§6[SiegeKills] §a+" + points + " Kriegspunkte §7(Gesamt: §f" + updated + "§7)");
    }

    private boolean isMinecartOrExploitDeath(EntityDamageEvent lastDamage) {
        if (lastDamage == null) {
            return false;
        }

        EntityDamageEvent.DamageCause cause = lastDamage.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.CRAMMING
                || cause == EntityDamageEvent.DamageCause.SUFFOCATION
                || cause == EntityDamageEvent.DamageCause.FALL) {
            return true;
        }

        if (lastDamage instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Minecart || damager instanceof ExplosiveMinecart) {
                return true;
            }
        }

        return false;
    }

    private boolean isSameTown(Player a, Player b) {
        try {
            Resident ra = TownyAPI.getInstance().getResident(a);
            Resident rb = TownyAPI.getInstance().getResident(b);
            if (ra != null && rb != null && ra.hasTown() && rb.hasTown()) {
                return ra.getTownOrNull().equals(rb.getTownOrNull());
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    public void tryStartRevolt(Player player) {
        int threshold = plugin.getConfig().getInt("war.revolt-threshold", 100);
        int pts = getPoints(player.getUniqueId());
        if (pts < threshold) {
            player.sendMessage("§cDu brauchst mindestens " + threshold + " Kriegspunkte fuer eine Revolte.");
            return;
        }

        Resident resident = TownyAPI.getInstance().getResident(player);
        Town town = resident != null ? resident.getTownOrNull() : null;
        if (town == null) {
            player.sendMessage("§cDu bist in keiner Stadt.");
            return;
        }

        if (activeRevolts.add(town.getName().toLowerCase())) {
            warPoints.put(player.getUniqueId(), pts - threshold);
            Bukkit.broadcastMessage("§4[Revolte] §c" + town.getName() + " hat eine Revolte gestartet!");
        } else {
            player.sendMessage("§eIn deiner Stadt laeuft bereits eine Revolte.");
        }
    }

    public void tryAnnexTown(Player player, String targetTownName) {
        if (targetTownName == null || targetTownName.isBlank()) {
            player.sendMessage("§cNutze: /siege annex <Stadtname>");
            return;
        }

        int threshold = plugin.getConfig().getInt("war.annex-threshold", 250);
        int pts = getPoints(player.getUniqueId());
        if (pts < threshold) {
            player.sendMessage("§cDu brauchst mindestens " + threshold + " Kriegspunkte zur Annektierung.");
            return;
        }

        Town target = TownyAPI.getInstance().getTown(targetTownName);
        if (target == null) {
            player.sendMessage("§cStadt nicht gefunden: " + targetTownName);
            return;
        }

        Resident resident = TownyAPI.getInstance().getResident(player);
        String ownerKey = (resident != null && resident.hasTown())
                ? resident.getTownOrNull().getName().toLowerCase()
                : player.getUniqueId().toString();

        warPoints.put(player.getUniqueId(), pts - threshold);
        annexedTownsByNationOrTown
                .computeIfAbsent(ownerKey, k -> new HashSet<>())
                .add(target.getName().toLowerCase());

        Bukkit.broadcastMessage("§4[Annektierung] §f" + target.getName() + " wurde dauerhaft annektiert!");
    }

    public int getPoints(UUID playerId) {
        return warPoints.getOrDefault(playerId, 0);
    }

    public ChestManager getChestManager() {
        return chestManager;
    }
}
