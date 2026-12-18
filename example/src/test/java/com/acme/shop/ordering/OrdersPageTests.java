package com.acme.shop.ordering;

import static dev.jbaby.wicket.testkit.locator.Locator.locate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.acme.shop.ordering.boundary.Orders;
import com.acme.shop.ordering.boundary.OrdersPage;
import com.acme.shop.ordering.entity.Order;
import com.acme.shop.ordering.entity.OrderRepository;
import dev.jbaby.fullstack4j.springboot.test.MongoDbReplicaSetConfiguration;
import dev.jbaby.wicket.oat.components.OatButton;
import dev.jbaby.wicket.springboot.test.WicketTest;
import dev.jbaby.wicket.testkit.WicketTestkit;
import java.util.List;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/// Renders the page in the whole application: proves markup, wicket:ids
/// and injection fit together. The rules themselves are proven in `OrdersTests`.
@WicketTest
@Import(MongoDbReplicaSetConfiguration.class)
class OrdersPageTests {

    static final List<Order.Line> ONE_WIDGET = List.of(new Order.Line("Widget", 1));

    @Autowired Orders orders;
    @Autowired OrderRepository repository;

    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
    }

    @Test
    void givenAnOpenOrder_whenTheOrdersPageOpens_thenItListsTheOrdersCustomer(WicketTester tester) {
        // given
        orders.place("ACME", ONE_WIDGET);

        // when
        tester.startPage(OrdersPage.class);

        // then
        tester.assertRenderedPage(OrdersPage.class);
        WicketTestkit.of(tester).assertRows(locate(ListView.class).withId("orders"), """
            | customer |
            | ACME     |
            """);
    }

    @Test
    void givenAnOpenOrderOnThePage_whenTheUserShipsIt_thenTheListUpdatesAndTheOrderIsNoLongerOpen(WicketTester tester) {
        // given
        var kit = WicketTestkit.of(tester);
        var order = orders.place("ACME", ONE_WIDGET);
        tester.startPage(OrdersPage.class);

        // when
        kit.click(locate(OatButton.class).withId("ship").inRowOf(order));

        // then
        kit.assertOnAjaxResponse(locate(WebMarkupContainer.class).withId("list"));
        assertThat(orders.open()).isEmpty();
    }

    @Test
    void givenTheOrdersPage_whenTheUserPlacesAnOrder_thenItIsOpen(WicketTester tester) {
        // given
        tester.startPage(OrdersPage.class);
        var form = tester.newFormTester("place");
        form.setValue("customer", "Initech");
        form.setValue("product", "Stapler");
        form.setValue("quantity", "2");

        // when
        form.submit();

        // then
        assertThat(orders.open()).extracting(Order::customer, Order::lines)
            .containsExactly(tuple("Initech", List.of(new Order.Line("Stapler", 2))));
    }
}
