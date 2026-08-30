package com.packport.ingest;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

public record AssetIndex(
        Map<String, AssetObject> objects,
        @JsonProperty("map_to_resources") Boolean mapToResources
) {
    public AssetIndex {
        objects = objects == null ? Map.of() : Map.copyOf(objects);
    }
}
