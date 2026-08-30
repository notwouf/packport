package com.packport.core.detection;

import com.packport.core.model.DetectionEvidence;
import com.packport.core.model.DetectionResult;
import com.packport.core.model.VersionId;
import com.packport.core.pack.PackMetadataReader;
import com.packport.core.pack.PackSnapshot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class DefaultSourceVersionDetector implements SourceVersionDetector {
    @Override
    public DetectionResult detect(PackSnapshot pack) throws IOException {
        var evidence = new ArrayList<DetectionEvidence>();
        var entries = pack.entries().keySet();
        int packFormat = PackMetadataReader.packFormat(pack).orElse(-1);
        boolean legacyBlocks = hasPrefix(entries, "assets/minecraft/textures/blocks/");
        boolean legacyItems = hasPrefix(entries, "assets/minecraft/textures/items/");
        boolean modernBlocks = hasPrefix(entries, "assets/minecraft/textures/block/");
        boolean modernItems = hasPrefix(entries, "assets/minecraft/textures/item/");
        boolean itemModels = hasPrefix(entries, "assets/minecraft/models/item/");

        if (legacyBlocks) {
            evidence.add(new DetectionEvidence(
                    "legacy-texture-directory",
                    "textures/blocks/ is present",
                    0.55));
        }
        if (legacyItems) {
            evidence.add(new DetectionEvidence(
                    "legacy-texture-directory",
                    "textures/items/ is present",
                    0.55));
        }
        if (modernBlocks) {
            evidence.add(new DetectionEvidence(
                    "modern-texture-directory",
                    "textures/block/ is present",
                    0.55));
        }
        if (modernItems) {
            evidence.add(new DetectionEvidence(
                    "modern-texture-directory",
                    "textures/item/ is present",
                    0.55));
        }
        if (itemModels) {
            evidence.add(new DetectionEvidence(
                    "model-directory",
                    "models/item/ is present",
                    0.25));
        }
        if (packFormat >= 0) {
            evidence.add(new DetectionEvidence(
                    "pack-format",
                    "pack_format=" + packFormat,
                    0.20));
        }

        if (legacyBlocks || legacyItems) {
            VersionId candidate = itemModels ? VersionId.of("1.8.9") : VersionId.of("1.7.10");
            double confidence = itemModels ? 0.80 : 0.65;
            if (packFormat == 1) {
                confidence = Math.min(0.95, confidence + 0.10);
            }
            List<VersionId> alternatives = itemModels
                    ? List.of(VersionId.of("1.7.10"))
                    : List.of(VersionId.of("1.8.9"));
            return new DetectionResult(candidate, confidence, evidence, alternatives, false);
        }

        if ((modernBlocks || modernItems) && packFormat == 46) {
            return new DetectionResult(VersionId.of("1.21.4"), 0.90, evidence, List.of(), false);
        }
        if (packFormat == 3) {
            return new DetectionResult(VersionId.of("1.12.2"), 0.75, evidence, List.of(), false);
        }
        if (packFormat == 4) {
            return new DetectionResult(VersionId.of("1.14.4"), 0.70, evidence, List.of(), false);
        }
        return DetectionResult.unknown(evidence);
    }

    private static boolean hasPrefix(Iterable<String> paths, String prefix) {
        for (String path : paths) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
