package dev.unbound.bondoflife;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class BondOfLifePlugin extends JavaPlugin {
    private BondOfLifeAbility ability;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ability = new BondOfLifeAbility(this);
        ability.start();

        PluginCommand cmd = getCommand("bondoflife");
        if (cmd != null) {
            BondCommand handler = new BondCommand(ability);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
    }

    @Override
    public void onDisable() {
        if (ability != null) ability.shutdown();
    }
}
