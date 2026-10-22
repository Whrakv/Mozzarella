package com.mozzarella.client.mixin;

import com.mozzarella.role.LooseHasteWindowClientState;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 187：亡命凑so 射击后【隐匿行踪·急行】窗口内，技能栏把名字从
 * 【隐匿行踪】换显为【隐匿行踪·急行】。
 *
 * <p>照 {@code SkillUnusableNameMixin} / {@code HaiqingSkillNameMixin} 的老路子：
 * 宿主技能栏逐帧取 {@code nameKey()} 翻译，RETURN 上换键立即生效。判定：</p>
 * <ul>
 *   <li>原键是 {@code skill.mozzarella.bad_soyokokoda.vanish}（两种凑so 共用同一技能）；</li>
 *   <li>本地玩家此刻是<b>亡命凑so</b>（普通凑so 不换）；</li>
 *   <li>本地客户端账本显示他正处急行窗口（{@code LooseHasteWindowClientState}，
 *       服务端每枪单发 {@code LooseHasteWindowPayload}）。</li>
 * </ul>
 *
 * <p>只影响本地玩家自己技能栏的显示；他人 / 服务端 announce 文本不受影响。</p>
 */
@Mixin(value = RoleSkill.Definition.class, remap = false)
public class LooseHasteWindowNameMixin {

    @Inject(method = "nameKey", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$looseHasteNameKey(CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        if (!"skill.mozzarella.bad_soyokokoda.vanish".equals(original)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return;
        }
        SRERole role = SREClient.gameComponent.getRole(client.player);
        if (role == null || !com.mozzarella.role.LooseSoyokokodaRole.isLooseSoyokokoda(role)) {
            return;
        }
        long gameTime = client.level == null ? 0L : client.level.getGameTime();
        if (!LooseHasteWindowClientState.isInWindow(client.player.getUUID(), gameTime)) {
            return;
        }
        cir.setReturnValue("skill.mozzarella.loose_soyokokoda.vanish_sprint");
    }
}
