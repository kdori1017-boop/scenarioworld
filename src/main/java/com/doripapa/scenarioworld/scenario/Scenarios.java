package com.doripapa.scenarioworld.scenario;

import net.minecraft.entity.EntityType;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 시나리오 목록.
 * 메인 시나리오는 순서대로, 서브 시나리오는 사이사이에 무작위로 도착합니다.
 */
public final class Scenarios {
    private Scenarios() {}

    private static final List<ScenarioDef> MAIN_LIST = new ArrayList<>();
    private static final List<ScenarioDef> SUB_LIST = new ArrayList<>();
    private static final Map<String, ScenarioDef> BY_ID = new HashMap<>();

    public static final List<ScenarioDef> MAIN = Collections.unmodifiableList(MAIN_LIST);
    public static final List<ScenarioDef> SUB = Collections.unmodifiableList(SUB_LIST);

    static {
        // ───────── 메인 시나리오 ─────────
        addMain(ScenarioDef.main(1, "main_1", "첫 번째 증명")
                .flavor("이 세계에 머물 자격을 증명하십시오. 생존은 증명한 자에게만 허락됩니다.")
                .killHostile(1).time(600).reward(300));

        addMain(ScenarioDef.main(2, "main_2", "괴물들의 밤")
                .flavor("곧 괴물 무리가 몰려옵니다. 무너지지 말고 끝까지 버티십시오.")
                .survive(true).time(300).reward(500));

        addMain(ScenarioDef.main(3, "main_3", "생존 물자")
                .flavor("맨손으로는 오래 버틸 수 없습니다. 철을 확보해 장비를 갖추십시오.")
                .collect(Items.IRON_INGOT, "철 주괴", 8).time(1200).reward(600));

        addMain(ScenarioDef.main(4, "main_4", "사냥꾼의 자격")
                .flavor("이제 쫓기는 쪽이 아니라 쫓는 쪽이 될 차례입니다.")
                .killHostile(10).time(900).reward(800));

        addMain(ScenarioDef.main(5, "main_5", "높은 곳의 시야")
                .flavor("높은 곳에 올라야 세계의 윤곽이 보입니다.")
                .reachHigh(120).time(900).reward(700));

        addMain(ScenarioDef.main(6, "main_6", "깊은 곳의 시험")
                .flavor("깊이 내려갈수록 보상과 위험은 함께 커집니다.")
                .reachLow(-20).time(1200).reward(900));

        addMain(ScenarioDef.main(7, "main_7", "불의 문")
                .flavor("다른 차원으로 향하는 문을 여십시오. 성좌들이 숨을 죽이고 지켜봅니다.")
                .enterNether().time(2400).reward(1500));

        addMain(ScenarioDef.main(8, "main_8", "화염의 수호자")
                .flavor("불의 요새를 지키는 수호자들을 쓰러뜨리십시오.")
                .kill(EntityType.BLAZE, "블레이즈", 3).time(2400).reward(2500));

        // ───────── 서브 시나리오 ─────────
        addSub(ScenarioDef.sub("sub_skeleton", "뼈 사냥꾼")
                .flavor("화살 소리가 들리는 쪽으로 가십시오.")
                .kill(EntityType.SKELETON, "스켈레톤", 3).time(480).reward(200));

        addSub(ScenarioDef.sub("sub_spider", "거미줄 걷어내기")
                .flavor("여덟 개의 눈이 당신을 노리고 있습니다.")
                .kill(EntityType.SPIDER, "거미", 3).time(480).reward(200));

        addSub(ScenarioDef.sub("sub_zombie", "좀비 소탕")
                .flavor("느리지만 끈질긴 것들을 정리하십시오.")
                .kill(EntityType.ZOMBIE, "좀비", 5).time(600).reward(250));

        addSub(ScenarioDef.sub("sub_creeper", "폭탄 해체반")
                .flavor("터지기 전에 처리하십시오.")
                .kill(EntityType.CREEPER, "크리퍼", 2).time(600).reward(300));

        addSub(ScenarioDef.sub("sub_coal", "검은 연료")
                .flavor("불을 밝힐 연료가 필요합니다.")
                .collect(Items.COAL, "석탄", 16).time(600).reward(200));

        addSub(ScenarioDef.sub("sub_copper", "구리 광맥")
                .flavor("반짝이는 주황빛 광석을 찾으십시오.")
                .collect(Items.RAW_COPPER, "구리 원석", 12).time(600).reward(200));

        addSub(ScenarioDef.sub("sub_bread", "빵 굽는 날")
                .flavor("싸움만큼 중요한 것은 배를 채우는 일입니다.")
                .collect(Items.BREAD, "빵", 3).time(900).reward(200));

        addSub(ScenarioDef.sub("sub_raid", "짧은 습격")
                .flavor("갑작스러운 습격입니다. 2분만 버티십시오.")
                .survive(true).time(120).reward(250));
    }

    private static void addMain(ScenarioDef.Builder b) {
        ScenarioDef def = b.build();
        MAIN_LIST.add(def);
        BY_ID.put(def.id, def);
    }

    private static void addSub(ScenarioDef.Builder b) {
        ScenarioDef def = b.build();
        SUB_LIST.add(def);
        BY_ID.put(def.id, def);
    }

    public static ScenarioDef byId(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static ScenarioDef randomSub(Random random) {
        return SUB_LIST.get(random.nextInt(SUB_LIST.size()));
    }
}
