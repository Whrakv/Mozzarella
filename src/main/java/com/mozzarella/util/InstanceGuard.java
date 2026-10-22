package com.mozzarella.util;

import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import com.mozzarella.MozzarellaMod;

import net.fabricmc.loader.api.FabricLoader;

/**
 * 同一个游戏目录里"是否已经有另一个实例在跑"的检查（用户 2026/10/1 的崩溃引出）。
 *
 * <h3>为什么值得检查</h3>
 * <p>2026/10/1 08:57 那次客户端崩溃（{@code customskinloader.CustomSkinLoader.<clinit>} 读
 * {@code customskinloader/utils/MinecraftUtil} 时 {@code EOFException}）的成因是：
 * 用户 08:57:13 启动了一次、08:57:52 <b>又启动了一次</b>，两个实例共用同一个版本目录；
 * 第二个实例在 08:57:54 重写了 <b>共享的</b>
 * {@code CustomSkinLoader\Core\CustomSkinLoader-Common.jar}（该文件的时间戳正好是 08:57:54），
 * 第一个实例 08:57:55 正要从这个文件里读类 → 读到写了一半的文件 → 崩溃。
 * 这类"两个实例互相覆盖共享缓存"的问题从崩溃栈上看完全是别人的锅（栈里一个本模组帧都没有），
 * 排查起来很费时间，所以这里在开局时先握一把锁、握不到就在日志里说清楚。</p>
 *
 * <h3>代价</h3>
 * <p>每个 JVM 只查一次，只是往 {@code config/mozzarella_instance.lock} 拿一个 OS 文件锁；
 * 进程退出（包括崩溃）时锁由系统释放，所以正常的一次性启动不会有任何告警。</p>
 */
public final class InstanceGuard {

    private static boolean checked;

    /** 同一个 JVM 里第一次调用时执行检查（由 mod 初始化时调用一次即可）。 */
    public static void checkOnce() {
        if (checked) {
            return;
        }
        checked = true;
        Path path = FabricLoader.getInstance().getConfigDir().resolve("mozzarella_instance.lock");
        try {
            Files.createDirectories(path.getParent());
            FileChannel channel = FileChannel.open(path,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock lock;
            try {
                lock = channel.tryLock();
            } catch (OverlappingFileLockException sameJvm) {
                return; // 同一个 JVM 里已经锁过了（客户端 + 集成服务端），正常
            }
            if (lock == null) {
                MozzarellaMod.LOGGER.warn(
                        "检测到同一游戏目录下已经有另一个实例在运行（共用同一个 config 目录）。"
                                + "同时跑两个实例会互相覆盖共享缓存（例如 CustomSkinLoader 的 Core jar），"
                                + "可能造成莫名其妙的崩溃——建议关掉多余的窗口，只留一个。");
                return;
            }
            // 故意不释放：锁随进程结束由系统回收，留着才挡得住后来的实例
        } catch (Exception e) {
            // 拿不到锁文件不算错（只读目录、磁盘异常……）：静默降级，绝不因为一个提示性检查影响开局
            MozzarellaMod.LOGGER.debug("Instance guard: lock check skipped", e);
        }
    }
}
