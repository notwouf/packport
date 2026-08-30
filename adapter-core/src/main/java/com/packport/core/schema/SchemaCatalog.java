package com.packport.core.schema;

import com.packport.core.model.VersionId;
import com.packport.core.model.VersionSchema;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class SchemaCatalog implements VersionSchemaProvider {
    private final Map<String, VersionSchema> schemas;

    private SchemaCatalog(Map<String, VersionSchema> schemas) {
        this.schemas = Map.copyOf(schemas);
    }

    public static SchemaCatalog builtIn() {
        Map<String, VersionSchema> schemas = new TreeMap<>();
        for (String version : new String[]{"1.7.10", "1.8.9", "1.12.2", "1.14.4", "1.21.4"}) {
            schemas.put(version, readResource(version));
        }
        return new SchemaCatalog(schemas);
    }

    @Override
    public VersionSchema load(VersionId version) {
        VersionSchema schema = schemas.get(version.value());
        if (schema == null) {
            throw new IllegalArgumentException(
                    "No schema is available for " + version.value() + ". Available schemas: " + schemas.keySet());
        }
        return schema;
    }

    public Set<String> availableVersions() {
        return schemas.keySet();
    }

    private static VersionSchema readResource(String version) {
        String resource = "/schemas/" + version + ".schema.json";
        try (InputStream input = SchemaCatalog.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Missing built-in schema resource: " + resource);
            }
            return JsonCodec.mapper().readValue(input, VersionSchema.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load built-in schema: " + resource, exception);
        }
    }
}
