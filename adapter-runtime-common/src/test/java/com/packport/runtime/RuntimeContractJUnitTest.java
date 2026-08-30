package com.packport.runtime;

import org.junit.jupiter.api.Test;

class RuntimeContractJUnitTest {
    @Test
    void offlineRuntimeContractPasses() throws Exception {
        RuntimeContractTest.main(new String[0]);
    }
}
