package mcjty.rftoolsdim.modules.dimlets.data;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import mcjty.rftoolsdim.RFToolsDim;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.Tags;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Function;

public class DimletPackages {

    public static int writePackage(RegistryAccess access, String filename, String modid) throws IOException {
        Path file = packagePath(filename);
        Files.createDirectories(file.getParent());

        String namespace = modid.toLowerCase(Locale.ROOT);
        JsonArray entries = new JsonArray();
        writeEntries(entries, access.registryOrThrow(Registries.STRUCTURE), namespace, DimletType.STRUCTURE,
                structure -> DimletSettings.create(DimletRarity.UNCOMMON, 100, 100, 100).build());
        writeEntries(entries, access.registryOrThrow(Registries.BIOME), namespace, DimletType.BIOME,
                biome -> DimletSettings.create(DimletRarity.COMMON, 10, 10, 1).build());
        writeEntries(entries, BuiltInRegistries.BLOCK, namespace, DimletType.BLOCK, block -> {
            var state = block.defaultBlockState();
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
                return null;
            }
            if (state.is(Tags.Blocks.ORES)) {
                return DimletSettings.create(DimletRarity.UNCOMMON, 100, 100, 100).build();
            }
            return DimletSettings.create(DimletRarity.COMMON, 10, 10, 10).build();
        });
        writeEntries(entries, BuiltInRegistries.FLUID, namespace, DimletType.FLUID, fluid -> {
            var state = fluid.defaultFluidState();
            return state.isSource() && state.createLegacyBlock().getBlock() != Blocks.AIR
                    ? DimletSettings.create(DimletRarity.COMMON, 10, 10, 10).build() : null;
        });

        try (var writer = Files.newBufferedWriter(file, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(entries, writer);
        }
        return entries.size();
    }

    private static <T> void writeEntries(JsonArray entries, Registry<T> registry, String namespace, DimletType type,
                                         Function<T, DimletSettings> defaults) {
        for (ResourceLocation id : registry.keySet().stream().sorted().toList()) {
            if (!id.getNamespace().equals(namespace) || DimletDictionary.get().getSettings(new DimletKey(type, id.toString())) != null) {
                continue;
            }
            DimletSettings settings = defaults.apply(registry.get(id));
            if (settings != null) {
                JsonObject entry = new JsonObject();
                entry.addProperty("type", type.name().toLowerCase(Locale.ROOT));
                entry.addProperty("key", id.toString());
                settings.buildElement(entry);
                entries.add(entry);
            }
        }
    }

    private static Path packagePath(String filename) {
        if (!filename.matches("[A-Za-z0-9_.-]+[.]json")) {
            throw new IllegalArgumentException("Expected a .json filename in config/rftoolsdim");
        }
        return FMLPaths.CONFIGDIR.get().resolve("rftoolsdim").resolve(filename);
    }

    public static void readPackage(RegistryAccess access, String filename, BiFunction<DimletKey, DimletSettings, Boolean> consumer) {
        var logger = RFToolsDim.setup.getLogger();
        try {
            Path file = packagePath(filename);
            boolean bundled = Files.notExists(file);
            InputStream input = bundled
                    ? RFToolsDim.class.getResourceAsStream("/data/rftoolsdim/dimletpackages/" + filename)
                    : Files.newInputStream(file);
            if (input == null) {
                logger.warn("Dimlet package {} was not found", filename);
                return;
            }

            JsonArray entries;
            try (JsonReader reader = new JsonReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                JsonElement root = Streams.parse(reader);
                if (!root.isJsonArray() || reader.peek() != JsonToken.END_DOCUMENT) {
                    throw new JsonParseException("Expected a JSON array");
                }
                entries = root.getAsJsonArray();
            }

            int accepted = 0;
            for (int i = 0; i < entries.size(); i++) {
                String label = "entry " + (i + 1);
                try {
                    JsonObject entry = entries.get(i).getAsJsonObject();
                    String key = requireString(entry, "key");
                    label += " (" + key + ")";
                    String type = requireString(entry, "type");
                    DimletType dimletType = DimletType.byName(type.toLowerCase(Locale.ROOT));
                    if (dimletType == null) {
                        throw new JsonParseException("Unknown dimlet type '" + type + "'");
                    }
                    DimletKey dimletKey = new DimletKey(dimletType, key);
                    DimletSettings settings = DimletSettings.parse(access, entry);
                    if (consumer.apply(dimletKey, settings)) {
                        accepted++;
                    } else if (!bundled || !isOptionalReference(dimletKey)) {
                        logger.warn("Dimlet package {}: {} has an unknown or unsupported {} reference", filename, label, type);
                    }
                } catch (IllegalArgumentException | IllegalStateException | JsonParseException e) {
                    logger.warn("Dimlet package {}: {}: {}", filename, label, e.getMessage());
                }
            }
            logger.info("Read dimlet package {}: {} valid entries", filename, accepted);
        } catch (IOException | IllegalArgumentException | IllegalStateException | JsonParseException e) {
            logger.warn("Could not read dimlet package {}: {}", filename, e.getMessage());
        }
    }

    static String requireString(JsonObject entry, String field) {
        JsonElement value = entry.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank()) {
            throw new JsonParseException("Expected a nonempty string for '" + field + "'");
        }
        return value.getAsString();
    }

    private static boolean isOptionalReference(DimletKey key) {
        if (key.type() == DimletType.ATTRIBUTE && key.key().equals("cities")) {
            return true;
        }
        return switch (key.type()) {
            case BIOME, BLOCK, FLUID, STRUCTURE -> {
                String name = key.key();
                ResourceLocation id = ResourceLocation.tryParse(name.startsWith("#") ? name.substring(1) : name);
                yield id != null && !id.getNamespace().equals("minecraft") && !id.getNamespace().equals(RFToolsDim.MODID)
                        && !ModList.get().isLoaded(id.getNamespace());
            }
            default -> false;
        };
    }
}
