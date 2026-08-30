package com.packport.runtime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Framework-free offline unit tests for the common runtime contract.
 *
 * <p>This class remains executable with only the JDK even though the module is
 * also wrapped by a root Gradle/JUnit test. It throws AssertionError on
 * failure and prints one success line on completion.</p>
 */
public final class RuntimeContractTest {
    private RuntimeContractTest() {
    }

    public static void main(String[] args) throws Exception {
        immutablePackTakesADeepSnapshot();
        lookupAndListingAreDeterministic();
        diagnosticsAreImmutableAndCollectable();
        resourceIdsRejectAmbiguousPaths();
        packMetadataHasExplicitCompatibilitySemantics();
        System.out.println("RuntimeContractTest: OK");
    }

    private static void immutablePackTakesADeepSnapshot() throws Exception {
        ResourceId id = ResourceId.of("minecraft", "textures/block/stone.png");
        byte[] source = new byte[]{1, 2, 3};
        Map<ResourceId, byte[]> input = new HashMap<>();
        input.put(id, source);

        ImmutableVirtualResourcePack pack = new ImmutableVirtualResourcePack("test", input);
        source[0] = 9;
        input.clear();

        VirtualResource resource = pack.lookup(id).orElseThrow();
        expect(java.util.Arrays.equals(new byte[]{1, 2, 3}, resource.copyBytes()), "pack must deep-copy input bytes");
        byte[] returned = resource.copyBytes();
        returned[1] = 8;
        expect(java.util.Arrays.equals(new byte[]{1, 2, 3}, resource.copyBytes()), "copyBytes must be defensive");
        expect(resource.length() == 3, "resource length must remain stable");
        expect(resource.openStream().read() == 1, "openStream must return the original snapshot");
        expect(pack.readOnly(), "pack must advertise read-only semantics");
    }

    private static void lookupAndListingAreDeterministic() {
        ResourceId stone = ResourceId.of("minecraft", "textures/block/stone.png");
        ResourceId dirt = ResourceId.of("minecraft", "textures/block/dirt.png");
        ResourceId sword = ResourceId.of("minecraft", "textures/item/diamond_sword.png");
        ResourceId other = ResourceId.of("example", "textures/block/stone.png");
        ImmutableVirtualResourcePack pack = new ImmutableVirtualResourcePack("test", Map.of(
                stone, new byte[]{1},
                dirt, new byte[]{2},
                sword, new byte[]{3},
                other, new byte[]{4}
        ));

        expect(pack.lookup(stone).isPresent(), "existing lookup must succeed");
        expect(pack.lookup(ResourceId.of("minecraft", "missing.json")).isEmpty(), "missing lookup must be empty");
        expect(pack.list("minecraft", "textures/block").equals(List.of(dirt, stone)), "listing must be sorted and prefix-scoped");
        expect(pack.list("minecraft", "").equals(List.of(dirt, stone, sword)), "namespace listing must be sorted");
        expect(pack.list("example", "textures").equals(List.of(other)), "namespace isolation must hold");
        expect(pack.namespaces().equals(java.util.Set.of("example", "minecraft")),
                "namespace discovery must be deterministic");
    }

    private static void diagnosticsAreImmutableAndCollectable() {
        RuntimeDiagnostic diagnostic = RuntimeDiagnostic.error(
                "TEST_ERROR",
                "broken resource",
                "minecraft:textures/block/stone.png",
                Map.of("phase", "lookup")
        );
        RuntimeDiagnosticReport report = RuntimeDiagnosticReport.of(diagnostic);
        expect(report.hasErrors(), "error report must report hasErrors");
        expect(report.diagnostics().size() == 1, "report must contain one diagnostic");
        expectThrows(UnsupportedOperationException.class, () -> report.diagnostics().add(diagnostic));
        expectThrows(UnsupportedOperationException.class, () -> diagnostic.context().put("x", "y"));

        CollectingRuntimeDiagnosticSink sink = new CollectingRuntimeDiagnosticSink();
        sink.report(RuntimeDiagnostic.info("TEST_INFO", "started"));
        sink.report(diagnostic);
        expect(sink.snapshot().diagnostics().size() == 2, "sink snapshot must preserve diagnostics");
        sink.clear();
        expect(sink.snapshot().diagnostics().isEmpty(), "sink clear must affect only future snapshots");
        expect(report.diagnostics().size() == 1, "previous report must remain immutable");
    }

    private static void resourceIdsRejectAmbiguousPaths() {
        expectThrows(IllegalArgumentException.class, () -> ResourceId.parse("minecraft:../secret"));
        expectThrows(IllegalArgumentException.class, () -> ResourceId.parse("Minecraft:textures/a"));
        expectThrows(IllegalArgumentException.class, () -> ResourceId.parse("minecraft:textures//a"));
        expectThrows(IllegalArgumentException.class, () -> ResourceId.parse("minecraft:textures\\a"));
    }

    private static void packMetadataHasExplicitCompatibilitySemantics() {
        ResourceId id = ResourceId.of("minecraft", "pack.mcmeta");
        Map<ResourceId, byte[]> resources = Map.of(id, new byte[]{1});

        ImmutableVirtualResourcePack ordinary = new ImmutableVirtualResourcePack("ordinary", resources);
        expect(ordinary.metadata().origin() == ResourcePackOrigin.ORDINARY,
                "packs without metadata must remain ordinary");
        expect(!ordinary.metadata().suppressVanillaIncompatibilityOverlay(),
                "ordinary packs must retain vanilla compatibility behavior");
        expect(ordinary.metadata().sourceMinecraftVersion().isEmpty(),
                "ordinary packs must not invent a source version");

        VirtualResourcePackMetadata adapted = VirtualResourcePackMetadata.packportAdaptedFrom("1.8.9");
        ImmutableVirtualResourcePack pack = new ImmutableVirtualResourcePack("adapted", resources, adapted);
        expect(pack.metadata().equals(adapted), "pack must retain immutable metadata");
        expect(pack.metadata().origin() == ResourcePackOrigin.PACKPORT_ADAPTED,
                "adapted packs must identify their origin");
        expect(pack.metadata().suppressVanillaIncompatibilityOverlay(),
                "adapted packs must request suppression of the vanilla overlay");
        expect(pack.metadata().sourceMinecraftVersion().orElseThrow().value().equals("1.8.9"),
                "adapted packs must expose their original Minecraft version");

        expect(VirtualResourcePackMetadata.packportAdapted().sourceMinecraftVersion().isEmpty(),
                "unknown source versions must remain optional");
        expectThrows(IllegalArgumentException.class, () -> MinecraftVersion.of("1.8.9/unsafe"));
        expectThrows(IllegalArgumentException.class, () -> MinecraftVersion.of("not-a-version"));
        expectThrows(IllegalArgumentException.class, () -> MinecraftVersion.of("1.8.9-"));
        expect(MinecraftVersion.of("24w14a").value().equals("24w14a"),
                "snapshot versions must be valid source versions");
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static <T extends Throwable> void expectThrows(Class<T> type, ThrowingRunnable action) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) {
                return;
            }
            throw new AssertionError("Expected " + type.getName() + " but got " + thrown, thrown);
        }
        throw new AssertionError("Expected " + type.getName() + " to be thrown");
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
