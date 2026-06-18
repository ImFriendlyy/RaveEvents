package me.imfriendlyy.raveevents.command;

import lombok.RequiredArgsConstructor;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.RaveEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
public class RaveEventsCommand implements CommandExecutor, TabCompleter {

    private final RaveEventsPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("raveevents.admin")) {
            sender.sendMessage(formatMsg("no-permission", Map.of()));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> handleReload(sender);
            case "status" -> handleStatus(sender);
            case "summon", "spawn" -> handleSummon(sender, args);
            case "drop" -> handleDrop(sender, args);
            case "cancel" -> handleCancel(sender);
            case "tp", "teleport" -> handleTeleport(sender, args);
            default -> sendHelp(sender, label);
        }
        return true;
    }



    private void handleTeleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Данная команда для игроков.</red>"));
            return;
        }
        RaveEvent active = plugin.getEventManager().getActiveEvent();
        if (active == null) {
            player.sendMessage(formatMsg("status-no-event", Map.of()));
            return;
        }
        Location loc = active.getLocation();
        if (loc == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize("<red>Не удалось обнаружить координаты ивента</red>"));
            return;
        }

        player.teleport(loc);
    }

    private void handleReload(CommandSender sender) {
        plugin.getConfigManager().reload();
        plugin.getMessagesManager().reload();
        plugin.getDataManager().reload();
        sender.sendMessage(formatMsg("reload-success", Map.of()));
    }

    private void handleDrop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Только для игроков.</red>"));
            return;
        }

        if (args.length < 5 || !args[1].equalsIgnoreCase("add")) {
            p.sendMessage(MiniMessage.miniMessage().deserialize("<red>Использование: /raveevents drop add <event> <chance> <count></red>"));
            return;
        }

        String eventId = args[2].toLowerCase();
        RaveEvent target = plugin.getEventManager().getEventById(eventId);
        if (target == null) {
            p.sendMessage(MiniMessage.miniMessage().deserialize("<red>Ивент <yellow>" + eventId + "</yellow> не найден.</red>"));
            return;
        }

        ItemStack item = p.getInventory().getItemInMainHand();
        if (item == null || item.getType() == Material.AIR) {
            p.sendMessage(formatMsg("drop-no-item", Map.of()));
            return;
        }

        double chance;
        int count;
        try {
            chance = Double.parseDouble(args[3]);
            count  = Integer.parseInt(args[4]);
        } catch (NumberFormatException e) {
            p.sendMessage(MiniMessage.miniMessage().deserialize("<red>Шанс и количество должны быть числами.</red>"));
            return;
        }

        item.setAmount(count);

        int currentId = 1;
        while (plugin.getDataManager().getData().contains(eventId + ".drops." + currentId)) {
            currentId++;
        }

        String path = eventId + ".drops." + currentId;
        plugin.getDataManager().getData().set(path + ".item", item);
        plugin.getDataManager().getData().set(path + ".chance", chance);
        plugin.getDataManager().save();

        p.sendMessage(formatMsg("drop-added", Map.of(
                "event",  target.getName(),
                "chance", String.valueOf(chance),
                "count",  String.valueOf(count),
                "id",     String.valueOf(currentId)
        )));
    }

    private void handleStatus(CommandSender sender) {
        RaveEvent active = plugin.getEventManager().getActiveEvent();
        if (active == null) {
            sender.sendMessage(formatMsg("status-no-event", Map.of()));
        } else {
            sender.sendMessage(formatMsg("status-active", Map.of(
                    "name", active.getName(),
                    "type", active.getType().getDisplayName(),
                    "x", String.valueOf(active.getLocation().getBlockX()),
                    "y", String.valueOf(active.getLocation().getBlockY()),
                    "z", String.valueOf(active.getLocation().getBlockZ())
            )));
        }
    }

    private void handleCancel(CommandSender sender) {
        RaveEvent active = plugin.getEventManager().getActiveEvent();
        if (active == null) {
            sender.sendMessage(formatMsg("status-no-event", Map.of()));
            return;
        }
        plugin.getEventManager().stopEvent(active);
        sender.sendMessage(MiniMessage.miniMessage().deserialize("<green>Активный ивент отменен.</green>"));
    }

    private void handleSummon(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Использование: /raveevents summon <event_id|random> [x y z world]</red>"));
            return;
        }

        String eventId = args[1].toLowerCase();
        RaveEvent eventToSummon;

        if (eventId.equals("random")) {
            eventToSummon = plugin.getEventManager().getRandomEvent();
        } else {
            eventToSummon = plugin.getEventManager().getEventById(eventId);
        }

        if (eventToSummon == null) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Ивент не найден.</red>"));
            return;
        }

        Location loc;
        if (args.length >= 6) {
            try {
                double x = Double.parseDouble(args[2]);
                double y = Double.parseDouble(args[3]);
                double z = Double.parseDouble(args[4]);
                World world = Bukkit.getWorld(args[5]);
                if (world == null) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Мир не найден.</red>"));
                    return;
                }
                loc = new Location(world, x, y, z);
            } catch (NumberFormatException e) {
                sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Координаты должны быть числами.</red>"));
                return;
            }
        } else {
            loc = randomLocation(eventToSummon);
            if (loc == null) {
                sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Не удалось сгенерировать случайные координаты.</red>"));
                return;
            }
        }

        eventToSummon.setLocation(loc);
        plugin.getEventManager().startEvent(eventToSummon);
    }

    private Location randomLocation(RaveEvent eventToSummon) {
        String cfgPath = "events." + eventToSummon.getType().name().toLowerCase() + "." + eventToSummon.getId();
        return plugin.getEventScheduler().randomCoordinates(cfgPath);
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>/" + label + " reload | status | summon | cancel | drop add"));
    }

    private Component formatMsg(String key, Map<String, String> placeholders) {
        String raw = plugin.getMessagesManager().getPrefix()
                + plugin.getMessagesManager().getMessage(key);
        return plugin.getTextFormatter().format(raw, placeholders);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filterList(List.of("reload", "status", "summon", "drop", "cancel", "tp"), args[0]);
        }
        if (args[0].equalsIgnoreCase("drop") && args.length == 2) {
            return filterList(List.of("add"), args[1]);
        }
        if (args[0].equalsIgnoreCase("drop") && args.length == 3) {
            List<String> events = new ArrayList<>();
            for (RaveEvent e : plugin.getEventManager().getAllEvents()) events.add(e.getId());
            return filterList(events, args[2]);
        }
        if (args[0].equalsIgnoreCase("drop") && args.length == 4) {
            return List.of("<chance>");
        }
        if (args[0].equalsIgnoreCase("drop") && args.length == 5) {
            return List.of("<count>");
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("summon")) {
            List<String> options = new ArrayList<>();
            options.add("random");
            for (RaveEvent e : plugin.getEventManager().getAllEvents()) {
                options.add(e.getId());
            }
            return filterList(options, args[1]);
        }
        if (args[0].equalsIgnoreCase("summon") && args.length >= 3 && args.length <= 5) {
            if (sender instanceof Player player) {
                if (args.length == 3) return List.of(String.valueOf(player.getLocation().getBlockX()));
                if (args.length == 4) return List.of(String.valueOf(player.getLocation().getBlockY()));
                if (args.length == 5) return List.of(String.valueOf(player.getLocation().getBlockZ()));
                if (args.length == 6) {
                    List<String> worlds = new ArrayList<>();
                    for (World w : Bukkit.getWorlds()) worlds.add(w.getName());
                    return filterList(worlds, args[5]);
                }
            }
        }
        if (args[0].equalsIgnoreCase("summon") && args.length == 6) {
            List<String> worlds = new ArrayList<>();
            for (World w : Bukkit.getWorlds()) worlds.add(w.getName());
            return filterList(worlds, args[5]);
        }
        if (args[0].equalsIgnoreCase("cancel")) {
            List<String> options = new ArrayList<>();
            for (RaveEvent e : plugin.getEventManager().getAllEvents()) {
                options.add(e.getId());
            }
            return filterList(options, args[1]);
        }
        return List.of();
    }

    private List<String> filterList(List<String> list, String prefix) {
        return list.stream()
                .filter(s -> s.toLowerCase().startsWith(prefix.toLowerCase()))
                .toList();
    }
}
