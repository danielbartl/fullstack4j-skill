package com.acme.shop.ordering.boundary;

import dev.jbaby.fullstack4j.springboot.WicketMounts;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/// Where ordering's pages live; the start page links to these paths.
@Component
class OrderMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/orders", OrdersPage.class);
    }
}
