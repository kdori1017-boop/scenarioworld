package com.doripapa.scenarioworld.stat;

import com.doripapa.scenarioworld.data.PlayerData;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;

/** 저장된 능력치 레벨을 실제 플레이어 속성에 반영합니다. */
public final class StatManager {
    private StatManager() {}

    public static void apply(ServerPlayerEntity player, PlayerData data) {
        for (StatType stat : StatType.values()) {
            EntityAttributeInstance instance = player.getAttributeInstance(stat.attribute());
            if (instance == null) continue;

            instance.removeModifier(stat.modifierId);
            int level = data.stats[stat.ordinal()];
            if (level > 0) {
                instance.addPersistentModifier(new EntityAttributeModifier(
                        stat.modifierId,
                        "scenarioworld." + stat.name().toLowerCase(Locale.ROOT),
                        stat.perLevel * level,
                        stat.operation));
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }
}
