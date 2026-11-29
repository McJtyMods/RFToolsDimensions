package mcjty.rftoolsdim.modules.blob;

import mcjty.rftoolsdim.modules.blob.client.DimensionalBlobModel;
import mcjty.rftoolsdim.modules.blob.client.DimensionalBlobRender;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.monster.slime.SlimeModel;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class ClientSetup {

    public static void register() {
        ModelLayerRegistry.registerModelLayer(DimensionalBlobModel.BLOB_LAYER, SlimeModel::createInnerBodyLayer);
        EntityRenderers.register(BlobModule.DIMENSIONAL_BLOB_COMMON.get(), DimensionalBlobRender::new);
        EntityRenderers.register(BlobModule.DIMENSIONAL_BLOB_RARE.get(), DimensionalBlobRender::new);
        EntityRenderers.register(BlobModule.DIMENSIONAL_BLOB_LEGENDARY.get(), DimensionalBlobRender::new);
    }
}
