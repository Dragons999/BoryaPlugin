package ru.timadragons.borya;

import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import java.util.List;

public class BoryaData {
    private final int index;
    private int healthLevel = 1;
    private int speedLevel = 1;
    private int combatLevel = 1;
    private int backpackLevel = 1;
    private String workMode = "FOLLOW";
    private List<ItemStack> backpackItems = new ArrayList<>();

    public BoryaData(int index) {
        this.index = index;
    }

    public int getIndex() {
        return index;
    }

    public int getHealthLevel() {
        return healthLevel;
    }

    public void setHealthLevel(int healthLevel) {
        this.healthLevel = Math.max(1, healthLevel);
    }

    public int getSpeedLevel() {
        return speedLevel;
    }

    public void setSpeedLevel(int speedLevel) {
        this.speedLevel = Math.max(1, speedLevel);
    }

    public int getCombatLevel() {
        return combatLevel;
    }

    public void setCombatLevel(int combatLevel) {
        this.combatLevel = Math.max(1, combatLevel);
    }

    public int getBackpackLevel() {
        return backpackLevel;
    }

    public void setBackpackLevel(int backpackLevel) {
        this.backpackLevel = Math.max(1, backpackLevel);
    }

    public String getWorkMode() {
        return workMode;
    }

    public void setWorkMode(String workMode) {
        this.workMode = (workMode != null) ? workMode : "FOLLOW";
    }

    public int getTotalLevel() {
        return healthLevel + speedLevel + combatLevel + backpackLevel - 3;
    }

    public int getBackpackSize() {
        if (backpackLevel >= 5) return 27;
        if (backpackLevel >= 3) return 18;
        return 9;
    }

    public List<ItemStack> getBackpackItems() {
        return backpackItems;
    }

    public void setBackpackItems(List<ItemStack> backpackItems) {
        this.backpackItems = (backpackItems != null) ? backpackItems : new ArrayList<>();
    }
}
