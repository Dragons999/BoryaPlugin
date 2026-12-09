package ru.timadragons.borya;

import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;

public class BoryaListener implements Listener {
    private final BoryaManager manager;

    public BoryaListener(BoryaManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!manager.isSummonItem(player.getInventory().getItemInMainHand())) return;

        event.setCancelled(true);
        manager.summonNewBorya(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        manager.spawnAllForPlayer(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.despawnAllForPlayer(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();
        if (attacker instanceof Cat cat) {
            if (cat.getCustomName() != null && cat.getCustomName().contains("Боря")) {
                BoryaData data = findBoryaByCat(cat);
                if (data != null) {
                    double bonusDamage = (data.getCombatLevel() - 1) * 2.5;
                    event.setDamage(event.getDamage() + bonusDamage);
                }
            }
        }
    }

    private BoryaData findBoryaByCat(Cat cat) {
        if (cat.getOwner() instanceof Player owner) {
            for (BoryaData data : manager.getPlayerBoryas(owner.getUniqueId()).values()) {
                if (cat.getCustomName() != null && cat.getCustomName().contains("#" + data.getIndex())) {
                    return data;
                }
            }
        }
        return null;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();

        if (title.startsWith(ChatColor.DARK_PURPLE + "Прокачка Борі #")) {
            event.setCancelled(true);
            int index = parseIndexFromTitle(title);
            if (index == -1) return;

            BoryaData data = manager.getBorya(player.getUniqueId(), index);
            if (data == null) return;

            int slot = event.getRawSlot();
            if (slot == 10) {
                upgradeStat(player, data, "health");
            } else if (slot == 12) {
                upgradeStat(player, data, "speed");
            } else if (slot == 14) {
                upgradeStat(player, data, "combat");
            } else if (slot == 16) {
                upgradeStat(player, data, "backpack");
            } else if (slot == 22) {
                player.closeInventory();
                manager.openBackpack(player, index);
            }
        }
    }

    private void upgradeStat(Player player, BoryaData data, String stat) {
        int currentLevel;
        int costPerLevel;
        switch (stat) {
            case "health" -> { currentLevel = data.getHealthLevel(); costPerLevel = 3; }
            case "speed" -> { currentLevel = data.getSpeedLevel(); costPerLevel = 3; }
            case "combat" -> { currentLevel = data.getCombatLevel(); costPerLevel = 4; }
            case "backpack" -> { currentLevel = data.getBackpackLevel(); costPerLevel = 5; }
            default -> { return; }
        }

        int cost = currentLevel * costPerLevel;
        if (player.getLevel() < cost) {
            player.sendMessage(ChatColor.RED + "Нужно " + cost + " уровней XP! У тебя сейчас: " + player.getLevel());
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        player.setLevel(player.getLevel() - cost);
        switch (stat) {
            case "health" -> data.setHealthLevel(currentLevel + 1);
            case "speed" -> data.setSpeedLevel(currentLevel + 1);
            case "combat" -> data.setCombatLevel(currentLevel + 1);
            case "backpack" -> data.setBackpackLevel(currentLevel + 1);
        }

        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        player.sendMessage(ChatColor.GREEN + "Характеристика Борі #" + data.getIndex() + " прокачана до ур. " + (currentLevel + 1) + "!");
        manager.spawnCat(player, data);
        manager.openUpgradeMenu(player, data.getIndex());
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        String title = event.getView().getTitle();
        if (title.startsWith(ChatColor.GREEN + "Рюкзак Борі #")) {
            int index = parseIndexFromTitle(title);
            if (index != -1) {
                Inventory inv = event.getInventory();
                manager.saveBackpack(player, index, inv);
                player.sendMessage(ChatColor.GRAY + "Рюкзак Борі #" + index + " сохранён.");
            }
        }
    }

    private int parseIndexFromTitle(String title) {
        int hashIndex = title.lastIndexOf('#');
        if (hashIndex == -1 || hashIndex + 1 >= title.length()) return -1;
        char c = title.charAt(hashIndex + 1);
        if (Character.isDigit(c)) {
            return Character.getNumericValue(c);
        }
        return -1;
    }
}
