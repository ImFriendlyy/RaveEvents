package me.imfriendlyy.raveevents;

import lombok.Getter;
import me.imfriendlyy.raveevents.command.RaveEventsCommand;
import me.imfriendlyy.raveevents.config.ConfigManager;
import me.imfriendlyy.raveevents.config.DataManager;
import me.imfriendlyy.raveevents.config.MessagesManager;
import me.imfriendlyy.raveevents.database.DatabaseManager;
import me.imfriendlyy.raveevents.event.EventManager;
import me.imfriendlyy.raveevents.event.list.RegionManager;
import me.imfriendlyy.raveevents.event.list.airdrop.AirDrop;
import me.imfriendlyy.raveevents.event.list.airdrop.AirdropListener;
import me.imfriendlyy.raveevents.event.list.eartgift.EarthGift;
import me.imfriendlyy.raveevents.event.list.lighthouse.LightHouse;
import me.imfriendlyy.raveevents.scheduler.EventScheduler;
import me.imfriendlyy.raveevents.util.TextFormat;
import me.imfriendlyy.raveevents.util.TextFormatter;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;

@Getter
public final class RaveEventsPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private MessagesManager messagesManager;
    private DataManager dataManager;
    private TextFormatter textFormatter;
    private DatabaseManager databaseManager;
    private EventManager eventManager;
    private RaveEventsCommand raveEventsCommand;
    private EventScheduler eventScheduler;
    private RegionManager regionManager;
    private Economy economy;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.reload();

        messagesManager = new MessagesManager(this);
        messagesManager.reload();
        
        dataManager = new DataManager(this);
        dataManager.reload();
        
        textFormatter = buildFormatter();

        initDataBase();

        regionManager = new RegionManager(this);
        setupEconomy();
        eventManager = new EventManager(this);
        eventScheduler = new EventScheduler(this, eventManager);
        eventManager.register(new AirDrop(this));
        eventManager.register(new LightHouse(this));
        eventManager.register(new EarthGift(this));
        getServer().getPluginManager().registerEvents(new AirdropListener(this), this);

        registerCommands();
        getLogger().info("RaveEvents enabled.");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) databaseManager.close();
        eventManager.stopEvent(eventManager.getActiveEvent());
        getLogger().info("RaveEvents disabled.");
    }

    private TextFormatter buildFormatter() {
        String raw = configManager.getString("text-format", "MINIMESSAGE").toUpperCase();
        TextFormat format;
        try {
            format = TextFormat.valueOf(raw);
        } catch (IllegalArgumentException e) {
            getLogger().warning("Unknown text-format '" + raw + "', defaulting to MINIMESSAGE.");
            format = TextFormat.MINIMESSAGE;
        }
        return new TextFormatter(format);
    }
    private void initDataBase() {
        databaseManager = new DatabaseManager(this);
        try {
            databaseManager.init();
        } catch (SQLException e) {
            getLogger().severe("Database initialization failed: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
    }
    private void registerCommands() {
        raveEventsCommand = new RaveEventsCommand(this);
        if (getCommand("raveevents") != null) {
            getCommand("raveevents").setExecutor(raveEventsCommand);
            getCommand("raveevents").setTabCompleter(raveEventsCommand);
        } else {
            getLogger().warning("Command 'raveevents' not found in plugin.yml!");
        }
    }
    private void setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            getLogger().warning("Vault не найден. Выдача денег за маяк будет недоступна.");
            return;
        }
        org.bukkit.plugin.RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            getLogger().warning("Economy-провайдер не найден. Установите EssentialsX или другой экономика-плагин.");
            return;
        }
        economy = rsp.getProvider();
        getLogger().info("Vault Economy подключён: " + economy.getName());
    }
}
