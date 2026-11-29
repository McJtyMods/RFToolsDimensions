package mcjty.rftoolsdim.dimension.biomes;

import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.data.DimensionSettings;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static mcjty.rftoolsdim.dimension.data.DimensionSettings.SETTINGS_CODEC;

public class RFTBiomeProvider extends BiomeSource {

    public static final MapCodec<RFTBiomeProvider> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    RegistryOps.retrieveRegistryLookup(Registries.WORLD_PRESET).forGetter(RFTBiomeProvider::getWorldPresetLookup),
                    RegistryOps.retrieveRegistryLookup(Registries.BIOME).forGetter(RFTBiomeProvider::getBiomeLookup),
                    SETTINGS_CODEC.fieldOf("settings").forGetter(RFTBiomeProvider::getSettings)
            ).apply(instance, RFTBiomeProvider::new));

    private final HolderLookup.RegistryLookup<WorldPreset> worldPresetLookup;
    private final HolderLookup.RegistryLookup<Biome> biomeLookup;
    private final DimensionSettings settings;
    private final Supplier<Selection> selection = Suppliers.memoize(this::resolveSelection);
    private final ConcurrentMap<ResourceKey<Biome>, Holder<Biome>> biomeMapping = new ConcurrentHashMap<>();
    private final AtomicBoolean warnedInvalidSample = new AtomicBoolean();

    public RFTBiomeProvider(HolderLookup.RegistryLookup<WorldPreset> worldPresetLookup, HolderLookup.RegistryLookup<Biome> biomeLookup, DimensionSettings settings) {
        this.settings = settings;
        this.biomeLookup = biomeLookup;
        this.worldPresetLookup = worldPresetLookup;
    }

    public HolderLookup.RegistryLookup<WorldPreset> getWorldPresetLookup() {
        return worldPresetLookup;
    }

    public HolderLookup.RegistryLookup<Biome> getBiomeLookup() {
        return biomeLookup;
    }

    public DimensionSettings getSettings() {
        return settings;
    }

    @Nonnull
    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        Selection resolved = selection.get();
        return switch (resolved.controller()) {
            case SINGLE -> Stream.of(resolved.first());
            case CHECKER -> Stream.of(resolved.first(), resolved.second()).distinct();
            case DEFAULT -> resolved.biomes().stream();
        };
    }

    private Selection resolveSelection() {
        var descriptor = settings.getCompiledDescriptor();
        List<Identifier> requested = descriptor.getBiomes();
        Set<TagKey<Biome>> categories = descriptor.getBiomeCategories();
        List<Holder<Biome>> explicit = new ArrayList<>();
        List<Identifier> missing = new ArrayList<>();
        for (Identifier id : requested) {
            var biome = biomeLookup.get(ResourceKey.create(Registries.BIOME, id));
            if (biome.isPresent()) {
                explicit.add(biome.get());
            } else {
                missing.add(id);
            }
        }
        if (!missing.isEmpty()) {
            RFToolsDim.setup.getLogger().warn("Dimension {} is missing requested biomes {}", settings.getDescription(), missing);
        }

        var biomeEntries = biomeLookup.listElements();
        if (settings.usesDimensionWorldgen()) {
            biomeEntries = biomeEntries.sorted(Comparator.comparing(entry -> entry.key().identifier()));
        }
        List<Holder<Biome>> all = biomeEntries.collect(Collectors.toList());
        List<Holder<Biome>> candidates = explicit.isEmpty() ? all : explicit;
        boolean restricted = !requested.isEmpty() || !categories.isEmpty();
        List<Holder<Biome>> allowed = categories.isEmpty() ? candidates
                : candidates.stream().filter(biome -> categories.stream().anyMatch(biome::is)).toList();
        Holder<Biome> plains = biomeLookup.get(Biomes.PLAINS).orElseThrow();
        if (allowed.isEmpty() || (explicit.isEmpty() && !requested.isEmpty() && categories.isEmpty())) {
            allowed = explicit.isEmpty() ? List.of(plains) : explicit;
            RFToolsDim.setup.getLogger().warn("Dimension {} has no biomes matching {} and {}; using {}",
                    settings.getDescription(), requested, categories, allowed);
        }

        var controller = descriptor.getBiomeControllerType();
        BiomeSource delegate = null;
        Holder<Biome> fallback = restricted ? allowed.get(0) : plains;
        if (controller == BiomeControllerType.DEFAULT) {
            delegate = worldPresetLookup.get(WorldPresets.NORMAL)
                    .flatMap(preset -> preset.value().overworld())
                    .map(stem -> stem.generator().getBiomeSource())
                    .orElse(null);
            if (delegate == null) {
                RFToolsDim.setup.getLogger().warn("Dimension {} has no normal preset biome source; using {}", settings.getDescription(), fallback);
            }
        }

        return new Selection(controller, List.copyOf(allowed), restricted, delegate, fallback);
    }

    private Holder<Biome> mapBiome(Holder<Biome> biome, Selection resolved) {
        if (!resolved.restricted()) {
            return biome;
        }
        Holder<Biome> best = resolved.fallback();
        float bestDistance = Float.POSITIVE_INFINITY;
        for (Holder<Biome> candidate : resolved.biomes()) {
            if (candidate.equals(biome)) {
                return candidate;
            }
            float distance = distance(candidate, biome);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static float distance(Holder<Biome> first, Holder<Biome> second) {
        if (first.value().equals(second.value())) {
            return -1;
        }
        Set<TagKey<Biome>> firstTags = first.tags().collect(Collectors.toCollection(HashSet::new));
        Set<TagKey<Biome>> secondTags = second.tags().collect(Collectors.toCollection(HashSet::new));
        int firstSize = firstTags.size();
        firstTags.removeAll(secondTags);
        int commonTags = firstSize - firstTags.size();
        float tagDistance = Math.max(firstTags.size(), secondTags.size() - commonTags);
        float temperatureDistance = first.value().getBaseTemperature() - second.value().getBaseTemperature();
        return tagDistance + temperatureDistance * temperatureDistance;
    }

    @Override
    @Nonnull
    public BiomeResolver createResolver(Climate.Sampler climate) {
        Selection resolved = selection.get();
        return switch (resolved.controller()) {
            case CHECKER -> (x, y, z) -> ((x >> 3) + (z >> 3)) % 2 == 0 ? resolved.first() : resolved.second();
            case SINGLE -> (x, y, z) -> resolved.first();
            case DEFAULT -> {
                var delegate = resolved.delegate();
                if (delegate == null) {
                    yield (x, y, z) -> resolved.fallback();
                }
                var resolver = delegate.createResolver(climate);
                yield (x, y, z) -> mapSample(resolver.getNoiseBiome(x, y, z), resolved);
            }
        };
    }

    private Holder<Biome> mapSample(Holder<Biome> sampled, Selection resolved) {
        if (sampled != null) {
            var key = sampled.unwrapKey();
            if (key.isPresent()) {
                return biomeMapping.computeIfAbsent(key.get(), id -> biomeLookup.get(id)
                        .map(biome -> mapBiome(biome, resolved)).orElseGet(() -> fallback(resolved, id.identifier().toString())));
            }
        }
        return fallback(resolved, sampled == null ? "null" : "an unregistered biome");
    }

    private Holder<Biome> fallback(Selection resolved, String sampled) {
        if (warnedInvalidSample.compareAndSet(false, true)) {
            RFToolsDim.setup.getLogger().warn("Dimension {} biome source returned {}; using {}",
                    settings.getDescription(), sampled, resolved.fallback());
        }
        return resolved.fallback();
    }

    private record Selection(BiomeControllerType controller, List<Holder<Biome>> biomes, boolean restricted,
                             @Nullable BiomeSource delegate, Holder<Biome> fallback) {

        private Holder<Biome> first() {
            return biomes.get(0);
        }

        private Holder<Biome> second() {
            return biomes.size() > 1 ? biomes.get(1) : first();
        }
    }
}
