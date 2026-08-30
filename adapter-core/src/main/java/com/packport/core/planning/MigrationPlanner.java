package com.packport.core.planning;

import com.packport.core.model.MigrationPlan;

import java.io.IOException;

public interface MigrationPlanner {
    MigrationPlan plan(MigrationRequest request) throws IOException;
}
