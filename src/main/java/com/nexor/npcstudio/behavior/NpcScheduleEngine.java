package com.nexor.npcstudio.behavior;

import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves a simple daily schedule using the world's displayed Minecraft time.
 *
 * Format: 06:00=гуляй; 12:00=стой; 18:00=следуй
 * The last entry at or before the current time remains active until the next entry.
 */
public final class NpcScheduleEngine {
    private static final Pattern TIME_PATTERN = Pattern.compile("^(\\d{1,2}):(\\d{2})$");

    private NpcScheduleEngine() {}

    public static BehaviorMode resolve(String schedule, long dayTime) {
        if (schedule == null || schedule.isBlank()) return null;

        Map<Integer, BehaviorMode> entries = parse(schedule);
        if (entries.isEmpty()) return null;

        // Minecraft dayTime 0 is 06:00. Convert it to a normal 00:00-23:59 clock.
        int currentClockTick = (int) Math.floorMod(dayTime + 6000L, 24000L);
        Map.Entry<Integer, BehaviorMode> active = null;
        for (Map.Entry<Integer, BehaviorMode> entry : entries.entrySet()) {
            if (entry.getKey() > currentClockTick) break;
            active = entry;
        }

        // If today's first entry has not happened yet, use yesterday's last entry.
        return active != null ? active.getValue() : entries.get(((TreeMap<Integer, BehaviorMode>) entries).lastKey());
    }

    private static Map<Integer, BehaviorMode> parse(String schedule) {
        Map<Integer, BehaviorMode> entries = new TreeMap<>();
        String[] commands = schedule.split("[;\\n]");

        for (String command : commands) {
            int separator = command.indexOf('=');
            if (separator < 0) continue;

            String timeText = command.substring(0, separator).trim();
            String instruction = command.substring(separator + 1).trim();
            Matcher matcher = TIME_PATTERN.matcher(timeText);
            if (!matcher.matches()) continue;

            int hour;
            int minute;
            try {
                hour = Integer.parseInt(matcher.group(1));
                minute = Integer.parseInt(matcher.group(2));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) continue;

            BehaviorMode mode = NpcBehaviorEngine.tryInterpret(instruction);
            if (mode == null) continue;

            int tickOfDay = hour * 1000 + minute * 1000 / 60;
            entries.put(tickOfDay, mode);
        }
        return entries;
    }
}
