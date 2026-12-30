package com.sigec.architecture;

import com.sigec.SigecApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    @Test
    void modulesRespectTheirBoundaries() {
        ApplicationModules.of(SigecApplication.class).verify();
    }
}
