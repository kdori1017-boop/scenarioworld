package com.doripapa.scenarioworld.data;

import com.doripapa.scenarioworld.ScenarioWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 모든 플레이어의 PlayerData 와 월드 공통 설정(시작 위치)을
 * 월드 폴더(data/scenarioworld.dat)에 저장합니다.
 */
public class ScenarioSaveState extends PersistentState {
    private final Map<UUID, PlayerData> players = new HashMap<>();

    /** /scenario setstart 로 정한 오프닝 시작 위치 */
    public boolean hasStart = false;
    public double startX, startY, startZ;
    public float startYaw, startPitch;

    public PlayerData get(UUID uuid) {
        return players.computeIfAbsent(uuid, k -> new PlayerData());
    }

    public void reset(UUID uuid) {
        players.put(uuid, new PlayerData());
        markDirty();
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtCompound all = new NbtCompound();
        players.forEach((uuid, data) -> all.put(uuid.toString(), data.toNbt()));
        nbt.put("players", all);

        nbt.putBoolean("hasStart", hasStart);
        nbt.putDouble("startX", startX);
        nbt.putDouble("startY", startY);
        nbt.putDouble("startZ", startZ);
        nbt.putFloat("startYaw", startYaw);
        nbt.putFloat("startPitch", startPitch);
        return nbt;
    }

    public static ScenarioSaveState fromNbt(NbtCompound nbt) {
        ScenarioSaveState state = new ScenarioSaveState();
        NbtCompound all = nbt.getCompound("players");
        for (String key : all.getKeys()) {
            try {
                state.players.put(UUID.fromString(key), PlayerData.fromNbt(all.getCompound(key)));
            } catch (IllegalArgumentException e) {
                ScenarioWorld.LOGGER.warn("잘못된 플레이어 데이터 무시: {}", key);
            }
        }
        state.hasStart = nbt.getBoolean("hasStart");
        state.startX = nbt.getDouble("startX");
        state.startY = nbt.getDouble("startY");
        state.startZ = nbt.getDouble("startZ");
        state.startYaw = nbt.getFloat("startYaw");
        state.startPitch = nbt.getFloat("startPitch");
        return state;
    }

    public static ScenarioSaveState get(MinecraftServer server) {
        PersistentStateManager manager = server.getOverworld().getPersistentStateManager();
        return manager.getOrCreate(ScenarioSaveState::fromNbt, ScenarioSaveState::new, ScenarioWorld.MOD_ID);
    }
}
