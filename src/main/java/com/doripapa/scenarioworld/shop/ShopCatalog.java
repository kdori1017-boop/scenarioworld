package com.doripapa.scenarioworld.shop;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.List;

/**
 * 도깨비 상점 판매 목록. 서버와 클라이언트가 같은 목록을 사용합니다.
 * 상품을 추가하려면 아래 목록에 한 줄만 추가하면 됩니다. (최대 10개가 화면에 보기 좋게 들어갑니다)
 */
public final class ShopCatalog {
    private ShopCatalog() {}

    /** 상점 구매 요청 번호는 100 + 목록 순번 */
    public static final int SHOP_OFFSET = 100;

    public record Entry(String name, Item item, int count, long price) {
        public ItemStack stack() {
            return new ItemStack(item, count);
        }
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("빵 꾸러미", Items.BREAD, 8, 50),
            new Entry("구운 소고기", Items.COOKED_BEEF, 8, 90),
            new Entry("철 검", Items.IRON_SWORD, 1, 150),
            new Entry("방패", Items.SHIELD, 1, 120),
            new Entry("철 흉갑", Items.IRON_CHESTPLATE, 1, 350),
            new Entry("황금 사과", Items.GOLDEN_APPLE, 1, 300),
            new Entry("엔더 진주", Items.ENDER_PEARL, 2, 200),
            new Entry("경험치 병", Items.EXPERIENCE_BOTTLE, 8, 250),
            new Entry("다이아몬드", Items.DIAMOND, 1, 500),
            new Entry("불사의 토템", Items.TOTEM_OF_UNDYING, 1, 2000)
    );
}
