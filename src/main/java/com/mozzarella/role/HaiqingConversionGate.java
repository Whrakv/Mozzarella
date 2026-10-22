package com.mozzarella.role;

/**
 * Bug 修复 75：命运少女转化门闩。
 *
 * <p>{@code HaiqingConversionImmuneMixin} 按设计拦住一切"目标职业 = 命运少女"的
 * {@code RoleUtils.changeRole}——那是防<b>随机/机制性转化</b>（秃鹫吃满尸体、赌徒等）
 * 把命运少女变出来，她只能开局分配。但宿主的 {@code /changeRole} 命令也是走同一条
 * {@code changeRole} 的<b>显式管理员指令</b>，也被那道闸一并拦下、改判成普通杀手
 * （Bug 75）。这里提供一个<b>命令窗口期标志</b>：{@code ChangeRoleCommandMixin} 在
 * 命令执行前打开、执行后关上，闸门见标志放行。非命令路径（随机/机制转化）恒为 false，
 * 原拦截照旧。</p>
 *
 * <p>放普通类而不是 mixin 包里：mixin 包内类不能被普通类引用（见 JudasShadowClientState
 * 的说明，那次踩过一次运行时 IllegalClassLoadError）。</p>
 */
public final class HaiqingConversionGate {

    /** 命令执行窗口期内为 true：/changeRole 是管理员显式指令，命运少女闸门放行。 */
    private static boolean allowConvertToHaiqing;

    private HaiqingConversionGate() {
    }

    public static void setAllowConvertToHaiqing(boolean allow) {
        allowConvertToHaiqing = allow;
    }

    public static boolean isAllowConvertToHaiqing() {
        return allowConvertToHaiqing;
    }
}
