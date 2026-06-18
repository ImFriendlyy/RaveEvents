package me.imfriendlyy.raveevents.event.list;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import org.bukkit.Location;

public class RegionManager {

    private final RaveEventsPlugin plugin;

    public RegionManager(RaveEventsPlugin plugin) {
        this.plugin = plugin;
    }

    public void createEventRegion(Location center, int radius, String regionName) {
        if (center == null || center.getWorld() == null) return;

        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        com.sk89q.worldguard.protection.managers.RegionManager manager = container.get(BukkitAdapter.adapt(center.getWorld()));

        if (manager == null) return;

        BlockVector3 min = BlockVector3.at(
                center.getBlockX() - radius,
                center.getWorld().getMinHeight(),
                center.getBlockZ() - radius
        );
        BlockVector3 max = BlockVector3.at(
                center.getBlockX() + radius,
                center.getWorld().getMaxHeight(),
                center.getBlockZ() + radius
        );

        ProtectedCuboidRegion region = new ProtectedCuboidRegion(regionName, min, max);

        region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
        region.setFlag(Flags.TNT, StateFlag.State.DENY);
        region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.BLOCK_BREAK, StateFlag.State.DENY);
        region.setFlag(Flags.BLOCK_PLACE, StateFlag.State.DENY);
        region.setFlag(Flags.INTERACT, StateFlag.State.ALLOW);
        region.setFlag(Flags.CHEST_ACCESS, StateFlag.State.ALLOW);

        manager.addRegion(region);

        plugin.getLogger().info("Event region '" + regionName + "' created at " + center.getBlockX() + ", " + center.getBlockZ());
    }

    public void createLighthouseRegion(Location center, int radius, String regionName) {
        if (center == null || center.getWorld() == null) return;

        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        com.sk89q.worldguard.protection.managers.RegionManager manager = container.get(BukkitAdapter.adapt(center.getWorld()));
        if (manager == null) return;

        BlockVector3 min = BlockVector3.at(
                center.getBlockX() - radius,
                center.getWorld().getMinHeight(),
                center.getBlockZ() - radius
        );
        BlockVector3 max = BlockVector3.at(
                center.getBlockX() + radius,
                center.getWorld().getMaxHeight(),
                center.getBlockZ() + radius
        );

        ProtectedCuboidRegion region = new ProtectedCuboidRegion(regionName, min, max);
        region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
        region.setFlag(Flags.TNT, StateFlag.State.DENY);
        region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
        region.setFlag(Flags.BLOCK_BREAK, StateFlag.State.DENY);
        region.setFlag(Flags.BLOCK_PLACE, StateFlag.State.DENY);

        manager.addRegion(region);
        plugin.getLogger().info("Регион маяка '" + regionName + "' создан");
    }

    public void removeEventRegion(org.bukkit.World world, String regionName) {
        if (world == null) return;

        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        com.sk89q.worldguard.protection.managers.RegionManager manager = container.get(BukkitAdapter.adapt(world));

        if (manager != null) {
            if (manager.hasRegion(regionName)) {
                manager.removeRegion(regionName);
                plugin.getLogger().info("Event region '" + regionName + "' removed.");
            }
        }
    }
}
