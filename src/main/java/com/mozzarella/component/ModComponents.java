package com.mozzarella.component;

import com.mozzarella.item.component.GrapplePullComponent;
import com.mozzarella.role.component.SansiPlayerComponent;
import com.mozzarella.role.component.SoyokokodaPlayerComponent;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

/**
 * CCA 组件工厂注册入口，在 fabric.mod.json 的 "cardinal-components" entrypoint 里声明本类。
 * 注意：每个组件除了在这里注册工厂，还要在 fabric.mod.json 的 custom.cardinal-components 数组里补上
 * 完整 ID，否则运行时 ComponentRegistry.getOrCreate 会抛异常。整合自 Whrakv's Extra Roles。
 */
public class ModComponents implements EntityComponentInitializer {

    @Override
    public void registerEntityComponentFactories(@NotNull EntityComponentFactoryRegistry registry) {
        // NEVER_COPY：玩家重生时不保留数据，游戏开局会重新 init()
        registry.beginRegistration(Player.class, SoyokokodaPlayerComponent.KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(SoyokokodaPlayerComponent::new);
        registry.beginRegistration(Player.class, SansiPlayerComponent.KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(SansiPlayerComponent::new);
        // 钩爪拉人用，不属于任何角色，所有玩家都挂一份
        registry.beginRegistration(Player.class, GrapplePullComponent.KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(GrapplePullComponent::new);
    }
}
