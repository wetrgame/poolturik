package ru.tournament;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class TournamentCommand implements CommandExecutor {

    private final TournamentManager manager;

    public TournamentCommand(TournamentPlugin plugin, TournamentManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Использование: /tur <start|stop|now|join|spec|leave>");
            return true;
        }

        String sub = args[0].toLowerCase();

        if (sub.equals("start") || sub.equals("stop") || sub.equals("now")) {
            if (!(sender instanceof Player p) || !p.hasPermission("tournament.admin")) {
                sender.sendMessage(ChatColor.RED + "У тебя нет прав для этой команды.");
                return true;
            }
            switch (sub) {
                case "start" -> manager.start(p);
                case "stop" -> manager.stop(p);
                case "now" -> manager.now(p);
            }
            return true;
        }

        if (!(sender instanceof Player p)) {
            sender.sendMessage(ChatColor.RED + "Только для игроков.");
            return true;
        }

        switch (sub) {
            case "join" -> manager.join(p);
            case "spec" -> manager.spec(p);
            case "leave" -> manager.leave(p);
            default -> p.sendMessage(ChatColor.RED + "Использование: /tur <start|stop|now|join|spec|leave>");
        }
        return true;
    }
}
