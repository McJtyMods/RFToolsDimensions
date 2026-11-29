package mcjty.rftoolsdim.dimension.data;

import mcjty.lib.varia.LevelTools;
import mcjty.rftoolsbase.api.dimension.IDimensionInformation;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import mcjty.rftoolsdim.dimension.power.PowerHandler;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class DimensionData implements IDimensionInformation {

    private final Identifier id;
    private final DimensionDescriptor descriptor;
    private final DimensionDescriptor randomizedDescriptor;
    private final DimensionDescriptor injectedDimlets = new DimensionDescriptor();
    private final UUID owner;
    private final UUID instanceId;
    private final long skyDimletTypes;
    private long energy;
    private int activityProbes;

    public DimensionData(Identifier id, DimensionDescriptor descriptor, DimensionDescriptor randomizedDescriptor,
                         final UUID owner,
                         long skyDimletTypes) {
        this.id = id;
        this.descriptor = descriptor;
        this.randomizedDescriptor = randomizedDescriptor;
        this.owner = owner;
        this.instanceId = UUID.randomUUID();
        this.skyDimletTypes = skyDimletTypes;
        activityProbes = 0;
    }

    public DimensionData(CompoundTag tag) {
        id = Identifier.parse(tag.getStringOr("id", ""));
        descriptor = new DimensionDescriptor();
        descriptor.read(tag.getStringOr("descriptor", ""));
        energy = tag.getLongOr("energy", 0L);
        if (tag.contains("randomized")) {
            randomizedDescriptor = new DimensionDescriptor();
            randomizedDescriptor.read(tag.getStringOr("randomized", ""));
        } else {
            randomizedDescriptor = DimensionDescriptor.EMPTY;
        }
        if (tag.contains("injected")) {
            injectedDimlets.read(tag.getStringOr("injected", ""));
        }
        skyDimletTypes = tag.getLongOr("skytypes", 0L);
        activityProbes = tag.getIntOr("probes", 0);
        instanceId = tag.read("instance", UUIDUtil.CODEC).orElse(null);
        if (tag.contains("owner")) {
            owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        } else {
            owner = null;
        }
    }

    public void write(CompoundTag tag) {
        tag.putString("id", id.toString());
        tag.putString("descriptor", descriptor.compact());
        tag.putString("randomized", randomizedDescriptor.compact());
        tag.putLong("energy", energy);
        tag.putLong("skytypes", skyDimletTypes);
        if (!getInjectedDimlets().isEmpty()) {
            tag.putString("injected", injectedDimlets.compact());
        }
        tag.putInt("probes", activityProbes);
        if (instanceId != null) {
            tag.store("instance", UUIDUtil.CODEC, instanceId);
        }
        if (owner != null) {
            tag.store("owner", UUIDUtil.CODEC, owner);
        }
    }

    public Identifier getId() {
        return id;
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public DimensionDescriptor getDescriptor() {
        return descriptor;
    }

    public DimensionDescriptor getRandomizedDescriptor() {
        return randomizedDescriptor;
    }

    @Override
    public UUID getOwner() {
        return owner;
    }

    public List<DimletKey> getInjectedDimlets() {
        return Collections.unmodifiableList(injectedDimlets.getDimlets());
    }

    public void addInjectedDimlet(DimletKey dimlet) {
        injectedDimlets.getDimlets().add(dimlet);
    }

    public long getSkyTypes() {
        long sky = skyDimletTypes;
        for (DimletKey dimlet : getInjectedDimlets()) {
            if (dimlet.type() == DimletType.SKY) {
                SkyDimletType type = SkyDimletType.byName(dimlet.key());
                if (type != null) {
                    sky = type.applyInjection(sky);
                }
            }
        }
        return sky;
    }

    @Override
    public long getEnergy() {
        return energy;
    }

    @Override
    public long getMaxEnergy(Level world) {
        return PowerHandler.calculateMaxDimensionPower(id, world);
    }

    @Override
    public int getActivityProbes() {
        return activityProbes;
    }

    public void setActivityProbes(int activityProbes) {
        this.activityProbes = activityProbes;
    }

    /// 'world' should be a valid world (or overworld). Can be null in case in which case the low power freeze will not happen
    public void setEnergy(Level overworld, long energy) {
        if (energy != this.energy) {
            long old = this.energy;
            this.energy = energy;
            if (overworld != null) {
//            if (PowerConfiguration.freezeUnpowered) { // @todo 1.16 config
                if (old == 0 && energy > 0) {
                    overworld = LevelTools.getLevel(overworld, id);
                    if (overworld != null) {
//                    RfToolsDimensionManager.unfreezeDimension(world);
                    }
                } else if (energy == 0) {
                    overworld = LevelTools.getLevel(overworld, id);
                    if (overworld != null) {
//                    RfToolsDimensionManager.freezeDimension(world);
                    }
                }
//            }
            }

        }
    }
}
