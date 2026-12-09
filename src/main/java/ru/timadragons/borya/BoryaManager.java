package ru.timadragons.borya;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BoryaManager {

    private final JavaPlugin plugin;
    private final NamespacedKey summonItemKey;
    private final NamespacedKey boryaOwnerKey;
    private final NamespacedKey boryaIndexKey;

    private final Map<UUID, Map<Integer, BoryaData>> playerBoryas = new HashMap<>();
    private final Map<UUID, Map<Integer, UUID>> activeCatEntities = new HashMap<>();

    private final File dataFile;
    private YamlConfiguration dataConfig;

    public BoryaManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.summonItemKey = new NamespacedKey(plugin, "borya_summon_item");
        this.boryaOwnerKey = new NamespacedKey(plugin, "borya_owner");
        this.boryaIndexKey = new NamespacedKey(plugin, "borya_index");

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.dataFile = new File(plugin.getDataFolder(), "boryas.yml");
        loadAllData();
    }

    public ItemStack createSummonItem() {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Ошейник призыва Бори");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Нажми ПКМ, чтобы призвать");
            lore.add(ChatColor.GRAY + "нового кота-компаньона Борю!");
            lore.add(ChatColor.DARK_GRAY + "Максимум: 5 котов на игрока");
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(summonItemKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isSummonItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(summonItemKey, PersistentDataType.BYTE);
    }

    public void registerRecipe() {
        NamespacedKey recipeKey = new NamespacedKey(plugin, "borya_collar_recipe");
        Bukkit.removeRecipe(recipeKey);

        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createSummonItem());
        recipe.shape(" S ", "GFG", " S ");
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('G', Material.GOLD_INGOT);
        recipe.setIngredient('F', Material.COD);

        Bukkit.addRecipe(recipe);
    }

    public void summonNewBorya(Player player) {
        if (player == null) {
            return;
        }

        UUID uuid = player.getUniqueId();
        Map<Integer, BoryaData> map = playerBoryas.computeIfAbsent(uuid, k -> new HashMap<>());

        int freeIndex = -1;
        for (int i = 1; i <= 5; i++) {
            if (!map.containsKey(i)) {
                freeIndex = i;
                break;
            }
        }

        if (freeIndex == -1) {
            player.sendMessage(ChatColor.RED + "У тебя уже максимальное количество котов Бори (5 из 5)!");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (isSummonItem(hand)) {
            if (hand.getAmount() > 1) {
                hand.setAmount(hand.getAmount() - 1);
            } else {
                player.getInventory().setItemInMainHand(null);
            }
        }

        BoryaData data = new BoryaData(freeIndex);
        map.put(freeIndex, data);
        spawnCat(player, data);
        saveAllData();

        player.sendMessage(ChatColor.GREEN + "Ты призвал нового кота: " + ChatColor.GOLD + "Боря #" + freeIndex + ChatColor.GREEN + "!");
        player.sendMessage(ChatColor.GRAY + "Используй " + ChatColor.YELLOW + "/боря " + freeIndex + ChatColor.GRAY + " для прокачки и рюкзака.");
        player.playSound(player.getLocation(), Sound.ENTITY_CAT_AMBIENT, 1f, 1.1f);
    }

    public Cat spawnCat(Player player, BoryaData data) {
        if (player == null || data == null) {
            return null;
        }

        UUID playerId = player.getUniqueId();
        int index = data.getIndex();

        despawnSingleCat(playerId, index);

        Location loc = player.getLocation();
        if (loc.getWorld() == null) {
            return null;
        }

        Cat cat = (Cat) loc.getWorld().spawnEntity(loc, EntityType.CAT);
        cat.setTamed(true);
        cat.setOwner(player);
        cat.setAdult();
        cat.setSitting(false);
        cat.setRemoveWhenFarAway(false);

        Cat.Type[] types = Cat.Type.values();
        cat.setCatType(types[(index - 1) % types.length]);

        cat.setCustomName(ChatColor.GOLD + "Боря #" + index + ChatColor.GRAY + " [Ур." + data.getTotalLevel() + "]");
        cat.setCustomNameVisible(true);

        cat.getPersistentDataContainer().set(boryaOwnerKey, PersistentDataType.STRING, playerId.toString());
        cat.getPersistentDataContainer().set(boryaIndexKey, PersistentDataType.INTEGER, index);

        double maxHealth = 20.0 + (data.getHealthLevel() - 1) * 10.0;
        double speed = 0.30 + (data.getSpeedLevel() - 1) * 0.04;
        double damage = 4.0 + (data.getCombatLevel() - 1) * 2.5;

        applyStats(cat, maxHealth, speed, damage);

        activeCatEntities.computeIfAbsent(playerId, k -> new HashMap<>()).put(index, cat.getUniqueId());
        return cat;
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

    public void spawnAllForPlayer(Player player) {
        if (player == null) {
            return;
        }
        Map<Integer, BoryaData> map = playerBoryas.get(player.getUniqueId());
        if (map == null || map.isEmpty()) {
            return;
        }
        for (BoryaData data : map.values()) {
            spawnCat(player, data);
        }
    }

    private void despawnSingleCat(UUID playerId, int index) {
        Map<Integer, UUID> entities = activeCatEntities.get(playerId);
        if (entities == null) {
            return;
        }
        UUID entityId = entities.remove(index);
        if (entityId != null) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
    }

    public void despawnAllForPlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        Map<Integer, UUID> entities = activeCatEntities.remove(playerId);
        if (entities != null) {
            for (UUID entityId : entities.values()) {
                Entity entity = Bukkit.getEntity(entityId);
                if (entity != null && entity.isValid()) {
                    entity.remove();
                }
            }
        }
        saveAllData();
    }

    public void despawnAll() {
        for (UUID playerId : new ArrayList<>(activeCatEntities.keySet())) {
            despawnAllForPlayer(playerId);
        }
        saveAllData();
    }

    public Map<Integer, BoryaData> getPlayerBoryas(UUID playerId) {
        return playerBoryas.getOrDefault(playerId, Collections.emptyMap());
    }

    public BoryaData getBorya(UUID playerId, int index) {
        return getPlayerBoryas(playerId).get(index);
    }

    public void openUpgradeMenu(Player player, int index) {
        if (player == null) {
            return;
        }
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            player.sendMessage(ChatColor.RED + "У тебя нет Бори #" + index + "! Сначала призови его ошейником призыва.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        Inventory menu = Bukkit.createInventory(null, 27, ChatColor.DARK_PURPLE + "Прокачка Бори #" + index);

        ItemStack filler = createMenuItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) {
            menu.setItem(i, filler);
        }

        menu.setItem(10, createMenuItem(
                Material.GOLDEN_APPLE,
                ChatColor.RED + "Здоровье " + ChatColor.GRAY + "[Ур. " + data.getHealthLevel() + "]",
                ChatColor.GRAY + "Текущее HP: " + ChatColor.WHITE + (20 + (data.getHealthLevel() - 1) * 10),
                ChatColor.YELLOW + "Цена улучшения: " + (data.getHealthLevel() * 3) + " ур. опыта",
                ChatColor.GREEN + "Нажми, чтобы улучшить!"
        ));

        menu.setItem(12, createMenuItem(
                Material.FEATHER,
                ChatColor.AQUA + "Скорость " + ChatColor.GRAY + "[Ур. " + data.getSpeedLevel() + "]",
                ChatColor.GRAY + "Бонус скорости: " + ChatColor.WHITE + "+" + ((data.getSpeedLevel() - 1) * 15) + "%",
                ChatColor.YELLOW + "Цена улучшения: " + (data.getSpeedLevel() * 3) + " ур. опыта",
                ChatColor.GREEN + "Нажми, чтобы улучшить!"
        ));

        menu.setItem(14, createMenuItem(
                Material.IRON_SWORD,
                ChatColor.GOLD + "Бой и урон " + ChatColor.GRAY + "[Ур. " + data.getCombatLevel() + "]",
                ChatColor.GRAY + "Доп. урон: " + ChatColor.WHITE + "+" + ((data.getCombatLevel() - 1) * 2.5),
                ChatColor.YELLOW + "Цена улучшения: " + (data.getCombatLevel() * 4) + " ур. опыта",
                ChatColor.GREEN + "Нажми, чтобы улучшить!"
        ));

        menu.setItem(16, createMenuItem(
                Material.BUNDLE,
                ChatColor.LIGHT_PURPLE + "Размер рюкзака " + ChatColor.GRAY + "[Ур. " + data.getBackpackLevel() + "]",
                ChatColor.GRAY + "Слотов сейчас: " + ChatColor.WHITE + data.getBackpackSize(),
                ChatColor.GRAY + "Ур. 3 = 18 слотов, Ур. 5 = 27 слотов",
                ChatColor.YELLOW + "Цена улучшения: " + (data.getBackpackLevel() * 5) + " ур. опыта",
                ChatColor.GREEN + "Нажми, чтобы улучшить!"
        ));

        menu.setItem(22, createMenuItem(
                Material.CHEST,
                ChatColor.GREEN + "" + ChatColor.BOLD + "Открыть рюкзак Бори #" + index,
                ChatColor.GRAY + "Доступно слотов: " + ChatColor.WHITE + data.getBackpackSize(),
                ChatColor.YELLOW + "Нажми, чтобы открыть инвентарь кота!"
        ));

        player.openInventory(menu);
    }

    public void openBackpack(Player player, int index) {
        if (player == null) {
            return;
        }
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            player.sendMessage(ChatColor.RED + "Боря #" + index + " не найден!");
            return;
        }

        int size = data.getBackpackSize();
        Inventory backpack = Bukkit.createInventory(null, size, ChatColor.DARK_PURPLE + "Рюкзак Бори #" + index);

        List<ItemStack> savedItems = data.getBackpackItems();
        if (savedItems != null) {
            for (int i = 0; i < Math.min(size, savedItems.size()); i++) {
                ItemStack item = savedItems.get(i);
                if (item != null) {
                    backpack.setItem(i, item);
                }
            }
        }

        player.openInventory(backpack);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.8f, 1.2f);
    }

    public void saveBackpack(Player player, int index, Inventory inventory) {
        if (player == null || inventory == null) {
            return;
        }
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < inventory.getSize(); i++) {
            items.add(inventory.getItem(i));
        }
        data.setBackpackItems(items);
        saveAllData();
    }

    private ItemStack createMenuItem(Material material, String name, String... loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (loreLines.length > 0) {
                List<String> lore = new ArrayList<>();
                Collections.addAll(lore, loreLines);
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public void saveAllData() {
        dataConfig = new YamlConfiguration();
        for (Map.Entry<UUID, Map<Integer, BoryaData>> playerEntry : playerBoryas.entrySet()) {
            String uuidStr = playerEntry.getKey().toString();
            for (Map.Entry<Integer, BoryaData> boryaEntry : playerEntry.getValue().entrySet()) {
                int index = boryaEntry.getKey();
                BoryaData data = boryaEntry.getValue();
                String path = "players." + uuidStr + "." + index;

                dataConfig.set(path + ".healthLevel", data.getHealthLevel());
                dataConfig.set(path + ".speedLevel", data.getSpeedLevel());
                dataConfig.set(path + ".combatLevel", data.getCombatLevel());
                dataConfig.set(path + ".backpackLevel", data.getBackpackLevel());
                dataConfig.set(path + ".backpackItems", data.getBackpackItems());
            }
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить boryas.yml: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private void loadAllData() {
        if (!dataFile.exists()) {
            return;
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection playersSection = dataConfig.getConfigurationSection("players");
        if (playersSection == null) {
            return;
        }

        for (String uuidStr : playersSection.getKeys(false)) {
            try {
                UUID playerId = UUID.fromString(uuidStr);
                ConfigurationSection boryasSection = playersSection.getConfigurationSection(uuidStr);
                if (boryasSection == null) {
                    continue;
                }
                Map<Integer, BoryaData> map = new HashMap<>();
                for (String indexStr : boryasSection.getKeys(false)) {
                    int index = Integer.parseInt(indexStr);
                    String path = indexStr;

                    BoryaData data = new BoryaData(index);
                    data.setHealthLevel(boryasSection.getInt(path + ".healthLevel", 1));
                    data.setSpeedLevel(boryasSection.getInt(path + ".speedLevel", 1));
                    data.setCombatLevel(boryasSection.getInt(path + ".combatLevel", 1));
                    data.setBackpackLevel(boryasSection.getInt(path + ".backpackLevel", 1));

                    List<?> rawList = boryasSection.getList(path + ".backpackItems");
                    if (rawList != null) {
                        List<ItemStack> items = new ArrayList<>();
                        for (Object obj : rawList) {
                            items.add(obj instanceof ItemStack ? (ItemStack) obj : null);
                        }
                        data.setBackpackItems(items);
                    }
                    map.put(index, data);
                }
                playerBoryas.put(playerId, map);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
