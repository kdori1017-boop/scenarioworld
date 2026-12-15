package com.doripapa.scenarioworld.scenario;

import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;

/**
 * 시나리오 하나의 설계도.
 * 새 시나리오는 Scenarios.java 에서 빌더로 간단히 추가할 수 있습니다.
 */
public final class ScenarioDef {

    public enum Objective {
        KILL_HOSTILE,   // 아무 적대 몬스터 N마리 처치
        KILL_TYPE,      // 특정 몹 N마리 처치
        SURVIVE,        // 제한 시간 동안 생존
        COLLECT,        // 인벤토리에 아이템 N개 보유
        REACH_HIGH,     // 높이 Y 이상 도달
        REACH_LOW,      // 높이 Y 이하 도달
        ENTER_NETHER    // 네더 진입
    }

    public final String id;
    public final boolean main;
    public final int number;
    public final String title;
    public final String flavor;
    public final String condition;
    public final Objective objective;
    public final int goal;
    public final int timeLimitSec;
    public final long reward;
    public final boolean waves;
    public final EntityType<?> entityTarget;
    public final Item itemTarget;
    public final String targetName;

    private ScenarioDef(Builder b) {
        this.id = b.id;
        this.main = b.main;
        this.number = b.number;
        this.title = b.title;
        this.flavor = b.flavor;
        this.objective = b.objective;
        this.goal = b.goal;
        this.timeLimitSec = b.timeLimitSec;
        this.reward = b.reward;
        this.waves = b.waves;
        this.entityTarget = b.entityTarget;
        this.itemTarget = b.itemTarget;
        this.targetName = b.targetName;
        this.condition = buildCondition();
    }

    private String buildCondition() {
        return switch (objective) {
            case KILL_HOSTILE -> "적대적 몬스터 " + goal + "마리 처치";
            case KILL_TYPE -> targetName + " " + goal + "마리 처치";
            case SURVIVE -> formatMinutes(timeLimitSec) + " 동안 생존 (사망 시 실패)";
            case COLLECT -> targetName + " " + goal + "개 확보 (인벤토리 보유)";
            case REACH_HIGH -> "높이 Y=" + goal + " 이상 도달";
            case REACH_LOW -> "높이 Y=" + goal + " 이하 도달";
            case ENTER_NETHER -> "네더 차원에 진입";
        };
    }

    public static String formatMinutes(int sec) {
        if (sec % 60 == 0) return (sec / 60) + "분";
        return (sec / 60) + "분 " + (sec % 60) + "초";
    }

    public String header() {
        return main ? "메인 시나리오 #" + number : "서브 시나리오";
    }

    public static Builder main(int number, String id, String title) {
        Builder b = new Builder(id, title);
        b.main = true;
        b.number = number;
        return b;
    }

    public static Builder sub(String id, String title) {
        return new Builder(id, title);
    }

    public static final class Builder {
        private final String id;
        private final String title;
        private boolean main = false;
        private int number = 0;
        private String flavor = "";
        private Objective objective = Objective.KILL_HOSTILE;
        private int goal = 1;
        private int timeLimitSec = 600;
        private long reward = 100;
        private boolean waves = false;
        private EntityType<?> entityTarget = null;
        private Item itemTarget = null;
        private String targetName = "";

        private Builder(String id, String title) {
            this.id = id;
            this.title = title;
        }

        public Builder flavor(String text) { this.flavor = text; return this; }

        public Builder killHostile(int count) {
            this.objective = Objective.KILL_HOSTILE;
            this.goal = count;
            return this;
        }

        public Builder kill(EntityType<?> type, String name, int count) {
            this.objective = Objective.KILL_TYPE;
            this.entityTarget = type;
            this.targetName = name;
            this.goal = count;
            return this;
        }

        public Builder survive(boolean withWaves) {
            this.objective = Objective.SURVIVE;
            this.waves = withWaves;
            this.goal = 1;
            return this;
        }

        public Builder collect(Item item, String name, int count) {
            this.objective = Objective.COLLECT;
            this.itemTarget = item;
            this.targetName = name;
            this.goal = count;
            return this;
        }

        public Builder reachHigh(int y) { this.objective = Objective.REACH_HIGH; this.goal = y; return this; }
        public Builder reachLow(int y) { this.objective = Objective.REACH_LOW; this.goal = y; return this; }
        public Builder enterNether() { this.objective = Objective.ENTER_NETHER; this.goal = 1; return this; }

        public Builder time(int seconds) { this.timeLimitSec = seconds; return this; }
        public Builder reward(long coins) { this.reward = coins; return this; }

        public ScenarioDef build() {
            return new ScenarioDef(this);
        }
    }
}
