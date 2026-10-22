package com.mozzarella.command;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

/**
 * 十六进制颜色参数（第 233 项）：{@code #RRGGBB} 与裸 {@code RRGGBB} <b>都收</b>。
 *
 * <p>为什么不能直接用 brigadier 的 {@code StringArgumentType.word()}：它走
 * {@code StringReader#readUnquotedString()}，而 {@code isAllowedInUnquotedString} 只允许
 * {@code 0-9 A-Z a-z _ - . +}——<b>{@code #} 不在内</b>，于是 {@code color #FF0000} 会在 {@code #}
 * 处直接解析失败（同一个坑第 232 项在 {@code mozzarella:painting} 的冒号上也踩过一次）。
 * 这里自定义一个只吞"可选 {@code #} + 十六进制字符"的参数类型，两种写法都能吃下。</p>
 *
 * <p>注册：{@code com.mozzarella.MozzarellaMod#onInitialize} 里用
 * {@code ArgumentTypeRegistry.registerArgumentType(..., SingletonArgumentInfo.contextFree(...))}
 * （照宿主 {@code SRECommandRegister} 的写法）。自定义参数类型必须注册，否则命令树同步给客户端时会炸。</p>
 *
 * <p>格式是否合法由 {@code PlayerIdAppearance#parseColor} 判定：长度不是 6、含非十六进制字符都会
 * 返回 -1，命令那边回一句"颜色格式不对"。所以这里不做格式校验，只负责把 token 读出来。</p>
 */
public final class HexColorArgument implements ArgumentType<String> {

    private static final Collection<String> EXAMPLES = List.of("#FF0000", "00FF00");

    private HexColorArgument() {
    }

    public static HexColorArgument hexColor() {
        return new HexColorArgument();
    }

    public static String get(CommandContext<?> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        if (reader.canRead() && reader.peek() == '#') {
            reader.skip();
        }
        while (reader.canRead() && isHexDigit(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            // 一个字符都没读到（例如直接写了个别的符号）：报"参数不正确"，与其它参数类型的口径一致
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument()
                    .createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }

    private static boolean isHexDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }
}
