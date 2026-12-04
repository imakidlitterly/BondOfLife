package dev.unbound.bondoflife;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

final class BondCommand
implements CommandExecutor,
TabCompleter {
    private final BondOfLifeAbility ability;

    BondCommand(BondOfLifeAbility ability) {
        this.ability = ability;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Usage: /" + label + " <player>");
                return true;
            }
            Player p = (Player)sender;
            this.ability.activate(p);
            return true;
        }
        if (args[0].equalsIgnoreCase("status")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Only players can check their bond status.");
                return true;
            }
            Player p = (Player)sender;
            this.ability.status(p);
            return true;
        }
        if (args[0].equalsIgnoreCase("dash")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Only players can dash.");
                return true;
            }
            this.ability.dual().dash((Player)sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("dual")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Only players can use the dual bond.");
                return true;
            }
            Player p = (Player)sender;
            if (args.length < 2 || !(args[1].equals("1") || args[1].equals("2"))) {
                sender.sendMessage("Usage: /" + label + " dual <1|2>");
                return true;
            }
            this.ability.dual().activate(p, Integer.parseInt(args[1]));
            return true;
        }
        if (!sender.hasPermission("bondoflife.others")) {
            sender.sendMessage("You don't have permission to bond other players.");
            return true;
        }
        Player target = Bukkit.getPlayerExact((String)args[0]);
        if (target == null) {
            sender.sendMessage("Player not found: " + args[0]);
            return true;
        }
        if (this.ability.activate(target) && !sender.equals((Object)target)) {
            sender.sendMessage("Bond of Life activated on " + target.getName() + ".");
        }
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        ArrayList<String> out = new ArrayList<String>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String s : new String[]{"status", "dual", "dash"}) {
                if (s.startsWith(prefix)) {
                    out.add(s);
                }
            }
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("dual")) {
            out.add("1");
            out.add("2");
        }
        if (args.length == 1 && sender.hasPermission("bondoflife.others")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) continue;
                out.add(p.getName());
            }
        }
        return out;
    }
}
