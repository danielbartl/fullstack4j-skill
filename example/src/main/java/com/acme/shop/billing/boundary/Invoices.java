package com.acme.shop.billing.boundary;

import com.acme.shop.billing.entity.Invoice;
import com.acme.shop.billing.entity.InvoiceRepository;
import com.acme.shop.ordering.entity.OrderShipped;
import java.util.List;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/// Where ordering's events and the invoices page enter billing.
@Component
@Transactional
public class Invoices {

    private final InvoiceRepository repository;

    Invoices(InvoiceRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    public void on(OrderShipped event) {
        if (!repository.existsByOrderId(event.orderId())) {
            repository.save(Invoice.raise(event.orderId()));
        }
    }

    public List<Invoice> all() {
        return repository.findAll();
    }
}
