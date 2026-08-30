package com.packport.core.conversion;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.packport.core.model.MigrationOperation;
import com.packport.core.model.MigrationPlan;
import com.packport.core.pack.PackMetadataReader;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.planning.AssetPathMapper;
import com.packport.core.planning.JsonResourceRewriter;
import com.packport.core.schema.VersionSchemaProvider;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class PackConverter {
    private final VersionSchemaProvider schemas;

    public PackConverter(VersionSchemaProvider schemas) {
        this.schemas = schemas;
    }

    public void convert(PackSnapshot pack, MigrationPlan plan, Path output) throws IOException {
        if (plan.hasErrors()) {
            throw new IllegalArgumentException("Cannot convert a plan containing errors");
        }
        if (output.toAbsolutePath().normalize().equals(pack.source().toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("Output path must differ from source pack path");
        }
        Path absoluteOutput = output.toAbsolutePath().normalize();
        Path parent = absoluteOutput.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = absoluteOutput.resolveSibling(absoluteOutput.getFileName() + ".tmp");
        Files.deleteIfExists(temporary);

        try (OutputStream outputStream = Files.newOutputStream(temporary);
             ZipOutputStream zip = new ZipOutputStream(outputStream)) {
            plan.operations().stream()
                    .sorted(Comparator.comparing(MigrationOperation::targetPath))
                    .forEach(operation -> {
                        try {
                            byte[] bytes = bytesFor(pack, plan, operation);
                            ZipEntry entry = new ZipEntry(operation.targetPath());
                            entry.setTime(0L);
                            zip.putNextEntry(entry);
                            zip.write(bytes);
                            zip.closeEntry();
                        } catch (IOException exception) {
                            throw new ConversionException(exception);
                        }
                    });
        } catch (ConversionException exception) {
            Files.deleteIfExists(temporary);
            throw exception.ioException;
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(temporary);
            throw exception;
        }

        try {
            Files.move(temporary, absoluteOutput, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(temporary, absoluteOutput, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private byte[] bytesFor(PackSnapshot pack, MigrationPlan plan, MigrationOperation operation) throws IOException {
        if (operation.type().equals("REWRITE_PACK_METADATA")) {
            int packFormat = Integer.parseInt(operation.parameters().get("packFormat"));
            return PackMetadataReader.withPackFormatAndProvenance(
                    pack,
                    packFormat,
                    plan.sourceVersion(),
                    plan.targetVersion());
        }
        byte[] source = pack.read(operation.sourcePath());
        if (!operation.type().equals("REWRITE_JSON_AST")) {
            return source;
        }
        if (plan.sourceVersion() == null) {
            return source;
        }
        AssetPathMapper mapper = new AssetPathMapper(
                schemas.load(plan.sourceVersion()),
                schemas.load(plan.targetVersion()));
        return JsonResourceRewriter.rewrite(source, mapper).bytes();
    }

    private static final class ConversionException extends RuntimeException {
        private final IOException ioException;

        private ConversionException(IOException ioException) {
            super(ioException);
            this.ioException = ioException;
        }
    }
}
