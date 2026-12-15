package com.doripapa.scenarioworld.client.screen;

import com.doripapa.scenarioworld.client.ClientScenarioData;
import com.doripapa.scenarioworld.client.ScenarioWorldClient;
import com.doripapa.scenarioworld.network.ModPackets;
import com.doripapa.scenarioworld.shop.ShopCatalog;
import com.doripapa.scenarioworld.stat.StatType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/**
 * K 키로 여는 "상태창".
 * [상태창] 탭: 코인, 진행도, 4대 능력치 강화
 * [도깨비 상점] 탭: 코인으로 아이템 구매
 */
public class StatusScreen extends Screen {
    private static final int W = 300;
    private static final int H = 214;

    private static final int PANEL_BG = 0xF0101018;
    private static final int BLUE = 0xFF3A7BD5;
    private static final int GOLD = 0xFFE8B24A;
    private static final int LIGHT = 0xFFD8D8E0;
    private static final int DIM = 0xFF8A8A99;

    private int left;
    private int top;
    private boolean shopTab = false;

    private ButtonWidget statusTabButton;
    private ButtonWidget shopTabButton;
    private final List<ButtonWidget> statButtons = new ArrayList<>();
    private final List<ButtonWidget> shopButtons = new ArrayList<>();

    public StatusScreen() {
        super(Text.literal("상태창"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        statButtons.clear();
        shopButtons.clear();

        statusTabButton = addDrawableChild(ButtonWidget.builder(Text.literal("상태창"), b -> setTab(false))
                .dimensions(left + 8, top + 6, 70, 18).build());
        shopTabButton = addDrawableChild(ButtonWidget.builder(Text.literal("도깨비 상점"), b -> setTab(true))
                .dimensions(left + 82, top + 6, 80, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("✕"), b -> close())
                .dimensions(left + W - 24, top + 6, 18, 18).build());

        // 능력치 강화 버튼
        StatType[] stats = StatType.values();
        for (int i = 0; i < stats.length; i++) {
            final int option = i;
            ButtonWidget button = ButtonWidget.builder(Text.empty(), b -> sendPurchase(option))
                    .dimensions(left + W - 104, statRowY(i) + 2, 96, 20).build();
            statButtons.add(addDrawableChild(button));
        }

        // 상점 버튼 (2열)
        for (int i = 0; i < ShopCatalog.ENTRIES.size(); i++) {
            final int option = ShopCatalog.SHOP_OFFSET + i;
            int col = i % 2;
            int row = i / 2;
            ButtonWidget button = ButtonWidget.builder(Text.empty(), b -> sendPurchase(option))
                    .dimensions(shopX(col) + 22, shopY(row), 118, 20).build();
            shopButtons.add(addDrawableChild(button));
        }

        refreshButtons();
        setTab(shopTab);
    }

    private int statRowY(int index) {
        return top + 90 + index * 28;
    }

    private int shopX(int col) {
        return left + 8 + col * 146;
    }

    private int shopY(int row) {
        return top + 52 + row * 28;
    }

    private void setTab(boolean shop) {
        shopTab = shop;
        statusTabButton.active = shop;
        shopTabButton.active = !shop;
        statButtons.forEach(b -> b.visible = !shop);
        shopButtons.forEach(b -> b.visible = shop);
    }

    private void sendPurchase(int option) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(option);
        ClientPlayNetworking.send(ModPackets.PURCHASE, buf);
    }

    /** 코인/레벨이 바뀌면 버튼 글자와 활성 상태를 갱신 */
    private void refreshButtons() {
        StatType[] stats = StatType.values();
        for (int i = 0; i < statButtons.size(); i++) {
            int level = ClientScenarioData.stats[i];
            ButtonWidget b = statButtons.get(i);
            if (level >= StatType.MAX_LEVEL) {
                b.setMessage(Text.literal("MAX").formatted(Formatting.GOLD));
                b.active = false;
            } else {
                long cost = StatType.cost(level);
                b.setMessage(Text.literal("강화 ◈ " + ClientScenarioData.formatCoins(cost)));
                b.active = ClientScenarioData.coins >= cost;
            }
        }
        for (int i = 0; i < shopButtons.size(); i++) {
            ShopCatalog.Entry e = ShopCatalog.ENTRIES.get(i);
            ButtonWidget b = shopButtons.get(i);
            b.setMessage(Text.literal(e.name() + "  ◈" + ClientScenarioData.formatCoins(e.price())));
            b.active = ClientScenarioData.coins >= e.price();
        }
    }

    @Override
    public void tick() {
        super.tick();
        refreshButtons();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);

        // 패널
        ctx.fill(left, top, left + W, top + H, PANEL_BG);
        ctx.drawBorder(left, top, W, H, BLUE);
        ctx.fill(left + 1, top + 29, left + W - 1, top + 30, 0x663A7BD5);

        if (shopTab) {
            renderShop(ctx);
        } else {
            renderStatus(ctx);
        }

        super.render(ctx, mouseX, mouseY, delta);

        // 버튼 위에 아이템 아이콘 표시
        if (shopTab) {
            for (int i = 0; i < ShopCatalog.ENTRIES.size(); i++) {
                ShopCatalog.Entry e = ShopCatalog.ENTRIES.get(i);
                int x = shopX(i % 2);
                int y = shopY(i / 2) + 2;
                ctx.fill(x, y - 2, x + 20, y + 18, 0xFF1C1C28);
                ctx.drawItem(e.stack(), x + 2, y);
                ctx.drawItemInSlot(textRenderer, e.stack(), x + 2, y);
            }
        }
    }

    private void renderStatus(DrawContext ctx) {
        int x = left + 12;
        int y = top + 36;
        String name = client != null && client.player != null ? client.player.getName().getString() : "";

        ctx.drawText(textRenderer, Text.literal("◆ 화신 ").formatted(Formatting.GRAY)
                .append(Text.literal(name).formatted(Formatting.WHITE, Formatting.BOLD)), x, y, LIGHT, true);
        ctx.drawText(textRenderer, "◈ 보유 코인  " + ClientScenarioData.formatCoins(ClientScenarioData.coins),
                x, y + 13, GOLD, true);
        ctx.drawText(textRenderer, "메인 진행도  " + ClientScenarioData.nextMain + " / " + ClientScenarioData.mainTotal
                        + "    클리어 " + ClientScenarioData.cleared + " · 실패 " + ClientScenarioData.failed,
                x, y + 26, DIM, false);

        ctx.drawText(textRenderer, Text.literal("능력치").formatted(Formatting.BOLD), x, top + 78, LIGHT, false);

        StatType[] stats = StatType.values();
        for (int i = 0; i < stats.length; i++) {
            StatType s = stats[i];
            int level = ClientScenarioData.stats[i];
            int rowY = statRowY(i);

            ctx.fill(left + 8, rowY, left + W - 8, rowY + 24, 0x30FFFFFF);
            ctx.drawText(textRenderer, Text.literal(s.displayName).formatted(s.color, Formatting.BOLD)
                    .append(Text.literal("  Lv." + level).formatted(Formatting.WHITE)), x, rowY + 3, LIGHT, true);
            ctx.drawText(textRenderer, s.effectText(level), x, rowY + 14, DIM, false);

            // 레벨 게이지
            int gx = left + 130;
            int gw = 54;
            ctx.fill(gx, rowY + 9, gx + gw, rowY + 13, 0xFF262633);
            int gf = (int) (gw * (level / (float) StatType.MAX_LEVEL));
            if (gf > 0) ctx.fill(gx, rowY + 9, gx + gf, rowY + 13, 0xFF000000 | s.color.getColorValue());
        }

        ctx.drawText(textRenderer, "K 또는 ESC로 닫기 · 시나리오를 클리어해 코인을 모으세요",
                x, top + H - 12, 0xFF5F5F70, false);
    }

    private void renderShop(DrawContext ctx) {
        int x = left + 12;
        ctx.drawText(textRenderer, Text.literal("도깨비 상점").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD),
                x, top + 36, LIGHT, true);
        String coins = "◈ " + ClientScenarioData.formatCoins(ClientScenarioData.coins);
        ctx.drawText(textRenderer, coins, left + W - 12 - textRenderer.getWidth(coins), top + 36, GOLD, true);
        ctx.drawText(textRenderer, "\"코인만 있으면 뭐든지 팔지!\"",
                x, top + H - 12, 0xFF5F5F70, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ScenarioWorldClient.statusKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
