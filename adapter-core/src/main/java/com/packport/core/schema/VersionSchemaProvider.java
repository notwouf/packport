package com.packport.core.schema;

import com.packport.core.model.VersionId;
import com.packport.core.model.VersionSchema;

public interface VersionSchemaProvider {
    VersionSchema load(VersionId version);
}
