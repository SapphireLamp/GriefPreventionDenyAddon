package com.github.sapphirelamp.denyaddon;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.logging.Level;

public final class GriefPreventionDenyAddon extends JavaPlugin
{
    private MessageManager messages;

    @Override
    public void onEnable()
    {
        saveDefaultConfig();
        messages = new MessageManager(this);

        Plugin griefPrevention = getServer().getPluginManager().getPlugin("GriefPrevention");
        if (griefPrevention == null || !griefPrevention.isEnabled())
        {
            getLogger().severe("GriefPrevention is required; disabling this addon.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        DenyTrustStore store;
        try
        {
            store = new DenyTrustStore(getDataFolder().toPath().resolve("denied-players.yml"), getLogger());
        }
        catch (IOException | org.bukkit.configuration.InvalidConfigurationException exception)
        {
            getLogger().log(Level.SEVERE, "Could not load the deny list; disabling this addon.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        DenyTrustListener listener = new DenyTrustListener(store, getLogger(), messages);
        getServer().getPluginManager().registerEvents(listener, this);

        DenyTrustCommand commandHandler = new DenyTrustCommand(this, store);
        registerCommand("denytrust", commandHandler);
        registerCommand("undenytrust", commandHandler);
    }

    private void registerCommand(String name, DenyTrustCommand commandHandler)
    {
        PluginCommand command = getCommand(name);
        if (command == null)
        {
            throw new IllegalStateException("Command '" + name + "' is missing from plugin.yml.");
        }
        command.setExecutor(commandHandler);
        command.setTabCompleter(commandHandler);
    }

    MessageManager messages()
    {
        return messages;
    }
}
