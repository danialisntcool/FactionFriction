package me.danialisntcool.factionfriction.mc;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record Parcel(byte[] data) implements CustomPacketPayload {
    public static final Type<Parcel> TYPE = new Type<>(Mc.resource("main"));
    public static final StreamCodec<FriendlyByteBuf, Parcel> CODEC = CustomPacketPayload.codec(
        (parcel, buffer) -> buffer.writeByteArray(parcel.data), buffer -> new Parcel(buffer.readByteArray()));

    @Override
    public Type<Parcel> type() {
        return TYPE;
    }
}
