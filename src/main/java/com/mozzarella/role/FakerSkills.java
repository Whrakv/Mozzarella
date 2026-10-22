package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;

/**
 * 伪造家的两个技能定义。
 *
 * <ul>
 *   <li><b>【伪造】</b>（技能键）：两段式。第一段埋标记，第二段在标记处放出假玩家，
 *       顶谁的脸是<b>事先在背包界面里挑好</b>的（{@code FakerRoleScreenExtension}），没挑就随机。
 *       冷却靠 {@link RoleSkill.Handler} 的返回值分流——第一段返回 {@code false} 不进 CD，
 *       第二段返回 {@code true} 才开始走，正好还原投稿备注"技能释放第二段后才开始进入 CD"。
 *       <b>1.11.8.0 以前</b>第二段是弹一个选脸窗口，为此两段都得返回 {@code false}、
 *       再在回包里手写一份冷却；改成事先选之后那一整段都删了。</li>
 *   <li><b>【切换伪装】</b>（Shift+技能键，{@code .shifted(true)}）：循环下一具假人的手持物。
 *       写法与夏目安安【洗脑】的切换器同源（{@link NatsumeBrainwash} 也是拿一个 shifted
 *       定义做循环），区别是这里只改一个记在 {@link FakerDummyManager} 里的枚举，不动技能槽。</li>
 * </ul>
 */
public final class FakerSkills {

    public static final ResourceLocation FORGE_ID = id("faker_forge");
    public static final ResourceLocation CYCLE_ID = id("faker_cycle");

    private FakerSkills() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, path);
    }

    public static void register(SRERole role) {
        int cd = MozzarellaConfig.get().fakerSkillCooldownSeconds;
        RoleSkill.register(role,
                RoleSkill.skill(FORGE_ID, "skill.mozzarella.faker.forge",
                        ctx -> FakerDummyManager.requestSpawn(ctx.player()))
                        .cooldownSeconds(cd)
                        .customAnnounce(SkillCooldowns.live(c -> c.fakerSkillCooldownSeconds))
                        .showOnHud(true)
                        .build(),
                RoleSkill.skill(CYCLE_ID, "skill.mozzarella.faker.cycle",
                        ctx -> FakerDummyManager.cycleHeld(ctx.player()))
                        .shifted(true)
                        .noAnnouncement()
                        .build());
    }
}
