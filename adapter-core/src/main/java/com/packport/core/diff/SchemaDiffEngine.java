package com.packport.core.diff;

import com.packport.core.model.LogicalResource;
import com.packport.core.model.MigrationClassification;
import com.packport.core.model.SchemaChange;
import com.packport.core.model.SchemaChangeType;
import com.packport.core.model.SchemaDiffReport;
import com.packport.core.model.VersionSchema;
import com.packport.core.serialization.JsonCodec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Deterministic, conservative comparison of two version schemas.
 *
 * <p>Matching is accepted only when the selected identity is unique. JSON resources are compared
 * structurally when canonical trees are available, while older schemas continue to use their
 * semantic hash as a conservative fallback. Dependency edges are compared through the same
 * resource matching relation, so a reference to a moved resource is not mistaken for a graph
 * change. A genuinely unknown semantic or graph change remains unclassified.</p>
 */
public final class SchemaDiffEngine {
    private static final Comparator<LogicalResource> RESOURCE_ORDER = Comparator
            .comparing(LogicalResource::physicalPath)
            .thenComparing(LogicalResource::namespace)
            .thenComparing(LogicalResource::semanticId)
            .thenComparing(resource -> resource.category().name())
            .thenComparing(resource -> resource.sourceKind().name())
            .thenComparing(LogicalResource::contentHash)
            .thenComparing(LogicalResource::semanticHash)
            .thenComparing(LogicalResource::contentType)
            .thenComparing(resource -> resource.dependencies().stream().sorted().toList().toString())
            .thenComparing(SchemaDiffEngine::canonicalJsonKey);

    public SchemaDiffReport diff(VersionSchema source, VersionSchema target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");

        List<LogicalResource> sourceResources = sortedResources(source);
        List<LogicalResource> targetResources = sortedResources(target);
        Map<String, List<Integer>> sourceByPath = index(sourceResources, LogicalResource::physicalPath);
        Map<String, List<Integer>> sourceBySemanticId = index(sourceResources, LogicalResource::semanticId);
        Map<String, List<Integer>> sourceBySemanticHash = index(sourceResources, LogicalResource::semanticHash);
        Map<String, List<Integer>> sourceByContentHash = index(sourceResources, LogicalResource::contentHash);
        Map<String, List<Integer>> targetByPath = index(targetResources, LogicalResource::physicalPath);
        Map<String, List<Integer>> targetBySemanticId = index(targetResources, LogicalResource::semanticId);
        Map<String, List<Integer>> targetBySemanticHash = index(targetResources, LogicalResource::semanticHash);
        Map<String, List<Integer>> targetByContentHash = index(targetResources, LogicalResource::contentHash);

        Set<Integer> consumedTargets = new HashSet<>();
        Map<Integer, Integer> sourceToTarget = new HashMap<>();
        Map<Integer, MatchChoice> choices = new HashMap<>();

        for (int sourceIndex = 0; sourceIndex < sourceResources.size(); sourceIndex++) {
            MatchChoice choice = chooseMatch(
                    sourceIndex,
                    sourceResources,
                    targetResources,
                    sourceByPath,
                    sourceBySemanticId,
                    sourceBySemanticHash,
                    sourceByContentHash,
                    targetByPath,
                    targetBySemanticId,
                    targetBySemanticHash,
                    targetByContentHash,
                    consumedTargets);
            choices.put(sourceIndex, choice);
            if (choice.targetIndex() != null) {
                consumedTargets.add(choice.targetIndex());
                sourceToTarget.put(sourceIndex, choice.targetIndex());
            }
        }

        DependencyGraphDiff.Index sourceDependencyIndex = DependencyGraphDiff.index(sourceResources);
        DependencyGraphDiff.Index targetDependencyIndex = DependencyGraphDiff.index(targetResources);
        List<SchemaChange> changes = new ArrayList<>();

        for (int sourceIndex = 0; sourceIndex < sourceResources.size(); sourceIndex++) {
            LogicalResource oldResource = sourceResources.get(sourceIndex);
            MatchChoice choice = choices.get(sourceIndex);
            if (choice.targetIndex() == null) {
                changes.add(unmatchedSourceChange(oldResource, choice.ambiguityEvidence()));
                continue;
            }
            LogicalResource newResource = targetResources.get(choice.targetIndex());
            changes.addAll(matchedChanges(
                    oldResource,
                    newResource,
                    choice,
                    sourceDependencyIndex,
                    targetDependencyIndex,
                    sourceToTarget));
        }

        for (int targetIndex = 0; targetIndex < targetResources.size(); targetIndex++) {
            if (!consumedTargets.contains(targetIndex)) {
                changes.add(unmatchedTargetChange(targetResources.get(targetIndex)));
            }
        }

        changes.sort(Comparator
                .comparing((SchemaChange change) -> change.type().name())
                .thenComparing(SchemaChange::sourcePath)
                .thenComparing(SchemaChange::targetPath)
                .thenComparing(SchemaChange::semanticId)
                .thenComparing(change -> change.classification() == null
                        ? ""
                        : change.classification().name())
                .thenComparing(change -> String.join("|", change.evidence()))
                .thenComparing(SchemaChange::message));
        return SchemaDiffReport.of(source.minecraftVersion(), target.minecraftVersion(), changes);
    }

    private static List<SchemaChange> matchedChanges(
            LogicalResource source,
            LogicalResource target,
            MatchChoice match,
            DependencyGraphDiff.Index sourceDependencyIndex,
            DependencyGraphDiff.Index targetDependencyIndex,
            Map<Integer, Integer> sourceToTarget
    ) {
        boolean pathChanged = !source.physicalPath().equals(target.physicalPath());
        boolean contentChanged = knownDifferent(source.contentHash(), target.contentHash());
        boolean contentKnownSame = sameNonBlank(source.contentHash(), target.contentHash());
        boolean identityChanged = !source.semanticId().equals(target.semanticId());
        boolean contentMove = pathChanged && contentKnownSame;
        boolean identityConflict = identityChanged && !contentMove;
        boolean jsonResource = isJsonResource(source) || isJsonResource(target);
        boolean semanticHashChanged = knownDifferent(source.semanticHash(), target.semanticHash());
        boolean contentHashUnavailable = hashAvailabilityDiffers(source.contentHash(), target.contentHash());
        boolean semanticHashUnavailable = hashAvailabilityDiffers(source.semanticHash(), target.semanticHash());

        JsonAstDiff.Result ast = null;
        if (jsonResource && source.canonicalJson() != null && target.canonicalJson() != null) {
            ast = JsonAstDiff.compare(source.canonicalJson(), target.canonicalJson());
        }

        DependencyGraphDiff.Comparison graph = DependencyGraphDiff.compare(
                source,
                target,
                sourceDependencyIndex,
                targetDependencyIndex,
                sourceToTarget);
        boolean astChanged = ast != null && !ast.equivalent();
        boolean semanticChanged = identityConflict
                || graph.graphChanged()
                || contentHashUnavailable
                || semanticHashUnavailable
                || (jsonResource ? (ast != null ? astChanged : semanticHashChanged) : semanticHashChanged);
        boolean allAstChangesAreReferenceRewrites = astChanged
                && graph.rawChanged()
                && !graph.graphChanged()
                && ast.operations().stream().allMatch(operation -> DependencyGraphDiff.isReferenceRewrite(
                        operation,
                        sourceDependencyIndex,
                        targetDependencyIndex,
                        sourceToTarget));

        if (!pathChanged && !contentChanged && !semanticChanged && !graph.rawChanged()) {
            return List.of();
        }

        TreeSet<String> evidence = new TreeSet<>();
        evidence.add(match.reason());
        if (pathChanged) {
            evidence.add("physical-path-changed");
        }
        if (contentKnownSame) {
            evidence.add("exact-content-hash");
        } else if (contentChanged) {
            evidence.add("content-hash-changed");
        }
        if (jsonResource) {
            if (ast == null) {
                evidence.add("json-ast-unavailable");
                evidence.add("semantic-hash");
                if (semanticHashChanged) {
                    evidence.add("semantic-hash-changed");
                } else if (!contentChanged) {
                    evidence.add("semantic-hash-equivalent");
                }
            } else if (ast.equivalent()) {
                evidence.add("json-ast-equivalent");
                if (semanticHashChanged) {
                    evidence.add("semantic-hash-disagrees");
                }
            } else {
                evidence.add("json-ast-changed");
                for (JsonAstDiff.Operation operation : ast.operations()) {
                    evidence.add("json-pointer:" + displayPointer(operation.pointer()) + ":" + operation.operation());
                }
            }
        }
        if (identityConflict) {
            evidence.add("logical-identity-changed");
        }
        if (contentHashUnavailable) {
            evidence.add("content-hash-unavailable");
        }
        if (semanticHashUnavailable) {
            evidence.add("semantic-hash-unavailable");
        }
        if (graph.rawChanged() && !graph.graphChanged()) {
            evidence.add("dependency-reference-rewrite");
            evidence.add("dependency-graph-preserved");
        }
        if (graph.graphChanged()) {
            for (String dependency : graph.added()) {
                evidence.add("dependency-added:" + dependency);
            }
            for (String dependency : graph.removed()) {
                evidence.add("dependency-removed:" + dependency);
            }
        }

        if (graph.graphChanged() || identityConflict || contentHashUnavailable || semanticHashUnavailable) {
            return List.of(new SchemaChange(
                    SchemaChangeType.SEMANTIC_CHANGED,
                    source.physicalPath(),
                    target.physicalPath(),
                    source.semanticId(),
                    null,
                    0.0,
                    evidence.stream().toList(),
                    "Resource identity or dependency graph changed and requires review."));
        }

        if (semanticChanged) {
            if (allAstChangesAreReferenceRewrites) {
                evidence.add("json-reference-rewrite");
                return List.of(new SchemaChange(
                        SchemaChangeType.SEMANTIC_CHANGED,
                        source.physicalPath(),
                        target.physicalPath(),
                        source.semanticId(),
                        MigrationClassification.AUTO,
                        0.90,
                        evidence.stream().toList(),
                        "JSON semantics changed only through references to graph-preserving resource moves."));
            }
            return List.of(new SchemaChange(
                    SchemaChangeType.SEMANTIC_CHANGED,
                    source.physicalPath(),
                    target.physicalPath(),
                    source.semanticId(),
                    null,
                    0.0,
                    evidence.stream().toList(),
                    "Resource semantics changed and requires review or an explicit migration rule."));
        }

        if (contentChanged) {
            return List.of(new SchemaChange(
                    SchemaChangeType.CONTENT_CHANGED,
                    source.physicalPath(),
                    target.physicalPath(),
                    source.semanticId(),
                    MigrationClassification.AUTO,
                    0.95,
                    evidence.stream().toList(),
                    "Resource content changed while its canonical semantics and dependency graph stayed equivalent."));
        }

        if (pathChanged && contentKnownSame) {
            return List.of(new SchemaChange(
                    SchemaChangeType.MOVED,
                    source.physicalPath(),
                    target.physicalPath(),
                    source.semanticId(),
                    MigrationClassification.AUTO,
                    1.0,
                    evidence.stream().toList(),
                    "Resource moved or was renamed with identical content and preserved dependencies."));
        }

        return List.of(new SchemaChange(
                SchemaChangeType.SEMANTIC_CHANGED,
                source.physicalPath(),
                target.physicalPath(),
                source.semanticId(),
                null,
                0.0,
                evidence.stream().toList(),
                "Resource changed in a way that cannot be classified safely."));
    }

    private static SchemaChange unmatchedSourceChange(LogicalResource resource, List<String> ambiguityEvidence) {
        TreeSet<String> evidence = new TreeSet<>();
        evidence.add("source-only-resource");
        evidence.addAll(ambiguityEvidence);
        return new SchemaChange(
                SchemaChangeType.REMOVED,
                resource.physicalPath(),
                "",
                resource.semanticId(),
                null,
                0.0,
                evidence.stream().toList(),
                ambiguityEvidence.isEmpty()
                        ? "Resource is present only in the source schema and requires review."
                        : "Resource could not be matched uniquely and requires review.");
    }

    private static SchemaChange unmatchedTargetChange(LogicalResource resource) {
        return new SchemaChange(
                SchemaChangeType.ADDED,
                "",
                resource.physicalPath(),
                resource.semanticId(),
                null,
                0.0,
                List.of("target-only-resource"),
                "Resource is present only in the target schema and requires review.");
    }

    private static MatchChoice chooseMatch(
            int sourceIndex,
            List<LogicalResource> sourceResources,
            List<LogicalResource> targetResources,
            Map<String, List<Integer>> sourceByPath,
            Map<String, List<Integer>> sourceBySemanticId,
            Map<String, List<Integer>> sourceBySemanticHash,
            Map<String, List<Integer>> sourceByContentHash,
            Map<String, List<Integer>> targetByPath,
            Map<String, List<Integer>> targetBySemanticId,
            Map<String, List<Integer>> targetBySemanticHash,
            Map<String, List<Integer>> targetByContentHash,
            Set<Integer> consumedTargets
    ) {
        LogicalResource source = sourceResources.get(sourceIndex);
        List<String> ambiguity = new ArrayList<>();
        List<MatchRule> rules = List.of(
                new MatchRule("physical-path", source.physicalPath(), sourceByPath, targetByPath),
                new MatchRule("logical-identity", source.semanticId(), sourceBySemanticId, targetBySemanticId),
                new MatchRule("semantic-hash", source.semanticHash(), sourceBySemanticHash, targetBySemanticHash),
                new MatchRule("content-hash", source.contentHash(), sourceByContentHash, targetByContentHash));

        for (MatchRule rule : rules) {
            if (rule.key() == null || rule.key().isBlank()) {
                continue;
            }
            if (rule.sourceCandidates().getOrDefault(rule.key(), List.of()).size() > 1) {
                ambiguity.add("ambiguous-" + rule.name() + "-source");
                continue;
            }
            List<Integer> candidates = rule.targetCandidates().getOrDefault(rule.key(), List.of());
            if (candidates.size() > 1) {
                ambiguity.add("ambiguous-" + rule.name() + "-candidates:" + candidatePaths(candidates, targetResources));
                continue;
            }
            if (candidates.size() == 1) {
                int candidate = candidates.get(0);
                if (!consumedTargets.contains(candidate)) {
                    return new MatchChoice(candidate, rule.name(), List.of());
                }
                ambiguity.add("target-already-matched:" + targetResources.get(candidate).physicalPath());
            }
        }

        if (!ambiguity.isEmpty()) {
            ambiguity.add("ambiguous-match");
        }
        return new MatchChoice(null, "unmatched", ambiguity.stream().distinct().sorted().toList());
    }

    private static String candidatePaths(List<Integer> candidates, List<LogicalResource> resources) {
        return candidates.stream()
                .map(resources::get)
                .map(LogicalResource::physicalPath)
                .sorted()
                .reduce((left, right) -> left + "|" + right)
                .orElse("");
    }

    private static Map<String, List<Integer>> index(
            List<LogicalResource> resources,
            Function<LogicalResource, String> keyExtractor
    ) {
        Map<String, List<Integer>> result = new HashMap<>();
        for (int index = 0; index < resources.size(); index++) {
            String key = keyExtractor.apply(resources.get(index));
            if (key != null && !key.isBlank()) {
                result.computeIfAbsent(key, ignored -> new ArrayList<>()).add(index);
            }
        }
        result.replaceAll((ignored, values) -> values.stream().sorted().toList());
        return result;
    }

    private static List<LogicalResource> sortedResources(VersionSchema schema) {
        return schema.resources().stream().sorted(RESOURCE_ORDER).toList();
    }

    private static boolean isJsonResource(LogicalResource resource) {
        String path = resource.physicalPath().toLowerCase(Locale.ROOT);
        return "application/json".equalsIgnoreCase(resource.contentType())
                || path.endsWith(".json")
                || path.endsWith(".mcmeta");
    }

    private static boolean sameNonBlank(String left, String right) {
        return left != null && !left.isBlank() && left.equals(right);
    }

    private static boolean knownDifferent(String left, String right) {
        return left != null && !left.isBlank()
                && right != null && !right.isBlank()
                && !left.equals(right);
    }

    private static boolean hashAvailabilityDiffers(String left, String right) {
        return (left == null || left.isBlank()) != (right == null || right.isBlank());
    }

    private static String canonicalJsonKey(LogicalResource resource) {
        if (resource.canonicalJson() == null) {
            return "";
        }
        try {
            return JsonCodec.writeString(resource.canonicalJson());
        } catch (Exception exception) {
            return resource.canonicalJson().toString();
        }
    }

    private static String displayPointer(String pointer) {
        return pointer.isEmpty() ? "/" : pointer;
    }

    private record MatchRule(
            String name,
            String key,
            Map<String, List<Integer>> sourceCandidates,
            Map<String, List<Integer>> targetCandidates
    ) {
    }

    private record MatchChoice(Integer targetIndex, String reason, List<String> ambiguityEvidence) {
        private MatchChoice {
            ambiguityEvidence = ambiguityEvidence == null ? List.of() : List.copyOf(ambiguityEvidence);
        }
    }
}
