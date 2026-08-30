package com.packport.fabric;

import com.packport.runtime.CollectingRuntimeDiagnosticSink;
import com.packport.runtime.ImmutableVirtualResourcePack;
import com.packport.runtime.ResourceId;
import com.packport.runtime.RuntimeDiagnostic;
import com.packport.runtime.RuntimeDiagnosticCodes;
import com.packport.runtime.RuntimeDiagnosticReport;
import com.packport.runtime.VirtualResourcePack;
import com.packport.runtime.VirtualResourcePackMetadata;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Framework-free offline tests for Fabric orchestration and failure reporting. */
public final class FabricRuntimeAdapterTest {
    private FabricRuntimeAdapterTest() {
    }

    public static void main(String[] args) {
        lifecycleAndLookupAreSeparatedFromFabricApis();
        adaptedPackPresentationReachesTheNativeBoundary();
        failedInstallationIsReportedAndRolledBack();
        System.out.println("FabricRuntimeAdapterTest: OK");
    }

    private static void lifecycleAndLookupAreSeparatedFromFabricApis() {
        ResourceId resourceId = ResourceId.of("minecraft", "textures/block/stone.png");
        VirtualResourcePack pack = new ImmutableVirtualResourcePack("test", Map.of(resourceId, new byte[]{4, 2}));
        FakePackBridge packBridge = new FakePackBridge();
        FakeReloadBridge reloadBridge = new FakeReloadBridge();
        CollectingRuntimeDiagnosticSink sink = new CollectingRuntimeDiagnosticSink();

        FabricRuntimeAdapter adapter = new FabricRuntimeAdapter(pack, packBridge, reloadBridge, sink::report);
        adapter.start();
        adapter.start();
        expect(adapter.started(), "adapter should be started");
        expect(packBridge.installCount == 1, "start must be idempotent");
        expect(reloadBridge.registerCount == 1, "reload registration must be idempotent");
        expect(packBridge.installedMetadata.origin() == com.packport.runtime.ResourcePackOrigin.ORDINARY,
                "ordinary packs must reach Fabric with ordinary metadata");
        expect(!packBridge.installedMetadata.suppressVanillaIncompatibilityOverlay(),
                "ordinary packs must not suppress the vanilla overlay");
        expect(adapter.lookup("minecraft", "textures/block/stone.png").orElseThrow().length() == 2,
                "lookup should delegate to the common pack");
        expect(adapter.list("minecraft", "textures").equals(List.of(resourceId)),
                "listing should delegate to the common pack");

        reloadBridge.listener.onReloadStarted();
        reloadBridge.listener.onReloadCompleted(RuntimeDiagnosticReport.of(
                RuntimeDiagnostic.warning("TEST_WARNING", "fixture warning", resourceId.toString())
        ));
        expect(sink.snapshot().diagnostics().stream().anyMatch(d -> d.code().equals("TEST_WARNING")),
                "reload diagnostics should reach the Fabric diagnostics boundary");

        expect(adapter.lookup("minecraft", "../outside").isEmpty(), "invalid lookup must be rejected");
        expect(sink.snapshot().diagnostics().stream().anyMatch(
                        d -> d.code().equals(RuntimeDiagnosticCodes.INVALID_RESOURCE_ID)),
                "invalid lookup must emit a structured diagnostic");

        adapter.close();
        adapter.close();
        expect(!adapter.started(), "adapter should be stopped after close");
        expect(packBridge.closed, "resource registration should be closed");
        expect(reloadBridge.closed, "reload registration should be closed");
        expectThrows(IllegalStateException.class, adapter::start);
    }

    private static void adaptedPackPresentationReachesTheNativeBoundary() {
        ResourceId resourceId = ResourceId.of("minecraft", "pack.mcmeta");
        VirtualResourcePackMetadata metadata = VirtualResourcePackMetadata.packportAdaptedFrom("1.7.10");
        VirtualResourcePack pack = new ImmutableVirtualResourcePack(
                "adapted",
                Map.of(resourceId, new byte[]{1}),
                metadata
        );
        FakePackBridge packBridge = new FakePackBridge();
        FakeReloadBridge reloadBridge = new FakeReloadBridge();
        FabricRuntimeAdapter adapter = new FabricRuntimeAdapter(pack, packBridge, reloadBridge, diagnostic -> {
        });

        expect(adapter.packMetadata().equals(metadata), "adapter must expose its stable metadata snapshot");
        adapter.start();
        expect(packBridge.installedMetadata.equals(metadata),
                "Fabric bridge must receive the pack presentation metadata");
        expect(packBridge.installedMetadata.suppressVanillaIncompatibilityOverlay(),
                "adapted metadata must request suppression at the native boundary");
        expect(packBridge.installedMetadata.sourceMinecraftVersion().orElseThrow().value().equals("1.7.10"),
                "native boundary must receive the original source version");
        adapter.close();
    }

    private static void failedInstallationIsReportedAndRolledBack() {
        ResourceId resourceId = ResourceId.of("minecraft", "textures/block/stone.png");
        VirtualResourcePack pack = new ImmutableVirtualResourcePack("test", Map.of(resourceId, new byte[]{1}));
        FakePackBridge packBridge = new FakePackBridge();
        FakeReloadBridge reloadBridge = new FakeReloadBridge();
        reloadBridge.failure = new IllegalStateException("test bridge failure");
        CollectingRuntimeDiagnosticSink sink = new CollectingRuntimeDiagnosticSink();
        FabricRuntimeAdapter adapter = new FabricRuntimeAdapter(pack, packBridge, reloadBridge, sink::report);

        expectThrows(IllegalStateException.class, adapter::start);
        expect(!adapter.started(), "failed start must leave adapter stopped");
        expect(packBridge.closed, "failed start must roll back resource registration");
        expect(sink.snapshot().diagnostics().stream().anyMatch(
                        d -> d.code().equals(RuntimeDiagnosticCodes.BRIDGE_INSTALL_FAILED)),
                "failed start must emit an install diagnostic");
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

    private static final class FakePackBridge implements FabricResourcePackBridge {
        private int installCount;
        private boolean closed;
        private VirtualResourcePackMetadata installedMetadata;

        @Override
        public Registration install(VirtualResourcePack pack, VirtualResourcePackMetadata metadata) {
            installCount++;
            installedMetadata = metadata;
            return () -> closed = true;
        }
    }

    private static final class FakeReloadBridge implements FabricReloadBridge {
        private int registerCount;
        private boolean closed;
        private Listener listener;
        private RuntimeException failure;

        @Override
        public Registration register(Listener listener) {
            registerCount++;
            if (failure != null) {
                throw failure;
            }
            this.listener = listener;
            return () -> closed = true;
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run();
    }
}
