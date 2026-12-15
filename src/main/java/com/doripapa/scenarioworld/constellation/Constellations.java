package com.doripapa.scenarioworld.constellation;

import com.doripapa.scenarioworld.data.PlayerData;
import com.doripapa.scenarioworld.scenario.ScenarioDef;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 성좌(하늘에서 플레이어를 지켜보는 존재)들.
 * 플레이어의 활약에 반응해 메시지를 보내고 코인을 후원합니다.
 * 모두 이 모드만의 오리지널 성좌입니다.
 */
public final class Constellations {
    private Constellations() {}

    public record Constellation(String name, Formatting color,
                                List<String> watch, List<String> cheer, List<String> mock) {}

    public static final List<Constellation> ALL = List.of(
            new Constellation("심연을 걷는 사서", Formatting.DARK_AQUA,
                    List.of("당신의 이야기를 조용히 기록하기 시작합니다.",
                            "책장을 넘기던 손을 멈추고 당신을 바라봅니다."),
                    List.of("이 장면은 꼭 남겨두어야겠다며 밑줄을 긋습니다.",
                            "흥미로운 문장이라며 고개를 끄덕입니다."),
                    List.of("기록할 가치가 없다며 책을 덮습니다.",
                            "한숨을 쉬며 다음 페이지를 기다립니다.")),
            new Constellation("불꽃 수염의 대장장이", Formatting.RED,
                    List.of("망치를 내려놓고 당신의 싸움을 지켜봅니다.",
                            "쇠 냄새가 나는 싸움이라며 코를 킁킁댑니다."),
                    List.of("호쾌한 일격에 망치를 높이 치켜듭니다!",
                            "좋은 쇠는 두들길수록 단단해진다며 크게 웃습니다."),
                    List.of("그 정도로는 칼 한 자루도 못 벼린다며 혀를 찹니다.")),
            new Constellation("달을 삼킨 여우", Formatting.LIGHT_PURPLE,
                    List.of("꼬리를 살랑이며 당신을 흥미롭게 지켜봅니다.",
                            "재미있는 장난감을 찾았다며 눈을 반짝입니다."),
                    List.of("깔깔 웃으며 박수를 칩니다.",
                            "이번 판은 당신에게 걸겠다며 꼬리를 흔듭니다."),
                    List.of("재미없다며 하품을 합니다.",
                            "꼬리로 얼굴을 가리고 킥킥 웃습니다.")),
            new Constellation("침묵하는 정원사", Formatting.GREEN,
                    List.of("말없이 당신의 성장을 지켜봅니다."),
                    List.of("새싹이 자라는 것을 보듯 미소 짓습니다.",
                            "당신이 걷는 길에 꽃잎 한 장을 떨어뜨립니다."),
                    List.of("시든 잎을 조용히 쓸어냅니다.")),
            new Constellation("웃는 가면의 광대", Formatting.GOLD,
                    List.of("가면 뒤에서 당신을 관찰합니다.",
                            "관객석 맨 앞줄에 자리를 잡습니다."),
                    List.of("최고의 공연이라며 기립 박수를 칩니다!",
                            "앙코르를 외치며 모자를 던집니다!"),
                    List.of("관객석에서 야유를 보냅니다.",
                            "이 공연은 환불이라며 투덜댑니다.")),
            new Constellation("바다를 기억하는 고래", Formatting.BLUE,
                    List.of("깊은 곳에서 당신의 숨소리를 듣고 있습니다."),
                    List.of("낮고 긴 노래로 당신을 축복합니다."),
                    List.of("파도처럼 조용히 물러납니다."))
    );

    private static final Random RNG = new Random();
    private static final Map<UUID, Integer> LAST_REACTION = new HashMap<>();
    private static final int REACTION_COOLDOWN = 20 * 15;

    // ───────── 반응 상황 ─────────

    /** 몹 처치 시: 가끔 지켜보는 메시지, 아슬아슬한 처치면 후원 */
    public static void onKill(ServerPlayerEntity player, PlayerData data, LivingEntity killed) {
        if (!(killed instanceof Monster)) return;
        if (!cooledDown(player)) return;

        boolean clutch = player.getHealth() <= player.getMaxHealth() * 0.3f;
        if (clutch && RNG.nextFloat() < 0.45f) {
            Constellation c = random();
            say(player, c, pick(c.cheer()));
            sponsor(player, data, c, 30 + RNG.nextInt(6) * 10L);
            markReacted(player);
        } else if (RNG.nextFloat() < 0.07f) {
            Constellation c = random();
            say(player, c, pick(c.watch()));
            markReacted(player);
        }
    }

    /** 시나리오 클리어 시: 1~3명의 성좌가 반응하고 후원 */
    public static void onClear(ServerPlayerEntity player, PlayerData data, ScenarioDef def) {
        List<Constellation> shuffled = new ArrayList<>(ALL);
        Collections.shuffle(shuffled, RNG);
        int count = def.main ? 1 + RNG.nextInt(3) : 1 + RNG.nextInt(2);
        for (int i = 0; i < count; i++) {
            Constellation c = shuffled.get(i);
            say(player, c, pick(c.cheer()));
            long amount = Math.max(10, Math.round(def.reward * (0.08 + RNG.nextDouble() * 0.17) / 10.0) * 10);
            sponsor(player, data, c, amount);
        }
        markReacted(player);
    }

    /** 시나리오 실패 시: 한 성좌가 실망을 표현 */
    public static void onFail(ServerPlayerEntity player) {
        Constellation c = random();
        say(player, c, pick(c.mock()));
        markReacted(player);
    }

    // ───────── 내부 도구 ─────────

    private static MutableText prefix(Constellation c) {
        return Text.literal("✦ ").formatted(Formatting.YELLOW)
                .append(Text.literal("성좌 ").formatted(Formatting.GRAY))
                .append(Text.literal("「" + c.name() + "」").formatted(c.color(), Formatting.BOLD))
                .append(Text.literal(" ▸ ").formatted(Formatting.DARK_GRAY));
    }

    public static void say(ServerPlayerEntity player, Constellation c, String line) {
        player.sendMessage(prefix(c).append(Text.literal(line).formatted(Formatting.WHITE)), false);
        player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.2f);
    }

    private static void sponsor(ServerPlayerEntity player, PlayerData data, Constellation c, long amount) {
        data.coins += amount;
        data.totalEarned += amount;
        player.sendMessage(prefix(c)
                .append(Text.literal(amount + " 코인").formatted(Formatting.GOLD, Formatting.BOLD))
                .append(Text.literal("을 후원했습니다!").formatted(Formatting.YELLOW)), false);
        player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.4f);
    }

    private static boolean cooledDown(ServerPlayerEntity player) {
        Integer last = LAST_REACTION.get(player.getUuid());
        int now = player.getServer() == null ? 0 : player.getServer().getTicks();
        return last == null || now - last >= REACTION_COOLDOWN;
    }

    private static void markReacted(ServerPlayerEntity player) {
        if (player.getServer() != null) {
            LAST_REACTION.put(player.getUuid(), player.getServer().getTicks());
        }
    }

    private static Constellation random() {
        return ALL.get(RNG.nextInt(ALL.size()));
    }

    private static String pick(List<String> lines) {
        return lines.get(RNG.nextInt(lines.size()));
    }
}
