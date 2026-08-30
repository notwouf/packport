package com.packport.ingest;

import com.packport.core.model.VersionSchema;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SchemaFileCodec {
    private SchemaFileCodec() {
    }

    public static VersionSchema read(Path path) throws IOException {
        return JsonCodec.read(Files.readAllBytes(path), VersionSchema.class);
    }

    public static void write(VersionSchema schema, Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (absolute.getParent() != null) {
            Files.createDirectories(absolute.getParent());
        }
        Files.write(absolute, JsonCodec.writeBytes(schema));
    }
}
