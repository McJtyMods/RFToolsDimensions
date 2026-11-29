package mcjty.rftoolsdim.dimension.data;

import mcjty.lib.worlddata.AbstractWorldData;
import mcjty.rftoolsdim.tools.LegacyDimensionStorage;

import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import java.util.HashMap;
import java.util.Map;

/**
 * Contains data that needs to be saved with the world. Like the name of the dimension, power, descriptor, ...
 */
public class PersistantDimensionManager extends AbstractWorldData<PersistantDimensionManager> {

    private static final String NAME = "rftoolsdim:dimensions";

    private final Map<Identifier, DimensionData> data = new HashMap<>();
    private final Map<DimensionDescriptor, DimensionData> dataByDescriptor = new HashMap<>();

    public PersistantDimensionManager() {
    }

    public PersistantDimensionManager(CompoundTag tag) {
        ListTag dimensions = tag.getListOrEmpty("dimensions");
        data.clear();
        dataByDescriptor.clear();
        for (Tag inbt : dimensions) {
            CompoundTag dtag = (CompoundTag) inbt;
            DimensionData dd = new DimensionData(dtag);
            data.put(dd.getId(), dd);
            dataByDescriptor.put(dd.getDescriptor(), dd);
        }
    }

    @Nonnull
    public static PersistantDimensionManager get(Level world) {
        return getData(world, PersistantDimensionManager::new,
                () -> LegacyDimensionStorage.<PersistantDimensionManager>load(world, "RFToolsDimensions.dat", PersistantDimensionManager::new, PersistantDimensionManager::new), NAME);
    }

    public DimensionData getData(Identifier id) {
        return data.get(id);
    }

    public DimensionData getData(DimensionDescriptor descriptor) {
        return dataByDescriptor.get(descriptor);
    }

    public Map<Identifier, DimensionData> getData() {
        return data;
    }

    // No error checking! It is assumed the caller checks before!
    public void register(DimensionData dd) {
        data.put(dd.getId(), dd);
        dataByDescriptor.put(dd.getDescriptor(), dd);
        setDirty();
    }

    public void forget(Identifier key) {
        DimensionData dd = data.remove(key);
        if (dd != null) {
            dataByDescriptor.remove(dd.getDescriptor(), dd);
            setDirty();
        }
    }

    @Nonnull
    @Override
    public CompoundTag save(@Nonnull CompoundTag compound, HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();

        ListTag list = new ListTag();
        for (Map.Entry<Identifier, DimensionData> entry : data.entrySet()) {
            CompoundTag dtag = new CompoundTag();
            entry.getValue().write(dtag);
            list.add(dtag);
        }

        tag.put("dimensions", list);
        return tag;
    }
}
