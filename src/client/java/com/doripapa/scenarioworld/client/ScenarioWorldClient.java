package com.doripapa.scenarioworld.client;

import com.doripapa.scenarioworld.client.hud.ScenarioHud;
import com.doripapa.scenarioworld.client.screen.StatusScreen;
import com.doripapa.scenarioworld.network.ModPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** 모드의 시작점(화면 쪽). 키 설정, 시나리오 창, 상태창을 등록합니다. */
public class ScenarioWorldClient implements ClientModInitializer {

    public static KeyBinding statusKey;

    @Override
    public void onInitializeClient() {
        statusKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.scenarioworld.status", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.scenarioworld"));

        // 서버가 보내준 최신 정보 받기
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.SYNC, (client, handler, buf, responseSender) -> {
            ClientScenarioData.Snapshot snapshot = ClientScenarioData.read(buf);
            client.execute(() -> ClientScenarioData.apply(snapshot));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientScenarioData.clientTick(client);
            while (statusKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new StatusScreen());
                }
            }
        });

        HudRenderCallback.EVENT.register(ScenarioHud::render);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientScenarioData.reset());
    }
}
