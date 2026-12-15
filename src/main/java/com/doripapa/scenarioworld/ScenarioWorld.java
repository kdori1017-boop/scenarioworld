package com.doripapa.scenarioworld;

import com.doripapa.scenarioworld.command.ScenarioCommand;
import com.doripapa.scenarioworld.network.ModPackets;
import com.doripapa.scenarioworld.scenario.ScenarioManager;
import com.doripapa.scenarioworld.scenario.StartSequence;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 모드의 시작점(서버/공통).
 * 여기서 "어떤 일이 일어나면 무엇을 할지"를 마인크래프트에 등록합니다.
 */
public class ScenarioWorld implements ModInitializer {
    public static final String MOD_ID = "scenarioworld";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        // 클라이언트(화면) ↔ 서버(게임 로직) 통신 등록
        ModPackets.registerServer();

        // /scenario 명령어 등록
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                ScenarioCommand.register(dispatcher));

        // 매 틱(1초에 20번) 시나리오 진행 처리
        ServerTickEvents.END_SERVER_TICK.register(ScenarioManager::tick);

        // 플레이어 접속 / 부활
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ScenarioManager.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                StartSequence.cancel(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                ScenarioManager.onRespawn(newPlayer, alive));

        // 플레이어가 무언가를 처치했을 때
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killed) -> {
            if (entity instanceof ServerPlayerEntity player) {
                ScenarioManager.onKill(player, killed);
            }
        });

        LOGGER.info("[Scenario World] 시나리오가 세계에 도착했습니다.");
    }
}
