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
    void givenTheMountedComponents_whenTheStartPageOpens_thenItLinksToEachOfThem(WicketTester tester) {
        // given ordering and billing, each mounting its page

        // when
        tester.startPage(StartPage.class);

        // then
        tester.assertRenderedPage(StartPage.class);
        tester.assertContains("href=\"orders\"");
        tester.assertContains("href=\"invoices\"");
    }

    @Test
    void givenTheOrdersLink_whenItsPathOpens_thenTheOrdersPageShows(WicketTester tester) {
        // given
        var path = "orders";

        // when
        tester.executeUrl(path);

        // then
        tester.assertRenderedPage(OrdersPage.class);
    }

    @Test
    void givenTheInvoicesLink_whenItsPathOpens_thenTheInvoicesPageShows(WicketTester tester) {
        // given
        var path = "invoices";

        // when
        tester.executeUrl(path);

        // then
        tester.assertRenderedPage(InvoicesPage.class);
    }
}
