package me.imfriendlyy.raveevents.event;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EventType {
    COMMON("Обычный"),
    RARE("Редкий"),
    EXTREME("Экстремальный");

    private final String displayName;
}
