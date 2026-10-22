package com.mozzarella.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;

/**
 * 雾影眼里的其他玩家——<b>脸全对不上号</b>。
 *
 * <p>不是把皮肤糊成噪点，而是把全场的皮肤<b>整个换位</b>：A 顶着 B 的皮肤、B 顶着 C 的，
 * 谁也不是自己。观感上就是理智见底时的那种"认不出人"，人还是人，只是对不上。</p>
 *
 * <p>只作用于<b>雾影自己那一块屏幕</b>：判定跑在本地客户端上，看的是"本地玩家是不是隐匿中的雾影"，
 * 别人看到的还是正常皮肤。<b>显形期间不打乱</b>——那几秒他现出身形，也就看清了。</p>
 *
 * <p>换位表是**一次成局**的：隐回去的那一刻洗一次牌，整段隐匿期间保持不变（省得一帧一个样），
 * 每次显形结束回到隐匿态会重新洗。场上人数变了也会重洗。</p>
 *
 * <p><b>重入保护</b>：这里要拿别人的皮肤，只能调 {@code otherPlayer.getSkin()}，
 * 而宿主的 {@code AbstractClientPlayerSkinMixin} 正是在 {@code getSkin} 的返回值上跑这个事件——
 * 不设防的话 A 问 B、B 又问 C，换位表里只要有环就是无限递归。所以取皮肤期间挂一个
 * {@code resolving} 标志，内层直接返回 null（= 交回原皮肤），拿到的就是<b>对方的原皮肤</b>。</p>
 */
public final class FogShadowScrambledSkins {

    /** 谁的脸该按谁来画：目标 UUID → 借来的那个人的 UUID。 */
    private static final Map<UUID, UUID> mapping = new HashMap<>();

    /** 上次洗牌时的在场名单，用来判断要不要重洗。 */
    private static List<UUID> roster = List.of();

    /** 取别人皮肤期间置位，挡住递归。 */
    private static boolean resolving = false;

    private FogShadowScrambledSkins() {
    }

    // ==================== 查询 ====================

    /**
     * 本地玩家（隐匿中的雾影）看 {@code target} 时该画谁的皮肤；不该换则返回 null。
     */
    public static PlayerSkin skinFor(AbstractClientPlayer target) {
        if (resolving || target == null || !MozzarellaConfig.get().fogShadowScrambleSkins) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null || mc.level == null) {
            return null;
        }
        // isHidden 同时管住两件事：不是雾影 → false；正在显形 → 也是 false。
        if (!FogShadowClientState.isHidden(self.getUUID())) {
            return null;
        }
        UUID owner = mapping.get(target.getUUID());
        if (owner == null || owner.equals(target.getUUID())) {
            return null;
        }
        if (!(mc.level.getPlayerByUUID(owner) instanceof AbstractClientPlayer source)) {
            return null;
        }
        resolving = true;
        try {
            return source.getSkin();
        } finally {
            resolving = false;
        }
    }

    // ==================== 每客户端 tick ====================

    /** 维护换位表：隐匿态才有，显形 / 不是雾影就撤掉（撤掉 = 下次隐回去重新洗牌）。 */
    public static void clientTick(Minecraft mc) {
        if (mc.level == null || mc.player == null
                || !MozzarellaConfig.get().fogShadowScrambleSkins
                || !FogShadowClientState.isHidden(mc.player.getUUID())) {
            if (!mapping.isEmpty()) {
                clear();
            }
            return;
        }
        // 表还空着就立刻建一张，之后每秒对一次名单即可。
        if (!mapping.isEmpty() && mc.player.tickCount % 20 != 0) {
            return;
        }
        List<UUID> current = new ArrayList<>();
        for (Player other : mc.level.players()) {
            if (!other.getUUID().equals(mc.player.getUUID())) {
                current.add(other.getUUID());
            }
        }
        current.sort(UUID::compareTo);
        if (current.equals(roster)) {
            return;
        }
        roster = current;
        shuffle(current);
    }

    /**
     * 洗一张<b>没有不动点</b>的换位表（谁都不会拿到自己的皮肤）。
     *
     * <p>先随机洗，再拿一遍"谁抽到了自己就跟后一位换"。这一遍就够：抽到自己说明
     * {@code shuffled[i] == roster[i]}，换过去之后位置 {@code i+1} 拿到的是 {@code roster[i]}，
     * 而 UUID 两两不同，所以不可能变成新的不动点；末位绕回 0 同理。</p>
     */
    private static void shuffle(List<UUID> players) {
        mapping.clear();
        int n = players.size();
        if (n < 2) {
            return; // 场上只剩一个别人，换无可换
        }
        List<UUID> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, new Random());
        for (int i = 0; i < n; i++) {
            if (shuffled.get(i).equals(players.get(i))) {
                Collections.swap(shuffled, i, (i + 1) % n);
            }
        }
        for (int i = 0; i < n; i++) {
            mapping.put(players.get(i), shuffled.get(i));
        }
    }

    private static void clear() {
        mapping.clear();
        roster = List.of();
    }

    /** 退出世界时收摊。 */
    public static void reset() {
        clear();
        resolving = false;
    }
}
