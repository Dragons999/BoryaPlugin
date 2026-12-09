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
        ItemStack item = new ItemStack(Material.RAW_SALMON);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "Призыв Борі");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "ПКМ — призвать / отозвать Борю",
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
        recipe.shape("BBB", "SNS", "BBB");
        recipe.setIngredient('B', Material.BLACK_WOOL);
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('N', Material.RAW_SALMON);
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
            player.sendMessage(ChatColor.RED + "У тебя уже максимум — 5 Борь!");
            return false;
        }
        int freeIndex = 1;
        while (map.containsKey(freeIndex) && freeIndex <= 5) {
            freeIndex++;
        }
        BoryaData data = new BoryaData(freeIndex);
        map.put(freeIndex, data);
        spawnCat(player, data);
        player.sendMessage(ChatColor.GREEN + "Боря #" + freeIndex + " призван! Меню: " + ChatColor.YELLOW + "/borya " + freeIndex);
        return true;
    }

    public void spawnCat(Player player, BoryaData data) {
        despawnCat(player.getUniqueId(), data.getIndex());
        Location loc = player.getLocation().clone().add(1.2, 0.2, 0);
        Cat cat = (Cat) player.getWorld().spawnEntity(loc, EntityType.CAT);
        cat.setCatType(Cat.Type.ALL_BLACK);
        cat.setTamed(true);
        cat.setOwner(player);
        cat.setCustomName(ChatColor.LIGHT_PURPLE + "Боря #" + data.getIndex() + ChatColor.GRAY + " [Lv." + data.getTotalLevel() + "]");
        cat.setCustomNameVisible(true);

        double maxHp = 20.0 + (data.getHealthLevel() - 1) * 6.0;
        cat.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).setBaseValue(maxHp);
        cat.setHealth(maxHp);

        double speed = 0.25 + (data.getSpeedLevel() - 1) * 0.04;
        cat.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MOVEMENT_SPEED).setBaseValue(speed);

        double damage = 4.0 + (data.getCombatLevel() - 1) * 2.5;
        cat.getAttribute(org.bukkit.attribute.Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(damage);

        cat.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        cat.getPersistentDataContainer().set(indexKey, PersistentDataType.INTEGER, data.getIndex());

        spawnedCats.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>()).put(data.getIndex(), cat);
    }

    public void spawnAllForPlayer(Player player) {
        Map<Integer, BoryaData> map = getPlayerBoryas(player.getUniqueId());
        for (BoryaData data : map.values()) {
            spawnCat(player, data);
        }
    }

    public void despawnCat(UUID uuid, int index) {
        Map<Integer, Cat> cats = spawnedCats.get(uuid);
        if (cats != null) {
            Cat cat = cats.remove(index);
            if (cat != null && cat.isValid()) {
                cat.remove();
            }
        }
    }

    public void despawnAllForPlayer(UUID uuid) {
        Map<Integer, Cat> cats = spawnedCats.remove(uuid);
        if (cats != null) {
            for (Cat cat : cats.values()) {
                if (cat != null && cat.isValid()) {
                    cat.remove();
                }
            }
        }
    }

    public void despawnAll() {
        for (UUID uuid : new ArrayList<>(spawnedCats.keySet())) {
            despawnAllForPlayer(uuid);
        }
    }

    public void openUpgradeMenu(Player player, int index) {
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            player.sendMessage(ChatColor.RED + "Боря #" + index + " ещё не призван!");
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 27, ChatColor.DARK_PURPLE + "Прокачка Борі #" + index);

        inv.setItem(10, createStatItem(Material.RED_DYE, ChatColor.RED + "Здоровье", data.getHealthLevel(), 3));
        inv.setItem(12, createStatItem(Material.SUGAR, ChatColor.AQUA + "Скорость", data.getSpeedLevel(), 3));
        inv.setItem(14, createStatItem(Material.IRON_SWORD, ChatColor.GOLD + "Бой", data.getCombatLevel(), 4));
        inv.setItem(16, createStatItem(Material.CHEST, ChatColor.GREEN + "Рюкзак (" + data.getBackpackSize() + " слотов)", data.getBackpackLevel(), 5));

        ItemStack openBag = new ItemStack(Material.ENDER_CHEST);
        ItemMeta bagMeta = openBag.getItemMeta();
        bagMeta.setDisplayName(ChatColor.YELLOW + "Открыть рюкзак Борі #" + index);
        openBag.setItemMeta(bagMeta);
        inv.setItem(22, openBag);

        player.openInventory(inv);
    }

    private ItemStack createStatItem(Material mat, String name, int level, int xpCostPerLevel) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        int cost = level * xpCostPerLevel;
        meta.setDisplayName(name + ChatColor.GRAY + " [Ур. " + level + "]");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Нажми, чтобы прокачать",
                ChatColor.GREEN + "Цена: " + cost + " уровней XP"
        ));
        item.setItemMeta(meta);
        return item;
    }

    public void openBackpack(Player player, int index) {
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) return;
        int size = data.getBackpackSize();
        Inventory inv = Bukkit.createInventory(null, size, ChatColor.GREEN + "Рюкзак Борі #" + index);
        List<ItemStack> items = data.getBackpackItems();
        for (int i = 0; i < Math.min(size, items.size()); i++) {
            inv.setItem(i, items.get(i));
        }
        player.openInventory(inv);
    }

    public void saveBackpack(Player player, int index, Inventory inv) {
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) return;
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) {
            list.add(inv.getItem(i));
        }
        data.setBackpackItems(list);
    }
                   }

