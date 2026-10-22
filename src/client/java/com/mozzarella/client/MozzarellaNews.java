package com.mozzarella.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import com.mozzarella.VersionCheck;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * 「更新公告」页面的两件事：<b>正文从哪来</b>与<b>这个版本见过没有</b>。
 *
 * <p>正文是模组自带的 {@code assets/mozzarella/texts/update_logs.md}（作者随版本维护），
 * 客户端读自己 jar 里那一份——不需要服务端把长文本推过来。</p>
 *
 * <p>"见过没有"记在客户端配置目录的 {@code mozzarella-news.txt} 里，键是
 * <b>服务器标识 + 模组版本</b>：换服务器会重新弹一次，同一个服务器同一个版本只弹一次
 * （用户口径：每个玩家每版本一次）。{@code /mzrl:news} 手动打开不受这份记录影响。</p>
 */
public final class MozzarellaNews {

    private static final ResourceLocation TEXT =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "texts/update_logs.md");

    private static List<String> lines;
    private static Path storeFile;

    private MozzarellaNews() {
    }

    /** 公告正文（按行）；读不到就给一行提示，绝不抛异常。 */
    public static List<String> lines() {
        if (lines != null) {
            return lines;
        }
        List<String> out = new ArrayList<>();
        try {
            Minecraft client = Minecraft.getInstance();
            Resource resource = client.getResourceManager().getResource(TEXT).orElse(null);
            if (resource == null) {
                out.add("（公告文本缺失：assets/mozzarella/texts/update_logs.md）");
            } else {
                try (InputStream in = resource.open()) {
                    String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
                        out.add(line);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            out.clear();
            out.add("（公告读取失败：" + e.getMessage() + "）");
        }
        lines = List.copyOf(out);
        return lines;
    }

    /** 这份公告的版本号（模组版本），显示在页面标题旁。 */
    public static String version() {
        return VersionCheck.VERSION == null ? "?" : VersionCheck.VERSION;
    }

    /** 这个（服务器 + 版本）是否已经弹过。 */
    public static boolean alreadySeen() {
        Properties props = load();
        return props != null && "1".equals(props.getProperty(key()));
    }

    /** 记下"这个服务器的这个版本已经弹过"。 */
    public static void markSeen() {
        Properties props = load();
        if (props == null) {
            return;
        }
        props.setProperty(key(), "1");
        try {
            Path file = storePath();
            Files.createDirectories(file.getParent());
            try (var out = Files.newOutputStream(file)) {
                props.store(out, "mozzarella news: which server+version already showed the update news");
            }
        } catch (IOException ignored) {
            // 写不进去也不影响玩：下次进来会再弹一次
        }
    }

    private static String key() {
        Minecraft client = Minecraft.getInstance();
        String server = client.getCurrentServer() == null
                ? "singleplayer"
                : client.getCurrentServer().ip;
        return server + "|" + version();
    }

    private static Properties load() {
        Properties props = new Properties();
        try {
            Path file = storePath();
            if (Files.exists(file)) {
                try (var in = Files.newInputStream(file)) {
                    props.load(in);
                }
            }
            return props;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Path storePath() {
        if (storeFile == null) {
            storeFile = FabricLoader.getInstance().getConfigDir().resolve("mozzarella-news.txt");
        }
        return storeFile;
    }

    /** 换世界 / 重连之后正文不用重读（jar 内资源不会变），这里只清缓存的口子留给将来用。 */
    public static void resetCache() {
        lines = null;
    }
}
