package com.doripapa.scenarioworld.scenario;

import com.doripapa.scenarioworld.constellation.Constellations;
import com.doripapa.scenarioworld.data.PlayerData;
import com.doripapa.scenarioworld.data.ScenarioSaveState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 처음 접속했을 때 한 번 재생되는 오프닝 연출(약 21초).
 * 암전 → 신호 수신 → 도깨비의 안내 → 번개 → 성좌의 등장 → 첫 시나리오 시작
 * 시작 위치는 관리자가 /scenario setstart 로 정해 둔 곳입니다.
 */
public final class StartSequence {
    private StartSequence() {}

    private static final int END_TICK = 20 * 21;

    private static final class Intro {
        int tick = 0;
        final boolean startScenario;

        Intro(boolean startScenario) {
            this.startScenario = startScenario;
        }
    }

    private static final Map<UUID, Intro> RUNNING = new HashMap<>();

    public static boolean isRunning(ServerPlayerEntity player) {
        return RUNNING.containsKey(player.getUuid());
    }

    /**
     * @param firstTime true 이면 시작 위치로 이동시키고 연출이 끝나면 첫 시나리오를 시작합니다.
     *                  false 이면 (다시 보기) 제자리에서 연출만 재생합니다.
     */
    public static void begin(ServerPlayerEntity player, boolean firstTime) {
        if (firstTime) {
            ScenarioSaveState state = ScenarioSaveState.get(player.getServer());
            if (state.hasStart) {
                ServerWorld overworld = player.getServer().getOverworld();
                player.teleport(overworld, state.startX, state.startY, state.startZ, state.startYaw, state.startPitch);
            }
        }
        // 암전 + 움직임 봉쇄(연출 시간 동안)
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 20 * 19, 0, false, false, false));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, END_TICK, 6, false, false, false));
        RUNNING.put(player.getUuid(), new Intro(firstTime));
    }

    /** 접속 종료 시 호출: 연출을 중단하고 효과를 지웁니다. */
    public static void cancel(ServerPlayerEntity player) {
        if (RUNNING.remove(player.getUuid()) != null) {
            player.removeStatusEffect(StatusEffects.DARKNESS);
            player.removeStatusEffect(StatusEffects.SLOWNESS);
        }
    }

    /** 매 틱 호출. 연출 중이면 true 를 돌려주어 다른 시나리오 진행을 잠시 멈추게 합니다. */
    public static boolean tick(ServerPlayerEntity player) {
        Intro intro = RUNNING.get(player.getUuid());
        if (intro == null) return false;

        step(player, intro);
        intro.tick++;
        return true;
    }

    private static void step(ServerPlayerEntity player, Intro intro) {
        int t = intro.tick;

        // 처음 6초는 심장 소리
        if (t < 20 * 6 && t % 30 == 0) {
            player.playSound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.MASTER, 1.0f, 1.0f);
        }

        switch (t) {
            case 0 -> player.sendMessage(Text.literal("……").formatted(Formatting.GRAY), true);

            case 40 -> {
                title(player, Text.literal("[ 수신 중 ]").formatted(Formatting.WHITE, Formatting.BOLD),
                        Text.literal("알 수 없는 신호가 도착했습니다").formatted(Formatting.GRAY));
                player.playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.MASTER, 1.0f, 0.7f);
            }

            case 120 -> dokkaebi(player, "화신 여러분, 잠시 주목해 주십시오.");
            case 180 -> dokkaebi(player, "오늘부터 이 세계는 '시나리오'의 규칙으로 움직입니다.");

            case 240 -> {
                lightning(player);
                dokkaebi(player, "첫 번째 시나리오가 곧 도착합니다. 증명하지 못한 이야기는 여기서 끝납니다.");
            }

            case 300 -> dokkaebi(player, "아, 그리고 수많은 성좌가 이 소동을 지켜보고 있습니다. 재미있는 이야기를 기대하겠습니다!");

            case 340 -> {
                Constellations.Constellation a = Constellations.ALL.get(2);
                Constellations.say(player, a, a.watch().get(0));
            }
            case 365 -> {
                Constellations.Constellation b = Constellations.ALL.get(1);
                Constellations.say(player, b, b.watch().get(0));
            }

            case 400 -> {
                lightning(player);
                player.playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 1.0f, 0.9f);
                title(player, Text.literal("시나리오 시작").formatted(Formatting.GOLD, Formatting.BOLD),
                        Text.literal("살아남으십시오").formatted(Formatting.WHITE));
            }

            case END_TICK -> finish(player, intro);

            default -> { }
        }
    }

    private static void finish(ServerPlayerEntity player, Intro intro) {
        RUNNING.remove(player.getUuid());
        player.removeStatusEffect(StatusEffects.DARKNESS);
        player.removeStatusEffect(StatusEffects.SLOWNESS);

        if (intro.startScenario) {
            PlayerData d = ScenarioManager.data(player);
            if (d.activeId == null && !Scenarios.MAIN.isEmpty()) {
                d.cooldownTicks = 0;
                ScenarioManager.start(player, d, Scenarios.MAIN.get(0));
            }
        }
    }

    // ───────── 연출 도구 ─────────

    private static void dokkaebi(ServerPlayerEntity player, String line) {
        player.sendMessage(Text.literal("[도깨비 「깨봉」] ").formatted(Formatting.DARK_PURPLE, Formatting.BOLD)
                .append(Text.literal(line).formatted(Formatting.WHITE)), false);
        player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.MASTER, 1.0f, 0.8f);
    }

    private static void title(ServerPlayerEntity player, Text title, Text subtitle) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 50, 15));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
    }

    /** 피해가 없는 연출용 번개를 플레이어 주변 멀리에 떨어뜨립니다. */
    private static void lightning(ServerPlayerEntity player) {
        ServerWorld world = (ServerWorld) player.getWorld();
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
        if (bolt == null) return;
        double angle = Math.random() * Math.PI * 2;
        bolt.refreshPositionAfterTeleport(new Vec3d(
                player.getX() + Math.cos(angle) * 25, player.getY(), player.getZ() + Math.sin(angle) * 25));
        bolt.setCosmetic(true);
        world.spawnEntity(bolt);
    }
}
