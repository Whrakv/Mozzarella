package com.mozzarella.client.ema;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** 客户端接线：状态包与选人面板。 */
public final class EmaClient {

    private EmaClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.EmaStatePayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> EmaClientState.update(payload.active(), payload.stage(), payload.stage3Used())));

        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.EmaPanelPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> Minecraft.getInstance().setScreen(new EmaPanelScreen(payload.candidates()))));
    }

    public static void reset() {
        EmaClientState.clear();
    }
}
