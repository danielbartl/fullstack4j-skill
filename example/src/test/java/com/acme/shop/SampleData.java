package com.acme.shop;

import com.acme.shop.ordering.boundary.Orders;
import com.acme.shop.ordering.entity.Order;
import dev.jbaby.fullstack4j.springboot.test.sketch.Personas;
import dev.jbaby.fullstack4j.springboot.test.sketch.SketchToolbar;
import java.util.List;
import net.datafaker.Faker;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/// The shop as people would find it: a dozen orders, some shipped, so `billing` raised their
/// invoices. For `TestShopApplication` and the screenshot tour; test code only.
@TestConfiguration(proxyBeanMethods = false)
public class SampleData {

    /// The shop has no sign-in, so everyone is a visitor.
    @Bean
    Personas personas() {
        return new Personas();
    }

    @Bean
    @ConditionalOnProperty(name = SketchToolbar.SAMPLE_DATA, havingValue = "full", matchIfMissing = true)
    ApplicationRunner placeSampleOrders(Faker faker, Orders orders) {
        return args -> {
            for (int i = 0; i < 12; i++) {
                var lines = List.of(new Order.Line(faker.resolve("ordering.product"), faker.number().numberBetween(1, 6)));
                var order = orders.place(faker.company().name(), lines);
                if (i % 3 == 0) {
                    orders.ship(order.id());
                }
            }
        };
    }
}
