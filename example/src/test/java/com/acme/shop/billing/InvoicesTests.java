package com.acme.shop.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.shop.billing.boundary.Invoices;
import com.acme.shop.billing.entity.Invoice;
import com.acme.shop.billing.entity.InvoiceRepository;
import com.acme.shop.ordering.entity.OrderShipped;
import dev.jbaby.fullstack4j.springboot.test.MongoDbReplicaSetConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.util.AopTestUtils;

/// Each test starts with the id of the requirement it proves.
/// The requirements live in this component's `package-info.java`.
@ApplicationModuleTest
@Import(MongoDbReplicaSetConfiguration.class)
class InvoicesTests {

    @Autowired Invoices invoices;
    @Autowired InvoiceRepository repository;

    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("R1.1 a shipped order gets an invoice")
    void givenNoInvoices_whenAnOrderShips_thenItIsInvoiced(Scenario scenario) {
        // given no invoices

        // when
        var shipped = scenario.publish(new OrderShipped("order-1"));

        // then
        shipped.andWaitForStateChange(invoices::all, all -> !all.isEmpty())
            .andVerify(all -> assertThat(all).extracting(Invoice::orderId).containsExactly("order-1"));
    }

    @Test
    @DisplayName("R1.2 an order shipped twice is billed once")
    void givenAnInvoicedOrder_whenItsShipmentIsDeliveredAgain_thenItKeepsOneInvoice() {
        // given: through the Spring proxy the listener runs asynchronously, so
        // deliver the event twice to the bean itself, one after the other
        Invoices listener = AopTestUtils.getTargetObject(invoices);
        listener.on(new OrderShipped("order-1"));

        // when
        listener.on(new OrderShipped("order-1"));

        // then
        assertThat(invoices.all()).extracting(Invoice::orderId).containsExactly("order-1");
    }
}
