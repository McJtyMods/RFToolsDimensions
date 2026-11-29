package mcjty.rftoolsdim.modules.dimlets.network;

import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

// Server will use this packet to send back dimlets to the client
public record PacketSendDimletPackages(Map<DimletKey, DimletSettings> dimlets,
                                       Map<String, Identifier> blockKnowledgeTags) implements CustomPacketPayload {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "senddimletpackages");
    public static final CustomPacketPayload.Type<PacketSendDimletPackages> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSendDimletPackages> CODEC =
            StreamCodec.ofMember(PacketSendDimletPackages::write, PacketSendDimletPackages::create);

    public static PacketSendDimletPackages create(RegistryFriendlyByteBuf buf) {
        int size = buf.readInt();
        Map<DimletKey, DimletSettings> dimlets = new HashMap<>(size);
        for (int i = 0; i < size; i++) {
            DimletKey key = DimletKey.create(buf);
            DimletSettings settings = new DimletSettings(buf);
            dimlets.put(key, settings);
        }
        int tagCount = buf.readVarInt();
        Map<String, Identifier> tags = new HashMap<>(tagCount);
        for (int i = 0; i < tagCount; i++) {
            tags.put(buf.readUtf(), buf.readIdentifier());
        }
        return new PacketSendDimletPackages(dimlets, tags);
    }

    public static PacketSendDimletPackages create(ServerLevel level, Map<DimletKey, DimletSettings> collected) {
        Map<String, Identifier> tags = new HashMap<>();
        for (DimletKey key : collected.keySet()) {
            if (key.type() == DimletType.BLOCK) {
                Identifier tag = KnowledgeManager.get().getBlockKnowledgeTag(level, key);
                if (tag != null) {
                    tags.put(key.key(), tag);
                }
            }
        }
        return new PacketSendDimletPackages(Map.copyOf(collected), tags);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeInt(dimlets.size());
        for (Map.Entry<DimletKey, DimletSettings> entry : dimlets.entrySet()) {
            entry.getKey().toBytes(buf);
            entry.getValue().toBytes(buf);
        }
        buf.writeVarInt(blockKnowledgeTags.size());
        blockKnowledgeTags.forEach((key, value) -> {
            buf.writeUtf(key);
            buf.writeIdentifier(value);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            DimletDictionary.getClient().receivePackage(dimlets);
            KnowledgeManager.getClient().receiveBlockKnowledgeTags(blockKnowledgeTags);
        });
    }
}
