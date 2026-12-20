package com.nexor.npcstudio.behavior;

import java.util.Locale;

/** Deterministic keyword interpreter for the built-in NPC behavior presets. */
public final class NpcBehaviorEngine {
    private NpcBehaviorEngine() {}

    public static BehaviorMode interpret(String instruction) {
        BehaviorMode parsed = tryInterpret(instruction);
        return parsed == null ? BehaviorMode.WANDER : parsed;
    }

    /** Returns null when the instruction does not match a known behavior. */
    public static BehaviorMode tryInterpret(String instruction) {
        String text = instruction == null ? "" : instruction.toLowerCase(Locale.ROOT);
        if (has(text, "следуй", "иди за", "follow")) return BehaviorMode.FOLLOW;
        if (has(text, "стой", "не двигайся", "стоять", "stay", "wait")) return BehaviorMode.STAY;
        if (has(text, "охраняй", "охранять", "guard", "защищай место")) return BehaviorMode.GUARD;
        if (has(text, "гуляй", "броди", "wander", "патрулируй", "patrol")) return BehaviorMode.WANDER;
        return null;
    }

    private static boolean has(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }
}
