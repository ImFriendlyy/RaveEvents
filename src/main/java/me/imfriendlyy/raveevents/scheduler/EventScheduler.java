package me.imfriendlyy.raveevents.scheduler;

import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.event.EventManager;
import me.imfriendlyy.raveevents.event.EventType;
import me.imfriendlyy.raveevents.event.RaveEvent;
import me.imfriendlyy.raveevents.event.list.airdrop.AirDrop;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class EventScheduler {

    private final RaveEventsPlugin plugin;
    private final EventManager eventManager;
    private final ZoneId timezone;

    private int announcementHour = -1;
    private boolean ann30Sent;
    private boolean ann45Sent;
    private boolean ann55Sent;

    private EventType pendingType;
    private RaveEvent pendingEvent;

    public EventScheduler(RaveEventsPlugin plugin, EventManager eventManager) {
        this.plugin = plugin;
        this.eventManager = eventManager;
        String tz = plugin.getConfigManager().getString("events.timezone", "Europe/Moscow");
        this.timezone = ZoneId.of(tz);
        start();
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::tick, 20L, 1200L);
    }

    private void tick() {
        ZonedDateTime now = ZonedDateTime.now(timezone);
        int hour = now.getHour();
        int minute = now.getMinute();

        if (hour != announcementHour) {
            // при первом тике announcementHour равен -1 и спавн не нужен
            if (minute == 0 && pendingEvent != null && announcementHour != -1) {
                RaveEvent toStart = pendingEvent;
                Bukkit.getScheduler().runTask(plugin, () -> eventManager.startEvent(toStart));
            }
            announcementHour = hour;
            ann30Sent = false;
            ann45Sent = false;
            ann55Sent = false;
            pendingType = null;
            pendingEvent = null;
        }

        if (minute >= 30 && !ann30Sent) {
            ann30Sent = true;
            resolvePendingEvent(now);
            sendAnnounce30();
        }

        if (minute >= 45 && !ann45Sent) {
            ann45Sent = true;
            // доп. вызов на случай если сервер запустился после 30-й минуты
            resolvePendingEvent(now);
            sendAnnounce45();
        }

        if (minute >= 55 && !ann55Sent) {
            ann55Sent = true;
            resolvePendingEvent(now);
            sendAnnounce55();
            Location location = randomCoordinates("events." + pendingEvent.getType() + "." + pendingEvent.getId());
            pendingEvent.setLocation(location);
        }
    }

    private void resolvePendingEvent(ZonedDateTime now) {
        if (pendingEvent != null) return;

        int nextHour = (now.getHour() + 1) % 24;
        LocalDate date = now.toLocalDate();
        // если следующий час - полночь берём следующий день для отслеживания экстремального ивента
        if (nextHour == 0) date = date.plusDays(1);

        pendingType = determineEventType(nextHour, date);

        RaveEvent selected = eventManager.selectEvent(pendingType);
        if (selected == null && pendingType != EventType.COMMON) {
            // откат к обычному типу если для определённого типа нет зарегистрированных ивентов
            pendingType = EventType.COMMON;
            selected = eventManager.selectEvent(EventType.COMMON);
        }
        pendingEvent = selected;
    }

    private EventType determineEventType(int eventHour, LocalDate date) {
        if (eventHour % 4 != 0) return EventType.COMMON;

        int extremeChance = plugin.getConfigManager().getInt("events.extreme.chance", 35);
        int windowStart = plugin.getConfigManager().getInt("events.extreme.time-window.start", 12);
        int windowEnd = plugin.getConfigManager().getInt("events.extreme.time-window.end", 20);

        boolean extremeEligible = !eventManager.isExtremeUsedToday(date)
                && eventHour >= windowStart
                && eventHour <= windowEnd;

        if (extremeEligible && ThreadLocalRandom.current().nextInt(100) < extremeChance) {
            return EventType.EXTREME;
        }
        return EventType.RARE;
    }

    private void sendAnnounce30() {
        if (pendingType == null) return;
        String raw = plugin.getMessagesManager().getMessage("announce-30min");
        plugin.getTextFormatter().broadcast(raw, Map.of("type", pendingType.getDisplayName()));
    }

    private void sendAnnounce45() {
        if (pendingType == null) return;
        String name = pendingEvent != null ? pendingEvent.getName() : "?";
        String raw = plugin.getMessagesManager().getMessage("announce-15min");
        plugin.getTextFormatter().broadcast(raw, Map.of(
                "type", pendingType.getDisplayName(),
                "name", name
        ));
    }

    private void sendAnnounce55() {
        if (pendingType == null) return;
        String name = pendingEvent != null ? pendingEvent.getName() : "?";
        String raw = plugin.getMessagesManager().getMessage("announce-5min");
        plugin.getTextFormatter().broadcast(raw, Map.of(
                "type", pendingType.getDisplayName(),
                "name", name
        ));
    }

    public Location randomCoordinates(String eventConfigPath) {
        String worldName = plugin.getConfigManager().getString(eventConfigPath + ".spawn-world", "world");
        World world = Bukkit.getWorld(worldName);

        if (world == null) {
            plugin.getLogger().warning("World '" + worldName + "' not found for path: " + eventConfigPath);
            world = Bukkit.getWorld("world");
        }

        int xFrom = plugin.getConfigManager().getInt(eventConfigPath + ".coordinates.X.From", -2500);
        int xTo   = plugin.getConfigManager().getInt(eventConfigPath + ".coordinates.X.To",    2500);
        int zFrom = plugin.getConfigManager().getInt(eventConfigPath + ".coordinates.Z.From", -2500);
        int zTo   = plugin.getConfigManager().getInt(eventConfigPath + ".coordinates.Z.To",    2500);

        double x = ThreadLocalRandom.current().nextDouble(xFrom, xTo);
        double z = ThreadLocalRandom.current().nextDouble(zFrom, zTo);
        double y = world.getHighestBlockYAt((int) x, (int) z) + 1;

        return new Location(world, x, y, z);
    }
}
