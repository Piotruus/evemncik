package pl.event2026;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class EventPlugin extends JavaPlugin {

    private ItemManager items;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "items.yml").exists()) {
            saveResource("items.yml", false);
        }

        items = new ItemManager(this);
        items.load();

        getServer().getPluginManager().registerEvents(new AbilityListener(this), this);

        EventCommand command = new EventCommand(this);
        PluginCommand pluginCommand = getCommand("event2026");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }
        getServer().getPluginManager().registerEvents(command, this);

        getLogger().info("Zaladowano przedmiotow: " + items.ids().size());
    }

    public ItemManager items() {
        return items;
    }
}
