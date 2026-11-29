package mcjty.rftoolsdim.modules.blob.client;

import mcjty.rftoolsdim.RFToolsDim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;

public class DimensionalBlobModel extends EntityModel<DimensionalBlobRender.State> {

    public static final String BODY = "body";
    public static final ModelLayerLocation BLOB_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "dimensional_bloc"), BODY);

    public DimensionalBlobModel(ModelPart root) {
        super(root);
    }
}
