package me.imfriendlyy.raveevents.util;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@RequiredArgsConstructor
public class TextFormatter {

    @Getter
    private final TextFormat format;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final LegacyComponentSerializer legacySerializer = LegacyComponentSerializer.legacyAmpersand();

    public Component format(String text, Map<String, String> placeholders) {
        String processed = applyPlaceholders(text, placeholders);
        return switch (format) {
            case MINIMESSAGE -> miniMessage.deserialize(processed);
            case LEGACY -> legacySerializer.deserialize(processed);
            case VANILLA -> Component.text(processed);
        };
    }

    public @NotNull Component format(String text) {
        return format(text, Map.of());
    }

    public void broadcast(String text, Map<String, String> placeholders) {
        Bukkit.broadcast(format(text, placeholders));
    }

    private String applyPlaceholders(String text, Map<String, String> placeholders) {
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            text = text.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return text;
    }
}
