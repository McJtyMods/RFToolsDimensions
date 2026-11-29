package mcjty.rftoolsdim.datagen;

import mcjty.lib.datagen.DataGen;
import mcjty.rftoolsdim.RFToolsDim;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class FabricDataGen implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        var pack = generator.createPack();
        pack.addProvider((output, lookup) -> {
            var data = new DataGen(output, lookup);
            RFToolsDim.instance.modules.datagen(data, lookup);
            data.generate();
            return data;
        });
    }
}
