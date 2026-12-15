package com.doripapa.scenarioworld.stat;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.Formatting;

import java.util.UUID;

/**
 * 4대 능력치. 코인으로 레벨을 올리면 실제 마인크래프트 능력치가 올라갑니다.
 */
public enum StatType {
    HEALTH("체력", Formatting.RED, "4f1f6c1e-6d1a-4b8e-9a51-0c1d2e3f4a01", 2.0, Operation.ADDITION),
    STRENGTH("근력", Formatting.GOLD, "4f1f6c1e-6d1a-4b8e-9a51-0c1d2e3f4a02", 0.5, Operation.ADDITION),
    AGILITY("민첩", Formatting.GREEN, "4f1f6c1e-6d1a-4b8e-9a51-0c1d2e3f4a03", 0.02, Operation.MULTIPLY_BASE),
    MAGIC("마력", Formatting.LIGHT_PURPLE, "4f1f6c1e-6d1a-4b8e-9a51-0c1d2e3f4a04", 0.5, Operation.ADDITION);

    public static final int MAX_LEVEL = 20;

    public final String displayName;
    public final Formatting color;
    public final UUID modifierId;
    public final double perLevel;
    public final Operation operation;

    StatType(String displayName, Formatting color, String uuid, double perLevel, Operation operation) {
        this.displayName = displayName;
        this.color = color;
        this.modifierId = UUID.fromString(uuid);
        this.perLevel = perLevel;
        this.operation = operation;
    }

    public EntityAttribute attribute() {
        return switch (this) {
            case HEALTH -> EntityAttributes.GENERIC_MAX_HEALTH;
            case STRENGTH -> EntityAttributes.GENERIC_ATTACK_DAMAGE;
            case AGILITY -> EntityAttributes.GENERIC_MOVEMENT_SPEED;
            case MAGIC -> EntityAttributes.GENERIC_ARMOR;
        };
    }

    /** 현재 레벨에서 다음 레벨로 올리는 비용 */
    public static long cost(int currentLevel) {
        return 100L + currentLevel * 60L;
    }

    public String effectText(int level) {
        double v = perLevel * level;
        return switch (this) {
            case HEALTH -> "최대 체력 +" + (int) v + " (하트 " + level + "칸)";
            case STRENGTH -> "공격력 +" + trim(v);
            case AGILITY -> "이동 속도 +" + Math.round(v * 100) + "%";
            case MAGIC -> "방어력 +" + trim(v) + " (2부: 스킬 자원)";
        };
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }
}
