package com.packport.core.diff;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Small, dependency-free JSON tree differ used by the schema diff engine.
 *
 * <p>The result is deliberately structural rather than textual: object key order is ignored,
 * array order is preserved, and every operation carries an RFC 6901 JSON pointer. The class is
 * package-private because the public schema contract remains {@code SchemaDiffReport}.</p>
 */
final class JsonAstDiff {
    private JsonAstDiff() {
    }

    static Result compare(JsonNode source, JsonNode target) {
        List<Operation> operations = new ArrayList<>();
        compareNodes(source, target, "", operations);
        operations.sort(Comparator
                .comparing(Operation::pointer)
                .thenComparing(Operation::operation)
                .thenComparing(operation -> valueKey(operation.sourceValue()))
                .thenComparing(operation -> valueKey(operation.targetValue())));
        return new Result(operations.isEmpty(), operations);
    }

    private static void compareNodes(JsonNode source, JsonNode target, String pointer, List<Operation> operations) {
        if (source == null || source.isMissingNode()) {
            if (target != null && !target.isMissingNode()) {
                operations.add(Operation.add(pointer, target));
            }
            return;
        }
        if (target == null || target.isMissingNode()) {
            operations.add(Operation.remove(pointer, source));
            return;
        }
        if (source.equals(target)) {
            return;
        }

        if (source.isObject() && target.isObject()) {
            Set<String> fields = new TreeSet<>();
            source.fieldNames().forEachRemaining(fields::add);
            target.fieldNames().forEachRemaining(fields::add);
            for (String field : fields) {
                String childPointer = pointer + "/" + escape(field);
                compareNodes(source.get(field), target.get(field), childPointer, operations);
            }
            return;
        }

        if (source.isArray() && target.isArray()) {
            int commonSize = Math.min(source.size(), target.size());
            for (int index = 0; index < commonSize; index++) {
                compareNodes(source.get(index), target.get(index), pointer + "/" + index, operations);
            }
            for (int index = commonSize; index < source.size(); index++) {
                operations.add(Operation.remove(pointer + "/" + index, source.get(index)));
            }
            for (int index = commonSize; index < target.size(); index++) {
                operations.add(Operation.add(pointer + "/" + index, target.get(index)));
            }
            return;
        }

        operations.add(Operation.replace(pointer, source, target));
    }

    private static String escape(String field) {
        return field.replace("~", "~0").replace("/", "~1");
    }

    private static String valueKey(JsonNode value) {
        return value == null ? "" : value.toString();
    }

    record Result(boolean equivalent, List<Operation> operations) {
        Result {
            operations = operations == null ? List.of() : List.copyOf(operations);
        }
    }

    record Operation(String operation, String pointer, JsonNode sourceValue, JsonNode targetValue) {
        Operation {
            sourceValue = sourceValue == null ? null : sourceValue.deepCopy();
            targetValue = targetValue == null ? null : targetValue.deepCopy();
        }

        static Operation add(String pointer, JsonNode value) {
            return new Operation("add", pointer, null, value);
        }

        static Operation remove(String pointer, JsonNode value) {
            return new Operation("remove", pointer, value, null);
        }

        static Operation replace(String pointer, JsonNode sourceValue, JsonNode targetValue) {
            return new Operation("replace", pointer, sourceValue, targetValue);
        }
    }
}
