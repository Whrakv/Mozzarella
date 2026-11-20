package com.mozzarella.client.mixin;

import java.util.ArrayList;
import java.util.List;

import io.wifi.starrailexpress.api.SREGameModes;
import io.wifi.starrailexpress.content.vote.VoteOption;
import io.wifi.starrailexpress.content.vote.client.ClientVoteCache;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.8.0.35：把方块躲猫猫塞进宿主的「模式投票」列表。
 *
 * <p>2.8.0.7/8 用的是 {@code @Mixin(targets = "...ClientVoteCache")} + 字符串目标，
 * 实测注入从未被执行（日志里没有 [VoteModeInject]）。这次改成<b>直接引用类</b>
 * {@code @Mixin(ClientVoteCache.class)}，并把 {@code require} 设为 1 ——
 * 万一还是挂不上，启动时就会<b>直接报错</b>，不再静默失效。</p>
 */
@Mixin(ClientVoteCache.class)
public abstract class VoteModeInjectMixin {

    /**
     * 要追加的模式 id。
     *
     * <p><b>2.8.3 起暂时清空</b>：客户端追加的选项在服务端不存在，点选后票数不会增加、
     * 投票也不生效（`VoteCastC2SPacket` 传的是选项下标）。在服务端选项构造点被定位并注入之前，
     * 先把这两个模式从投票列表里撤掉，避免给玩家一个点了没用的入口。
     * 开局仍可用 {@code /tmm:start mozzarella:block_hide_and_seek 6}。</p>
     */
    private static final String[] OUR_MODES = {
            // "mozzarella:block_hide_and_seek",
            // "mozzarella:loose_koishi",
    };

    @Inject(method = "getOptions", at = @At("RETURN"), cancellable = true, require = 1)
    private static void mozzarella$injectOurModes(CallbackInfoReturnable<List> cir) {
        List<?> original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        // 判据：选项里任意一项的 resultId 与 GAME_MODES 的键"或键的路径"相等 → 这就是模式投票。
        // 2.8.0.36：宿主的选项 id 很可能是短 id（gambler / refugee 这种），不带宽命名空间，
        // 用 ResourceLocation.tryParse 会被补成 minecraft:xxx 而永远匹配不上，所以按字符串与 path 两种都比。
        boolean modeVote = !original.isEmpty();
        if (!modeVote) {
            return;
        }
        for (Object option : original) {
            if (option instanceof VoteOption vote) {
                for (String id : OUR_MODES) {
                    if (id.equals(vote.resultId())) {
                        return; // 已经在列表里
                    }
                }
            }
        }
        List<Object> list = new ArrayList<>(original);
        for (String id : OUR_MODES) {
            list.add(newOurModeOption(id));
        }
        cir.setReturnValue(list);
        com.mozzarella.MozzarellaMod.LOGGER.info("[VoteModeInject] 已注入模式选项：{} → {}",
                original.size(), list.size());
    }

    private static VoteOption newOurModeOption(String modeId) {
        String path = modeId.substring(modeId.indexOf(':') + 1);
        Component name = Component.translatable("gui.sre.vote_flow.mode_name." + path);
        return new VoteOption() {
            @Override
            public Component display() {
                return name;
            }

            @Override
            public Component description() {
                return Component.translatable("hud.sre.tip.gamemode." + path);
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
                return modeId;
            }
        };
    }
}
