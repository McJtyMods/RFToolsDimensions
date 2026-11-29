package mcjty.rftoolsdim.setup;

import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

public class ClientSetup {


    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientDimensionData.get().clear();
        DimletDictionary.getClient().reset();
        KnowledgeManager.getClient().clear();
    }
}
