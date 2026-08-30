package com.packport.fabric;

import com.packport.runtime.RuntimeDiagnostic;
import com.packport.runtime.RuntimeDiagnosticCodes;
import com.packport.runtime.RuntimeDiagnosticReport;
import com.packport.runtime.ResourceId;
import com.packport.runtime.VirtualResource;
import com.packport.runtime.VirtualResourcePack;
import com.packport.runtime.VirtualResourcePackMetadata;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Loader-neutral orchestration for the Fabric runtime integration.
 *
 * <p>This class owns lifecycle ordering only. It does not know whether the
 * concrete Fabric bridge uses a resource-pack provider, a mixin, or a future
 * official API.</p>
 */
public final class FabricRuntimeAdapter implements AutoCloseable {
    private final VirtualResourcePack pack;
    private final VirtualResourcePackMetadata metadata;
    private final FabricResourcePackBridge resourcePackBridge;
    private final FabricReloadBridge reloadBridge;
    private final FabricDiagnosticsBridge diagnostics;
    private final FabricReloadBridge.Listener reloadListener = new FabricReloadBridge.Listener() {
        @Override
        public void onReloadStarted() {
            diagnostics.publish(RuntimeDiagnostic.info("RUNTIME_RELOAD_STARTED", "Packport resource reload started"));
        }

        @Override
        public void onReloadCompleted(RuntimeDiagnosticReport report) {
            if (report != null) {
                report.diagnostics().forEach(diagnostics::publish);
            }
        }
    };

    private FabricResourcePackBridge.Registration resourcePackRegistration;
    private FabricReloadBridge.Registration reloadRegistration;
    private boolean started;
    private boolean closed;

    public FabricRuntimeAdapter(
            VirtualResourcePack pack,
            FabricResourcePackBridge resourcePackBridge,
            FabricReloadBridge reloadBridge,
            FabricDiagnosticsBridge diagnostics
    ) {
        this.pack = Objects.requireNonNull(pack, "pack");
        if (!pack.readOnly()) {
            throw new IllegalArgumentException("Fabric runtime requires a read-only virtual resource pack");
        }
        this.metadata = Objects.requireNonNull(pack.metadata(), "pack.metadata() must not return null");
        this.resourcePackBridge = Objects.requireNonNull(resourcePackBridge, "resourcePackBridge");
        this.reloadBridge = Objects.requireNonNull(reloadBridge, "reloadBridge");
        this.diagnostics = Objects.requireNonNull(diagnostics, "diagnostics");
    }

    /** Installs the pack and reload listener once, in a rollback-safe order. */
    public synchronized void start() {
        if (closed) {
            throw new IllegalStateException("Fabric runtime adapter has been closed");
        }
        if (started) {
            return;
        }
        try {
            resourcePackRegistration = Objects.requireNonNull(
                    resourcePackBridge.install(pack, metadata),
                    "resourcePackBridge.install returned null"
            );
            reloadRegistration = Objects.requireNonNull(
                    reloadBridge.register(reloadListener),
                    "reloadBridge.register returned null"
            );
            started = true;
        } catch (RuntimeException failure) {
            closeRegistration(reloadRegistration);
            closeRegistration(resourcePackRegistration);
            reloadRegistration = null;
            resourcePackRegistration = null;
            reportFailure(
                    RuntimeDiagnosticCodes.BRIDGE_INSTALL_FAILED,
                    "Unable to install Fabric runtime integration",
                    failure
            );
            throw failure;
        }
    }

    public synchronized boolean started() {
        return started;
    }

    /**
     * Returns the stable metadata snapshot supplied to the Fabric bridge.
     * The target binding can use it while integrating the native pack list;
     * this method does not create or manage a Packport screen.
     */
    public VirtualResourcePackMetadata packMetadata() {
        return metadata;
    }

    /** Direct lookup for a version-specific Fabric resource provider. */
    public Optional<VirtualResource> lookup(ResourceId id) {
        return pack.lookup(Objects.requireNonNull(id, "id"));
    }

    /** String-based lookup boundary with structured invalid-input diagnostics. */
    public Optional<VirtualResource> lookup(String namespace, String path) {
        try {
            return lookup(ResourceId.of(namespace, path));
        } catch (IllegalArgumentException | NullPointerException exception) {
            reportFailure(
                    RuntimeDiagnosticCodes.INVALID_RESOURCE_ID,
                    "Fabric requested an invalid resource identifier",
                    exception,
                    namespace + ":" + path
            );
            return Optional.empty();
        }
    }

    /** Listing boundary for a version-specific Fabric resource provider. */
    public List<ResourceId> list(String namespace, String pathPrefix) {
        try {
            return pack.list(namespace, pathPrefix);
        } catch (IllegalArgumentException | NullPointerException exception) {
            reportFailure(
                    RuntimeDiagnosticCodes.INVALID_RESOURCE_ID,
                    "Fabric requested an invalid resource prefix",
                    exception,
                    namespace + ":" + pathPrefix
            );
            return List.of();
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        FabricReloadBridge.Registration reload = reloadRegistration;
        FabricResourcePackBridge.Registration resources = resourcePackRegistration;
        reloadRegistration = null;
        resourcePackRegistration = null;
        started = false;
        closed = true;

        // Remove the reload listener before the resource provider it observes.
        closeRegistration(reload);
        closeRegistration(resources);
        try {
            pack.close();
        } catch (Exception exception) {
            reportFailure(
                    RuntimeDiagnosticCodes.PACK_CLOSE_FAILED,
                    "Unable to close the virtual resource pack",
                    exception
            );
        }
    }

    private void closeRegistration(AutoCloseable registration) {
        if (registration == null) {
            return;
        }
        try {
            registration.close();
        } catch (Exception exception) {
            reportFailure(
                    RuntimeDiagnosticCodes.BRIDGE_CLOSE_FAILED,
                    "Unable to close Fabric runtime integration",
                    exception
            );
        }
    }

    private void reportFailure(String code, String message, Throwable failure) {
        reportFailure(code, message, failure, "");
    }

    private void reportFailure(String code, String message, Throwable failure, String resourcePath) {
        String detail = failure.getMessage() == null ? failure.getClass().getName() : failure.getMessage();
        diagnostics.publish(RuntimeDiagnostic.error(
                code,
                message + ": " + detail,
                resourcePath,
                Map.of("exception", failure.getClass().getName())
        ));
    }
}
