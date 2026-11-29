package mcjty.rftoolsdim.setup;

import mcjty.rftoolsdim.dimension.DimensionRegistry;
import mcjty.rftoolsdim.dimension.client.RFToolsDimensionSpecialEffects;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

public class ClientSetup {

    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(DimensionRegistry.RFTOOLS_EFFECTS_ID, new RFToolsDimensionSpecialEffects());
    }

    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientDimensionData.get().clear();
        DimletDictionary.getClient().reset();
        KnowledgeManager.getClient().clear();
    }
}
