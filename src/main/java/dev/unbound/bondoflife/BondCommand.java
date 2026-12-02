package dev.unbound.bondoflife;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class BondCommand implements CommandExecutor, TabCompleter {
    private final BondOfLifeAbility ability;

    BondCommand(BondOfLifeAbility ability) {
        this.ability = ability;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Usage: /" + label + " <player>");
                return true;
            }
            ability.activate(p);
            return true;
        }

        if (args[0].equalsIgnoreCase("status")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Only players can check their bond status.");
                return true;
            }
            ability.status(p);
            return true;
        }

        if (!sender.hasPermission("bondoflife.others")) {
            sender.sendMessage("You don't have permission to bond other players.");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage("Player not found: " + args[0]);
            return true;
        }
        if (ability.activate(target) && !sender.equals(target)) {
            sender.sendMessage("Bond of Life activated on " + target.getName() + ".");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1 && "status".startsWith(args[0].toLowerCase(Locale.ROOT))) out.add("status");
        if (args.length == 1 && sender.hasPermission("bondoflife.others")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(p.getName());
            }
        }
        return out;
    }
}
