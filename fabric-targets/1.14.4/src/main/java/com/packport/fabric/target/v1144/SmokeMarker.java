package com.packport.fabric.target.v1144;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/** Writes a machine-checkable result for the auto-terminating launch smokes. */
final class SmokeMarker {
    private SmokeMarker() {
    }

    static boolean autoStopEnabled() {
        return Boolean.parseBoolean(System.getProperty("packport.smoke.autostop", "false"));
    }

    static void write(String side, TargetVirtualResourcePack pack) {
        File marker = markerFile(side);
        File parent = marker.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IllegalStateException("Unable to create smoke marker directory: " + parent);
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(marker))) {
            writer.write("status=PASS\n");
            writer.write("side=" + side + "\n");
            writer.write("minecraft_version=1.14.4\n");
            writer.write("pack_id=" + pack.packId() + "\n");
            writer.write("source_minecraft_version=" + pack.sourceMinecraftVersion() + "\n");
            writer.write("suppress_vanilla_incompatibility_overlay="
                    + pack.suppressVanillaIncompatibilityOverlay() + "\n");
            writer.write("resource=" + pack.smokeResourceId() + "\n");
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to write smoke marker: " + marker, exception);
        }
    }

    static void writeFailure(String side, RuntimeException exception) {
        File marker = markerFile(side);
        File parent = marker.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(marker))) {
            writer.write("status=FAIL\n");
            writer.write("side=" + side + "\n");
            writer.write("error=" + exception.getClass().getName() + ": " + exception.getMessage() + "\n");
        } catch (IOException ignored) {
            // Preserve the original launch failure; the Gradle verification will
            // also report that the marker is absent or failed.
        }
    }

    private static File markerFile(String side) {
        String configured = System.getProperty("packport.smoke.marker", "");
        if (!configured.isEmpty()) {
            return new File(configured);
        }
        return new File("client".equals(side) ? "client.ok" : "server.ok");
    }
}
