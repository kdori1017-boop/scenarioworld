package com.doripapa.scenarioworld.client.hud;

import com.doripapa.scenarioworld.client.ClientScenarioData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/**
 * 화면 오른쪽 위에 그려지는 "시나리오 창".
 * 시나리오가 없을 때는 코인과 다음 시나리오까지 남은 시간만 작게 보여줍니다.
 */
public final class ScenarioHud {
    private ScenarioHud() {}

    private static final int WIDTH = 190;
    private static final int PAD = 7;
    private static final int MARGIN = 6;

    private static final int BG = 0xD80E0E16;
    private static final int GOLD = 0xFFE8B24A;
    private static final int CYAN = 0xFF4AC6E8;
    private static final int LIGHT = 0xFFD8D8E0;
    private static final int DIM = 0xFF8A8A99;
    private static final int YELLOW = 0xFFFFE066;
    private static final int RED = 0xFFFF5555;

    /** 진행 막대를 부드럽게 채우기 위한 현재 표시값 */
    private static float shownFraction = 0f;

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.options.debugEnabled) return;

        TextRenderer tr = mc.textRenderer;
        int screenWidth = ctx.getScaledWindowWidth();

        if (ClientScenarioData.active) {
            drawScenarioWindow(ctx, tr, screenWidth);
        } else {
            shownFraction = 0f;
            drawIdleBadge(ctx, tr, screenWidth);
        }
    }

    private static void drawScenarioWindow(DrawContext ctx, TextRenderer tr, int screenWidth) {
        int accent = ClientScenarioData.main ? GOLD : CYAN;

        // 오른쪽에서 미끄러져 들어오는 애니메이션
        float t = Math.min(1f, (System.currentTimeMillis() - ClientScenarioData.shownAt) / 450f);
        float ease = 1f - (float) Math.pow(1f - t, 3);
        int slide = (int) ((1f - ease) * (WIDTH + MARGIN * 2));

        List<OrderedText> conditionLines = tr.wrapLines(Text.literal(ClientScenarioData.condition), WIDTH - PAD * 2);

        int height = PAD + 10 + 13 + 6 + conditionLines.size() * 10 + 4 + 10 + 8 + 10 + PAD - 2;
        int x = screenWidth - WIDTH - MARGIN + slide;
        int y = MARGIN;

        // 배경과 테두리
        ctx.fill(x, y, x + WIDTH, y + height, BG);
        ctx.fill(x, y, x + WIDTH, y + 2, accent);
        ctx.drawBorder(x, y, WIDTH, height, 0x30FFFFFF);
        ctx.fill(x, y + 2, x + 2, y + height, (accent & 0x00FFFFFF) | 0x80000000);

        int cy = y + PAD;

        // 1줄: 머리말 + 타이머
        String headerText = (ClientScenarioData.main ? "◆ " : "◇ ") + ClientScenarioData.header;
        ctx.drawText(tr, Text.literal(headerText).formatted(Formatting.BOLD), x + PAD, cy, accent, true);

        int remaining = ClientScenarioData.remainingTicks;
        boolean urgent = remaining <= 20 * 60;
        boolean blinkOff = urgent && (System.currentTimeMillis() / 400) % 2 == 0;
        String timer = "◷ " + ClientScenarioData.formatTime(remaining);
        int timerColor = urgent ? (blinkOff ? 0xFFAA3333 : RED) : LIGHT;
        ctx.drawText(tr, timer, x + WIDTH - PAD - tr.getWidth(timer), cy, timerColor, true);
        cy += 10;

        // 2줄: 시나리오 제목
        ctx.drawText(tr, Text.literal("「" + ClientScenarioData.title + "」").formatted(Formatting.BOLD),
                x + PAD, cy + 1, 0xFFFFFFFF, true);
        cy += 13;

        // 구분선
        ctx.fill(x + PAD, cy + 1, x + WIDTH - PAD, cy + 2, 0x40FFFFFF);
        cy += 6;

        // 클리어 조건
        for (OrderedText line : conditionLines) {
            ctx.drawText(tr, line, x + PAD, cy, LIGHT, false);
            cy += 10;
        }
        cy += 4;

        // 진행 상황
        ctx.drawText(tr, ClientScenarioData.progressText, x + PAD, cy, YELLOW, true);
        cy += 10;

        // 진행 막대
        float target = ClientScenarioData.fraction;
        shownFraction += (target - shownFraction) * 0.12f;
        int barX = x + PAD;
        int barW = WIDTH - PAD * 2;
        ctx.fill(barX, cy + 1, barX + barW, cy + 5, 0xFF262633);
        int filled = (int) (barW * shownFraction);
        if (filled > 0) {
            ctx.fill(barX, cy + 1, barX + filled, cy + 5, accent);
            ctx.fill(barX, cy + 1, barX + filled, cy + 2, 0x60FFFFFF);
        }
        cy += 8;

        // 보상 / 보유 코인
        ctx.drawText(tr, "보상 ◈ " + ClientScenarioData.formatCoins(ClientScenarioData.reward), x + PAD, cy, DIM, false);
        String coins = "보유 ◈ " + ClientScenarioData.formatCoins(ClientScenarioData.coins);
        ctx.drawText(tr, coins, x + WIDTH - PAD - tr.getWidth(coins), cy, coinColor(), false);
    }

    private static void drawIdleBadge(DrawContext ctx, TextRenderer tr, int screenWidth) {
        String coins = "◈ " + ClientScenarioData.formatCoins(ClientScenarioData.coins) + " 코인";
        String next = null;
        if (ClientScenarioData.auto && ClientScenarioData.cooldownTicks > 0) {
            next = "다음 시나리오 " + ClientScenarioData.formatTime(ClientScenarioData.cooldownTicks);
        }

        int w = Math.max(tr.getWidth(coins), next == null ? 0 : tr.getWidth(next)) + 12;
        int h = next == null ? 14 : 24;
        int x = screenWidth - w - MARGIN;
        int y = MARGIN;

        ctx.fill(x, y, x + w, y + h, 0xA00E0E16);
        ctx.fill(x, y, x + w, y + 1, GOLD);
        ctx.drawText(tr, coins, x + 6, y + 4, coinColor(), true);
        if (next != null) {
            ctx.drawText(tr, next, x + 6, y + 14, DIM, false);
        }
    }

    /** 코인이 막 늘어났으면 잠깐 반짝입니다. */
    private static int coinColor() {
        long since = System.currentTimeMillis() - ClientScenarioData.coinFlashAt;
        if (since < 1200 && (since / 150) % 2 == 0) return 0xFFFFFFFF;
        return GOLD;
    }
}
