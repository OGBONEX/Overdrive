package com.overdrive.client.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record OverdriveIdentityPayload(String kind, String first, String second, String third)
        implements CustomPayload {
    public static final Id<OverdriveIdentityPayload> ID =
            new Id<>(Identifier.tryParse("overdrive:identity"));
    public static final PacketCodec<RegistryByteBuf, OverdriveIdentityPayload> CODEC =
            PacketCodec.of(OverdriveIdentityPayload::write, OverdriveIdentityPayload::read);

    public OverdriveIdentityPayload {
        if (kind == null || first == null || second == null || third == null) {
            throw new IllegalArgumentException("Identity payload fields cannot be null.");
        }
        if (!kind.equals("auth") && !kind.equals("identity") && !kind.equals("remove")) {
            throw new IllegalArgumentException("Unsupported OverDrive identity message.");
        }
    }

    private static OverdriveIdentityPayload read(RegistryByteBuf buf) {
        String kind = buf.readString(32);
        String first = buf.readString(2048);
        if ("identity".equals(kind)) {
            return new OverdriveIdentityPayload(kind, first, buf.readString(36), buf.readString(32));
        }
        if ("auth".equals(kind) || "remove".equals(kind)) {
            return new OverdriveIdentityPayload(kind, first, "", "");
        }
        throw new IllegalArgumentException("Unsupported OverDrive identity message.");
    }

    private void write(RegistryByteBuf buf) {
        buf.writeString(kind, 32);
        buf.writeString(first, 2048);
        if ("identity".equals(kind)) {
            buf.writeString(second, 36);
            buf.writeString(third, 32);
        }
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
