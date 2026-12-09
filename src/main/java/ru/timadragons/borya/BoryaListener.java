package ru.timadragons.borya;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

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
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Cat cat)) return;

        BoryaData data = findBoryaByCat(cat);
        if (data == null) return;

        Player player = event.getPlayer();
        if (!(cat.getOwner() instanceof Player owner) || !owner.getUniqueId().equals(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        ItemStack hand = player.getInventory().getItemInMainHand();

        if (hand.getType() != Material.AIR && manager.isBoryaFood(hand.getType())) {
            AttributeInstance maxHpAttr = cat.getAttribute(Attribute.MAX_HEALTH);
            double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
            if (cat.getHealth() < maxHp) {
                double newHp = Math.min(maxHp, cat.getHealth() + 8.0);
                cat.setHealth(newHp);
                consumeOneFromHand(player, hand);
                cat.getWorld().playSound(cat.getLocation(), Sound.ENTITY_CAT_EAT, 1f, 1.1f);
                cat.getWorld().spawnParticle(Particle.HEART, cat.getLocation().add(0, 0.7, 0), 6, 0.3, 0.3, 0.3);
                player.sendMessage(ChatColor.GREEN + "Боря #" + data.getIndex() + " поел! Здоровье: " + (int) newHp + "/" + (int) maxHp);
                return;
            }
        }

        if (hand.getType() != Material.AIR) {
            ItemStack toGive = hand.clone();
            toGive.setAmount(1);
            if (manager.giveItemToBorya(player, data.getIndex(), toGive)) {
                consumeOneFromHand(player, hand);
                cat.getWorld().playSound(cat.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.9f, 1.2f);
                player.sendMessage(ChatColor.GREEN + "Передал Боре #" + data.getIndex() + ": "
                        + ChatColor.YELLOW + hand.getType().name().toLowerCase().replace('_', ' '));
            } else {
                player.sendMessage(ChatColor.RED + "Рюкзак Бори #" + data.getIndex() + " полон! Прокачай рюкзак или открой его.");
            }
            return;
        }

        manager.openUpgradeMenu(player, data.getIndex());
    }

    private void consumeOneFromHand(Player player, ItemStack hand) {
        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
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
        Entity damager = event.getDamager();
        if (damager instanceof Cat cat) {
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
            String name = cat.getCustomName();
            if (name == null) return null;
            for (BoryaData data : manager.getPlayerBoryas(owner.getUniqueId()).values()) {
                if (name.contains("#" + data.getIndex())) {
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

        if (title.startsWith(ChatColor.DARK_PURPLE + "Прокачка Бори #")) {
            event.setCancelled(true);
            int index = parseIndexFromTitle(title);
            if (index == -1) return;

            BoryaData data = manager.getBorya(player.getUniqueId(), index);
            if (data == null) return;

            int slot = event.getRawSlot();
            if (slot == 10) {
                upgradeStat(player, data, "здоровье");
            } else if (slot == 12) {
                upgradeStat(player, data, "скорость");
            } else if (slot == 14) {
                upgradeStat(player, data, "бой");
            } else if (slot == 16) {
                upgradeStat(player, data, "рюкзак");
            } else if (slot == 19) {
                manager.setBoryaMode(player, index, "FOLLOW");
                manager.openUpgradeMenu(player, index);
            } else if (slot == 20) {
                manager.setBoryaMode(player, index, "WOOD");
                manager.openUpgradeMenu(player, index);
            } else if (slot == 21) {
                manager.feedBoryaFromBackpack(player, index);
                manager.openUpgradeMenu(player, index);
            } else if (slot == 22) {
                player.closeInventory();
                manager.openBackpack(player, index);
            } else if (slot == 24) {
                manager.setBoryaMode(player, index, "MINE");
                manager.openUpgradeMenu(player, index);
            } else if (slot == 25) {
                manager.setBoryaMode(player, index, "GATHER");
                manager.openUpgradeMenu(player, index);
            }
        }
    }

    private void upgradeStat(Player player, BoryaData data, String stat) {
        int currentLevel;
        int costPerLevel;
        switch (stat) {
            case "здоровье" -> { currentLevel = data.getHealthLevel(); costPerLevel = 3; }
            case "скорость" -> { currentLevel = data.getSpeedLevel(); costPerLevel = 3; }
            case "бой" -> { currentLevel = data.getCombatLevel(); costPerLevel = 4; }
            case "рюкзак" -> { currentLevel = data.getBackpackLevel(); costPerLevel = 5; }
            default -> { return; }
        }

        int cost = currentLevel * costPerLevel;
        if (player.getLevel() < cost) {
            player.sendMessage(ChatColor.RED + "Нужно " + cost + " ур. опыта! У тебя сейчас: " + player.getLevel());
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        player.setLevel(player.getLevel() - cost);
        switch (stat) {
            case "здоровье" -> data.setHealthLevel(currentLevel + 1);
            case "скорость" -> data.setSpeedLevel(currentLevel + 1);
            case "бой" -> data.setCombatLevel(currentLevel + 1);
            case "рюкзак" -> data.setBackpackLevel(currentLevel + 1);
        }

        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        player.sendMessage(ChatColor.GREEN + "Характеристика Бори #" + data.getIndex() + " прокачана до ур. " + (currentLevel + 1));
        manager.spawnCat(player, data);
        manager.saveAllData();
        manager.openUpgradeMenu(player, data.getIndex());
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        String title = event.getView().getTitle();
        if (title.startsWith(ChatColor.DARK_PURPLE + "Рюкзак Бори #")) {
            int index = parseIndexFromTitle(title);
            if (index != -1) {
                Inventory inv = event.getInventory();
                manager.saveBackpack(player, index, inv);
                player.sendMessage(ChatColor.GRAY + "Рюкзак Бори #" + index + " сохранён.");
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
