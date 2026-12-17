package com.acme.shop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.acme.shop.ordering.boundary.Orders;
import com.acme.shop.ordering.entity.Order;
import com.acme.shop.ordering.entity.OrderRepository;
import com.acme.shop.ordering.entity.OrderShipped;
import dev.jbaby.fullstack4j.springboot.test.MongoDbReplicaSetConfiguration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;

/// Each test starts with the id of the requirement it proves.
/// The requirements live in this component's `package-info.java`.
@ApplicationModuleTest
@Import(MongoDbReplicaSetConfiguration.class)
class OrdersTests {

    static final List<Order.Line> ONE_WIDGET = List.of(new Order.Line("Widget", 1));

    @Autowired Orders orders;
    @Autowired OrderRepository repository;

    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("R1.1 a placed order is listed as open")
    void givenNoOrders_whenACustomerPlacesOne_thenItIsListedAsOpen() {
        // given no orders

        // when
        var order = orders.place("ACME", ONE_WIDGET);

        // then
        assertThat(orders.open()).extracting(Order::id).containsExactly(order.id());
    }

    @Test
    @DisplayName("R1.2 an order without lines is rejected")
    void givenNoLines_whenACustomerPlacesAnOrder_thenItIsRejected() {
        // given
        List<Order.Line> noLines = List.of();

        // when
        var outcome = catchThrowable(() -> orders.place("ACME", noLines));

        // then
        assertThat(outcome).isInstanceOf(IllegalArgumentException.class);
        assertThat(orders.open()).isEmpty();
    }

    @Test
    @DisplayName("R2.1 a shipped order is no longer open")
    void givenAnOpenOrder_whenItShips_thenItIsNoLongerOpen() {
        // given
        var order = orders.place("ACME", ONE_WIDGET);

        // when
        orders.ship(order.id());

        // then
        assertThat(orders.open()).isEmpty();
    }

    @Test
    @DisplayName("R2.2 shipping an order publishes OrderShipped")
    void givenAnOpenOrder_whenItShips_thenOrderShippedIsPublished(Scenario scenario) {
        // given
        var order = orders.place("ACME", ONE_WIDGET);

        // when
        var shipping = scenario.stimulate(() -> orders.ship(order.id()));

        // then
        shipping.andWaitForEventOfType(OrderShipped.class)
            .toArriveAndVerify(event -> assertThat(event.orderId()).isEqualTo(order.id()));
    }

    @Test
    @DisplayName("R2.3 an order cannot ship twice")
    void givenAShippedOrder_whenItShipsAgain_thenItIsRefused() {
        // given
        var order = orders.place("ACME", ONE_WIDGET);
        orders.ship(order.id());

        // when
        var outcome = catchThrowable(() -> orders.ship(order.id()));

        // then
        assertThat(outcome).isInstanceOf(IllegalStateException.class);
    }
}
