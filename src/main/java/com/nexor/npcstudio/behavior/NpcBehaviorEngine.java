package com.nexor.npcstudio.behavior;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Monster;

import java.util.Locale;

/** Small, offline command interpreter for NPC task text. */
public final class NpcBehaviorEngine {
    private NpcBehaviorEngine() {}

    public static BehaviorMode interpret(String instruction) {
        BehaviorMode parsed = tryInterpret(instruction);
        return parsed == null ? BehaviorMode.WANDER : parsed;
    }

    /** Returns null when the instruction does not select a movement preset. */
    public static BehaviorMode tryInterpret(String instruction) {
        String text = normalize(instruction);
        if (has(text, "следуй за", "иди за", "follow")) return BehaviorMode.FOLLOW;
        if (has(text, "стой", "не двигайся", "стоять", "stay", "wait")) return BehaviorMode.STAY;
        if (has(text, "охраняй", "охранять", "guard", "защищай место")) return BehaviorMode.GUARD;
        if (has(text, "гуляй", "броди", "ходи", "иди", "перемещайся",
                "wander", "walk", "roam", "патрулируй", "patrol")) return BehaviorMode.WANDER;
        return null;
    }

    /** Enables the in-game hostile-mob combat action when the task asks for it. */
    public static boolean shouldAttackHostiles(String instruction) {
        String text = normalize(instruction);
        return has(text, "убивай", "убить", "убивай всех", "уничтожай",
                "атакуй", "атаковать", "нападай", "бей мобов", "kill", "attack");
    }

    /** Enables opening nearby wooden doors while the NPC is carrying out its task. */
    public static boolean shouldOpenWoodenDoors(String instruction) {
        String text = normalize(instruction);
        return (has(text, "открой", "открывай", "открывает", "open") && has(text, "двер"))
                || has(text, "открывай там", "открывает там");
    }

    /**
     * Optional target words narrow the command to named hostile mob families.
     * With no recognized target word, any hostile Monster is eligible.
     */
    public static boolean matchesHostileTarget(String instruction, Monster target) {
        String text = normalize(instruction);
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        String path = id == null ? "" : id.getPath();

        boolean hasSpecificTarget = false;
        boolean matches = false;

        if (has(text, "зомби")) {
            hasSpecificTarget = true;
            matches |= path.contains("zombie");
        }
        if (has(text, "скелет")) {
            hasSpecificTarget = true;
            matches |= path.contains("skeleton") || path.contains("stray");
        }
        if (has(text, "крипер")) {
            hasSpecificTarget = true;
            matches |= path.contains("creeper");
        }
        if (has(text, "паук")) {
            hasSpecificTarget = true;
            matches |= path.contains("spider");
        }
        if (has(text, "ведьм")) {
            hasSpecificTarget = true;
            matches |= path.contains("witch");
        }
        if (has(text, "эндермен")) {
            hasSpecificTarget = true;
            matches |= path.contains("enderman");
        }
        if (has(text, "пиглин")) {
            hasSpecificTarget = true;
            matches |= path.contains("piglin");
        }

        return !hasSpecificTarget || matches;
    }

    private static String normalize(String instruction) {
        return instruction == null ? "" : instruction.toLowerCase(Locale.ROOT);
    }

    private static boolean has(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }
}
