package com.packport.core.diff;

import com.packport.core.model.LogicalResource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Compares dependency edges for a pair of already matched resources.
 *
 * <p>Dependency values are intentionally resolved conservatively. A token that maps to more than
 * one resource is left unresolved instead of being guessed. This prevents a directory move or a
 * basename collision from being reported as an automatic graph-preserving rewrite.</p>
 */
final class DependencyGraphDiff {
    private DependencyGraphDiff() {
    }

    static Index index(List<LogicalResource> resources) {
        Map<String, List<Integer>> aliases = new TreeMap<>();
        for (int index = 0; index < resources.size(); index++) {
            for (String alias : aliases(resources.get(index))) {
                aliases.computeIfAbsent(alias, ignored -> new ArrayList<>()).add(index);
            }
        }
        aliases.replaceAll((ignored, values) -> values.stream().distinct().sorted().toList());
        return new Index(aliases);
    }

    static Comparison compare(
            LogicalResource source,
            LogicalResource target,
            Index sourceIndex,
            Index targetIndex,
            Map<Integer, Integer> sourceToTarget
    ) {
        Set<String> sourceTokens = normalizedDependencies(source);
        Set<String> targetTokens = normalizedDependencies(target);
        boolean rawChanged = !sourceTokens.equals(targetTokens);

        Map<Integer, List<String>> sourceResolved = resolveTokens(sourceTokens, sourceIndex);
        Map<Integer, List<String>> targetResolved = resolveTokens(targetTokens, targetIndex);
        Set<String> sourceUnresolved = unresolvedTokens(sourceTokens, sourceIndex);
        Set<String> targetUnresolved = unresolvedTokens(targetTokens, targetIndex);

        List<String> removed = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> entry : sourceResolved.entrySet()) {
            Integer mappedTarget = sourceToTarget.get(entry.getKey());
            if (mappedTarget == null || !targetResolved.containsKey(mappedTarget)) {
                removed.addAll(entry.getValue());
            }
        }
        for (String token : sourceUnresolved) {
            if (!targetUnresolved.contains(token)) {
                removed.add(token);
            }
        }

        Set<Integer> mappedSourceNodes = new TreeSet<>();
        for (Integer sourceNode : sourceResolved.keySet()) {
            Integer targetNode = sourceToTarget.get(sourceNode);
            if (targetNode != null) {
                mappedSourceNodes.add(targetNode);
            }
        }
        List<String> added = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> entry : targetResolved.entrySet()) {
            if (!mappedSourceNodes.contains(entry.getKey())) {
                added.addAll(entry.getValue());
            }
        }
        for (String token : targetUnresolved) {
            if (!sourceUnresolved.contains(token)) {
                added.add(token);
            }
        }

        removed = removed.stream().distinct().sorted().toList();
        added = added.stream().distinct().sorted().toList();
        return new Comparison(rawChanged, !added.isEmpty() || !removed.isEmpty(), added, removed);
    }

    static boolean isReferenceRewrite(
            JsonAstDiff.Operation operation,
            Index sourceIndex,
            Index targetIndex,
            Map<Integer, Integer> sourceToTarget
    ) {
        if (!operation.operation().equals("replace")
                || operation.sourceValue() == null
                || operation.targetValue() == null
                || !operation.sourceValue().isTextual()
                || !operation.targetValue().isTextual()) {
            return false;
        }
        Resolution source = sourceIndex.resolve(operation.sourceValue().textValue());
        Resolution target = targetIndex.resolve(operation.targetValue().textValue());
        return source.unique()
                && target.unique()
                && sourceToTarget.getOrDefault(source.resourceIndex(), -1) == target.resourceIndex();
    }

    private static Map<Integer, List<String>> resolveTokens(Set<String> tokens, Index index) {
        Map<Integer, List<String>> resolved = new TreeMap<>();
        for (String token : tokens) {
            Resolution resolution = index.resolve(token);
            if (resolution.unique()) {
                resolved.computeIfAbsent(resolution.resourceIndex(), ignored -> new ArrayList<>()).add(token);
            }
        }
        resolved.replaceAll((ignored, values) -> values.stream().sorted().toList());
        return resolved;
    }

    private static Set<String> unresolvedTokens(Set<String> tokens, Index index) {
        Set<String> unresolved = new TreeSet<>();
        for (String token : tokens) {
            if (!index.resolve(token).unique()) {
                unresolved.add(token);
            }
        }
        return unresolved;
    }

    private static Set<String> normalizedDependencies(LogicalResource resource) {
        Set<String> result = new TreeSet<>();
        for (String dependency : resource.dependencies()) {
            if (dependency != null && !dependency.isBlank()) {
                result.add(normalize(dependency));
            }
        }
        return result;
    }

    private static Set<String> aliases(LogicalResource resource) {
        Set<String> result = new LinkedHashSet<>();
        addAlias(result, resource.semanticId());

        String path = normalize(resource.physicalPath());
        addPathAliases(result, path, null);
        if (path.startsWith("assets/")) {
            int namespaceStart = "assets/".length();
            int namespaceEnd = path.indexOf('/', namespaceStart);
            if (namespaceEnd > namespaceStart && namespaceEnd + 1 < path.length()) {
                String namespace = path.substring(namespaceStart, namespaceEnd);
                String relative = path.substring(namespaceEnd + 1);
                addPathAliases(result, relative, namespace);
            }
        }
        return result;
    }

    private static void addPathAliases(Set<String> aliases, String path, String namespace) {
        String withoutExtension = removeExtension(path);
        addAlias(aliases, path);
        addAlias(aliases, withoutExtension);
        if (namespace != null) {
            addAlias(aliases, namespace + ":" + path);
            addAlias(aliases, namespace + ":" + withoutExtension);
        }

        int firstSlash = withoutExtension.indexOf('/');
        if (firstSlash >= 0 && firstSlash + 1 < withoutExtension.length()) {
            String suffix = withoutExtension.substring(firstSlash + 1);
            addAlias(aliases, suffix);
            if (namespace != null) {
                addAlias(aliases, namespace + ":" + suffix);
            }
        }

        String singular = withoutExtension
                .replace("textures/blocks/", "textures/block/")
                .replace("textures/items/", "textures/item/")
                .replace("models/blocks/", "models/block/")
                .replace("models/items/", "models/item/");
        addAlias(aliases, singular);
        if (namespace != null) {
            addAlias(aliases, namespace + ":" + singular);
        }
    }

    private static void addAlias(Set<String> aliases, String value) {
        if (value != null && !value.isBlank()) {
            aliases.add(normalize(value));
        }
    }

    private static String normalize(String value) {
        String normalized = value.trim().replace('\\', '/');
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        return normalized;
    }

    private static String removeExtension(String value) {
        int slash = value.lastIndexOf('/');
        int dot = value.lastIndexOf('.');
        return dot > slash ? value.substring(0, dot) : value;
    }

    record Comparison(
            boolean rawChanged,
            boolean graphChanged,
            List<String> added,
            List<String> removed
    ) {
        Comparison {
            added = added == null ? List.of() : List.copyOf(added);
            removed = removed == null ? List.of() : List.copyOf(removed);
        }
    }

    static final class Index {
        private final Map<String, List<Integer>> aliases;

        private Index(Map<String, List<Integer>> aliases) {
            this.aliases = Map.copyOf(aliases);
        }

        Resolution resolve(String dependency) {
            String normalized = normalize(dependency);
            List<Integer> candidates = aliases.getOrDefault(normalized, List.of());
            return candidates.size() == 1
                    ? new Resolution(candidates.get(0), false)
                    : new Resolution(-1, !candidates.isEmpty());
        }
    }

    record Resolution(int resourceIndex, boolean ambiguous) {
        boolean unique() {
            return resourceIndex >= 0 && !ambiguous;
        }
    }
}
