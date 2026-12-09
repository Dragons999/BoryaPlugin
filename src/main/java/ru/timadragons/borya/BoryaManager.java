package ru.timadragons.borya;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Cat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

public class BoryaManager {

    private final JavaPlugin plugin;

    public BoryaManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public Cat spawnBorya(Location location, Player owner) {
        if (location == null || location.getWorld() == null) {
            return null;
        }

        Cat borya = (Cat) location.getWorld().spawnEntity(location, EntityType.CAT);
        borya.setCustomName(ChatColor.GOLD + "Боря");
        borya.setCustomNameVisible(true);

        if (owner != null) {
            borya.setTamed(true);
            borya.setOwner(owner);
        }

        applyStats(borya, 40.0, 0.35, 6.0);
        return borya;
    }

    public void applyStats(Cat borya, double maxHealth, double movementSpeed, double attackDamage) {
        if (borya == null) {
            return;
        }

        setAttributeValue(borya, Attribute.MAX_HEALTH, maxHealth);
        borya.setHealth(maxHealth);

        setAttributeValue(borya, Attribute.MOVEMENT_SPEED, movementSpeed);
        setAttributeValue(borya, Attribute.ATTACK_DAMAGE, attackDamage);
    }

    private void setAttributeValue(Cat entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public boolean isSummonItem(ItemStack item) {
        return false;
    }

    public void summonNewBorya(Player player) {
        if (player != null) {
            spawnBorya(player.getLocation(), player);
        }
    }

    public void spawnAllForPlayer(Player player) {
        if (player != null) {
            spawnBorya(player.getLocation(), player);
        }
    }

    public void despawnAllForPlayer(UUID playerId) {
    }

    public Map<Integer, BoryaData> getPlayerBoryas(UUID playerId) {
        return Collections.emptyMap();
    }

    public BoryaData getBorya(UUID playerId, int index) {
        return getPlayerBoryas(playerId).get(index);
    }

    public void openBackpack(Player player, int index) {
    }

    public Cat spawnCat(Player player, BoryaData data) {
        if (player == null) {
            return null;
        }
        return spawnBorya(player.getLocation(), player);
    }

    public void openUpgradeMenu(Player player, int index) {
    }

    public void saveBackpack(Player player, int index, Inventory inventory) {
    }

    public void registerRecipe() {
    }

    public void despawnAll() {
    }
                                             }

