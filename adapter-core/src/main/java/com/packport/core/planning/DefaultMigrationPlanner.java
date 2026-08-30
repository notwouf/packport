package com.packport.core.planning;

import com.fasterxml.jackson.databind.JsonNode;
import com.packport.core.assets.ModelDependencyResolver;
import com.packport.core.assets.ModelId;
import com.packport.core.assets.PackAssetRepository;
import com.packport.core.assets.TextureId;
import com.packport.core.detection.SourceVersionDetector;
import com.packport.core.model.DetectionResult;
import com.packport.core.model.MigrationClassification;
import com.packport.core.model.MigrationDiagnostic;
import com.packport.core.model.MigrationOperation;
import com.packport.core.model.MigrationPlan;
import com.packport.core.model.MigrationSummary;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.VersionId;
import com.packport.core.model.VersionSchema;
import com.packport.core.pack.PackMetadataReader;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.schema.VersionSchemaProvider;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public final class DefaultMigrationPlanner implements MigrationPlanner {
    private final VersionSchemaProvider schemas;
    private final SourceVersionDetector detector;

    public DefaultMigrationPlanner(VersionSchemaProvider schemas, SourceVersionDetector detector) {
        this.schemas = schemas;
        this.detector = detector;
    }

    @Override
    public MigrationPlan plan(MigrationRequest request) throws IOException {
        PackSnapshot pack = PackSnapshot.load(request.packPath());
        DetectionResult detection = detector.detect(pack);
        if (request.sourceOverride() != null) {
            detection = detection.withOverride(request.sourceOverride());
        }

        List<MigrationDiagnostic> diagnostics = new ArrayList<>();
        VersionId sourceVersion = detection.candidateVersion();
        if (sourceVersion == null) {
            diagnostics.add(MigrationDiagnostic.error(
                    "SOURCE_VERSION_UNKNOWN",
                    "",
                    "Unable to infer the source Minecraft version; provide --source."));
            return buildPlan(null, request.targetVersion(), detection, List.of(), diagnostics);
        }

        VersionSchema sourceSchema;
        VersionSchema targetSchema;
        try {
            sourceSchema = schemas.load(sourceVersion);
        } catch (IllegalArgumentException exception) {
            diagnostics.add(MigrationDiagnostic.error("SOURCE_SCHEMA_UNAVAILABLE", "", exception.getMessage()));
            return buildPlan(sourceVersion, request.targetVersion(), detection, List.of(), diagnostics);
        }
        try {
            targetSchema = schemas.load(request.targetVersion());
        } catch (IllegalArgumentException exception) {
            diagnostics.add(MigrationDiagnostic.error("TARGET_SCHEMA_UNAVAILABLE", "", exception.getMessage()));
            return buildPlan(sourceVersion, request.targetVersion(), detection, List.of(), diagnostics);
        }

        AssetPathMapper pathMapper = new AssetPathMapper(sourceSchema, targetSchema);
        List<MigrationOperation> operations = new ArrayList<>();
        Set<String> targetPaths = new HashSet<>();
        Set<String> selectedPaths = selectWithDependencyClosure(pack, pathMapper, request, diagnostics);
        for (String sourcePath : selectedPaths) {
            PathMapping mapping = pathMapper.mapPath(sourcePath);
            MigrationOperation operation = operationFor(pack, mapping, pathMapper, targetSchema, diagnostics);
            if (!targetPaths.add(operation.targetPath())) {
                diagnostics.add(MigrationDiagnostic.error(
                        "TARGET_PATH_COLLISION",
                        operation.targetPath(),
                        "Multiple source resources resolve to the same target path."));
                continue;
            }
            operations.add(operation);
        }

        return buildPlan(sourceVersion, request.targetVersion(), detection, operations, diagnostics);
    }

    private static Set<String> selectWithDependencyClosure(
            PackSnapshot pack,
            AssetPathMapper pathMapper,
            MigrationRequest request,
            List<MigrationDiagnostic> diagnostics
    ) {
        TreeSet<String> selected = new TreeSet<>();
        for (String path : new TreeSet<>(pack.entries().keySet())) {
            ResourceCategory category = pathMapper.mapPath(path).category();
            if (isExcluded(category, request)) {
                diagnostics.add(MigrationDiagnostic.info(
                        "FILTER_EXCLUDED",
                        path,
                        "Resource excluded by category filter: " + category));
            } else {
                selected.add(path);
            }
        }

        Deque<String> pending = new ArrayDeque<>(selected);
        ModelDependencyResolver modelResolver = new ModelDependencyResolver(new PackAssetRepository(pack));
        while (!pending.isEmpty()) {
            String path = pending.removeFirst();
            addJsonModelReferences(pack, path, selected, pending, pathMapper, request, diagnostics);
            if (!isModelPath(path)) {
                continue;
            }
            Optional<ModelId> modelId = modelId(path);
            if (modelId.isEmpty()) {
                continue;
            }
            var resolution = modelResolver.resolve(modelId.orElseThrow());
            if (resolution.model().isEmpty()) {
                continue;
            }
            var resolved = resolution.model().orElseThrow();
            for (ModelId dependency : resolved.modelDependencies()) {
                addIfPresent(pack, dependency.packPath(), selected, pending, pathMapper, request, diagnostics);
            }
            for (TextureId dependency : resolved.textureDependencies()) {
                addTextureIfPresent(pack, dependency, selected, pending, pathMapper, request, diagnostics);
            }
        }
        return selected;
    }

    private static void addJsonModelReferences(
            PackSnapshot pack,
            String path,
            Set<String> selected,
            Deque<String> pending,
            AssetPathMapper pathMapper,
            MigrationRequest request,
            List<MigrationDiagnostic> diagnostics
    ) {
        if ((!path.endsWith(".json") && !path.endsWith(".mcmeta")) || !path.startsWith("assets/")) {
            return;
        }
        JsonNode root;
        try {
            root = JsonCodec.readTree(pack.read(path));
        } catch (IOException | RuntimeException ignored) {
            return;
        }
        String namespace = namespaceOf(path);
        collectModelReferences(root, value -> {
            try {
                ModelId model = ModelId.parse(value, namespace);
                addIfPresent(pack, model.packPath(), selected, pending, pathMapper, request, diagnostics);
            } catch (IllegalArgumentException ignored) {
                // A textual value in a JSON document is not necessarily a model id.
            }
        });
    }

    private static void collectModelReferences(JsonNode node, java.util.function.Consumer<String> consumer) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                if ((entry.getKey().equals("model") || entry.getKey().equals("parent"))
                        && entry.getValue().isTextual()) {
                    consumer.accept(entry.getValue().textValue());
                }
                collectModelReferences(entry.getValue(), consumer);
            });
        } else if (node.isArray()) {
            node.forEach(child -> collectModelReferences(child, consumer));
        }
    }

    private static void addTextureIfPresent(
            PackSnapshot pack,
            TextureId texture,
            Set<String> selected,
            Deque<String> pending,
            AssetPathMapper pathMapper,
            MigrationRequest request,
            List<MigrationDiagnostic> diagnostics
    ) {
        String canonical = texture.packPath();
        if (pack.contains(canonical)) {
            addIfPresent(pack, canonical, selected, pending, pathMapper, request, diagnostics);
            addIfPresent(pack, canonical + ".mcmeta", selected, pending, pathMapper, request, diagnostics);
            return;
        }
        String legacy = canonical.replace("/textures/block/", "/textures/blocks/")
                .replace("/textures/item/", "/textures/items/");
        if (!legacy.equals(canonical) && pack.contains(legacy)) {
            addIfPresent(pack, legacy, selected, pending, pathMapper, request, diagnostics);
            addIfPresent(pack, legacy + ".mcmeta", selected, pending, pathMapper, request, diagnostics);
        }
    }

    private static void addIfPresent(
            PackSnapshot pack,
            String path,
            Set<String> selected,
            Deque<String> pending,
            AssetPathMapper pathMapper,
            MigrationRequest request,
            List<MigrationDiagnostic> diagnostics
    ) {
        if (!pack.contains(path) || selected.contains(path)) {
            return;
        }
        ResourceCategory category = pathMapper.mapPath(path).category();
        if (request.excludedCategories().contains(category)) {
            diagnostics.add(MigrationDiagnostic.warning(
                    "FILTER_DEPENDENCY_EXCLUDED",
                    path,
                    "A required dependency was excluded explicitly: " + category));
            return;
        }
        selected.add(path);
        pending.addLast(path);
        diagnostics.add(MigrationDiagnostic.info(
                "FILTER_DEPENDENCY_INCLUDED",
                path,
                "Included as a transitive resource dependency: " + category));
    }

    private static boolean isModelPath(String path) {
        return path.startsWith("assets/") && path.contains("/models/") && path.endsWith(".json");
    }

    private static Optional<ModelId> modelId(String path) {
        int namespaceStart = "assets/".length();
        int namespaceEnd = path.indexOf('/', namespaceStart);
        int modelsStart = path.indexOf("/models/", namespaceEnd);
        if (namespaceEnd < 0 || modelsStart < 0 || !path.endsWith(".json")) {
            return Optional.empty();
        }
        String namespace = path.substring(namespaceStart, namespaceEnd);
        String modelPath = path.substring(modelsStart + "/models/".length(), path.length() - ".json".length());
        try {
            return Optional.of(ModelId.of(namespace, modelPath));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static String namespaceOf(String path) {
        int start = "assets/".length();
        int end = path.indexOf('/', start);
        return end > start ? path.substring(start, end) : "minecraft";
    }

    private static MigrationOperation operationFor(
            PackSnapshot pack,
            PathMapping mapping,
            AssetPathMapper pathMapper,
            VersionSchema targetSchema,
            List<MigrationDiagnostic> diagnostics
    ) throws IOException {
        String sourcePath = mapping.sourcePath();
        String targetPath = mapping.targetPath();
        if (sourcePath.equals("pack.mcmeta")) {
            diagnostics.add(MigrationDiagnostic.info(
                    "PACK_METADATA_REWRITTEN",
                    sourcePath,
                    "pack_format will be updated to " + targetSchema.packFormat()));
            return new MigrationOperation(
                    "REWRITE_PACK_METADATA",
                    sourcePath,
                    targetPath,
                    MigrationClassification.AUTO,
                    1.0,
                    List.of("target-schema-pack-format"),
                    Map.of("packFormat", Integer.toString(targetSchema.packFormat())),
                    false);
        }

        if (sourcePath.endsWith(".json") || sourcePath.endsWith(".mcmeta")) {
            JsonResourceRewriter.RewriteResult rewrite = JsonResourceRewriter.rewrite(pack.read(sourcePath), pathMapper);
            if (rewrite.changed()) {
                return new MigrationOperation(
                        "REWRITE_JSON_AST",
                        sourcePath,
                        targetPath,
                        MigrationClassification.AUTO,
                        0.98,
                        List.of("canonical-texture-reference"),
                        Map.of("targetPath", targetPath),
                        false);
            }
        }

        if (mapping.changed()) {
            return new MigrationOperation(
                    "MOVE_RESOURCE",
                    sourcePath,
                    targetPath,
                    MigrationClassification.AUTO,
                    1.0,
                    List.of("schema-texture-directory"),
                    Map.of("sourcePrefix", sourcePath.substring(0, sourcePath.lastIndexOf('/') + 1),
                            "targetPrefix", targetPath.substring(0, targetPath.lastIndexOf('/') + 1)),
                    true);
        }

        return new MigrationOperation(
                "COPY_RESOURCE",
                sourcePath,
                targetPath,
                MigrationClassification.AUTO,
                1.0,
                List.of("unchanged-resource"),
                Map.of(),
                true);
    }

    private static boolean isExcluded(ResourceCategory category, MigrationRequest request) {
        if (category == null) {
            return false;
        }
        if (request.excludedCategories().contains(category)) {
            return true;
        }
        if (request.includedCategories().isEmpty() || request.includedCategories().contains(category)) {
            return false;
        }
        // Item/block model and blockstate paths are classified as their owning
        // semantic category, so selecting ITEMS or BLOCKS keeps dependencies
        // together instead of producing an inconsistent filtered pack.
        return category != ResourceCategory.MODELS
                || (!request.includedCategories().contains(ResourceCategory.BLOCKS)
                && !request.includedCategories().contains(ResourceCategory.ITEMS));
    }

    private static MigrationPlan buildPlan(
            VersionId sourceVersion,
            VersionId targetVersion,
            DetectionResult detection,
            List<MigrationOperation> operations,
            List<MigrationDiagnostic> diagnostics
    ) {
        return new MigrationPlan(
                sourceVersion,
                targetVersion,
                detection,
                operations,
                List.of(),
                List.of(),
                diagnostics,
                MigrationSummary.from(operations, diagnostics));
    }
}
