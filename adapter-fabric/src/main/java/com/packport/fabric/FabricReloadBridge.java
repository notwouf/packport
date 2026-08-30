package com.packport.fabric;

import com.packport.runtime.RuntimeDiagnosticReport;

/** Version-specific boundary for the client resource reload lifecycle. */
public interface FabricReloadBridge {
    Registration register(Listener listener);

    interface Listener {
        void onReloadStarted();

        void onReloadCompleted(RuntimeDiagnosticReport report);
    }

    interface Registration extends AutoCloseable {
        @Override
        void close();
    }
}
