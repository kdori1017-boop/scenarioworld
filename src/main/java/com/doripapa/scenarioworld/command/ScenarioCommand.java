package com.doripapa.scenarioworld.command;

import com.doripapa.scenarioworld.data.PlayerData;
import com.doripapa.scenarioworld.data.ScenarioSaveState;
import com.doripapa.scenarioworld.scenario.ScenarioDef;
import com.doripapa.scenarioworld.scenario.ScenarioManager;
import com.doripapa.scenarioworld.scenario.Scenarios;
import com.doripapa.scenarioworld.scenario.StartSequence;
import com.doripapa.scenarioworld.stat.StatManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * /scenario 명령어
 *  status              : 내 진행 상황 보기
 *  auto on|off         : 시나리오 자동 도착 켜기/끄기
 *  (관리자) start main|sub, clear, fail, coins <수량>, reset
 */
public final class ScenarioCommand {
    private ScenarioCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("scenario")
                .then(literal("status").executes(ctx -> status(ctx.getSource())))
                .then(literal("auto")
                        .then(literal("on").executes(ctx -> setAuto(ctx.getSource(), true)))
                        .then(literal("off").executes(ctx -> setAuto(ctx.getSource(), false))))
                .then(literal("start").requires(src -> src.hasPermissionLevel(2))
                        .then(literal("main").executes(ctx -> start(ctx.getSource(), true)))
                        .then(literal("sub").executes(ctx -> start(ctx.getSource(), false))))
                .then(literal("clear").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> finish(ctx.getSource(), true)))
                .then(literal("fail").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> finish(ctx.getSource(), false)))
                .then(literal("coins").requires(src -> src.hasPermissionLevel(2))
                        .then(argument("amount", LongArgumentType.longArg(-1_000_000, 1_000_000))
                                .executes(ctx -> addCoins(ctx.getSource(), LongArgumentType.getLong(ctx, "amount")))))
                .then(literal("reset").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> reset(ctx.getSource())))
                .then(literal("setstart").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> setStart(ctx.getSource())))
                .then(literal("clearstart").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> clearStart(ctx.getSource())))
                .then(literal("intro").requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> intro(ctx.getSource())))
        );
    }

    private static int status(ServerCommandSource src) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = ScenarioManager.data(p);
        ScenarioDef def = Scenarios.byId(d.activeId);
        src.sendFeedback(() -> Text.literal("━━ 시나리오 현황 ━━").formatted(Formatting.GOLD, Formatting.BOLD), false);
        src.sendFeedback(() -> Text.literal("진행 중: " + (def == null ? "없음" : def.header() + " 「" + def.title + "」")), false);
        src.sendFeedback(() -> Text.literal("메인 진행도: " + d.nextMain + " / " + Scenarios.MAIN.size()), false);
        src.sendFeedback(() -> Text.literal("코인: " + d.coins + "  (누적 " + d.totalEarned + ")").formatted(Formatting.YELLOW), false);
        src.sendFeedback(() -> Text.literal("클리어 " + d.clearedCount + "회 / 실패 " + d.failedCount + "회"), false);
        src.sendFeedback(() -> Text.literal("자동 도착: " + (d.autoEnabled ? "켜짐" : "꺼짐")), false);
        return 1;
    }

    private static int setAuto(ServerCommandSource src, boolean on) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = ScenarioManager.data(p);
        d.autoEnabled = on;
        ScenarioManager.sync(p, d);
        src.sendFeedback(() -> Text.literal("시나리오 자동 도착: " + (on ? "켜짐" : "꺼짐")).formatted(Formatting.GREEN), false);
        return 1;
    }

    private static int start(ServerCommandSource src, boolean main) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = ScenarioManager.data(p);
        if (d.activeId != null) {
            src.sendError(Text.literal("이미 진행 중인 시나리오가 있습니다. (/scenario clear 또는 fail)"));
            return 0;
        }
        if (main) {
            if (d.nextMain >= Scenarios.MAIN.size()) {
                src.sendError(Text.literal("남은 메인 시나리오가 없습니다."));
                return 0;
            }
            ScenarioManager.start(p, d, Scenarios.MAIN.get(d.nextMain));
        } else {
            ScenarioManager.start(p, d, Scenarios.randomSub(new java.util.Random()));
        }
        return 1;
    }

    private static int finish(ServerCommandSource src, boolean success) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = ScenarioManager.data(p);
        ScenarioDef def = Scenarios.byId(d.activeId);
        if (def == null) {
            src.sendError(Text.literal("진행 중인 시나리오가 없습니다."));
            return 0;
        }
        if (success) ScenarioManager.complete(p, d, def);
        else ScenarioManager.fail(p, d, def, "관리자 명령");
        return 1;
    }

    private static int addCoins(ServerCommandSource src, long amount) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = ScenarioManager.data(p);
        d.coins = Math.max(0, d.coins + amount);
        ScenarioManager.sync(p, d);
        src.sendFeedback(() -> Text.literal("코인 " + amount + " 지급 → 현재 " + d.coins).formatted(Formatting.YELLOW), false);
        return 1;
    }

    private static int setStart(ServerCommandSource src) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        if (p.getWorld() != src.getServer().getOverworld()) {
            src.sendError(Text.literal("시작 위치는 오버월드에서만 정할 수 있습니다."));
            return 0;
        }
        ScenarioSaveState state = ScenarioSaveState.get(src.getServer());
        state.hasStart = true;
        state.startX = p.getX();
        state.startY = p.getY();
        state.startZ = p.getZ();
        state.startYaw = p.getYaw();
        state.startPitch = p.getPitch();
        state.markDirty();
        src.getServer().getOverworld().setSpawnPos(p.getBlockPos(), p.getYaw());   // 사망 시에도 이 근처에서 부활
        src.sendFeedback(() -> Text.literal("오프닝 시작 위치를 현재 위치로 정했습니다. (부활 지점도 함께 변경)")
                .formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int clearStart(ServerCommandSource src) {
        ScenarioSaveState state = ScenarioSaveState.get(src.getServer());
        state.hasStart = false;
        state.markDirty();
        src.sendFeedback(() -> Text.literal("오프닝 시작 위치를 해제했습니다. (접속한 자리에서 바로 시작)")
                .formatted(Formatting.YELLOW), true);
        return 1;
    }

    private static int intro(ServerCommandSource src) throws CommandSyntaxException {
        StartSequence.begin(src.getPlayerOrThrow(), false);
        return 1;
    }

    private static int reset(ServerCommandSource src) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        ScenarioSaveState state = ScenarioSaveState.get(src.getServer());
        state.reset(p.getUuid());
        PlayerData d = state.get(p.getUuid());
        StatManager.apply(p, d);
        ScenarioManager.sync(p, d);
        src.sendFeedback(() -> Text.literal("시나리오 기록을 초기화했습니다.").formatted(Formatting.RED), false);
        return 1;
    }
}
