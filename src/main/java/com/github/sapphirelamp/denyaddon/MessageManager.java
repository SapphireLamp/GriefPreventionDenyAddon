package com.github.sapphirelamp.denyaddon;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Locale;
import java.util.logging.Level;

/**
 * Loads localized messages and resolves message keys with optional replacements.
 */
final class MessageManager
{
    /** The language used when no language is configured or the selected language is unavailable. */
    private static final String DEFAULT_LANGUAGE = "en";

    /** The plugin instance used to access configuration, resources, and logging. */
    private final GriefPreventionDenyAddon plugin;

    /** The currently loaded messages, including English defaults for missing translations. */
    private YamlConfiguration messages;

    /**
     * Creates a manager and loads the configured language.
     *
     * @param plugin the owning plugin
     */
    MessageManager(GriefPreventionDenyAddon plugin)
    {
        this.plugin = plugin;
        load();
    }

    /**
     * Gets a localized message and substitutes its placeholders in order.
     *
     * @param key the message key to look up
     * @param replacements values to replace the message's placeholders with
     * @return the localized message, or the key if no message is configured
     */
    String get(String key, Object... replacements)
    {
        // Return the key itself when no translated value exists.
        String message = messages.getString(key);
        if (message == null)
        {
            message = key;
        }

        // Replace placeholders such as {player} in the order replacements are provided.
        for (Object replacement : replacements)
        {
            message = message.replaceFirst("\\{[^}]+}", String.valueOf(replacement));
        }
        return message;
    }

    /**
     * Loads the configured language, falling back to English when necessary.
     */
    private void load()
    {
        // Initialize the plugin data folder and copy the bundled language resources once.
        plugin.saveDefaultConfig();
        plugin.saveResource("languages/en.yml", false);
        plugin.saveResource("languages/ja.yml", false);

        // Normalize values such as "JA-JP" so they correspond to a bundled language file.
        String language = plugin.getConfig().getString("language", DEFAULT_LANGUAGE)
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("-", "_");
        if (language.isEmpty())
        {
            language = DEFAULT_LANGUAGE;
        }

        messages = loadLanguage(language);
        // If the configured language is unavailable, report it and retry with English.
        if (!language.equals(DEFAULT_LANGUAGE) && messages == null)
        {
            plugin.getLogger().warning("Unknown language '" + language + "'; falling back to '" + DEFAULT_LANGUAGE + "'.");
            messages = loadLanguage(DEFAULT_LANGUAGE);
        }
        // Keep the manager usable even if both language loading attempts fail.
        if (messages == null)
        {
            plugin.getLogger().log(Level.SEVERE, "Could not load bundled English messages.");
            messages = new YamlConfiguration();
        }
    }

    /**
     * Loads a language file and fills missing entries with English defaults.
     *
     * @param language the normalized language identifier
     * @return the loaded language configuration, or {@code null} if its file is missing
     */
    private YamlConfiguration loadLanguage(String language)
    {
        File file = new File(plugin.getDataFolder(), "languages/" + language + ".yml");
        if (!file.isFile())
        {
            return null;
        }

        YamlConfiguration languageMessages = YamlConfiguration.loadConfiguration(file);
        // Fill missing non-English entries from the English resource.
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
