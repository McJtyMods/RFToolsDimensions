package mcjty.rftoolsdim.tools;

import mcjty.lib.varia.LevelTools;
import mcjty.lib.worlddata.AbstractWorldData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Function;
import java.util.function.Supplier;

public final class LegacyDimensionStorage {

    private LegacyDimensionStorage() {
    }

    public static <T extends AbstractWorldData<T>> T load(Level level, String filename, Function<CompoundTag, T> read, Supplier<T> create) {
        var file = LevelTools.getOverworld(level).getServer().getWorldPath(LevelResource.DATA).resolve(filename);
        if (Files.notExists(file)) {
            return create.get();
        }
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.create(32 * 1024 * 1024));
            T data = read.apply(root.getCompoundOrEmpty("data"));
            data.setDirty();
            return data;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read RFTools Dimensions save data at " + file, e);
        }
    }
}
