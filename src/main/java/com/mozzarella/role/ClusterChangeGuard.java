package com.mozzarella.role;

import io.wifi.starrailexpress.api.SRERole;

/**
 * 集群的「身份变换免疫」判定：不让任何职业把玩家<b>无端变成</b>集群。
 *
 * <h3>为什么需要</h3>
 * <p>宿主的换职业统一入口是 {@code RoleUtils#changeRole(...)} → {@code SREGameWorldComponent#addRole}
 * → {@code SRERoleWorldComponent#addRole(UUID, SRERole, boolean)}；失忆患者（选一个职业接手）、
 * 赌徒（摇一个职业塞给你）、中立领袖给追随者换杀手职业、亡灵法师复活选职业等，全都走这条路。
 * 集群是个"整队共享生命 + 开局一次性登记队伍"（{@link ClusterTeam}）的团队职业，
 * 一旦凭空多出一个不在队伍里的集群，就会出现"没共享生命、不参与团灭"的错乱身份。</p>
 *
 * <h3>拦的是"凭空产出"，不是"互换搬运"</h3>
 * <p>判定只看目标职业是不是集群、以及玩家当前有没有真职业，所以：</p>
 * <ul>
 *   <li>开局首次分配、轮抽发真职业（当前是占位 {@code wifi:custom_pending}）→ <b>放行</b>；</li>
 *   <li>已经是集群的玩家被重复写入集群 → 放行（无变化）；</li>
 *   <li>有真职业的玩家被改成集群 → <b>拦掉</b>（无论来自哪个职业/命令）——
 *       这一条挡的是"无端多一个集群"；</li>
 *   <li><b>互换</b>（{@link SaekiMiriaSwap} 米莉亚、{@link HaiqingSwap} 命运少女）→ 放行：
 *       互换只是让集群这份身份在两名玩家之间搬家、集群总数不变，队伍状态由
 *       {@link ClusterTeam} 的角色表驱动自动跟上。调用方用
 *       {@link #beginSwap()} / {@link #endSwap()} 把这两次写入括起来即可。</li>
 * </ul>
 */
public final class ClusterChangeGuard {

    /** 轮抽/特殊模式的占位职业 id 路径（{@code SpecialGameModeRoles.CUSTOM_PENDING}）。 */
    private static final String PLACEHOLDER_PATH = "custom_pending";

    /** 互换作用域计数：>0 时放行"把某人改成集群"（因为同时有另一人交出集群）。 */
    private static int swapScope = 0;

    private ClusterChangeGuard() {
    }

    /** 这个职业是不是集群。 */
    public static boolean isCluster(SRERole role) {
        return role != null && ClusterRole.ID.equals(role.identifier());
    }

    /**
     * 进入互换作用域：括住"把集群从 A 搬到 B"的那两次 {@code addRole}。
     * 只在服务端主线程上用（我们的两个互换技能都在主线程同步执行）。
     */
    public static void beginSwap() {
        swapScope++;
    }

    /** 退出互换作用域。 */
    public static void endSwap() {
        if (swapScope > 0) {
            swapScope--;
        }
    }

    /**
     * 这次"把角色设成 {@code target}"是否属于"被别的职业凭空变换成集群"。
     *
     * @param current 玩家当前职业（可为 {@code null}）
     * @param target  即将写入的职业
     * @return {@code true} = 应当拦下这次写入
     */
    public static boolean blocksChange(SRERole current, SRERole target) {
        if (!isCluster(target)) {
            return false;
        }
        if (swapScope > 0) {
            return false; // 互换：身份只是换人，集群总数不变
        }
        if (current == null) {
            return false; // 开局首次分配
        }
        if (isCluster(current)) {
            return false; // 本来就是集群，重复写入没有变化
        }
        if (isPlaceholder(current)) {
            return false; // 轮抽占位阶段发真职业
        }
        return true; // 有真职业 → 改成集群 = 凭空多一个集群，拦掉
    }

    /**
     * 占位职业判定：刻意<b>只比 id 路径</b>，不去引用
     * {@code SpecialGameModeRoles.CUSTOM_PENDING}——那个类的静态初始化会注册职业，
     * 在服务端启动早期被我们触发容易和宿主的注册顺序打架。
     */
    private static boolean isPlaceholder(SRERole role) {
        return role != null && PLACEHOLDER_PATH.equals(role.identifier().getPath());
    }
}
