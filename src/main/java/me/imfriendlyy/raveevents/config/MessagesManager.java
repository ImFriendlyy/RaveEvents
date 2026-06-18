package me.imfriendlyy.raveevents.config;

import lombok.RequiredArgsConstructor;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;

@RequiredArgsConstructor
public class MessagesManager {

    private final RaveEventsPlugin plugin;

    private FileConfiguration messages;

    public void reload() {
        messages = loadOrCreate("messages.yml");
    }

    public String getMessage(String key) {
        return messages.getString(key, "");
    }

    public String getMessage(String key, String def) {
        return messages.getString(key, def);
    }

    public String getPrefix() {
        return messages.getString("prefix", "");
    }

    public void saveMessages() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        try {
            messages.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not save messages.yml", e);
        }
    }

    private FileConfiguration loadOrCreate(String filename) {
        File file = new File(plugin.getDataFolder(), filename);
        if (!file.exists()) {
            plugin.saveResource(filename, false);
        }
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        var defaultStream = plugin.getResource(filename);
        if (defaultStream != null) {
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            cfg.setDefaults(defaults);
        }
        return cfg;
    }
}

