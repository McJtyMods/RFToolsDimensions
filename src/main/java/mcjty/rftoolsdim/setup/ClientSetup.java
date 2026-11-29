package mcjty.rftoolsdim.setup;

import mcjty.lib.network.PayloadContext;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.client.OverlayRenderer;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.dimension.network.PackagePropageDataToClients;
import mcjty.rftoolsdim.dimension.tools.PacketSyncDimensionListChanges;
import mcjty.rftoolsdim.modules.dimensionbuilder.client.DimensionItemProperties;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.network.PacketSendDimletPackages;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import mcjty.rftoolsdim.modules.workbench.network.PacketPatternToClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

public class ClientSetup implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        RFToolsDim.instance.modules.initClient();
        DimensionItemProperties.register();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "low_power"),
                (graphics, delta) -> OverlayRenderer.render(graphics));
        ClientPlayNetworking.registerGlobalReceiver(PacketSendDimletPackages.TYPE,
                (packet, context) -> packet.handle(new PayloadContext(context.player(), context.client())));
        ClientPlayNetworking.registerGlobalReceiver(PacketPatternToClient.TYPE,
                (packet, context) -> packet.handle(new PayloadContext(context.player(), context.client())));
        ClientPlayNetworking.registerGlobalReceiver(PackagePropageDataToClients.TYPE,
                (packet, context) -> packet.handle(new PayloadContext(context.player(), context.client())));
        ClientPlayNetworking.registerGlobalReceiver(PacketSyncDimensionListChanges.TYPE,
                (packet, context) -> packet.handle(new PayloadContext(context.player(), context.client())));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientDimensionData.get().clear();
            DimletDictionary.getClient().reset();
            KnowledgeManager.getClient().clear();
        });
    }
}
