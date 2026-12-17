package com.acme.shop;

import dev.jbaby.wicket.oat.WicketOats;
import org.apache.wicket.Page;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

/// Mounts no page itself: each component's boundary contributes a `WicketMounts`
/// bean, so the root package depends on no component.
@Component
public class WicketApplication extends WebApplication {

    @Override
    public Class<? extends Page> getHomePage() {
        return StartPage.class;
    }

    @Override
    protected void init() {
        super.init();
        WicketOats.install(this);
    }
}
