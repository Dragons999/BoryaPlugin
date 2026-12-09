package ru.timadragons.borya;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BoryaCommand implements CommandExecutor {
    private final BoryaManager manager;

    public BoryaCommand(BoryaManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Команда доступна только игрокам.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Использование: " + ChatColor.YELLOW + "/borya [1-5]");
            return true;
        }

        int index;
        try {
            index = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Укажи номер Борі от 1 до 5!");
            return true;
        }

        if (index < 1 || index > 5) {
            player.sendMessage(ChatColor.RED + "Номер Борі должен быть от 1 до 5!");
            return true;
        }

        manager.openUpgradeMenu(player, index);
        return true;
    }
}
