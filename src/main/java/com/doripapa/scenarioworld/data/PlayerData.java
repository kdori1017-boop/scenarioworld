package com.doripapa.scenarioworld.data;

import com.doripapa.scenarioworld.stat.StatType;
import net.minecraft.nbt.NbtCompound;

/**
 * 플레이어 한 명의 시나리오 기록(코인, 능력치, 진행 중인 시나리오 등).
 * 월드 저장 파일에 함께 저장됩니다.
 */
public class PlayerData {
    public long coins = 0;
    public long totalEarned = 0;
    public int[] stats = new int[StatType.values().length];

    /** 다음에 도전할 메인 시나리오 순번(0부터 시작) */
    public int nextMain = 0;

    /** 진행 중인 시나리오 ID (없으면 null) */
    public String activeId = null;
    public int progress = 0;
    public int remainingTicks = 0;
    public int waveTicks = 0;
    public int waveCount = 0;

    /** 다음 시나리오가 도착하기까지 남은 틱 */
    public int cooldownTicks = 20 * 10;
    public boolean lastWasSub = false;
    public boolean autoEnabled = true;
    public boolean welcomed = false;

    public int clearedCount = 0;
    public int failedCount = 0;

    public NbtCompound toNbt() {
        NbtCompound n = new NbtCompound();
        n.putLong("coins", coins);
        n.putLong("totalEarned", totalEarned);
        n.putIntArray("stats", stats);
        n.putInt("nextMain", nextMain);
        if (activeId != null) n.putString("activeId", activeId);
        n.putInt("progress", progress);
        n.putInt("remainingTicks", remainingTicks);
        n.putInt("waveTicks", waveTicks);
        n.putInt("waveCount", waveCount);
        n.putInt("cooldownTicks", cooldownTicks);
        n.putBoolean("lastWasSub", lastWasSub);
        n.putBoolean("autoEnabled", autoEnabled);
        n.putBoolean("welcomed", welcomed);
        n.putInt("clearedCount", clearedCount);
        n.putInt("failedCount", failedCount);
        return n;
    }

    public static PlayerData fromNbt(NbtCompound n) {
        PlayerData d = new PlayerData();
        d.coins = n.getLong("coins");
        d.totalEarned = n.getLong("totalEarned");
        int[] s = n.getIntArray("stats");
        System.arraycopy(s, 0, d.stats, 0, Math.min(s.length, d.stats.length));
        d.nextMain = n.getInt("nextMain");
        d.activeId = n.contains("activeId") ? n.getString("activeId") : null;
        d.progress = n.getInt("progress");
        d.remainingTicks = n.getInt("remainingTicks");
        d.waveTicks = n.getInt("waveTicks");
        d.waveCount = n.getInt("waveCount");
        d.cooldownTicks = n.getInt("cooldownTicks");
        d.lastWasSub = n.getBoolean("lastWasSub");
        d.autoEnabled = !n.contains("autoEnabled") || n.getBoolean("autoEnabled");
        d.welcomed = n.getBoolean("welcomed");
        d.clearedCount = n.getInt("clearedCount");
        d.failedCount = n.getInt("failedCount");
        return d;
    }
}
