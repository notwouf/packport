package com.packport.runtime;

/** Stable codes for the common runtime contract. */
public final class RuntimeDiagnosticCodes {
    public static final String INVALID_RESOURCE_ID = "RUNTIME_INVALID_RESOURCE_ID";
    public static final String BRIDGE_INSTALL_FAILED = "RUNTIME_BRIDGE_INSTALL_FAILED";
    public static final String BRIDGE_CLOSE_FAILED = "RUNTIME_BRIDGE_CLOSE_FAILED";
    public static final String PACK_CLOSE_FAILED = "RUNTIME_PACK_CLOSE_FAILED";

    private RuntimeDiagnosticCodes() {
    }
}
