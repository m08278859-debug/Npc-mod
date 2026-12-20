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

    public static boolean shouldAttackHostiles(String instruction) {
        String text = normalize(instruction);
        return has(text, "убивай", "убить", "уничтожай", "атакуй",
                "атаковать", "нападай", "бей мобов", "kill", "attack");
    }

    public static boolean shouldOpenWoodenDoors(String instruction) {
        String text = normalize(instruction);
        return has(text, "открой двери", "открывай двери", "открой дверь",
                "открывай дверь", "open doors", "open door");
    }

    /** Optional mob names narrow the target set; otherwise any hostile Monster is eligible. */
    public static boolean matchesHostileTarget(String instruction, Monster target) {
        String text = normalize(instruction);
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        String path = id == null ? "" : id.getPath();

        boolean specific = false;
        boolean matches = false;
        if (has(text, "зомби")) { specific = true; matches |= path.contains("zombie"); }
        if (has(text, "скелет")) { specific = true; matches |= path.contains("skeleton") || path.contains("stray"); }
        if (has(text, "крипер")) { specific = true; matches |= path.contains("creeper"); }
        if (has(text, "паук")) { specific = true; matches |= path.contains("spider"); }
        if (has(text, "ведьм")) { specific = true; matches |= path.contains("witch"); }
        if (has(text, "эндермен")) { specific = true; matches |= path.contains("enderman"); }
        if (has(text, "пиглин")) { specific = true; matches |= path.contains("piglin"); }
        return !specific || matches;
    }

    private static String normalize(String instruction) {
        return instruction == null ? "" : instruction.toLowerCase(Locale.ROOT);
    }

    private static boolean has(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }
}
