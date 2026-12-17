package com.acme.shop;

import com.acme.shop.billing.boundary.InvoicesPage;
import com.acme.shop.ordering.boundary.OrdersPage;
import dev.jbaby.fullstack4j.springboot.test.MongoDbReplicaSetConfiguration;
import dev.jbaby.wicket.springboot.test.WicketTest;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

/// The start page links to paths, not classes, so this test checks that each
/// path it links to is one a component mounts.
@WicketTest
@Import(MongoDbReplicaSetConfiguration.class)
class StartPageTests {

    @Test
    void linksToEveryComponent(WicketTester tester) {
        tester.startPage(StartPage.class);

        tester.assertRenderedPage(StartPage.class);
        tester.assertContains("href=\"orders\"");
        tester.assertContains("href=\"invoices\"");
    }

    @Test
    void opensTheOrders(WicketTester tester) {
        tester.executeUrl("orders");

        tester.assertRenderedPage(OrdersPage.class);
    }

    @Test
    void opensTheInvoices(WicketTester tester) {
        tester.executeUrl("invoices");

        tester.assertRenderedPage(InvoicesPage.class);
    }
}
