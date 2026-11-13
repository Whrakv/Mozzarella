package com.mozzarella.client.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.8.0.7：把我们的模式塞进宿主的「模式投票」列表。
 *
 * <p>背景：宿主的投票选项是<b>服务端构造</b>后经 {@code VoteSyncS2CPacket} 下发的，
 * 客户端只画 {@code ClientVoteCache.getOptions()}；而 {@code SREGameModes.registerGameMode}
 * 只让模式能被<b>指令</b>选中（`/…` 补全里有，投票列表里没有）。
 * 我们试过从服务端找构造点，短期内定位不到，所以先在这里做<b>显示层注入</b>：
 * 当当前投票标题就是"选择模式"时，把我们的模式追加成一个选项。</p>
 *
 * <p>投票时发出去的是 {@code resultId()} 字符串，而宿主的
 * {@code MapVotingManager#isValidGameMode} 是拿 {@code GAME_MODES} 的键做 {@code String.equals}
 * 校验的——我们的模式确实在那张表里，所以这一项<b>是能被服务端接受的</b>。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.content.vote.client.ClientVoteCache")
public abstract class VoteModeInjectMixin {

    /** 我们的模式 id（结果字符串用 toString，和指令补全里的一致）。 */
    private static final String[] MOZZARELLA_MODES = {
            "mozzarella:block_hide_and_seek",
    };

    @Inject(method = "getOptions", at = @At("RETURN"), cancellable = true)
    private static void mozzarella$injectOurModes(CallbackInfoReturnable<List> cir) {
        List<?> original = cir.getReturnValue();
        if (original == null || original.isEmpty()) {
            return;
        }
        // 判定"这一票投的是模式"：只要有任意一个选项的 resultId 是 GAME_MODES 里的键，
        // 就说明这是模式投票。这个判据比比对标题可靠（标题字段不一定是 gui.sre.vote_flow.mode）。
        boolean modeVote = false;
        for (Object option : original) {
            if (option instanceof io.wifi.starrailexpress.content.vote.VoteOption vote) {
                String id = vote.resultId();
                if (id == null) {
                    continue;
                }
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null && io.wifi.starrailexpress.api.SREGameModes.GAME_MODES.containsKey(rl)) {
                    modeVote = true;
                    break;
                }
            }
        }
        if (!modeVote) {
            return;
        }
        List<Object> list = new ArrayList<>(original);
        for (String id : MOZZARELLA_MODES) {
            boolean present = false;
            for (Object option : list) {
                if (option instanceof io.wifi.starrailexpress.content.vote.VoteOption vote
                        && id.equals(vote.resultId())) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                list.add(newOurModeOption(id));
            }
        }
        cir.setReturnValue(list);
        // 诊断：能从日志确认这段到底有没有跑到（defaultRequire = 0 时静默失效很难查）
        com.mozzarella.MozzarellaMod.LOGGER.info("[VoteModeInject] 模式投票注入：原 {} 项 → 现 {} 项",
                original.size(), list.size());
    }

    /** 造一个"文本型"投票项：显示名走与宿主同名规则的语言键。 */
    private static io.wifi.starrailexpress.content.vote.VoteOption newOurModeOption(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        Component name = Component.translatable("gui.sre.vote_flow.mode_name." + path);
        return new io.wifi.starrailexpress.content.vote.VoteOption() {
            @Override
            public Component display() {
                return name;
            }

            @Override
            public Component description() {
                return Component.empty();
            }

            @Override
            public ResourceLocation typeId() {
                return ResourceLocation.fromNamespaceAndPath("mozzarella", "vote_mode");
            }

            @Override
            public boolean isPlayer() {
                return false;
            }

            @Override
            public boolean isItem() {
                return false;
            }

            @Override
            public String resultId() {
                return id;
            }
        };
    }
}
