package com.mozzarella.game;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.disguise.EntityDisguise;
import io.wifi.starrailexpress.disguise.EntityDisguiseState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 方块躲猫猫：变身提示（2.8.0.9）。
 *
 * <p>自然精灵变身后<b>看不到自己变成了什么</b>（宿主没有这条提示，代码层面已核实），
 * 所以这里每 tick 看一眼变身状态，<b>一变身就发一条中文方块名</b>：
 * 名字取自 {@code Block#getName()}（走 lang，天然是「橡木木板」而不是 {@code minecraft:oak_planks}）。</p>
 *
 * <p>方块来源：宿主把"变成的方块"塞在 {@code EntityDisguiseState#nbt()} 里（展示实体 / 微缩方块），
 * 所以按 NBT 里出现的 {@code id} 反查方块；拿不到方块就退回显示实体类型名，再不行就不发提示。</p>
 */
public final class NatureSpiritDisguiseHint {

    /** 玩家 → 上一次看到的变身签名（避免每 tick 重复发）。 */
    private static final Map<UUID, String> LAST = new HashMap<>();

    private NatureSpiritDisguiseHint() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(NatureSpiritDisguiseHint::tick);
    }

    public static void reset() {
        LAST.clear();
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (!BlockHideAndSeekMode.isActive(game) || !isHider(game, player)) {
                LAST.remove(player.getUUID());
                continue;
            }
            EntityDisguiseState state = EntityDisguise.get(player.getUUID());
            if (state == null || state.isNone()) {
                LAST.remove(player.getUUID());
                continue;
            }
            String signature = signatureOf(state);
            if (signature.equals(LAST.get(player.getUUID()))) {
                continue;
            }
            LAST.put(player.getUUID(), signature);
            Component label = labelOf(state);
            if (label != null) {
                player.displayClientMessage(Component
                        .translatable("message.mozzarella.block_hide_seek.disguised_as", label)
                        .withStyle(ChatFormatting.AQUA), false);
            }
        }
    }

    private static boolean isHider(SREGameWorldComponent game, ServerPlayer player) {
        var role = game.getRole(player);
        return role != null && ModRoles.NATURE_SPIRIT_ID.equals(role.identifier());
    }

    private static String signatureOf(EntityDisguiseState state) {
        String type = state.type() == null ? "?" : BuiltInRegistries.ENTITY_TYPE.getKey(state.type()).toString();
        return type + "#" + (state.nbt() == null ? "-" : state.nbt().hashCode());
    }

    /** 从变身状态里解析出"变成了什么"的可读名字。 */
    private static Component labelOf(EntityDisguiseState state) {
        // 1) 自然精灵走的是 EntityDisguise.disguiseKeepEyeHeight(..., NBT)，方块存在 "BlockState" 键里
        var nbt = state.nbt();
        if (nbt != null && nbt.contains("BlockState")) {
            try {
                var blockState = net.minecraft.nbt.NbtUtils.readBlockState(
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), nbt.getCompound("BlockState"));
                if (blockState != null && !blockState.isAir()) {
                    return blockState.getBlock().getName();
                }
            } catch (Exception ignored) {
                // 结构不匹配就走下面的兜底
            }
        }
        if (nbt != null) {
            for (String key : new String[] { "block_state", "id", "block" }) {
                if (nbt.contains(key)) {
                    var rl = net.minecraft.resources.ResourceLocation.tryParse(nbt.getString(key));
                    if (rl != null) {
                        var block = BuiltInRegistries.BLOCK.get(rl);
                        if (block != null && block != net.minecraft.world.level.block.Blocks.AIR) {
                            return block.getName();
                        }
                    }
                }
            }
        }
        // 2) 退回实体类型名（至少让玩家知道自己"变成了东西"）
        EntityType<?> type = state.type();
        if (type != null) {
            return type.getDescription();
        }
        return null;
    }
}
