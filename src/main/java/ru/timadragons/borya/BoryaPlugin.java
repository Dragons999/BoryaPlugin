package ru.timadragons.borya;

import org.bukkit.plugin.java.JavaPlugin;

public class BoryaPlugin extends JavaPlugin {
    private BoryaManager manager;

    @Override
    public void onEnable() {
        this.manager = new BoryaManager(this);
        this.manager.registerRecipe();

        if (getCommand("borya") != null) {
            getCommand("borya").setExecutor(new BoryaCommand(manager));
        }

        getServer().getPluginManager().registerEvents(new BoryaListener(manager), this);
        getLogger().info("BoryaPlugin включен!");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.despawnAll();
        }
        getLogger().info("BoryaPlugin выключен!");
    }
}
