package com.nexor.npcstudio.role;

import java.util.Locale;

/** Story archetypes are labels only; they never restrict an NPC's custom scenario or behavior. */
public enum CharacterRole {
    ORDINARY("ordinary", "Обычный"),
    VICTIM("victim", "Жертва"),
    VILLAIN("villain", "Злодей"),
    HERO("hero", "Герой"),
    VILLAIN_HELPER("villain_helper", "Помощник злодея"),
    HERO_HELPER("hero_helper", "Помощник героя"),
    GOOD("good", "Добрый"),
    EVIL("evil", "Злой"),
    GOOD_UNDERCOVER("good_undercover", "Добрый под прикрытием"),
    EVIL_UNDERCOVER("evil_undercover", "Злой под прикрытием"),
    TRAITOR("traitor", "Предатель"),
    DOUBLE_AGENT("double_agent", "Двойной агент"),
    DETECTIVE("detective", "Детектив"),
    CIVILIAN("civilian", "Мирный житель"),
    GUARD("guard", "Охранник"),
    LEADER("leader", "Лидер"),
    MENTOR("mentor", "Наставник"),
    MYSTERIOUS("mysterious", "Загадочный персонаж"),
    RIVAL("rival", "Соперник"),
    WITNESS("witness", "Свидетель"),
    MERCHANT("merchant", "Торговец"),
    QUEST_GIVER("quest_giver", "Выдающий задания"),
    COMPANION("companion", "Спутник"),
    EXTRA("extra", "Массовка");

    private final String key;
    private final String label;

    CharacterRole(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public static String nextKey(String current) {
        String normalized = normalize(current);
        CharacterRole[] roles = values();
        for (int i = 0; i < roles.length; i++) {
            if (roles[i].key.equals(normalized) || roles[i].label.toLowerCase(Locale.ROOT).equals(normalized)) {
                return roles[(i + 1) % roles.length].key;
            }
        }
        // A custom or legacy role starts cycling from the first built-in archetype.
        return ORDINARY.key;
    }

    public static String labelOf(String raw) {
        if (raw == null || raw.isBlank()) return ORDINARY.label;
        String normalized = normalize(raw);
        for (CharacterRole role : values()) {
            if (role.key.equals(normalized) || role.label.toLowerCase(Locale.ROOT).equals(normalized)) {
                return role.label;
            }
        }
        return switch (normalized) {
            case "actor" -> "Актёр";
            case "questgiver" -> "Выдающий задания";
            case "npc" -> "Обычный";
            default -> raw.trim();
        };
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
