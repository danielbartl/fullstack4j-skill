package com.acme.shop.ordering.boundary;

import com.acme.shop.ordering.entity.Order;
import java.util.List;
import dev.jbaby.wicket.oat.Oat;
import dev.jbaby.wicket.oat.OatVariant;
import dev.jbaby.wicket.oat.components.OatButton;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.NumberTextField;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.spring.injection.annot.SpringBean;

public class OrdersPage extends WebPage {

    @SpringBean
    private Orders orders;

    public OrdersPage() {
        var list = new WebMarkupContainer("list");
        add(list.setOutputMarkupId(true));

        var open = LoadableDetachableModel.of(orders::open);
        list.add(new ListView<>("orders", open) {
            @Override
            protected void populateItem(ListItem<Order> item) {
                Order order = item.getModelObject();
                String id = order.id();
                item.add(new Label("customer", order.customer()));
                item.add(OatButton.onClick("ship", "Ship", ajax -> {
                    orders.ship(id);
                    Oat.toast(ajax, "Shipped", OatVariant.SUCCESS);
                    ajax.add(list);
                }));
            }
        });

        // places an order of one line; the list shows it after the page reloads
        var customer = new TextField<>("customer", Model.of(""));
        var product = new TextField<>("product", Model.of(""));
        var quantity = new NumberTextField<>("quantity", Model.of(1), Integer.class).setMinimum(1);
        add(new Form<Void>("place") {
            @Override
            protected void onSubmit() {
                orders.place(customer.getModelObject(),
                        List.of(new Order.Line(product.getModelObject(), quantity.getModelObject())));
                customer.setModelObject("");
                product.setModelObject("");
            }
        }.add(new FeedbackPanel("feedback"),
                customer.setRequired(true).setLabel(Model.of("Customer")),
                product.setRequired(true).setLabel(Model.of("Product")),
                quantity.setRequired(true).setLabel(Model.of("Quantity"))));
    }
}
