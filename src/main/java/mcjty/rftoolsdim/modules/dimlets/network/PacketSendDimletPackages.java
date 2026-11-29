package mcjty.rftoolsdim.modules.dimlets.network;

import mcjty.lib.network.CustomPacketPayload;
import mcjty.lib.network.PlayPayloadContext;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.Map;

// Server will use this packet to send back dimlets to the client
public record PacketSendDimletPackages(Map<DimletKey, DimletSettings> dimlets,
                                       Map<String, ResourceLocation> blockKnowledgeTags) implements CustomPacketPayload {

    public static final ResourceLocation ID = new ResourceLocation(RFToolsDim.MODID, "senddimletpackages");

    public static PacketSendDimletPackages create(FriendlyByteBuf buf) {
        int size = buf.readInt();
        Map<DimletKey, DimletSettings> dimlets = new HashMap<>(size);
        for (int i = 0; i < size; i++) {
            DimletKey key = DimletKey.create(buf);
            DimletSettings settings = new DimletSettings(buf);
            dimlets.put(key, settings);
        }
        Map<String, ResourceLocation> tags = buf.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readResourceLocation);
        return new PacketSendDimletPackages(dimlets, tags);
    }

    public static PacketSendDimletPackages create(ServerLevel level, Map<DimletKey, DimletSettings> collected) {
        Map<String, ResourceLocation> tags = new HashMap<>();
        for (DimletKey key : collected.keySet()) {
            if (key.type() == DimletType.BLOCK) {
                ResourceLocation tag = KnowledgeManager.get().getBlockKnowledgeTag(level, key);
                if (tag != null) {
                    tags.put(key.key(), tag);
                }
            }
        }
        return new PacketSendDimletPackages(Map.copyOf(collected), tags);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(dimlets.size());
        for (Map.Entry<DimletKey, DimletSettings> entry : dimlets.entrySet()) {
            entry.getKey().toBytes(buf);
            entry.getValue().toBytes(buf);
        }
        buf.writeMap(blockKnowledgeTags, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeResourceLocation);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    public void handle(PlayPayloadContext ctx) {
        ctx.workHandler().submitAsync(() -> {
            DimletDictionary.getClient().receivePackage(dimlets);
            KnowledgeManager.getClient().receiveBlockKnowledgeTags(blockKnowledgeTags);
        });
    }
}
