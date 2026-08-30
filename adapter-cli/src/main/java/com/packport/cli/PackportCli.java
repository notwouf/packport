package com.packport.cli;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.packport.core.conversion.PackConverter;
import com.packport.core.detection.DefaultSourceVersionDetector;
import com.packport.core.detection.SourceVersionDetector;
import com.packport.core.diff.SchemaDiffEngine;
import com.packport.core.model.DetectionResult;
import com.packport.core.model.MigrationPlan;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.planning.DefaultMigrationPlanner;
import com.packport.core.planning.MigrationRequest;
import com.packport.core.planning.MigrationPlanner;
import com.packport.core.schema.SchemaCatalog;
import com.packport.core.serialization.JsonCodec;
import com.packport.ingest.SchemaFileCodec;
import com.packport.ingest.SchemaIngestRequest;
import com.packport.ingest.SchemaIngestor;
import com.packport.ingest.MinecraftArtifactClient;
import com.packport.ingest.OfficialVersionIngestor;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public final class PackportCli {
    private PackportCli() {
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || isHelp(args[0])) {
            printUsage(out);
            return 0;
        }

        try {
            return switch (args[0]) {
                case "detect" -> detect(parseOptions(args, 1), out);
                case "plan" -> plan(parseOptions(args, 1), out);
                case "convert" -> convert(parseOptions(args, 1), out);
                case "ingest" -> ingest(parseOptions(args, 1), out);
                case "ingest-official" -> ingestOfficial(parseOfficialOptions(args, 1), out);
                case "diff" -> diff(parseDiffOptions(args, 1), out);
                default -> {
                    err.println("Unknown command: " + args[0]);
                    printUsage(err);
                    yield 2;
                }
            };
        } catch (Exception exception) {
            err.println("packport: " + exception.getMessage());
            return 2;
        }
    }

    private static int detect(Options options, PrintStream out) throws IOException, JsonProcessingException {
        requirePack(options);
        PackSnapshot pack = PackSnapshot.load(options.packPath());
        SourceVersionDetector detector = new DefaultSourceVersionDetector();
        DetectionResult result = detector.detect(pack);
        if (options.sourceVersion() != null) {
            result = result.withOverride(options.sourceVersion());
        }
        out.print(JsonCodec.writeString(result));
        out.println();
        return 0;
    }

    private static int plan(Options options, PrintStream out) throws IOException, JsonProcessingException {
        requirePack(options);
        VersionId target = requireTarget(options);
        MigrationPlan plan = createPlanner().plan(new MigrationRequest(
                options.packPath(),
                target,
                options.sourceVersion(),
                options.includedCategories(),
                options.excludedCategories()));
        String json = JsonCodec.writeString(plan);
        writeReport(options.reportPath(), json);
        out.print(json);
        out.println();
        return plan.hasErrors() ? 3 : 0;
    }

    private static int convert(Options options, PrintStream out) throws IOException, JsonProcessingException {
        requirePack(options);
        VersionId target = requireTarget(options);
        if (options.outputPath() == null) {
            throw new IllegalArgumentException("convert requires --output <zip>");
        }
        MigrationPlan plan = createPlanner().plan(new MigrationRequest(
                options.packPath(),
                target,
                options.sourceVersion(),
                options.includedCategories(),
                options.excludedCategories()));
        if (plan.hasErrors()) {
            String json = JsonCodec.writeString(plan);
            writeReport(options.reportPath(), json);
            out.print(json);
            out.println();
            return 3;
        }

        PackSnapshot pack = PackSnapshot.load(options.packPath());
        new PackConverter(SchemaCatalog.builtIn()).convert(pack, plan, options.outputPath());
        String json = JsonCodec.writeString(new ConversionReport(options.outputPath().toString(), plan));
        writeReport(options.reportPath(), json);
        out.print(json);
        out.println();
        return 0;
    }

    private static int ingest(Options options, PrintStream out) throws IOException, JsonProcessingException {
        requirePack(options);
        if (options.schemaVersion() == null) {
            throw new IllegalArgumentException("ingest requires --version <minecraft-version>");
        }
        if (options.outputPath() == null) {
            throw new IllegalArgumentException("ingest requires --output <schema.json>");
        }
        var schema = new SchemaIngestor().ingest(new SchemaIngestRequest(
                options.schemaVersion(),
                VersionKind.RELEASE,
                options.packFormat() == null ? 0 : options.packFormat(),
                options.packPath(),
                options.sourceLabel() == null ? "cli-input" : options.sourceLabel()));
        SchemaFileCodec.write(schema, options.outputPath());
        out.print(JsonCodec.writeString(schema));
        out.println();
        return 0;
    }

    private static int diff(DiffOptions options, PrintStream out) throws IOException, JsonProcessingException {
        var source = SchemaFileCodec.read(options.sourceSchema());
        var target = SchemaFileCodec.read(options.targetSchema());
        var report = new SchemaDiffEngine().diff(source, target);
        String json = JsonCodec.writeString(report);
        writeReport(options.reportPath(), json);
        out.print(json);
        out.println();
        return report.hasUnclassifiedChanges() ? 3 : 0;
    }

    private static int ingestOfficial(OfficialOptions options, PrintStream out)
            throws IOException, JsonProcessingException {
        Path cache = options.cacheDirectory() == null
                ? Path.of(".packport-cache")
                : options.cacheDirectory();
        var schema = new OfficialVersionIngestor(new MinecraftArtifactClient(cache))
                .ingest(options.version(), options.refreshManifest());
        if (options.outputPath() != null) {
            SchemaFileCodec.write(schema, options.outputPath());
        }
        out.print(JsonCodec.writeString(schema));
        out.println();
        return 0;
    }

    private static MigrationPlanner createPlanner() {
        SchemaCatalog catalog = SchemaCatalog.builtIn();
        return new DefaultMigrationPlanner(catalog, new DefaultSourceVersionDetector());
    }

    private static void writeReport(Path reportPath, String json) throws IOException {
        if (reportPath == null) {
            return;
        }
        Path absolute = reportPath.toAbsolutePath().normalize();
        if (absolute.getParent() != null) {
            Files.createDirectories(absolute.getParent());
        }
        Files.writeString(absolute, json + System.lineSeparator());
    }

    private static void requirePack(Options options) {
        if (options.packPath() == null) {
            throw new IllegalArgumentException("a pack path is required");
        }
    }

    private static VersionId requireTarget(Options options) {
        if (options.targetVersion() == null) {
            throw new IllegalArgumentException("--target <minecraft-version> is required");
        }
        return options.targetVersion();
    }

    private static Options parseOptions(String[] args, int offset) {
        Path pack = null;
        VersionId source = null;
        VersionId target = null;
        VersionId schemaVersion = null;
        Path output = null;
        Path report = null;
        Integer packFormat = null;
        String sourceLabel = null;
        Set<ResourceCategory> include = EnumSet.noneOf(ResourceCategory.class);
        Set<ResourceCategory> exclude = EnumSet.noneOf(ResourceCategory.class);

        int index = offset;
        while (index < args.length) {
            String argument = args[index];
            if (argument.equals("--help") || argument.equals("-h")) {
                printUsage(System.out);
                return new Options(null, null, null, null, null, null, null, null, Set.of(), Set.of());
            }
            if (argument.equals("--source")) {
                source = VersionId.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--target")) {
                target = VersionId.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--version")) {
                schemaVersion = VersionId.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--pack-format")) {
                packFormat = Integer.parseInt(nextValue(args, ++index, argument));
            } else if (argument.equals("--source-label")) {
                sourceLabel = nextValue(args, ++index, argument);
            } else if (argument.equals("--output")) {
                output = Path.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--report")) {
                report = Path.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--include")) {
                include.addAll(parseCategories(nextValue(args, ++index, argument)));
            } else if (argument.equals("--exclude")) {
                exclude.addAll(parseCategories(nextValue(args, ++index, argument)));
            } else if (argument.startsWith("-")) {
                throw new IllegalArgumentException("unknown option: " + argument);
            } else if (pack == null) {
                pack = Path.of(argument);
            } else {
                throw new IllegalArgumentException("unexpected argument: " + argument);
            }
            index++;
        }
        return new Options(pack, source, target, schemaVersion, packFormat, sourceLabel, output, report, include, exclude);
    }

    private static DiffOptions parseDiffOptions(String[] args, int offset) {
        Path source = null;
        Path target = null;
        Path report = null;
        for (int index = offset; index < args.length; index++) {
            String argument = args[index];
            if (argument.equals("--report") || argument.equals("--output")) {
                report = Path.of(nextValue(args, ++index, argument));
            } else if (argument.startsWith("-")) {
                throw new IllegalArgumentException("unknown option: " + argument);
            } else if (source == null) {
                source = Path.of(argument);
            } else if (target == null) {
                target = Path.of(argument);
            } else {
                throw new IllegalArgumentException("unexpected argument: " + argument);
            }
        }
        if (source == null || target == null) {
            throw new IllegalArgumentException("diff requires <source-schema> <target-schema>");
        }
        return new DiffOptions(source, target, report);
    }

    private static OfficialOptions parseOfficialOptions(String[] args, int offset) {
        VersionId version = null;
        Path cache = null;
        Path output = null;
        boolean refresh = false;
        for (int index = offset; index < args.length; index++) {
            String argument = args[index];
            if (argument.equals("--cache")) {
                cache = Path.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--output")) {
                output = Path.of(nextValue(args, ++index, argument));
            } else if (argument.equals("--refresh-manifest")) {
                refresh = true;
            } else if (argument.startsWith("-")) {
                throw new IllegalArgumentException("unknown option: " + argument);
            } else if (version == null) {
                version = VersionId.of(argument);
            } else {
                throw new IllegalArgumentException("unexpected argument: " + argument);
            }
        }
        if (version == null) {
            throw new IllegalArgumentException("ingest-official requires <minecraft-version>");
        }
        return new OfficialOptions(version, cache, output, refresh);
    }

    private static String nextValue(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException(option + " requires a value");
        }
        return args[index];
    }

    private static Set<ResourceCategory> parseCategories(String value) {
        EnumSet<ResourceCategory> categories = EnumSet.noneOf(ResourceCategory.class);
        Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(token -> !token.isEmpty())
                .map(token -> token.toUpperCase(Locale.ROOT))
                .map(ResourceCategory::valueOf)
                .forEach(categories::add);
        return categories;
    }

    private static boolean isHelp(String argument) {
        return argument.equals("--help") || argument.equals("-h");
    }

    private static void printUsage(PrintStream out) {
        out.println("Universal Minecraft Resource Pack Adapter - offline CLI");
        out.println();
        out.println("Usage:");
        out.println("  packport detect <pack> [--source <version>]");
        out.println("  packport plan <pack> --target <version> [options]");
        out.println("  packport convert <pack> --target <version> --output <zip> [options]");
        out.println("  packport ingest <pack> --version <version> [--pack-format <n>] --output <schema.json>");
        out.println("  packport ingest-official <version> [--cache <dir>] [--output <schema.json>]");
        out.println("  packport diff <source-schema> <target-schema> [--report <path>]");
        out.println();
        out.println("Options:");
        out.println("  --source <version>  Override source version detection");
        out.println("  --target <version>  Target schema version");
        out.println("  --version <version> Version being ingested");
        out.println("  --pack-format <n>   Resource pack format for ingestion");
        out.println("  --source-label <id> Stable provenance label for ingestion");
        out.println("  --cache <dir>        Official artifact cache directory");
        out.println("  --refresh-manifest   Refresh the cached official version manifest");
        out.println("  --output <path>      Converted ZIP path");
        out.println("  --report <path>      Write the JSON report to a file");
        out.println("  --include <A,B>      Include only semantic categories");
        out.println("  --exclude <A,B>      Exclude semantic categories");
    }

    private record Options(
            Path packPath,
            VersionId sourceVersion,
            VersionId targetVersion,
            VersionId schemaVersion,
            Integer packFormat,
            String sourceLabel,
            Path outputPath,
            Path reportPath,
            Set<ResourceCategory> includedCategories,
            Set<ResourceCategory> excludedCategories
    ) {
    }

    private record ConversionReport(String output, MigrationPlan plan) {
    }

    private record DiffOptions(Path sourceSchema, Path targetSchema, Path reportPath) {
    }

    private record OfficialOptions(
            VersionId version,
            Path cacheDirectory,
            Path outputPath,
            boolean refreshManifest
    ) {
    }
}
