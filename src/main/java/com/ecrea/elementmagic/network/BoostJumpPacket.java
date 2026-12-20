package com.ecrea.elementmagic.network;

import com.ecrea.elementmagic.event.BoostJumpHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server packet sent when a player with the ブースト (Boost) effect
 * presses Jump while gliding with Angel Wings.
 */
public class BoostJumpPacket {
    public BoostJumpPacket() {
    }

    public static void encode(BoostJumpPacket msg, FriendlyByteBuf buf) {
        // No payload needed
    }

    public static BoostJumpPacket decode(FriendlyByteBuf buf) {
        return new BoostJumpPacket();
    }

    public static void handle(BoostJumpPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null) {
                BoostJumpHandler.performFlightBoostServer(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
