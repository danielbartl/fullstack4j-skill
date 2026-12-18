# Business component layout and code shapes

## Contents

- [What goes where](#what-goes-where)
- [Naming](#naming)
- [The facade](#the-facade)
- [A sketch](#a-sketch)
- [Control](#control)
- [Documents, JPA entities and repositories](#documents-jpa-entities-and-repositories)
- [Pages, markup and mounts](#pages-markup-and-mounts)
- [Events](#events)
- [Listeners](#listeners)
- [Calls between business components](#calls-between-business-components)
- [The shared layout](#the-shared-layout)
- [The root package](#the-root-package)
- [Signing in](#signing-in)
- [Moving a Spring MVC application over](#moving-a-spring-mvc-application-over)
- [Imports](#imports)

## What goes where

A business component (BC) is a direct subpackage of the application's base package, and Spring
Modulith treats it as a module. Its base package holds only the spec. Below it are three
packages, after Adam Bien's boundary-control-entity pattern (the `bce` skill):

| `ordering.boundary` | `ordering.control` | `ordering.entity` |
|---|---|---|
| the facade (`Orders`): transactions, authorization | logic other BCs call (`OrderBook`) | documents or JPA entities (`Order`), with their rules |
| pages (`OrdersPage`) and their markup | logic too big for the facade | repositories (`OrderRepository`) |
| the mounts bean (`OrderMounts`) | | records other BCs see (`OrderSummary`) |
| listeners and schedules | | events (`OrderShipped`) |

Ask "who reaches this, and from where?" A person, another system or a schedule: `boundary`.
Another BC's code: `control`, or a record or event in `entity`. Only this BC: wherever its layer
puts it.

Dependencies point downward: the boundary uses control and entity, control uses entity, entity
uses only entity. The same goes across BCs: another BC's boundary or control may call this BC's
control and use its entity's records; another BC's entity may use only this BC's entity. **No one
outside a BC uses its boundary**: the boundary is where the outside reaches the BC, not other BCs.

Spring Modulith hides every type a BC doesn't expose. Expose what other BCs use, and nothing more:

```java
/// What other components call: …
@NamedInterface("control")
package com.acme.shop.ordering.control;

import org.springframework.modulith.NamedInterface;
```

```java
@NamedInterface("events")
public record OrderShipped(String orderId) {}
```

Documents, JPA entities and repositories stay unexposed. `public` on them only lets other BCs
*compile* against them; `verify()` then fails them.

Control is optional: a BC whose rules fit on its entities and whose facade stays short has only a
boundary and an entity. Add control when another BC needs to call this one, or when the facade
starts holding logic instead of handing work on. A BC without a boundary, only control and entity,
is a *realization package* in `bce`'s terms: shared logic named after its domain concern
(`pricing`), never a place for leftovers.

## Naming

- BC: one lowercase business word (`ordering`, `billing`, `shipping`). Not a technical layer
  (`web`, `shared`, `util`, `config`, `domain`) and not an activity (`ordermanagement`).
- Facade: the plural of what the BC manages (`Orders`, `Invoices`).
- Control: named after its responsibility (`OrderBook`, `Pricing`, `Ledger`). No `*Service`,
  `*Manager`, `*Impl`, `*Creator` or `*Control`: the name says what the class is about, not what
  technical role it plays. The fullstack4j rules reject them, and `*Dto`.
- Document or JPA entity: the singular noun (`Order`, `Invoice`). Repository:
  `<Entity>Repository`.
- Page: `<Thing>Page` (`OrdersPage`), markup `<Thing>Page.html`. Mounts: `<Thing>Mounts`.
- Event: what happened, in the past tense (`OrderShipped`, `InvoiceRaised`).
- Records for other BCs: named after what they carry (`OrderSummary`).

## The facade

One class in the boundary, holding the operations the pages call. It opens the transaction,
checks who may do what, and hands the work to entities and control. Where there is no control,
it is also what publishes the BC's events.

```java
package com.acme.shop.ordering.boundary;

@Component
@Transactional
public class Orders {

    private final OrderRepository repository;
    private final ApplicationEventPublisher events;

    Orders(OrderRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public Order place(String customer, List<Order.Line> lines) {
        return repository.save(Order.open(customer, lines));
    }

    public List<Order> open() {
        return repository.findByShippedAtIsNull();
    }

    public void ship(String id) {
        var order = repository.findById(id).orElseThrow().ship();
        repository.save(order);
        // billing and shipping react to this; ordering never calls them
        events.publishEvent(new OrderShipped(order.id()));
    }
}
```

- `@Component`, not `@Service`. Constructor injection with a package-private constructor; no
  field injection in Spring beans.
- Public methods are the operations from the spec. A public method with no operation is drift.
- With Spring Security, put `@PreAuthorize` on the operations that need it, here and nowhere else.
  A page only some roles may open refuses the others itself ([The shared layout](#the-shared-layout)).
  `@Transactional`, `@PreAuthorize`, listeners and `@Scheduled` belong in the boundary only.
- The facade hands its documents and JPA entities to its own BC's pages as they are. Other BCs
  only ever get records, from control ([Entities on pages](#entities-on-pages)).

## A sketch

`/fullstack4j sketch` writes the boundary first, so people click through the screens before the
logic exists. A sketch is real code in the BC's real places; only the facade's body is
temporary:

```java
package com.acme.shop.ordering.boundary;

// sketch: keeps the orders in memory until the component is applied
@Component
public class Orders {

    private final Clock clock;
    private final Map<Long, Order> orders = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    Orders(Clock clock) {
        this.clock = clock;
    }

    public List<Order> open() {
        return orders.values().stream().filter(Order::isOpen)
            .sorted(Comparator.comparing(Order::placedAt)).toList();
    }

    @PreAuthorize("hasRole('CLERK')")
    public Order place(String customer, List<Order.Line> lines) {
        var order = new Order(ids.incrementAndGet(), customer, lines, clock.instant(), null);
        orders.put(order.id(), order);
        return order;
    }
}
```

- **The spec says it is a sketch**: the BC's `package-info.java` holds only its title, a
  `> Sketch: <the brief's one-liner>` line, and `@ApplicationModule`. `new` replaces it with the
  spec; until then the system document shows the BC as sketched. A BC that has only its page in the
  app map says `> Planned: <the brief's one-liner>` instead, and stays planned.
- **The methods are the real ones**: the names, parameters and return types `new` will turn into
  operations. Pages call them as they will call the real facade.
- **The records the pages show** live in `entity`, as records, with the name the document or JPA
  entity will have: `apply` turns the one into the other. Ids are `Long`, or `String` when the
  project is on MongoDB (`setup.md`, The first database).
- **State lives where the real logic will**: in the facade when only its pages use it, in
  `control` when other BCs will call it (expose that control as usual).
- **Time comes from a `Clock` bean** (a `ClockConfiguration` in the root package), so sample data
  can give records believable dates.
- **Authorization is real** from the start: `@PreAuthorize` on the facade, as it will stay, and
  `onlyFor(…)` on the pages only some roles may open, the app map's included
  ([The shared layout](#the-shared-layout)). `SecurityConfiguration` keeps the accounts in memory
  until the BC that owns users is applied ([Signing in](#signing-in)).
- **No persistence**: no repository, no persistence add-on, no Flyway. A project of sketches
  needs no database; the first `apply` adds it.
- **The skin** is Shadwick's `Skin.SKETCH`, which looks hand-drawn so nobody mistakes the sketch
  for the product. Read it from a property, so `apply` switches it back in one place:

```java
@Component
public class WicketApplication extends WebApplication {

    private final Skin skin;

    WicketApplication(@Value("${app.skin:vega}") String skin) {
        this.skin = Skin.valueOf(skin.toUpperCase());
    }

    @Override
    protected void init() {
        super.init();
        Shadwick.install(this).setSkin(skin);
    }
}
```

```properties
# a sketch: the hand-drawn skin until the components are applied
app.skin=sketch
```

The fullstack4j rules hold from the first sketch: pages reach data only through the facade, and
every public facade method needs a caller, so a method no screen uses shows up before it becomes
an operation.

**What `apply` changes**: the facade's body (it calls repositories and control, opens the
transaction with `@Transactional`, publishes the events), the records that become documents or
JPA entities, and the comment that says it is a sketch. **What stays**: the pages and their
markup, the mounts, the facade's signatures, the authorization, and `SampleData`, which then
fills the real database.

## Control

Control holds the logic other BCs call, and logic the facade shouldn't carry. It runs in the
caller's transaction: the facade or listener that called it opened one.

```java
package com.acme.shop.ordering.control;

@Component
public class OrderBook {

    private final OrderRepository repository;

    OrderBook(OrderRepository repository) {
        this.repository = repository;
    }

    public Optional<OrderSummary> summary(String id) {
        return repository.findById(id).map(Order::summary);
    }
}
```

Expose the package with `@NamedInterface("control")` (above). The facade then delegates to control
instead of the repository for the same work, so the rule lives in one place. A page of another BC
that calls this control directly runs without a transaction: each repository call is one. If the
calling BC needs several reads to agree, its facade opens the transaction and calls control from
there.

## Documents, JPA entities and repositories

Entities carry their rules, so the facade and control stay thin and the rules can't be skipped.

**With the MongoDB add-on**, a document is a Java record stored as one MongoDB document, shaped
like the code: an order with its lines inside, not two collections joined together.

```java
package com.acme.shop.ordering.entity;

/// Stored as one document, lines included: no join table, no mapping layer,
/// no migration script for a new field.
@Document("orders")
public record Order(@Id String id, String customer, List<Line> lines, Instant shippedAt) {

    public record Line(String product, int quantity) {}

    public static Order open(String customer, List<Line> lines) {
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order needs lines");
        }
        return new Order(null, customer, List.copyOf(lines), null);
    }

    public Order ship() {
        if (shippedAt != null) {
            throw new IllegalStateException("already shipped");
        }
        return new Order(id, customer, lines, Instant.now());
    }
}
```

```java
public interface OrderRepository extends MongoRepository<Order, String> {

    List<Order> findByShippedAtIsNull();
}
```

Records are immutable: a state change returns a new record, and the facade saves it. New fields
need no migration; old documents read the field as `null`, so handle `null` where it matters.

**With the JPA add-on**, an entity is a class: Hibernate needs a no-argument constructor and
mutable fields. Keep the constructor `protected`, create instances through a factory that checks
the rules, and change state through methods named after what happens, not setters. The accessors
have the names a record's would have (`customer()`, not `getCustomer()`), so the pages of a sketch
don't notice that its record became an entity; Hibernate reads the fields:

```java
package com.acme.shop.ordering.entity;

@Entity
@Table(name = "orders")
public class Order {

    @Embeddable
    public record Line(String product, int quantity) {}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customer;

    @ElementCollection
    @CollectionTable(name = "order_line", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<Line> lines;

    private Instant shippedAt;

    protected Order() {
    }

    public static Order open(String customer, List<Line> lines) {
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order needs lines");
        }
        var order = new Order();
        order.customer = customer;
        order.lines = List.copyOf(lines);
        return order;
    }

    public void ship() {
        if (shippedAt != null) {
            throw new IllegalStateException("already shipped");
        }
        shippedAt = Instant.now();
    }

    public Long id() {
        return id;
    }

    public String customer() {
        return customer;
    }

    public List<Line> lines() {
        return lines;
    }
}
```

```java
public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "lines")
    List<Order> findByShippedAtIsNull();
}
```

Inside a transaction, Hibernate saves a changed entity by itself at commit, so the facade's `ship`
needs no `save`.

### The schema

With JPA, Flyway owns the schema, and Hibernate only checks at startup that the entities fit it:

```properties
# Flyway owns the schema (db/migration); Hibernate only checks that the entities fit it
spring.jpa.hibernate.ddl-auto=validate
```

Migrations are `src/main/resources/db/migration/V<number>__<what>.sql`, numbered across the whole
project. Each BC brings its own (`V2__ordering.sql`, `V3__billing.sql`). Flyway refuses a migration
that changed after it ran, so once one has left your machine, a change is a new migration.

**The first one creates Spring Modulith's table**, where `spring-modulith-starter-jpa` keeps the
events on their way to the listeners. Nothing else creates it: with `validate` the application
doesn't start without it, and without `validate` the first event with a listener fails together with
the transaction that published it. `V1__event_publication.sql`, for PostgreSQL:

```sql
-- Spring Modulith's event publication registry
create table event_publication (
    id                     uuid                     not null primary key,
    listener_id            text                     not null,
    event_type             text                     not null,
    serialized_event       text                     not null,
    publication_date       timestamp with time zone not null,
    completion_date        timestamp with time zone,
    status                 text,
    completion_attempts    int,
    last_resubmission_date timestamp with time zone
);

create index event_publication_serialized_event_hash_idx
    on event_publication using hash (serialized_event);
create index event_publication_by_completion_date_idx
    on event_publication (completion_date);
```

That is Spring Modulith 2.2's own definition. For another version or database, copy it from
`spring-modulith-events-jdbc`, under `org/springframework/modulith/events/jdbc/schemas/v2/`.

Then `V2__ordering.sql`, for the `Order` above:

```sql
create table orders (
    id         bigint generated by default as identity primary key,
    customer   varchar(255) not null,
    shipped_at timestamp with time zone
);

create table order_line (
    order_id bigint       not null references orders (id),
    position int          not null,
    product  varchar(255) not null,
    quantity int          not null,
    primary key (order_id, position)
);
```

- **Ids** are `identity` columns, with `GenerationType.IDENTITY` on the entity. A plain
  `@GeneratedValue` expects a sequence (`orders_seq`) instead.
- **Names**: `shippedAt` is the column `shipped_at`. Name the table with `@Table` when the entity's
  name is an SQL keyword, as `order` is.
- **Types**: `String` is `varchar(n)`, `Long` is `bigint`, `int` is `int`, `boolean` is `boolean`,
  `Instant` is `timestamp with time zone`.
- **Rules the spec states** may stand in the schema too, when two requests at once could get past the
  entity's check: a name that is taken once is a `unique` index. The facade still checks first, so
  the user gets a message and not a database error.

### Entities on pages

One rule: **a BC's pages use that BC's documents and JPA entities directly; other BCs only ever get
records.** Don't write a second set of records just for the BC's own pages.

- A page reads them while it renders, through `LoadableDetachableModel`, and keeps none of them
  between requests: it captures the id ([Pages](#pages-markup-and-mounts)).
- A page changes nothing on an entity. It calls the facade, which does that in a transaction.
- With JPA, a page sees only what the facade loaded. The transaction ends with the facade's call,
  and a list inside an entity (`lines`) is loaded only when somebody reads it, which then fails on
  the page with a `LazyInitializationException`. Name what the page shows in the repository:
  `@EntityGraph(attributePaths = "lines")` on the query. Spring Boot's `open-in-view` doesn't help:
  it works for Spring MVC, and Wicket's pages don't go through that.
- When a page shows something no entity holds (a count, values of two entities), the facade returns
  a record for it, which lives in `entity`.

### Rejections

Rejections use plain JDK exceptions, and tests for `If … then` requirements assert exactly
these:

- input that is wrong in itself (blank name, no lines, a day in the past):
  `IllegalArgumentException`;
- a request that conflicts with the current state (already shipped, already booked, a name
  that's taken): `IllegalStateException`;
- an id that doesn't exist: the `NoSuchElementException` from `findById(id).orElseThrow()`. If a
  requirement covers unknown ids, assert that.

A page that takes an id from its address should answer 404 for an unknown one, and a plain
`NoSuchElementException` answers 500. Give it an exception with a status, in the BC's `entity`; it
is still a `NoSuchElementException` to every test:

```java
package com.acme.shop.ordering.entity;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class OrderNotFoundException extends NoSuchElementException {

    public OrderNotFoundException(String id) {
        super("there is no order " + id);
    }
}
```

```java
var order = repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
```

Prefer derived query methods; reach for `@Query`, `MongoTemplate` or the `EntityManager` only when
a derived name gets unreadable.

## Pages, markup and mounts

Pages are plain Wicket `WebPage`s in the boundary. They get the facade through `@SpringBean`, read
through `LoadableDetachableModel` so lists reload on every request, and update parts of the page
with Ajax.

```java
package com.acme.shop.ordering.boundary;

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
    }
}
```

Markup lives in `src/main/resources/<package path>/<Page>.html`, not next to the Java file,
because the build only copies resources from `src/main/resources`:

```html
<!DOCTYPE html>
<html xmlns:wicket="http://wicket.apache.org">
<head>
    <title>Open orders</title>
</head>
<body>
<main class="container">
    <h1>Open orders</h1>

    <ul wicket:id="list">
        <li wicket:id="orders">
            <span wicket:id="customer">Jane Doe</span>
            <button wicket:id="ship">Ship</button>
        </li>
    </ul>
</main>
</body>
</html>
```

The boundary mounts its own pages with a `WicketMounts` bean, which the fullstack4j starter calls
once Wicket has started. The root's `WicketApplication` mounts nothing, so it needs no BC's pages:

```java
package com.acme.shop.ordering.boundary;

@Component
class OrderMounts implements WicketMounts {

    @Override
    public void mount(WebApplication application) {
        application.mountPage("/orders", OrdersPage.class);
        application.mountPage("/orders/${id}", OrderPage.class);
    }
}
```

- Pages call the facade, never a repository; the fullstack4j rules enforce that.
- Wicket stores pages serialised between requests. Capture ids, not documents or entities, in Ajax
  lambdas (`String id = order.id()`), read lists through `LoadableDetachableModel` (it drops its
  value after each request), and keep only `Serializable` values in other models. Documents, JPA
  entities and another BC's records aren't `Serializable`; for a dropdown of them, map to a small
  page-local `record Choice(String id, String label) implements Serializable`. The rules fail on a
  page field, or a value captured by an anonymous component, that holds a document or an entity.
- Pages carry no Spring annotations (`@Transactional`, `@Async`, …): Spring never manages a page,
  so they would do nothing. That work belongs on the facade.
- A page that the user may not open throws Spring Security's `AccessDeniedException`, and the
  Wicket Spring Boot Starter answers 403. An unknown id lets the facade's exception through: 404
  when its class carries `@ResponseStatus(HttpStatus.NOT_FOUND)`
  ([Rejections](#rejections)), otherwise 500.
- Link to another BC's page by its path in the markup (`<a href="invoices">`), not by its class:
  its boundary is not yours to use. Link back to the start page with
  `new BookmarkablePageLink<>("home", getApplication().getHomePage())`.
- For Oat components, theming and layout classes, use the `wicket-oat` skill; for Shadwick, the
  `shadwick` skill.

### Forms

A form with Oat fields and an Ajax submit button. Oat fields are panels that hand their label to
the actual input inside them, so page tests find the input by its label (see `testing.md`):

```java
var name = new Model<String>();
var capacity = new Model<Integer>();
var form = new Form<Void>("add");
add(form.setOutputMarkupId(true));
form.add(new OatTextField<>("name", "Name", name).setRequired(true));
var capacityField = new OatNumberField<>("capacity", "Capacity", capacity).setMin(1).setRequired(true);
capacityField.getInput().setType(Integer.class);
form.add(capacityField);
form.add(OatSubmitButton.onSubmit("submit", "Add room", ajax -> {
    try {
        var room = rooms.add(name.getObject(), capacity.getObject());
        Oat.toast(ajax, room.name() + " added", OatVariant.SUCCESS);
        name.setObject(null);
        capacity.setObject(null);
        ajax.add(list, form);
    } catch (IllegalArgumentException | IllegalStateException rejected) {
        Oat.toast(ajax, rejected.getMessage(), OatVariant.DANGER);
    }
}));
```

```html
<form wicket:id="add">
    <div wicket:id="name"></div>
    <div wicket:id="capacity"></div>
    <button wicket:id="submit">Add room</button>
</form>
```

When validation fails (a required field is empty), each Oat field shows its message by itself,
without the form being re-rendered, so it needs no second lambda. The page catches the BC's
rejections and shows them; the rules themselves stay in the entities and control.

## Events

An event is a record in the publishing BC's entity, exposed on its own. It carries ids and
whatever data listeners need to react without calling back.

```java
package com.acme.shop.ordering.entity;

/// The one type of ordering that other components see: exposed on its own, so
/// the documents next to it stay hidden.
@NamedInterface("events")
public record OrderShipped(String orderId) {}
```

Publish it with `ApplicationEventPublisher` from the facade or control that changed the state,
inside the same transaction. Spring Modulith stores each publication in its event publication
registry (in MongoDB or in the JPA database, with the persistence add-on) and delivers it to
listeners after the commit. If a listener fails, the publication stays incomplete and can be
redelivered.

## Listeners

An event from another BC enters the listening BC through its boundary, like a request from a
page: `@ApplicationModuleListener` opens a transaction, and transactions belong in the boundary.

```java
package com.acme.shop.billing.boundary;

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
```

`@ApplicationModuleListener` means: run asynchronously, in a new transaction, after the
publisher's transaction committed. Two consequences:

- **Idempotency.** Delivery is at least once, so the listener must cope with seeing the same
  event twice (the `If … then` requirement in the spec).
- **Tests.** Calling `invoices.on(...)` through the Spring bean returns before anything happened.
  `testing.md` shows how to test listeners.

The listening BC declares the event's named interface in its `package-info.java`:
`allowedDependencies = "ordering :: events"`. A schedule (`@Scheduled`) enters the same way, in
the boundary.

## Calls between business components

Use an event whenever you can. When a BC really must ask another one something now (say a page
shows the customer of an order owned by `ordering`), it calls `ordering`'s control, which answers
with records from `ordering`'s entity:

```java
package com.acme.shop.ordering.entity;

@NamedInterface("summaries")
public record OrderSummary(String id, String customer) {}
```

```java
package com.acme.shop.ordering.control;   // @NamedInterface("control") on the package

@Component
public class OrderBook {
    // ...
    public Optional<OrderSummary> summary(String id) {
        return repository.findById(id).map(Order::summary);
    }
}
```

The caller's facade or control injects `OrderBook` and sees nothing but it and the record. Never
return a document or JPA entity, or take one as a parameter: the caller would depend on
`ordering`'s persistence, and `verify()` fails with "depends on non-exposed type".

Records are made for the caller: only the fields it needs, named in its terms. Add the operation
to the called BC's spec and the call to the caller's `## Calls`, add
`"ordering :: control", "ordering :: summaries"` to the caller's `allowedDependencies`, and record
the call under `## Components` in the root `package-info.java`.

## The shared layout

Pages usually share a layout: a base page with the header and navigation, and small pieces every
form uses. Put them in one BC whose boundary holds only that (`shell.boundary.ShopPage`), expose
its boundary with `@NamedInterface("layout")`, and name that BC to the rules in `ArchitectureTests`:

```java
Fullstack4jRules.builder(ShopApplication.class, "shell")
```

It is the one boundary other BCs' boundaries may use, and only their boundaries. Keep business
logic out of it; it composes pages, nothing else. So it needs no spec: its `package-info.java` has a
title and a `>` line, and the system document shows it as the layout, not as a gap.

With Spring Security, the base page also lets a page refuse whoever may not open it:

```java
package com.acme.shop.shell.boundary;

public abstract class ShopPage extends WebPage {

    /// Refuses the page to everyone without one of the roles.
    protected static void onlyFor(String... roles) {
        var access = AuthorityAuthorizationManager.hasAnyRole(roles)
            .authorize(() -> SecurityContextHolder.getContext().getAuthentication(), null);
        if (!access.isGranted()) {
            throw new AccessDeniedException("only for " + String.join(", ", roles));
        }
    }
}
```

```java
public class InvoicesPage extends ShopPage {

    public InvoicesPage() {
        onlyFor("CLERK");
    }
}
```

- **Call it first in the constructor** of every page only some roles may open. In the app map such a
  page has no facade yet, so nothing else would refuse anyone. Later it keeps the page closed even
  when it calls only operations everyone may use.
- **It replaces no `@PreAuthorize`**: the facade still checks each operation, whichever page calls it.
- Hide the links to such pages from the other roles, in the layout's navigation.

## The root package

The application's base package (`com.acme.shop`) is not a BC, but Spring Modulith still checks it
as a module (`root:com.acme.shop`): it may use only what BCs expose.

- `ShopApplication`: the `@SpringBootApplication` class.
- `WicketApplication`: `@Component` extending `WebApplication`. It installs the UI add-on
  (`WicketOats.install(this)` or `Shadwick.install(this)`) and mounts nothing: each BC's
  boundary contributes a `WicketMounts` bean.
- `StartPage`: the home page, linking to each BC's pages by their paths.
- `package-info.java`: the system doc (see `spec.md`).

```java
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
```

```java
public class StartPage extends WebPage {
}
```

```html
<!DOCTYPE html>
<html xmlns:wicket="http://wicket.apache.org">
<head>
    <title>Shop</title>
</head>
<body>
<main class="container">
    <h1>Shop</h1>
    <nav>
        <ul>
            <li><a href="orders">Open orders</a></li>
            <li><a href="invoices">Open invoices</a></li>
        </ul>
    </nav>
</main>
</body>
</html>
```

Before the first BC exists, the start page is just the heading with an empty `<nav>`; each new BC
adds its link. If the home page belongs to a BC instead, `getHomePage()` names that page, and the
page needs a type-level `@NamedInterface`. Keep business logic out of the root.

## Signing in

With Spring Security, a `SecurityConfiguration` in the root package says who has to sign in, and how.
What each role may do stays with the facades and pages:

```java
package com.acme.shop;

/// Who has to sign in, and how. What each role may do, the facades and pages decide.
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfiguration {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(requests -> requests
                .requestMatchers("/", "/error").permitAll()
                .anyRequest().authenticated())
            .formLogin(withDefaults())
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }

    // sketch: keeps the accounts in memory until the component that owns users is applied
    @Bean
    InMemoryUserDetailsManager accounts() {
        return new InMemoryUserDetailsManager();
    }
}
```

- **`@EnableMethodSecurity`** switches `@PreAuthorize` on. Without it, every check on a facade is
  silently ignored.
- **Public pages** are listed by path, the start page here. Don't list roles per path: Wicket also
  serves pages under addresses of its own, so a role check belongs on the page or the facade.
- **The sign-in page** (`/login`) and the one that signs out (`/logout`) are Spring Security's own
  here, which is enough for a sketch. For one in the application's look, put it in the shared layout's
  component, mount it at `/login`, and use `.formLogin(login -> login.loginPage("/login").permitAll())`.
  Spring Security then no longer offers a page for signing out either. Both forms post to Spring
  Security, with its CSRF token; Shadwick's `SwLoginForm` and `SwUserMenu` do that (`shadwick` skill).
- **Nothing to exempt for Wicket**: the Wicket Spring Boot Starter lets Wicket's forms and Ajax calls
  through without a CSRF token, guards them itself, and opens the packaged CSS and scripts to
  visitors. Leave out the CSRF exemptions that guides for other setups show.
- **No accounts in main code.** A sketch starts without any; `SampleData` adds one for each persona
  (`testing.md`, Sample data).

## Moving a Spring MVC application over

Move one BC at a time; Wicket and Spring MVC run side by side meanwhile, since the Wicket Spring
Boot Starter passes the requests Wicket doesn't handle on to Spring MVC.

| Spring MVC | fullstack4j |
|---|---|
| `@Controller` with templates | a Wicket page in the boundary, its markup next to it under `src/main/resources` |
| `@Service` with `@Transactional` and `@PreAuthorize` | the facade in the boundary; what other BCs call moves to control |
| DTOs and form objects | records in entity, or a small mutable class bound with a `CompoundPropertyModel` for a form |
| `@RestController` | stays a controller, in the boundary |
| `@EventListener` on a service | `@ApplicationModuleListener` in the listening BC's boundary |
| a `common` or `util` package | the BC that owns the concept, or a realization package named after it |

Write the BC's spec first (`/fullstack4j new`), from what the old code does, then move the code
until its tests pass.

## Imports

The code shapes above leave out imports. The ones that aren't obvious:

| Type | Package |
|---|---|
| `@ApplicationModule`, `@NamedInterface` | `org.springframework.modulith` |
| `@ApplicationModuleListener` | `org.springframework.modulith.events` |
| `WicketMounts` | `dev.jbaby.fullstack4j.springboot` |
| `@Document` | `org.springframework.data.mongodb.core.mapping` |
| `@Id` (documents) | `org.springframework.data.annotation` |
| `MongoRepository` | `org.springframework.data.mongodb.repository` |
| `@Entity`, `@Id`, `@GeneratedValue`, `@Table`, `@Embeddable`, `@ElementCollection`, `@CollectionTable`, `@JoinColumn`, `@OrderColumn` (JPA) | `jakarta.persistence` |
| `JpaRepository`, `@EntityGraph` | `org.springframework.data.jpa.repository` |
| `@ResponseStatus` | `org.springframework.web.bind.annotation` |
| `HttpStatus` | `org.springframework.http` |
| `@PreAuthorize` | `org.springframework.security.access.prepost` |
| `AccessDeniedException` | `org.springframework.security.access` |
| `AuthorityAuthorizationManager` | `org.springframework.security.authorization` |
| `SecurityContextHolder` | `org.springframework.security.core.context` |
| `@EnableMethodSecurity` | `org.springframework.security.config.annotation.method.configuration` |
| `HttpSecurity` | `org.springframework.security.config.annotation.web.builders` |
| `withDefaults` (static import from `Customizer`) | `org.springframework.security.config` |
| `SecurityFilterChain` | `org.springframework.security.web` |
| `InMemoryUserDetailsManager` | `org.springframework.security.provisioning` |
| `@SpringBean` | `org.apache.wicket.spring.injection.annot` |
| `WicketOats`, `Oat`, `OatVariant` | `dev.jbaby.wicket.oat` |
| `OatButton`, `OatSubmitButton` | `dev.jbaby.wicket.oat.components` |
| `OatTextField`, `OatNumberField` | `dev.jbaby.wicket.oat.components.form` |
| `Shadwick` | `dev.jbaby.shadwick` |
