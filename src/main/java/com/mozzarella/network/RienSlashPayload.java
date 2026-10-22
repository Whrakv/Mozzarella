package com.mozzarella.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.ArrayList;

/** Fixed endpoints of a diagonal cut inside the collision-limited dash path; cosmetic only. */
public record RienSlashPayload(Vec3 start, Vec3 end, List<Vec3> contacts) implements CustomPacketPayload {
    public RienSlashPayload { contacts=List.copyOf(contacts); if (contacts.size()>2) throw new IllegalArgumentException("Too many scythe contacts"); }
    public static final Type<RienSlashPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mozzarella", "rien_slash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RienSlashPayload> CODEC = new StreamCodec<>() {
        public RienSlashPayload decode(RegistryFriendlyByteBuf b) {
            Vec3 start=new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
            Vec3 end=new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
            int count=b.readVarInt();
            if (count<0 || count>2) throw new IllegalArgumentException("Invalid scythe contacts");
            List<Vec3> contacts=new ArrayList<>(count);
            for (int i=0;i<count;i++) contacts.add(new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));
            return new RienSlashPayload(start,end,contacts);
        }
        public void encode(RegistryFriendlyByteBuf b, RienSlashPayload p) {
            b.writeDouble(p.start.x); b.writeDouble(p.start.y); b.writeDouble(p.start.z);
            b.writeDouble(p.end.x); b.writeDouble(p.end.y); b.writeDouble(p.end.z);
            b.writeVarInt(p.contacts.size());
            for (Vec3 contact : p.contacts) { b.writeDouble(contact.x); b.writeDouble(contact.y); b.writeDouble(contact.z); }
        }
    };
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
