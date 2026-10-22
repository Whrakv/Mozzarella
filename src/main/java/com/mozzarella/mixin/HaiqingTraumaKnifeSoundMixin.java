package com.mozzarella.mixin;

import com.mozzarella.role.HaiqingKnifeLock;
import com.mozzarella.role.HaiqingRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 命运少女创伤模式的刀声<b>全服静音</b>（1.13.0.7，蓝刀=创伤模式）。
 *
 * <p>模式语义（与客户端染色一致）：场上存在击杀能力队友 → <b>创伤模式（蓝刀）</b>——
 * 命中不击杀、只施加【命运创伤】，出刀（举起 prepare / 命中 stab）<b>静音，全服无人可闻
 * （含她自己）</b>；队友清零 → <b>击杀模式（红刀）</b>——正常击杀，刀声所有人可闻（含她自己）。</p>
 *
 * <p>实现：宿主 {@code KnifeItem#use} 以<b>刀主本人实体</b>为源播放 prepare
 * （{@code user.playSound}），这里在广播源头（{@code Entity#playSound}）判定"出声者是创伤
 * 模式中的命运少女"时整条掐掉服务端广播——周围无人可闻。她自己客户端上的本地预测音
 * （物品 use 的客户端本地播放不经服务端）由客户端 {@code HaiqingKnifeSoundMixin} 静音，
 * 双端合起来达成"她无声、附近任何人也听不到"。其它杀手的刀声照常（出声者不是她）。
 * 创伤模式命中不击杀（{@code onUseKnifeHit} 返回 false 让 {@code KnifeStabPayload$Receiver}
 * 提前 return），宿主不会播 stab——拦 prepare 即达成全静音。</p>
 *
 * <p><b>目标必须写 Entity</b>：{@code playSound(SoundEvent,float,float)} 声明在
 * {@code Entity} 上，LivingEntity 只是继承——注到 LivingEntity 会报
 * "could not find any targets"（启动即崩）。</p>
 */
@Mixin(net.minecraft.world.entity.Entity.class)
public class HaiqingTraumaKnifeSoundMixin {

    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$muteTraumaMaidenKnifeSound(SoundEvent sound, float volume, float pitch,
            CallbackInfo ci) {
        if (mozzarella$shouldMute((net.minecraft.world.entity.Entity) (Object) this, sound)) {
            // 诊断日志降到 debug：原为 1.13.0.7 定位用，命中分支罕见但不必默认落盘。
            com.mozzarella.MozzarellaMod.LOGGER.debug(
                    "[HaiqingKnifeDBG] 服务端拦截 prepare/stab 广播: 出声者={}, 音效={}, 音量={}",
                    ((net.minecraft.world.entity.Entity) (Object) this).getScoreboardName(), sound,
                    volume);
            ci.cancel();
        }
    }

    /**
     * 是否要掐：出声者必须是命运少女本人，且当前是创伤模式（存在击杀能力队友）。
     * 只掐她自己的刀声（举起/命中），别的声音照常。
     *
     * <p>注意：宿主播放刀声的实体方法只有
     * {@code playSound(SoundEvent,float,float)}（prepare 由 {@code KnifeItem#use} 里的
     * {@code user.playSound} 播、stab 由 {@code KnifeStabPayload$Receiver} 里的
     * {@code target.playSound} 播，4.3.6 与 4.4.0 反编译一致）——Entity 上没有带
     * {@code SoundSource} 的 playSound 重载，只注这一个入口即可。</p>
     */
    private static boolean mozzarella$shouldMute(net.minecraft.world.entity.Entity entity,
            SoundEvent sound) {
        // 1.13.2.24：**音效引用比较必须排在最前**。本注入点是 Entity#playSound(CallbackInfo)
        // 的 HEAD——服务端每个 ServerPlayer 每一次出声（脚步、受击、吃东西、丢物品…）都会走，
        // 而真正要拦的只有 prepare/stab 两种。旧顺序把"查组件 + 查职业 + 全场数击杀能力队友"
        // 摆在最前，于是每次玩家出声都要付一次 O(n) 玩家扫描。
        if (sound != TMMSounds.ITEM_KNIFE_PREPARE && sound != TMMSounds.ITEM_KNIFE_STAB) {
            return false;
        }
        if (!(entity instanceof ServerPlayer wielder)) {
            return false;
        }
        SRERole role = SREGameWorldComponent.KEY.get(wielder.level()).getRole(wielder);
        return role != null && HaiqingRole.ID.equals(role.identifier())
                && HaiqingKnifeLock.isTraumaMode(wielder);
    }
}
