package mcjty.rftoolsdim.compat.rrv;

import cc.cassian.rrv.api.ReliableRecipeViewerClientPlugin;
import cc.cassian.rrv.api.recipe.ItemView;
import mcjty.lib.compat.rrv.RrvCompatibility;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;

import java.util.Objects;

public class RFToolsDimensionsRrvPlugin implements ReliableRecipeViewerClientPlugin {

    @Override
    public void onIntegrationInitialize() {
        if (RrvCompatibility.isSupported()) {
            ItemView.addItemCheck((first, second) -> {
                var component = DimletModule.ITEM_DIMLET_DATA.get();
                return !(first.has(component) || second.has(component))
                        || Objects.equals(DimletTools.getDimletKey(first), DimletTools.getDimletKey(second));
            });
        }
    }
}
