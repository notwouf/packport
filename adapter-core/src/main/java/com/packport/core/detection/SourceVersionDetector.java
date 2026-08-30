package com.packport.core.detection;

import com.packport.core.model.DetectionResult;
import com.packport.core.pack.PackSnapshot;

import java.io.IOException;

public interface SourceVersionDetector {
    DetectionResult detect(PackSnapshot pack) throws IOException;
}
