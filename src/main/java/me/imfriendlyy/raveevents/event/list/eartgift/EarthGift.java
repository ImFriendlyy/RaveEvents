package me.imfriendlyy.raveevents.event.list.eartgift;

import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.EventType;
import me.imfriendlyy.raveevents.event.RaveEvent;
import org.bukkit.*;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class EarthGift extends RaveEvent {

    private final RaveEventsPlugin plugin;
    private static Location giftLocation;
    private static final NamespacedKey gift_key = new NamespacedKey("raveevents", "earth_gift");

    public EarthGift(RaveEventsPlugin plugin) {
        super(
                "earth_gifts",
                plugin.getConfigManager().getString("events.rare.eartgifts.event-name", "Дары земли"),
                EventType.RARE,
                plugin.getConfigManager().getInt("events.rare.eartgifts.general-time", 600)
        );
        this.plugin = plugin;
    }

    @Override
    public void onStart() {
        Location location = getLocation();
        if (location == null) {
            plugin.getLogger().warning("Failed to start EarthGift event: location is null");
            return;
        }
        giftLocation = randomHeight(location);
        spawnGift(giftLocation);
        fillLoot(giftLocation);
        broadcast(giftLocation);
    }

    @Override
    public void onEnd() {
        removeGift();
        broadcastEnd();
    }

    private void spawnGift(Location loc) {
        Block block = loc.getBlock();
        block.setType(Material.BARREL);
        if (block.getState() instanceof Barrel barrel) {
            barrel.getPersistentDataContainer().set(gift_key, PersistentDataType.BOOLEAN, true);
            barrel.update();
        }
    }

    private void fillLoot(Location loc) {
        Block block = loc.getBlock();
        if (!(block.getState() instanceof Barrel barrel)) return;

        int maxItems = plugin.getConfigManager().getInt("events.rare.eartgifts.max-items", 5);
        ConfigurationSection section = plugin.getDataManager().getData().getConfigurationSection("earth_gifts.drops");

        List<ItemStack> rolledLoot = new ArrayList<>();

        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (rolledLoot.size() >= maxItems) break;
                String path = "earth_gifts.drops." + key;
                double chance = plugin.getDataManager().getData().getDouble(path + ".chance", 0);
                ItemStack item = plugin.getDataManager().getData().getItemStack(path + ".item");
                if (item != null && ThreadLocalRandom.current().nextDouble(100.0) < chance) {
                    rolledLoot.add(item.clone());
                }
            }
        }

        Inventory inv = barrel.getInventory();
        inv.clear();

        for (ItemStack item : rolledLoot) {
            int slot;
            do {
                slot = ThreadLocalRandom.current().nextInt(inv.getSize());
            } while (inv.getItem(slot) != null);
            inv.setItem(slot, item);
        }
    }

    private static void removeGift() {
        if (giftLocation == null) return;
        Block block = giftLocation.getBlock();
        if (block.getType() == Material.BARREL) {
            block.setType(Material.AIR);
        }
    }

    private void broadcast(Location location) {
        String msg = plugin.getMessagesManager().getMessage("earthgift.events.earthgift.start-broadcast");
        if (msg == null || msg.isBlank()) return;
        plugin.getTextFormatter().broadcast(msg, Map.of(
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ()),
                "name", getName(),
                "type", getType().getDisplayName()
        ));
    }

    private void broadcastEnd() {
        String msg = plugin.getMessagesManager().getMessage("earthgift.events.earthgift.end-broadcast");
        if (msg == null || msg.isBlank()) return;
        plugin.getTextFormatter().broadcast(msg, Map.of(
                "name", getName(),
                "type", getType().getDisplayName()
        ));
    }

    private Location randomHeight(Location location) {
        int depthBelow = plugin.getConfigManager().getInt("events.rare.eartgifts.spawn-depth", 10);
        int minY = plugin.getConfigManager().getInt("events.rare.eartgifts.min-depth-y", -50);
        int surfaceY = location.getWorld().getHighestBlockYAt(location.getBlockX(), location.getBlockZ());
        int targetY = Math.max(surfaceY - depthBelow, minY);

        return new Location(location.getWorld(), location.getBlockX(), targetY, location.getBlockZ());
    }
}
