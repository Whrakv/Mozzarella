package com.mozzarella.mixin;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.role.HaiqingKnifeLock;
import com.mozzarella.role.HaiqingRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 命运少女创伤模式刀声全服静音 —— <b>Level 层广播兜底</b>（1.13.0.9）。
 *
 * <p><b>为什么需要这一层：</b>宿主 {@code Player} 覆写了
 * {@code playSound(SoundEvent,float,float)}（{@code KnifeItem#use} 里
 * {@code user.playSound(prepare)} 与 {@code KnifeStabPayload$Receiver} 里
 * {@code target.playSound(stab)} 的接收者都是 {@code Player}，字节码解析到
 * {@code class_1657.method_5783}，即声明在 Player 上），覆写内部<b>不经过
 * {@code Entity#playSound}</b>，而是直接调 {@code Level#playSound(this, x,y,z,
 * sound, source, vol, pitch)} 向世界广播（服务端 {@code ServerLevel} 据此向附近
 * 玩家发包）。因此只注 {@code Entity#playSound}（{@link HaiqingTraumaKnifeSoundMixin}）
 * 拦不到这条广播——创伤模式命运少女举起刀时<b>其他玩家仍能听见</b>（本 bug）。</p>
 *
 * <p>这里在 {@code Level#playSound} 的实体方法上拦：出声者（sender）是<b>创伤模式中的
 * 命运少女本人</b>且音效是 prepare/stab 时整条掐掉，广播不再发出——全服无人可闻。
 * 击杀模式（红刀，无击杀能力队友）sender 判定不通过，声音照常。其它杀手的刀声
 * （sender 不是她）不受影响。客户端本地预测音仍由客户端
 * {@code com.mozzarella.client.mixin.HaiqingKnifeSoundMixin} 静音。</p>
 *
 * <p>方法目标：{@code Level#playSound(@Nullable Player, double, double, double,
 * SoundEvent, SoundSource, float, float)} —— Level 上的实体方法（无 seed 的 7 参版），
 * {@code Player} 覆写内部调用的正是它；ServerLevel/ClientLevel 均继承该实体方法，
 * 注入点同时覆盖两端，但 sender 判定限定 {@code ServerPlayer}，客户端本地播放
 * （sender = LocalPlayer）不受影响。</p>
 */
@Mixin(Level.class)
public class HaiqingLevelKnifeSoundMixin {

    @Inject(method = "playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$muteTraumaMaidenLevelBroadcast(Player sender, double x, double y, double z,
            SoundEvent sound, SoundSource source, float volume, float pitch, CallbackInfo ci) {
        if (!mozzarella$shouldMute(sender, sound)) {
            return;
        }
        // 诊断日志降到 debug（原 1.13.0.9 定位用）
        MozzarellaMod.LOGGER.debug(
                "[HaiqingKnifeDBG] 服务端拦截Level广播 prepare/stab: 出声者={}, 音效={}, 音量={}, 位置=({}, {}, {})",
                sender.getScoreboardName(), sound, volume, (float) x, (float) y, (float) z);
        ci.cancel();
    }

    /**
     * 出声者必须是创伤模式中的命运少女本人，音效必须是她的刀声（举起/命中）。
     */
    private static boolean mozzarella$shouldMute(Player sender, SoundEvent sound) {
        // 1.13.2.24：音效引用比较前置。Level#playSound(Player,...) 是每次世界音效广播的入口
        // （实体、方块、环境音都算），把玩家扫描排在它前面等于给每一次音效都加一次 O(n) 开销。
        if (sound != TMMSounds.ITEM_KNIFE_PREPARE && sound != TMMSounds.ITEM_KNIFE_STAB) {
            return false;
        }
        if (!(sender instanceof ServerPlayer wielder)) {
            return false;
        }
        SRERole role = SREGameWorldComponent.KEY.get(wielder.level()).getRole(wielder);
        return role != null && HaiqingRole.ID.equals(role.identifier())
                && HaiqingKnifeLock.isTraumaMode(wielder);
    }
}
