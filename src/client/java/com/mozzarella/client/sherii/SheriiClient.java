package com.mozzarella.client.sherii;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** 客户端接线：只收"当前力度"包，用来换技能栏名字。 */
public final class SheriiClient {

    private SheriiClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.SheriiModePayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> SheriiClientState.update(payload.mode())));
    }

    public static void reset() {
        SheriiClientState.clear();
    }
}
