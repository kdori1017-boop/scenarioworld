package com.doripapa.scenarioworld.client;

import com.doripapa.scenarioworld.stat.StatType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.PacketByteBuf;

/**
 * 화면에 그릴 정보를 보관하는 곳(클라이언트 전용).
 * 서버가 1초마다 최신 정보를 보내고, 그 사이 타이머는 화면 쪽에서 부드럽게 줄여 줍니다.
 */
public final class ClientScenarioData {
    private ClientScenarioData() {}

    public record Snapshot(boolean active, String id, boolean main, String header, String title,
                           String condition, String progressText, float fraction,
                           int remainingTicks, int totalTicks, long reward,
                           long coins, int[] stats, int cleared, int failed,
                           int nextMain, int mainTotal, int cooldownTicks, boolean auto) {}

    public static boolean active;
    public static String id = "";
    public static boolean main;
    public static String header = "";
    public static String title = "";
    public static String condition = "";
    public static String progressText = "";
    public static float fraction;
    public static int remainingTicks;
    public static int totalTicks = 1;
    public static long reward;

    public static long coins;
    public static int[] stats = new int[StatType.values().length];
    public static int cleared;
    public static int failed;
    public static int nextMain;
    public static int mainTotal;
    public static int cooldownTicks;
    public static boolean auto = true;

    /** 시나리오 창이 새로 열린 시각(슬라이드 애니메이션용) */
    public static long shownAt;
    /** 코인이 늘어난 시각(반짝임 효과용) */
    public static long coinFlashAt;

    public static Snapshot read(PacketByteBuf buf) {
        boolean active = buf.readBoolean();
        String id = "", header = "", title = "", condition = "", progress = "";
        boolean main = false;
        float fraction = 0f;
        int remaining = 0, total = 1;
        long reward = 0;
        if (active) {
            id = buf.readString();
            main = buf.readBoolean();
            header = buf.readString();
            title = buf.readString();
            condition = buf.readString();
            progress = buf.readString();
            fraction = buf.readFloat();
            remaining = buf.readVarInt();
            total = buf.readVarInt();
            reward = buf.readVarLong();
        }
        long coins = buf.readVarLong();
        int[] stats = new int[StatType.values().length];
        for (int i = 0; i < stats.length; i++) stats[i] = buf.readVarInt();
        int cleared = buf.readVarInt();
        int failed = buf.readVarInt();
        int nextMain = buf.readVarInt();
        int mainTotal = buf.readVarInt();
        int cooldown = buf.readVarInt();
        boolean auto = buf.readBoolean();
        return new Snapshot(active, id, main, header, title, condition, progress, fraction,
                remaining, total, reward, coins, stats, cleared, failed, nextMain, mainTotal, cooldown, auto);
    }

    public static void apply(Snapshot s) {
        if (s.active() && (!active || !s.id().equals(id))) {
            shownAt = System.currentTimeMillis();
        }
        if (s.coins() > coins) {
            coinFlashAt = System.currentTimeMillis();
        }
        active = s.active();
        id = s.id();
        main = s.main();
        header = s.header();
        title = s.title();
        condition = s.condition();
        progressText = s.progressText();
        fraction = s.fraction();
        remainingTicks = s.remainingTicks();
        totalTicks = Math.max(1, s.totalTicks());
        reward = s.reward();
        coins = s.coins();
        stats = s.stats();
        cleared = s.cleared();
        failed = s.failed();
        nextMain = s.nextMain();
        mainTotal = s.mainTotal();
        cooldownTicks = s.cooldownTicks();
        auto = s.auto();
    }

    public static void clientTick(MinecraftClient client) {
        if (client.world == null || client.isPaused()) return;
        if (active && remainingTicks > 0) remainingTicks--;
        if (!active && cooldownTicks > 0) cooldownTicks--;
    }

    public static void reset() {
        active = false;
        id = "";
        coins = 0;
        stats = new int[StatType.values().length];
        cleared = failed = nextMain = mainTotal = cooldownTicks = 0;
    }

    public static String formatTime(int ticks) {
        int sec = Math.max(0, ticks / 20);
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    public static String formatCoins(long value) {
        return String.format("%,d", value);
    }
}
