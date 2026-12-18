package com.acme.shop;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import dev.jbaby.fullstack4j.springboot.test.MongoDbReplicaSetConfiguration;
import dev.jbaby.fullstack4j.springboot.test.sketch.Personas;
import dev.jbaby.fullstack4j.springboot.test.sketch.ScreenTour;
import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import org.apache.wicket.protocol.http.WebApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/// The screenshots of the system document: every page mounted without parameters, as a visitor
/// and as each persona of `SampleData`, plus the stops below. Runs only for
/// `./mvnw verify -Dfullstack4j.docs`, with the screenshot add-on
/// (`com.microsoft.playwright:playwright` in test scope).
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// the database configuration of the persistence add-on, or none while every component is a sketch
@Import({MongoDbReplicaSetConfiguration.class, SampleData.class, SketchToolbar.class})
@EnabledIfSystemProperty(named = "fullstack4j.docs", matches = ".*")
class ScreenTourTests {

    @LocalServerPort
    int port;

    @Autowired
    WebApplication application;

    @Autowired
    Personas personas;

    @Test
    void givenTheSampleData_whenEveryPageIsVisited_thenEachPersonaHasItsScreenshots() {
        // given the sample data and the personas of SampleData

        // when
        var screens = ScreenTour.of(application, "http://localhost:" + port)
            .personas(personas)
            // what the tour can't find itself: a page with an id ("/orders/1"), a form showing its
            // errors. A stop clicks by role and visible name, as a person would
            .stop(ScreenTour.VISITOR, "/orders", "An order without a customer",
                    page -> page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Place")).click())
            .take();

        // then: in target/fullstack4j-docs/screens, for the document
        assertThat(screens).filteredOn(screen -> screen.file() != null)
            .extracting(ScreenTour.Screen::persona)
            .contains(ScreenTour.VISITOR)
            .containsAll(personas.all().stream().map(Personas.Persona::label).toList());
    }
}
