package com.acme.shop;

import dev.jbaby.fullstack4j.springboot.test.Fullstack4jRules;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ArchitectureTests {

    ApplicationModules modules = ApplicationModules.of(ShopApplication.class);

    @Test
    void componentsUseOnlyWhatOthersExpose() {
        // fails on cycles and on any use of a type another component
        // doesn't expose as a named interface, from the root too
        modules.verify();
    }

    @Test
    void followsTheFullstack4jRules() {
        // the BCE shape verify() leaves alone: component names, boundary,
        // control and entity, where transactions and documents live, what
        // pages keep, how events travel, and no @Disabled tests. Name the
        // component holding the shared page layout, if there is one:
        // Fullstack4jRules.builder(ShopApplication.class, "shell")
        Fullstack4jRules.builder(ShopApplication.class)
            .build()
            .checkAll();
    }

    @Test
    void documentsTheArchitecture() {
        new Documenter(modules).writeDocumentation();
    }
}
