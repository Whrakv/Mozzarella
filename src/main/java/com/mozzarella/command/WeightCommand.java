package com.mozzarella.command;

import java.util.List;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mozzarella.role.NewRoleBoost;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /mzrl:weight <子命令>}——查看职业<b>当前权重</b>（用户 2026/9/30 新增需求；第 232 项改命令树）。
 *
 * <p>宿主自己的 {@code /setRoleWeight <职业> <权重>} 只能<b>写</b>（而且要求 OP）：
 * 用户想核对"限时权重提升到底把谁提到多少了"，原本只能自己去翻
 * {@code config/harpymodloader.json}。这条命令把那张表读出来给他看，所以<b>不需要权限</b>。</p>
 *
 * <ul>
 *   <li>{@code all}：列出所有职业的当前权重（表里没有 = 1.0）；</li>
 *   <li>{@code boost}：列出代码里登记的全部"新职业限时提升"窗口（含未生效/已过期）；</li>
 *   <li>{@code changed}：只列<b>权重不等于 1.0</b> 的条目（原"不给参数"的行为，最常用）；</li>
 *   <li>{@code role <职业>}：报这一条现在是多少、是否在限时提升窗口内。</li>
 * </ul>
 *
 * <p>命令根自身不带执行体，所以只打 {@code /mzrl:weight} 会显示"命令不完整"（第 232 项的树口径）。</p>
 */
public final class WeightCommand {

    private WeightCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        // 第 232 项（用户 10/1 的新命令树）：
        //   根命令本身"解析为命令不完整"（不再直接列东西）；
        //   changed = 原"不给参数"的行为（只列权重不为 1.0 的职业，最常用）；
        //   role <职业> = 指定查看某职业（原先是根上直接挂一个 role 参数）。
        // 用户没想好英文名，这两条由我定：changed（改过的）与 role（指定职业）。
        dispatcher.register(Commands.literal(name)
                // 第 235 项（用户 10/1）：权限与其它管理命令统一为 OP 2 级。
                // （原先这条是"无权限"，但 /mzrl:vote weight 因为根节点是 OP2 而需要权限，两处不一致。）
                // 注：用户随后撤回了"单机房主也放行"的设想——列车服务器本来就得开作弊启动，所以不额外放行。
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("all").executes(WeightCommand::listEveryRole))
                .then(Commands.literal("boost").executes(WeightCommand::listBoost))
                .then(Commands.literal("changed").executes(WeightCommand::listChanged))
                .then(Commands.literal("role")
                        .then(Commands.argument("role",
                                        org.agmas.harpymodloader.commands.argument.RoleArgumentType.skipVanilla())
                                .executes(WeightCommand::showOne))));
    }

    /** 不给参数：只列"当前权重不为 1"的职业（旧行为，最常用）。 */
    private static int listChanged(CommandContext<CommandSourceStack> ctx) {
        List<Map.Entry<String, Float>> entries = NewRoleBoost.nonDefaultWeights();
        if (entries.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("commands.mozzarella.weight.none"), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.weight.header", entries.size()), false);
        for (Map.Entry<String, Float> e : entries) {
            String id = e.getKey();
            float value = e.getValue() == null ? 1.0f : e.getValue();
            boolean boosted = Math.abs(value - NewRoleBoost.BOOST) < 1.0e-4f;
            Component name = roleName(id);
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    boosted ? "commands.mozzarella.weight.line_boosted" : "commands.mozzarella.weight.line",
                    name, value), false);
        }
        return 1;
    }

    /** {@code /mzrl:weight all}：所有职业的当前权重（表里没有的按 1.0 算）。 */
    private static int listEveryRole(CommandContext<CommandSourceStack> ctx) {
        List<io.wifi.starrailexpress.api.SRERole> roles =
                new java.util.ArrayList<>(io.wifi.starrailexpress.api.TMMRoles.ROLES.values());
        roles.sort(java.util.Comparator.comparing(r -> r.identifier().toString()));
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.weight.all_header", roles.size()), false);
        for (io.wifi.starrailexpress.api.SRERole role : roles) {
            String id = role.identifier().toString();
            float value = NewRoleBoost.currentWeight(id);
            boolean changed = Math.abs(value - 1.0f) > 1.0e-4f;
            Component name = roleName(role);
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    changed ? "commands.mozzarella.weight.line" : "commands.mozzarella.weight.all_line",
                    name, value), false);
        }
        return 1;
    }

    /** {@code /mzrl:weight boost}：当前版本"概率提升"的职业与窗口生效时间。 */
    private static int listBoost(CommandContext<CommandSourceStack> ctx) {
        // 第 195 项（用户 10/1）：列**代码里写着的全部**提升窗口（含还没到 / 已经过期的），
        // 不再只列"今天正好在窗口里"的那几个；生效时间范围照旧跟在每一行后面。
        List<NewRoleBoost.BoostWindow> windows = NewRoleBoost.allWindows();
        if (windows.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("commands.mozzarella.weight.boost_none"), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.weight.boost_header", windows.size()), false);
        for (NewRoleBoost.BoostWindow w : windows) {
            Component name = roleName(w.roleId());
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.mozzarella.weight.boost_line", name,
                    NewRoleBoost.currentWeight(w.roleId()),
                    w.start().toString(), w.end().toString()), false);
        }
        return 1;
    }

    private static int showOne(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        SRERole role = org.agmas.harpymodloader.commands.argument.RoleArgumentType.getRole(ctx, "role");
        String id = role.identifier().toString();
        float value = NewRoleBoost.currentWeight(id);
        boolean inWindow = NewRoleBoost.isBoosted(role);
        Component name = roleName(role);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.mozzarella.weight.one", name, value,
                Component.translatable(inWindow
                        ? "commands.mozzarella.weight.window_on"
                        : "commands.mozzarella.weight.window_off")), false);
        return 1;
    }

    /**
     * 第 215 项（用户 10/1）：命令里不再显示职业 id，而是<b>按客户端语言</b>解析的职业名。
     *
     * <p>宿主的职业名本身就是 {@code Component.translatable("announcement.star.role.<path>")}，
     * 而命令的反馈文本是在<b>客户端</b>渲染的——把它当参数塞进去，客户端就会用自己的语言解析，
     * 中文玩家看中文、英文玩家看英文，我们这边不需要额外判断语言。</p>
     */
    private static Component roleName(SRERole role) {
        if (role == null) {
            return Component.literal("?");
        }
        Component name = role.getDisplayName();
        String key = com.mozzarella.util.DisplayText.keyOf(name);
        return key == null || key.isEmpty() ? name : Component.translatable(key);
    }

    /** 按 id 找职业再取名；找不到（表里有脏数据）就退回 id 本身。 */
    private static Component roleName(String roleId) {
        net.minecraft.resources.ResourceLocation key =
                net.minecraft.resources.ResourceLocation.tryParse(roleId);
        SRERole role = key == null ? null : io.wifi.starrailexpress.api.TMMRoles.getRole(key);
        return role == null ? Component.literal(roleId) : roleName(role);
    }
}
