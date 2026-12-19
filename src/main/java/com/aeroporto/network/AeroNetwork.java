package com.aeroporto.network;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class AeroNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Aeroporto.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private AeroNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Control.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Control::encode)
                .decoder(Control::decode)
                .consumerMainThread(Control::handle)
                .add();
    }

    /** Cliente do piloto -> servidor, todo tick: roll, potência e trem de pouso (a posição vai pelo pacote de veículo do vanilla). */
    public record Control(int entityId, float roll, float throttle, boolean gear) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeFloat(roll);
            buf.writeFloat(throttle);
            buf.writeBoolean(gear);
        }

        public static Control decode(FriendlyByteBuf buf) {
            return new Control(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readBoolean());
        }

        public void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (player.level().getEntity(entityId) instanceof AircraftEntity aircraft
                    && aircraft.getControllingPassenger() == player
                    && Float.isFinite(roll) && Float.isFinite(throttle)) {
                aircraft.applyControl(roll, throttle, gear);
            }
        }
    }
}
