package com.github.sapphirelamp.denyaddon;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Locale;
import java.util.logging.Level;

final class MessageManager
{
    private static final String DEFAULT_LANGUAGE = "en";

    private final GriefPreventionDenyAddon plugin;
    private YamlConfiguration messages;

    MessageManager(GriefPreventionDenyAddon plugin)
    {
        this.plugin = plugin;
        load();
    }

    String get(String key, Object... replacements)
    {
        String message = messages.getString(key);
        if (message == null)
        {
            message = key;
        }

        for (Object replacement : replacements)
        {
            message = message.replaceFirst("\\{[^}]+}", String.valueOf(replacement));
        }
        return message;
    }

    private void load()
    {
        plugin.saveDefaultConfig();
        plugin.saveResource("languages/en.yml", false);
        plugin.saveResource("languages/ja.yml", false);

        String language = plugin.getConfig().getString("language", DEFAULT_LANGUAGE)
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("-", "_");
        if (language.isEmpty())
        {
            language = DEFAULT_LANGUAGE;
        }

        messages = loadLanguage(language);
        if (!language.equals(DEFAULT_LANGUAGE) && messages == null)
        {
            plugin.getLogger().warning("Unknown language '" + language + "'; falling back to '" + DEFAULT_LANGUAGE + "'.");
            messages = loadLanguage(DEFAULT_LANGUAGE);
        }
        if (messages == null)
        {
            plugin.getLogger().log(Level.SEVERE, "Could not load bundled English messages.");
            messages = new YamlConfiguration();
        }
    }

    private YamlConfiguration loadLanguage(String language)
    {
        File file = new File(plugin.getDataFolder(), "languages/" + language + ".yml");
        if (!file.isFile())
        {
            return null;
        }

        YamlConfiguration languageMessages = YamlConfiguration.loadConfiguration(file);
        if (!language.equals(DEFAULT_LANGUAGE))
        {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new File(plugin.getDataFolder(), "languages/" + DEFAULT_LANGUAGE + ".yml"));
            for (String key : defaults.getKeys(true))
            {
                if (!defaults.isConfigurationSection(key) && !languageMessages.contains(key))
                {
                    languageMessages.set(key, defaults.get(key));
                }
            }
        }
        return languageMessages;
    }
}
