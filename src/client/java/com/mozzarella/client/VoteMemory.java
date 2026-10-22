package com.mozzarella.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.Gson;

import net.fabricmc.loader.api.FabricLoader;

/**
 * 投票选择的客户端本地记忆（1.6.20.0）：点"确认"提交时把所选角色 id 写入
 * {@code config/mozzarella_vote_memory.json}；下次投票窗口打开时自动预选其中仍然可投的角色，
 * 无需重选。纯客户端行为，服务端不感知；读写失败一律静默（丢失记忆不影响投票本身）。
 */
public final class VoteMemory {

    private static final Path FILE =
            FabricLoader.getInstance().getConfigDir().resolve("mozzarella_vote_memory.json");
    private static final Gson GSON = new Gson();

    private VoteMemory() {
    }

    /** 读取上次提交的角色 id 列表；文件不存在/损坏时返回空列表。 */
    public static List<String> load() {
        try {
            if (Files.exists(FILE)) {
                String[] ids = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), String[].class);
                if (ids != null) {
                    return List.of(ids);
                }
            }
        } catch (Exception ignored) {
        }
        return List.of();
    }

    /** 保存本次提交的角色 id 列表。 */
    public static void save(List<String> ids) {
        try {
            Files.writeString(FILE, GSON.toJson(ids), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}
