package ru.timadragons.borya;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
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
import java.util.Collection;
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
    private final NamespacedKey collarRecipeKey;

    private final Map<UUID, Map<Integer, BoryaData>> playerBoryas = new HashMap<>();
    private final Map<UUID, Map<Integer, UUID>> activeCatEntities = new HashMap<>();

    private final File dataFile;

    public BoryaManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.summonItemKey = new NamespacedKey(plugin, "borya_summon_item");
        this.boryaOwnerKey = new NamespacedKey(plugin, "borya_owner");
        this.boryaIndexKey = new NamespacedKey(plugin, "borya_index");
        this.collarRecipeKey = new NamespacedKey(plugin, "borya_collar_recipe");

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.dataFile = new File(plugin.getDataFolder(), "boryas.yml");
        loadAllData();
        startAiTask();
    }

    public ItemStack createSummonItem() {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Ошейник призыва Бори");
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Нажми ПКМ, чтобы призвать");
            lore.add(ChatColor.GRAY + "кота-компаньона Борю!");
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

    public boolean isBoryaFood(Material mat) {
        if (mat == null) return false;
        return mat == Material.COD || mat == Material.SALMON || mat == Material.TROPICAL_FISH
                || mat == Material.COOKED_COD || mat == Material.COOKED_SALMON
                || mat == Material.BEEF || mat == Material.COOKED_BEEF
                || mat == Material.CHICKEN || mat == Material.COOKED_CHICKEN
                || mat == Material.PORKCHOP || mat == Material.COOKED_PORKCHOP
                || mat == Material.MUTTON || mat == Material.COOKED_MUTTON
                || mat == Material.RABBIT || mat == Material.COOKED_RABBIT;
    }

    public void registerRecipe() {
        Bukkit.removeRecipe(collarRecipeKey);

        ShapedRecipe recipe = new ShapedRecipe(collarRecipeKey, createSummonItem());
        recipe.shape(" S ", "GFG", " S ");
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('G', Material.GOLD_INGOT);
        recipe.setIngredient('F', Material.COD);

        Bukkit.addRecipe(recipe);
    }

    public void summonNewBorya(Player player) {
        if (player == null) return;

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

        player.sendMessage(ChatColor.GREEN + "Ты призвал кота: " + ChatColor.GOLD + "Боря #" + freeIndex + ChatColor.GREEN + "!");
        player.sendMessage(ChatColor.GRAY + "ПКМ по коту с предметом — передать; пустая рука — меню; команда: " + ChatColor.YELLOW + "/боря " + freeIndex);
        player.playSound(player.getLocation(), Sound.ENTITY_CAT_AMBIENT, 1f, 1.1f);
    }

    public Cat spawnCat(Player player, BoryaData data) {
        if (player == null || data == null) return null;

        UUID playerId = player.getUniqueId();
        int index = data.getIndex();

        despawnSingleCat(playerId, index);

        Location loc = player.getLocation();
        if (loc.getWorld() == null) return null;

        Cat cat = (Cat) loc.getWorld().spawnEntity(loc, EntityType.CAT);
        cat.setTamed(true);
        cat.setOwner(player);
        cat.setAdult();
        cat.setSitting(false);
        cat.setRemoveWhenFarAway(false);

        cat.setCatType(Cat.Type.ALL_BLACK);
        cat.setCollarColor(DyeColor.YELLOW);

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
        if (borya == null) return;
        setAttributeValue(borya, Attribute.MAX_HEALTH, maxHealth);
        borya.setHealth(Math.min(maxHealth, Math.max(1.0, maxHealth)));
        setAttributeValue(borya, Attribute.MOVEMENT_SPEED, movementSpeed);
        setAttributeValue(borya, Attribute.ATTACK_DAMAGE, attackDamage);
    }

    private void setAttributeValue(Cat entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public boolean giveItemToBorya(Player player, int index, ItemStack item) {
        if (player == null || item == null || item.getType() == Material.AIR) return false;
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) return false;

        int maxSlots = data.getBackpackSize();
        List<ItemStack> items = data.getBackpackItems();
        while (items.size() < maxSlots) {
            items.add(null);
        }

        ItemStack remaining = item.clone();
        for (int i = 0; i < maxSlots; i++) {
            ItemStack slot = items.get(i);
            if (slot != null && slot.getType() != Material.AIR
                    && slot.isSimilar(remaining) && slot.getAmount() < slot.getMaxStackSize()) {
                int canAdd = slot.getMaxStackSize() - slot.getAmount();
                int toAdd = Math.min(canAdd, remaining.getAmount());
                slot.setAmount(slot.getAmount() + toAdd);
                remaining.setAmount(remaining.getAmount() - toAdd);
                if (remaining.getAmount() <= 0) {
                    saveAllData();
                    return true;
                }
            }
        }

        for (int i = 0; i < maxSlots; i++) {
            ItemStack slot = items.get(i);
            if (slot == null || slot.getType() == Material.AIR) {
                items.set(i, remaining);
                saveAllData();
                return true;
            }
        }
        return false;
    }

    public void setBoryaMode(Player player, int index, String mode) {
        if (player == null) return;
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            player.sendMessage(ChatColor.RED + "У тебя нет Бори #" + index + "!");
            return;
        }
        data.setWorkMode(mode);
        saveAllData();

        switch (mode) {
            case "WOOD" -> {
                player.playSound(player.getLocation(), Sound.ITEM_AXE_STRIP, 1f, 1f);
                player.sendMessage(ChatColor.GOLD + "Боря #" + index + ": иду рубить дерево!");
            }
            case "MINE" -> {
                player.playSound(player.getLocation(), Sound.BLOCK_STONE_BREAK, 1f, 1f);
                player.sendMessage(ChatColor.AQUA + "Боря #" + index + ": иду добывать руду!");
            }
            case "GATHER" -> {
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
                player.sendMessage(ChatColor.LIGHT_PURPLE + "Боря #" + index + ": собираю предметы рядом!");
            }
            default -> {
                player.playSound(player.getLocation(), Sound.ENTITY_CAT_PURR, 1f, 1f);
                player.sendMessage(ChatColor.GREEN + "Боря #" + index + ": следую за тобой!");
            }
        }
    }

    public void feedBoryaFromBackpack(Player player, int index) {
        if (player == null) return;
        BoryaData data = getBorya(player.getUniqueId(), index);
        if (data == null) {
            player.sendMessage(ChatColor.RED + "У тебя нет Бори #" + index + "!");
            return;
        }

        Cat cat = getActiveCat(player.getUniqueId(), index);
        if (cat == null || !cat.isValid() || cat.isDead()) {
            cat = spawnCat(player, data);
        }
        if (cat == null) return;

        List<ItemStack> items = data.getBackpackItems();
        for (int i = 0; i < items.size(); i++) {
            ItemStack item = items.get(i);
            if (item != null && item.getType() != Material.AIR && isBoryaFood(item.getType())) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    items.set(i, null);
                }
                AttributeInstance maxHpAttr = cat.getAttribute(Attribute.MAX_HEALTH);
                double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
                double newHp = Math.min(maxHp, cat.getHealth() + 8.0);
                cat.setHealth(newHp);
                cat.getWorld().playSound(cat.getLocation(), Sound.ENTITY_CAT_EAT, 1f, 1.1f);
                cat.getWorld().spawnParticle(Particle.HEART, cat.getLocation().add(0, 0.7, 0), 6, 0.3, 0.3, 0.3);
                saveAllData();
                player.sendMessage(ChatColor.GREEN + "Боря #" + index + " поел из рюкзака! HP: " + (int) newHp + "/" + (int) maxHp);
                return;
            }
        }

        player.sendMessage(ChatColor.RED + "В рюкзаке Бори #" + index + " нет еды! Скинь ему рыбу или мясо ПКМ.");
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
    }

    private Cat getActiveCat(UUID playerId, int index) {
        Map<Integer, UUID> map = activeCatEntities.get(playerId);
        if (map == null) return null;
        UUID catId = map.get(index);
        if (catId == null) return null;
        Entity entity = Bukkit.getEntity(catId);
        return entity instanceof Cat cat ? cat : null;
    }

    private void startAiTask() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Map.Entry<UUID, Map<Integer, UUID>> playerEntry : new ArrayList<>(activeCatEntities.entrySet())) {
                Player owner = Bukkit.getPlayer(playerEntry.getKey());
                if (owner == null || !owner.isOnline()) continue;

                for (Map.Entry<Integer, UUID> catEntry : new ArrayList<>(playerEntry.getValue().entrySet())) {
                    int index = catEntry.getKey();
                    Entity entity = Bukkit.getEntity(catEntry.getValue());
                    if (!(entity instanceof Cat cat) || !cat.isValid() || cat.isDead()) continue;

                    BoryaData data = getBorya(owner.getUniqueId(), index);
                    if (data == null) continue;

                    autoEatFromBackpack(cat, data);

                    String mode = data.getWorkMode();
                    if ("WOOD".equals(mode)) {
                        chopNearestWood(cat, data, owner);
                    } else if ("MINE".equals(mode)) {
                        mineNearestOreOrStone(cat, data, owner);
                    } else if ("GATHER".equals(mode)) {
                        gatherNearbyItems(cat, data, owner);
                    }
                }
            }
        }, 40L, 40L);
    }

    private void autoEatFromBackpack(Cat cat, BoryaData data) {
        AttributeInstance maxHpAttr = cat.getAttribute(Attribute.MAX_HEALTH);
        double maxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
        if (cat.getHealth() > maxHp * 0.7) return;

        List<ItemStack> items = data.getBackpackItems();
        for (int i = 0; i < items.size(); i++) {
            ItemStack item = items.get(i);
            if (item != null && item.getType() != Material.AIR && isBoryaFood(item.getType())) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    items.set(i, null);
                }
                cat.setHealth(Math.min(maxHp, cat.getHealth() + 8.0));
                cat.getWorld().playSound(cat.getLocation(), Sound.ENTITY_CAT_EAT, 0.9f, 1.1f);
                cat.getWorld().spawnParticle(Particle.HEART, cat.getLocation().add(0, 0.6, 0), 4, 0.2, 0.2, 0.2);
                saveAllData();
                break;
            }
        }
    }

    private void chopNearestWood(Cat cat, BoryaData data, Player owner) {
        Block target = findNearestBlock(cat.getLocation(), 6, true);
        if (target == null) return;

        cat.teleport(target.getLocation().add(0.5, 0, 0.5));
        Collection<ItemStack> drops = target.getDrops(new ItemStack(Material.IRON_AXE));
        target.setType(Material.AIR);
        cat.getWorld().playSound(target.getLocation(), Sound.BLOCK_WOOD_BREAK, 1f, 1f);
        cat.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0.5, 0.5, 0.5), 10, 0.3, 0.3, 0.3);

        for (ItemStack drop : drops) {
            storeInBackpackOrDrop(data, drop, owner.getLocation());
        }
    }

    private void mineNearestOreOrStone(Cat cat, BoryaData data, Player owner) {
        Block target = findNearestBlock(cat.getLocation(), 6, false);
        if (target == null) return;

        cat.teleport(target.getLocation().add(0.5, 0, 0.5));
        Collection<ItemStack> drops = target.getDrops(new ItemStack(Material.IRON_PICKAXE));
        target.setType(Material.AIR);
        cat.getWorld().playSound(target.getLocation(), Sound.BLOCK_STONE_BREAK, 1f, 1f);
        cat.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0.5, 0.5, 0.5), 10, 0.3, 0.3, 0.3);

        for (ItemStack drop : drops) {
            storeInBackpackOrDrop(data, drop, owner.getLocation());
        }
    }

    private void gatherNearbyItems(Cat cat, BoryaData data, Player owner) {
        for (Entity nearby : cat.getNearbyEntities(6, 3, 6)) {
            if (nearby instanceof Item itemEntity && itemEntity.isValid() && itemEntity.getPickupDelay() <= 0) {
                ItemStack stack = itemEntity.getItemStack();
                cat.teleport(itemEntity.getLocation());
                cat.getWorld().playSound(cat.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.3f);
                storeInBackpackOrDrop(data, stack, owner.getLocation());
                itemEntity.remove();
                break;
            }
        }
    }

    private Block findNearestBlock(Location center, int radius, boolean woodMode) {
        if (center.getWorld() == null) return null;
        Block best = null;
        double bestDist = Double.MAX_VALUE;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -1; y <= 5; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block block = center.getBlock().getRelative(x, y, z);
                    Material type = block.getType();
                    boolean match = woodMode ? Tag.LOGS.isTagged(type) : isMineableBlock(type);
                    if (match) {
                        double dist = block.getLocation().distanceSquared(center);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = block;
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean isMineableBlock(Material mat) {
        return mat == Material.COAL_ORE || mat == Material.DEEPSLATE_COAL_ORE
                || mat == Material.IRON_ORE || mat == Material.DEEPSLATE_IRON_ORE
                || mat == Material.COPPER_ORE || mat == Material.DEEPSLATE_COPPER_ORE
                || mat == Material.GOLD_ORE || mat == Material.DEEPSLATE_GOLD_ORE
                || mat == Material.REDSTONE_ORE || mat == Material.DEEPSLATE_REDSTONE_ORE
                || mat == Material.LAPIS_ORE || mat == Material.DEEPSLATE_LAPIS_ORE
                || mat == Material.DIAMOND_ORE || mat == Material.DEEPSLATE_DIAMOND_ORE
                || mat == Material.EMERALD_ORE || mat == Material.DEEPSLATE_EMERALD_ORE;
    }

    private void storeInBackpackOrDrop(BoryaData data, ItemStack drop, Location fallbackLoc) {
        if (drop == null || drop.getType() == Material.AIR || drop.getAmount() <= 0) return;

        int maxSlots = data.getBackpackSize();
        List<ItemStack> items = data.getBackpackItems();
        while (items.size() < maxSlots) {
            items.add(null);
        }

        ItemStack remaining = drop.clone();
        for (int i = 0; i < maxSlots; i++) {
            ItemStack slotItem = items.get(i);
            if (slotItem != null && slotItem.getType() != Material.AIR
                    && slotItem.isSimilar(remaining) && slotItem.getAmount() < slotItem.getMaxStackSize()) {
                int canAdd = slotItem.getMaxStackSize() - slotItem.getAmount();
                int toAdd = Math.min(canAdd, remaining.getAmount());
                slotItem.setAmount(slotItem.getAmount() + toAdd);
                remaining.setAmount(remaining.getA
