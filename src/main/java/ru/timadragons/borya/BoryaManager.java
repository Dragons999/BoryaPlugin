package ru.timadragons.borya;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class BoryaManager {
    private final BoryaPlugin plugin;
    private final NamespacedKey ownerKey;
    private final NamespacedKey indexKey;
    private final NamespacedKey summonItemKey;

    private final Map<UUID, Map<Integer, BoryaData>> playerBoryas = new HashMap<>();
    private final Map<UUID, Map<Integer, Cat>> spawnedCats = new HashMap<>();

    public BoryaManager(BoryaPlugin plugin) {
        this.plugin = plugin;
        this.ownerKey = new NamespacedKey(plugin, "owner");
        this.indexKey = new NamespacedKey(plugin, "index");
        this.summonItemKey = new NamespacedKey(plugin, "summon_borya");
    }

    public ItemStack createSummonItem() {
        ItemStack item = new ItemStack(Material.SALMON);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "Призыв Бори");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "ПКМ - призвать / отозвать Борю",
                ChatColor.GRAY + "Максимум: " + ChatColor.GOLD + "5 Борь",
                ChatColor.GRAY + "Прокачка: " + ChatColor.AQUA + "/borya [1-5]"
        ));
        meta.getPersistentDataContainer().set(summonItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isSummonItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(summonItemKey, PersistentDataType.BYTE);
    }

    public void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, "borya_summon"), createSummonItem());
        recipe.shape("BBB", "SSS", "NNN");
        recipe.setIngredient('B', Material.BLACK_WOOL);
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('N', Material.SALMON);
        Bukkit.addRecipe(recipe);
    }

    public Map<Integer, BoryaData> getPlayerBoryas(UUID uuid) {
        return playerBoryas.computeIfAbsent(uuid, k -> new LinkedHashMap<>());
    }

    public BoryaData getBorya(UUID uuid, int index) {
        return getPlayerBoryas(uuid).get(index);
    }

    public boolean summonNewBorya(Player player) {
        Map<Integer, BoryaData> map = getPlayerBoryas(player.getUniqueId());
        if (map.size() >= 5) {
            player.sendMessage(ChatColor.RED + "У тебя уже максимум - 5 Борь!");
            return false;
        }
        int freeIndex = 1;
        while (map.containsKey(freeIndex) && freeIndex <= 5) {
            freeIndex++;
        }
        BoryaData data = new BoryaData(freeIndex);
        map.put(freeIndex, data);
        spawnCat(player, data);
        player.sendMessage(ChatColor.GREEN + "Боря #" + freeIndex + " призван! Меню: " + ChatColor.YELLOW
                           
