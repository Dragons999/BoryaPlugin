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
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Использование: " + ChatColor.YELLOW + "/боря <1-5> [дерево|руда|лут|покушать|стоп]");
            return true;
        }

        int index;
        try {
            index = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Укажи номер Бори от 1 до 5!");
            return true;
        }

        if (index < 1 || index > 5) {
            player.sendMessage(ChatColor.RED + "Номер Бори должен быть от 1 до 5!");
            return true;
        }

        if (args.length == 1) {
            manager.openUpgradeMenu(player, index);
            return true;
        }

        String action = args[1].toLowerCase();
        switch (action) {
            case "дерево", "лес", "рубить" -> manager.setBoryaMode(player, index, "WOOD");
            case "руда", "копать", "камень" -> manager.setBoryaMode(player, index, "MINE");
            case "лут", "собирать" -> manager.setBoryaMode(player, index, "GATHER");
            case "стоп", "следуй", "стой" -> manager.setBoryaMode(player, index, "FOLLOW");
            case "покушать", "есть", "еда" -> manager.feedBoryaFromBackpack(player, index);
            default -> player.sendMessage(ChatColor.YELLOW + "Действия: дерево, руда, лут, покушать, стоп");
        }
        return true;
    }
}
