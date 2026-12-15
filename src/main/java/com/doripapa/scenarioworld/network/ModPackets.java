package com.doripapa.scenarioworld.network;

import com.doripapa.scenarioworld.ScenarioWorld;
import com.doripapa.scenarioworld.scenario.ScenarioManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.util.Identifier;

/**
 * 서버 ↔ 클라이언트 통신 채널.
 * SYNC     : 서버 → 화면 (시나리오 창, 코인, 능력치 표시용)
 * PURCHASE : 화면 → 서버 (상태창에서 버튼을 눌렀을 때)
 */
public final class ModPackets {
    private ModPackets() {}

    public static final Identifier SYNC = ScenarioWorld.id("sync");
    public static final Identifier PURCHASE = ScenarioWorld.id("purchase");

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(PURCHASE, (server, player, handler, buf, responseSender) -> {
            int option = buf.readVarInt();
            server.execute(() -> ScenarioManager.purchase(player, option));
        });
    }
}
