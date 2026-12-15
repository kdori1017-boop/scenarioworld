package com.doripapa.scenarioworld.scenario;

import com.doripapa.scenarioworld.constellation.Constellations;
import com.doripapa.scenarioworld.data.PlayerData;
import com.doripapa.scenarioworld.data.ScenarioSaveState;
import com.doripapa.scenarioworld.network.ModPackets;
import com.doripapa.scenarioworld.shop.ShopCatalog;
import com.doripapa.scenarioworld.stat.StatManager;
import com.doripapa.scenarioworld.stat.StatType;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

import java.util.List;
import java.util.Random;

/**
 * 시나리오의 두뇌.
 * 시작 → 진행 확인 → 클리어/실패 → 다음 시나리오 예약 의 흐름을 모두 처리합니다.
 */
public final class ScenarioManager {
    private ScenarioManager() {}

    private static final Random RNG = new Random();

    private static final int BETWEEN_DELAY = 20 * 60;          // 클리어 후 다음 시나리오까지 1분
    private static final int FAIL_RETRY_DELAY = 20 * 90;       // 실패 후 재도전까지 1분 30초
    private static final int ENDGAME_MIN_DELAY = 20 * 60 * 5;  // 메인을 다 깬 뒤 서브 간격 5~10분
    private static final int ENDGAME_MAX_DELAY = 20 * 60 * 10;
    private static final int WAVE_INTERVAL = 20 * 30;          // 습격 간격 30초
    private static final float SUB_CHANCE = 0.35f;             // 메인 사이에 서브가 끼어들 확률

    private static final List<EntityType<? extends HostileEntity>> WAVE_MOBS =
            List.of(EntityType.HUSK, EntityType.SPIDER, EntityType.ZOMBIE);

    public static PlayerData data(ServerPlayerEntity player) {
        return ScenarioSaveState.get(player.getServer()).get(player.getUuid());
    }

    private static void save(ServerPlayerEntity player) {
        ScenarioSaveState.get(player.getServer()).markDirty();
    }

    // ═════════════════ 매 틱 처리 ═════════════════

    public static void tick(MinecraftServer server) {
        ScenarioSaveState state = ScenarioSaveState.get(server);
        boolean everySecond = server.getTicks() % 20 == 0;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            PlayerData d = state.get(player.getUuid());
            if (StartSequence.tick(player)) {      // 오프닝 연출 중에는 다른 진행을 잠시 멈춥니다
                if (everySecond) sync(player, d);
                continue;
            }
            if (d.activeId != null) {
                tickActive(player, d, everySecond);
            } else {
                tickIdle(player, d);
            }
            if (everySecond) sync(player, d);
        }
        if (everySecond) state.markDirty();
    }

    private static void tickActive(ServerPlayerEntity player, PlayerData d, boolean everySecond) {
        ScenarioDef def = Scenarios.byId(d.activeId);
        if (def == null) {          // 시나리오가 삭제된 경우 안전하게 정리
            d.activeId = null;
            return;
        }

        d.remainingTicks--;

        if (def.waves && player.isAlive()) {
            d.waveTicks--;
            if (d.waveTicks <= 0) {
                spawnWave(player, d);
                d.waveTicks = WAVE_INTERVAL;
            }
        }

        if (everySecond) {
            if (def.objective == ScenarioDef.Objective.SURVIVE && !player.isAlive()) {
                fail(player, d, def, "사망");
                return;
            }
            checkPassive(player, d, def);
            if (d.activeId == null) return;   // 방금 클리어됨
        }

        if (d.remainingTicks <= 0) {
            if (def.objective == ScenarioDef.Objective.SURVIVE && player.isAlive()) {
                complete(player, d, def);
            } else {
                fail(player, d, def, "제한 시간 초과");
            }
        }
    }

    private static void tickIdle(ServerPlayerEntity player, PlayerData d) {
        if (!d.autoEnabled || !player.isAlive()) return;
        if (d.cooldownTicks > 0) {
            d.cooldownTicks--;
            return;
        }
        startNext(player, d);
    }

    /** 처치 외의 조건(아이템, 높이, 차원, 생존 시간)을 1초마다 확인 */
    private static void checkPassive(ServerPlayerEntity player, PlayerData d, ScenarioDef def) {
        switch (def.objective) {
            case COLLECT -> {
                d.progress = Math.min(player.getInventory().count(def.itemTarget), def.goal);
                if (d.progress >= def.goal) complete(player, d, def);
            }
            case REACH_HIGH -> {
                d.progress = player.getBlockY();
                if (d.progress >= def.goal) complete(player, d, def);
            }
            case REACH_LOW -> {
                d.progress = player.getBlockY();
                if (d.progress <= def.goal) complete(player, d, def);
            }
            case ENTER_NETHER -> {
                if (player.getWorld().getRegistryKey() == World.NETHER) complete(player, d, def);
            }
            case SURVIVE -> d.progress = def.timeLimitSec - Math.max(0, d.remainingTicks / 20);
            default -> { }
        }
    }

    // ═════════════════ 시작 / 클리어 / 실패 ═════════════════

    public static void startNext(ServerPlayerEntity player, PlayerData d) {
        boolean mainLeft = d.nextMain < Scenarios.MAIN.size();
        if (mainLeft) {
            boolean subFirst = d.nextMain >= 1 && !d.lastWasSub && RNG.nextFloat() < SUB_CHANCE;
            start(player, d, subFirst ? Scenarios.randomSub(RNG) : Scenarios.MAIN.get(d.nextMain));
        } else {
            start(player, d, Scenarios.randomSub(RNG));
        }
    }

    public static void start(ServerPlayerEntity player, PlayerData d, ScenarioDef def) {
        d.activeId = def.id;
        d.progress = 0;
        d.remainingTicks = def.timeLimitSec * 20;
        d.waveTicks = 20 * 5;
        d.waveCount = 0;
        d.lastWasSub = !def.main;
        if (def.objective == ScenarioDef.Objective.REACH_HIGH || def.objective == ScenarioDef.Objective.REACH_LOW) {
            d.progress = player.getBlockY();
        }

        Formatting accent = def.main ? Formatting.GOLD : Formatting.AQUA;

        // 큰 화면 제목
        showTitle(player,
                Text.literal(def.header()).formatted(accent, Formatting.BOLD),
                Text.literal("「" + def.title + "」").formatted(Formatting.WHITE));

        // 채팅 안내문
        player.sendMessage(Text.literal("━━━━━━━━━━━━━━━━━━━━━━").formatted(Formatting.DARK_GRAY), false);
        player.sendMessage(Text.literal("[시스템] ").formatted(Formatting.GRAY)
                .append(Text.literal(def.header() + " 「" + def.title + "」").formatted(accent, Formatting.BOLD))
                .append(Text.literal(" 이(가) 도착했습니다.").formatted(Formatting.GRAY)), false);
        player.sendMessage(Text.literal(def.flavor).formatted(Formatting.ITALIC, Formatting.WHITE), false);
        player.sendMessage(line("클리어 조건", def.condition, Formatting.YELLOW), false);
        player.sendMessage(line("제한 시간", ScenarioDef.formatMinutes(def.timeLimitSec), Formatting.WHITE), false);
        player.sendMessage(line("보상", def.reward + " 코인", Formatting.GOLD), false);
        player.sendMessage(line("실패 시", def.main ? "위더·구속 15초 + 보유 코인 10% 몰수" : "벌칙 없음",
                def.main ? Formatting.RED : Formatting.GREEN), false);
        player.sendMessage(Text.literal("━━━━━━━━━━━━━━━━━━━━━━").formatted(Formatting.DARK_GRAY), false);

        player.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.0f, def.main ? 0.8f : 1.3f);
        save(player);
        sync(player, d);
    }

    public static void complete(ServerPlayerEntity player, PlayerData d, ScenarioDef def) {
        d.coins += def.reward;
        d.totalEarned += def.reward;
        d.clearedCount++;
        if (def.main) d.nextMain++;
        d.activeId = null;
        d.progress = 0;
        d.cooldownTicks = d.nextMain < Scenarios.MAIN.size()
                ? BETWEEN_DELAY
                : ENDGAME_MIN_DELAY + RNG.nextInt(ENDGAME_MAX_DELAY - ENDGAME_MIN_DELAY);

        showTitle(player,
                Text.literal("시나리오 클리어!").formatted(Formatting.GREEN, Formatting.BOLD),
                Text.literal("+" + def.reward + " 코인").formatted(Formatting.GOLD));
        player.sendMessage(Text.literal("[시스템] ").formatted(Formatting.GRAY)
                .append(Text.literal("「" + def.title + "」 클리어! ").formatted(Formatting.GREEN, Formatting.BOLD))
                .append(Text.literal("보상 " + def.reward + " 코인이 지급되었습니다.").formatted(Formatting.GOLD)), false);
        player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1.0f, 1.0f);

        Constellations.onClear(player, d, def);

        if (def.main && d.nextMain == Scenarios.MAIN.size()) {
            player.sendMessage(Text.literal("[시스템] 현재 공개된 모든 메인 시나리오를 클리어했습니다! 다음 장은 곧 도착합니다.")
                    .formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), false);
        } else {
            player.sendMessage(Text.literal("[시스템] 다음 시나리오까지 잠시 숨을 고르십시오. (K: 상태창·도깨비 상점)")
                    .formatted(Formatting.GRAY), false);
        }
        save(player);
        sync(player, d);
    }

    public static void fail(ServerPlayerEntity player, PlayerData d, ScenarioDef def, String reason) {
        d.failedCount++;
        d.activeId = null;
        d.progress = 0;
        d.cooldownTicks = FAIL_RETRY_DELAY;

        showTitle(player,
                Text.literal("시나리오 실패").formatted(Formatting.DARK_RED, Formatting.BOLD),
                Text.literal(reason).formatted(Formatting.RED));
        player.sendMessage(Text.literal("[시스템] ").formatted(Formatting.GRAY)
                .append(Text.literal("「" + def.title + "」 실패 — " + reason).formatted(Formatting.RED, Formatting.BOLD)), false);

        if (def.main) {
            long lost = d.coins / 10;
            d.coins -= lost;
            if (player.isAlive()) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 20 * 15, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20 * 15, 1));
            }
            player.sendMessage(Text.literal("[벌칙] 위더·구속 15초, 코인 " + lost + "개가 몰수되었습니다. 잠시 후 같은 시나리오에 재도전합니다.")
                    .formatted(Formatting.RED), false);
        }
        player.playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0f, 0.7f);
        Constellations.onFail(player);
        save(player);
        sync(player, d);
    }

    // ═════════════════ 이벤트 ═════════════════

    public static void onKill(ServerPlayerEntity player, LivingEntity killed) {
        PlayerData d = data(player);
        ScenarioDef def = Scenarios.byId(d.activeId);
        if (def != null) {
            boolean counts = switch (def.objective) {
                case KILL_HOSTILE -> killed instanceof Monster;
                case KILL_TYPE -> killed.getType() == def.entityTarget;
                default -> false;
            };
            if (counts) {
                d.progress++;
                if (d.progress >= def.goal) {
                    complete(player, d, def);
                } else {
                    player.sendMessage(Text.literal("처치 " + d.progress + " / " + def.goal).formatted(Formatting.YELLOW), true);
                    sync(player, d);
                }
            }
        }
        Constellations.onKill(player, d, killed);
        save(player);
    }

    public static void onJoin(ServerPlayerEntity player) {
        PlayerData d = data(player);
        StatManager.apply(player, d);
        if (!d.welcomed) {
            d.welcomed = true;
            save(player);
            StartSequence.begin(player, true);     // 처음 접속: 오프닝 연출 후 첫 시나리오 시작
        }
        sync(player, d);
    }

    public static void onRespawn(ServerPlayerEntity player, boolean alive) {
        PlayerData d = data(player);
        StatManager.apply(player, d);
        if (!alive) {
            player.setHealth(player.getMaxHealth());
            ScenarioDef def = Scenarios.byId(d.activeId);
            if (def != null && def.objective == ScenarioDef.Objective.SURVIVE) {
                fail(player, d, def, "사망");
            }
        }
        sync(player, d);
    }

    // ═════════════════ 상태창 구매 ═════════════════

    public static void purchase(ServerPlayerEntity player, int option) {
        PlayerData d = data(player);
        StatType[] stats = StatType.values();

        if (option >= 0 && option < stats.length) {
            StatType stat = stats[option];
            int level = d.stats[option];
            if (level >= StatType.MAX_LEVEL) {
                player.sendMessage(Text.literal(stat.displayName + "은(는) 이미 최대 레벨입니다.").formatted(Formatting.RED), true);
                return;
            }
            long cost = StatType.cost(level);
            if (d.coins < cost) {
                player.sendMessage(Text.literal("코인이 부족합니다. (필요: " + cost + ")").formatted(Formatting.RED), true);
                return;
            }
            d.coins -= cost;
            d.stats[option]++;
            StatManager.apply(player, d);
            if (stat == StatType.HEALTH) player.heal(2.0f);
            player.sendMessage(Text.literal("[능력치] ").formatted(Formatting.GRAY)
                    .append(Text.literal(stat.displayName + " Lv." + d.stats[option]).formatted(stat.color, Formatting.BOLD))
                    .append(Text.literal(" — " + stat.effectText(d.stats[option])).formatted(Formatting.WHITE)), false);
            player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.8f, 1.2f);
        } else if (option >= ShopCatalog.SHOP_OFFSET && option - ShopCatalog.SHOP_OFFSET < ShopCatalog.ENTRIES.size()) {
            ShopCatalog.Entry entry = ShopCatalog.ENTRIES.get(option - ShopCatalog.SHOP_OFFSET);
            if (d.coins < entry.price()) {
                player.sendMessage(Text.literal("코인이 부족합니다. (필요: " + entry.price() + ")").formatted(Formatting.RED), true);
                return;
            }
            d.coins -= entry.price();
            player.getInventory().offerOrDrop(entry.stack());
            player.sendMessage(Text.literal("[도깨비 상점] ").formatted(Formatting.LIGHT_PURPLE)
                    .append(Text.literal(entry.name() + " ×" + entry.count()).formatted(Formatting.WHITE, Formatting.BOLD))
                    .append(Text.literal(" 구매 완료! (-" + entry.price() + " 코인)").formatted(Formatting.GOLD)), false);
            player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0f, 0.9f);
        } else {
            return;   // 잘못된 요청은 무시
        }
        save(player);
        sync(player, d);
    }

    // ═════════════════ 습격 웨이브 ═════════════════

    private static void spawnWave(ServerPlayerEntity player, PlayerData d) {
        ServerWorld world = (ServerWorld) player.getWorld();
        if (world.getDifficulty() == Difficulty.PEACEFUL) return;

        d.waveCount++;
        int count = 2 + Math.min(3, d.waveCount - 1);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            BlockPos pos = findSpawnPos(world, player.getBlockPos());
            if (pos == null) continue;
            EntityType<? extends HostileEntity> type = WAVE_MOBS.get(RNG.nextInt(WAVE_MOBS.size()));
            HostileEntity mob = type.spawn(world, pos, SpawnReason.EVENT);
            if (mob != null) {
                mob.setTarget(player);
                spawned++;
            }
        }
        if (spawned > 0) {
            player.sendMessage(Text.literal("⚠ 제" + d.waveCount + "파 습격! 괴물 " + spawned + "마리가 몰려옵니다!")
                    .formatted(Formatting.RED, Formatting.BOLD), true);
            player.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 0.5f, 1.2f);
        }
    }

    private static BlockPos findSpawnPos(ServerWorld world, BlockPos center) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = RNG.nextDouble() * Math.PI * 2;
            int dist = 8 + RNG.nextInt(8);
            int x = center.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * dist);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos pos = new BlockPos(x, center.getY() + dy, z);
                BlockPos below = pos.down();
                if (world.getBlockState(below).isSolidBlock(world, below)
                        && world.isAir(pos) && world.isAir(pos.up())) {
                    return pos;
                }
            }
        }
        return null;
    }

    // ═════════════════ 화면 동기화 ═════════════════

    public static void sync(ServerPlayerEntity player, PlayerData d) {
        if (!ServerPlayNetworking.canSend(player, ModPackets.SYNC)) return;

        PacketByteBuf buf = PacketByteBufs.create();
        ScenarioDef def = Scenarios.byId(d.activeId);
        buf.writeBoolean(def != null);
        if (def != null) {
            buf.writeString(def.id);
            buf.writeBoolean(def.main);
            buf.writeString(def.header());
            buf.writeString(def.title);
            buf.writeString(def.condition);
            buf.writeString(progressText(d, def));
            buf.writeFloat(progressFraction(d, def));
            buf.writeVarInt(Math.max(0, d.remainingTicks));
            buf.writeVarInt(def.timeLimitSec * 20);
            buf.writeVarLong(def.reward);
        }
        buf.writeVarLong(d.coins);
        for (int level : d.stats) buf.writeVarInt(level);
        buf.writeVarInt(d.clearedCount);
        buf.writeVarInt(d.failedCount);
        buf.writeVarInt(d.nextMain);
        buf.writeVarInt(Scenarios.MAIN.size());
        buf.writeVarInt(Math.max(0, d.cooldownTicks));
        buf.writeBoolean(d.autoEnabled);
        ServerPlayNetworking.send(player, ModPackets.SYNC, buf);
    }

    private static String progressText(PlayerData d, ScenarioDef def) {
        return switch (def.objective) {
            case KILL_HOSTILE, KILL_TYPE -> "처치 " + d.progress + " / " + def.goal;
            case COLLECT -> def.targetName + " " + d.progress + " / " + def.goal;
            case SURVIVE -> "생존 중... 끝까지 버티십시오";
            case REACH_HIGH -> "현재 Y=" + d.progress + "  →  목표 Y≥" + def.goal;
            case REACH_LOW -> "현재 Y=" + d.progress + "  →  목표 Y≤" + def.goal;
            case ENTER_NETHER -> "네더 차원 진입 대기 중";
        };
    }

    private static float progressFraction(PlayerData d, ScenarioDef def) {
        float f = switch (def.objective) {
            case KILL_HOSTILE, KILL_TYPE, COLLECT -> (float) d.progress / def.goal;
            case SURVIVE -> 1f - (float) d.remainingTicks / (def.timeLimitSec * 20f);
            case REACH_HIGH -> (d.progress - 64f) / (def.goal - 64f);
            case REACH_LOW -> (64f - d.progress) / (64f - def.goal);
            case ENTER_NETHER -> 0f;
        };
        return Math.max(0f, Math.min(1f, f));
    }

    // ═════════════════ 작은 도구 ═════════════════

    private static void showTitle(ServerPlayerEntity player, Text title, Text subtitle) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 50, 15));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
    }

    private static MutableText line(String label, String value, Formatting valueColor) {
        return Text.literal("  ▪ " + label + ": ").formatted(Formatting.GRAY)
                .append(Text.literal(value).formatted(valueColor));
    }
}
