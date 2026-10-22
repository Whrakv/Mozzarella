package com.mozzarella.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * ModMenu 集成：在模组列表里给 Mozzarella 提供"配置"按钮，打开职业配置界面。
 * 通过 {@code fabric.mod.json} 的 {@code entrypoints.modmenu} 注册。
 */
public class MozzarellaModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return MozzarellaConfigScreen::create;
    }
}
