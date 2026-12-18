# Testing

Four kinds of test, all run by `./mvnw verify`, and the screenshot tour, which runs only for the
system document:

| Kind | Proves | Where |
|---|---|---|
| Requirement tests | each `Rn.m` of a business component's spec | `src/test/java/<base>/<component>/<Facade>Tests.java` |
| Page tests | markup, `wicket:id`s and injection fit together | `src/test/java/<base>/<component>/<Page>Tests.java` |
| `ArchitectureTests` | components use only what others expose, no cycles, and the fullstack4j rules: names, boundary, control and entity, where transactions and documents live, what pages keep, how events travel, no `@Disabled` | root test package |
| `SpecTraceabilityTests` | every `Rn.m` has a test, every test id has an `Rn.m` | root test package |
| `ScreenTourTests` | nothing: it takes the screenshots and records who may open what, for `-Dfullstack4j.docs` | root test package |

Every test that touches the database runs against a real one in Docker via Testcontainers:
MongoDB through `MongoDbReplicaSetConfiguration`, PostgreSQL through `PostgreSqlConfiguration`,
both from the test starter (see `setup.md`). There are no mocks of repositories and no in-memory
database, so what passes here also works in production. The one thing a requirement test does
replace is another component's control: see
[A component that calls another](#a-component-that-calls-another).

Test code may use any type of any component: `verify()` and the fullstack4j rules only check main
code, apart from the rule against `@Disabled`. A component's tests use its own facade and
repository; a page test or seed data may use another component's facade to set things up.

The code shapes below use MongoDB; with JPA, import `PostgreSqlConfiguration` instead, and the rest
stays the same.

Run one test class while you work (`./mvnw test -Dtest=OrdersTests`, with a JDK set as in
`setup.md`), and the whole `./mvnw verify` before you call it done.

## Contents

- [How a test reads](#how-a-test-reads)
- [Requirement tests](#requirement-tests)
- [States the operations can't reach](#states-the-operations-cant-reach)
- [Publishing an event](#publishing-an-event)
- [Listening to an event](#listening-to-an-event)
- [Repeated delivery](#repeated-delivery)
- [A component that calls another](#a-component-that-calls-another)
- [Page tests](#page-tests)
- [Start page](#start-page)
- [Sample data](#sample-data)
- [The screenshot tour](#the-screenshot-tour)
- [Imports](#imports)
- [Architecture and traceability](#architecture-and-traceability)
- [When verify fails](#when-verify-fails)
- [When the fullstack4j rules fail](#when-the-fullstack4j-rules-fail)

## How a test reads

The tests are the system's executable specification: someone who reads only a component's tests
should learn what it promises, case by case, without opening the main code. Every test, requirement
and page tests alike, is written for that reader:

- **The name states the case** as `givenX_whenY_thenZ`, in the domain's words, not the code's:
  `givenAShippedOrder_whenItShipsAgain_thenItIsRefused`, not `shipThrowsIllegalState`. A long
  name is fine; a vague one isn't.
- **The body has three blocks**, each under its comment and separated by a blank line: `// given`
  sets up the state the case starts from, `// when` does the one thing the case is about, and
  `// then` checks what came of it. When there is nothing to set up, say so
  (`// given no orders`) and leave the block empty. These three comments are the exception to
  `java-conventions`' "no comments" default: they are the outline a reader scans.
- **One action per test.** If the `when` needs two steps, the case is really two cases, or the
  first step belongs in `given`.
- **Assert outcomes only**: what a user or another component can observe. That is the value an
  operation returns, what the facade lists afterwards, the event published, what the page shows,
  and the exception a refusal throws. Don't assert how the code got there: no `verify(…)` of calls
  on a mock, no reading private fields, no checks that the `given` worked (if the setup is wrong,
  the `then` fails anyway). Assert the exact value (`containsExactly`, `isEqualTo`) rather than
  `isNotEmpty` or `hasSize`.
- **Keep the `when` apart from the `then`**: catch a refusal with AssertJ's `catchThrowable`
  in the `when` (`var outcome = catchThrowable(() -> orders.ship(id))`) and assert on `outcome`
  in the `then`, instead of `assertThatThrownBy`. Spring Modulith's `Scenario` splits the same
  way: `stimulate` or `publish` in the `when`, `andWaitFor…` in the `then`.
- **Helpers speak the domain** (`ONE_WIDGET`, `order("ACME")`) and hide plumbing such as
  `deleteAll()` in `@BeforeEach`. Keep everything the case depends on in the test itself, so its
  `given` reads as the precondition.

`ArchitectureTests` and `SpecTraceabilityTests` are checks on the code, not cases of the system,
so they keep the names they come with.

## Requirement tests

One test class per facade, in the component's **base** test package, bootstrapping only that
component with `@ApplicationModuleTest`. One `@Test` per requirement id, with the id first in
`@DisplayName`. A requirement test writes its values out (`"ACME"`, `3`): a reader sees what the
requirement is about, and the test doesn't change when the sample data does. Datafaker is for
the data around the tests, never for what a test proves.

```java
package com.acme.shop.ordering;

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
```

- The `@DisplayName` starts with the id and a space (`"R2.3 an order cannot ship twice"`);
  `SpecTraceabilityTests` reads exactly that. The rest of it is the requirement in a few words;
  the method name is the case that proves it.
- One test per id, not one parameterized test per group: the statements of a group usually check
  different things (a list, an exception, an event), which don't share one test body.
- Test through the facade, the way the pages reach the component. The repository is only there
  to reset state. Control that other components call gets its own tests the same way
  (`OrderBookTests`), each id where the spec puts it.
- Start every test from an empty collection or table (`deleteAll()` in `@BeforeEach`). Tests
  share one database container per Spring context.
- A sketch has no repository to reset, but its page tests, and then the requirement tests, come
  before the real one. Until then, add an interface with the repository's name and place and only
  `void deleteAll()`, implemented by whatever holds the sketch's records. The real repository
  replaces it, and the tests stay as they are. Don't use `@DirtiesContext` instead: it starts the
  whole application again for every test, and a new database with it once the first component is
  applied.
- An id may have more than one test when one statement needs several cases. Each of them starts
  with the same id.

## States the operations can't reach

Some requirements are about states the operations can't create: a booking from yesterday can
only age into the past, it can't be booked there. Save such a document directly through the
repository in the test's setup; that is setup, not a shortcut around the rules under test.

For rules about "today" or "now", inject a `java.time.Clock` into the facade and call
`LocalDate.now(clock)`. Declare the production clock once on the application class:

```java
@Bean
Clock clock() {
    return Clock.systemDefaultZone();
}
```

and fix it in the test, so the requirement no longer depends on the day the build runs:

```java
@ApplicationModuleTest
@Import(MongoDbReplicaSetConfiguration.class)
class BookingsTests {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-03-01T09:00:00Z"), ZoneOffset.UTC);
        }
    }
    // ...
}
```

## Publishing an event

Spring Modulith's `Scenario` is injected as a test method parameter. `stimulate` runs the
operation and waits for the event:

```java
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
```

## Listening to an event

`publish` sends the event the way the other component would, then waits until the listener's effect
is visible. The listener runs asynchronously, so assert on the state you waited for, not right
after `publish`. The event is the `when`; the state it leads to is the `then`:

```java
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
```

## Repeated delivery

To prove a listener is idempotent, deliver the same event twice, one after the other. Through
the Spring bean, `@ApplicationModuleListener` makes each call asynchronous: the calls race and
the assertion runs before either finished. Call the bean itself instead:

```java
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
```

The bean itself has no transaction either. That is enough for this listener, which only calls the
repository. A listener that changes a JPA entity it loaded, or reads with `@Lock`, needs the
transaction Spring Modulith would open. Without it, the change is silently not saved, or the read
fails with `No active transaction`. Deliver the event in a transaction of its own then, with a
helper every delivery goes through:

```java
@Autowired TransactionTemplate transactions;

private void deliver(OrderShipped event) {
    Invoices listener = AopTestUtils.getTargetObject(invoices);
    transactions.executeWithoutResult(transaction -> listener.on(event));
}
```

Delivery itself is already covered by the `Scenario` test above; this one is about the rule.

## A component that calls another

`@ApplicationModuleTest` starts only the component under test, so the control it calls on another
component has no bean. Replace it with `@MockitoBean` and stub what the requirements need. The
control's operations and records are the agreed contract between the two components, so standing
in for them keeps the component's tests independent of the other component's rules, which that
component's own tests prove. The mock is setup, never an outcome: stub what the `given` needs, and
don't `verify` calls on it in the `then`:

```java
/// Only this component is bootstrapped, so `rooms`'s control is stood in for
/// by a mock of `RoomCatalog`, the one thing this component asks it.
@ApplicationModuleTest
@Import(MongoDbReplicaSetConfiguration.class)
class BookingsTests {

    static final BookableRoom ATLAS = new BookableRoom("atlas", "Atlas", 8);

    @Autowired Bookings bookings;
    @Autowired BookingRepository repository;
    @MockitoBean RoomCatalog rooms;

    @BeforeEach
    void startEmpty() {
        repository.deleteAll();
        when(rooms.find(anyString())).thenReturn(Optional.empty());
        when(rooms.find(ATLAS.id())).thenReturn(Optional.of(ATLAS));
    }

    // ... one @Test per requirement id, as above
}
```

Page tests (`@WicketTest`) and `@SpringBootTest` start the whole application, so there the real
control answers.

## Page tests

Page tests render a page in the whole application with Wicket's `WicketTester`. They prove the
page works (markup and `wicket:id`s match, `@SpringBean` injection works, Ajax updates the right
component), not the business rules, which the requirement tests already cover. So they carry no
requirement id unless a requirement is genuinely about the UI.

`@WicketTest`, from the Wicket Spring Boot Starter's test module, which the test starter brings, is
`@SpringBootTest` plus a `WicketTester` for each test: declare it as a parameter of the `@Test`
method (or of a `@BeforeEach`, which then gets the same one). The tester runs a new instance of
`WicketApplication`, with `@SpringBean` injection and every component's mounts, and is destroyed
after the test. No servlet container starts.

The testkit, from wicket-testkit, which the test starter brings too, wraps that tester:
`var kit = WicketTestkit.of(tester)`. With Spring Security, wrap it as
`WicketTestkit.of(tester).sameOrigin()`, so its requests carry the headers a browser sends and pass
Wicket's resource isolation. Find
components with its locators: by type, `wicket:id`, label and the row of a list. Don't address them
by component paths such as `"list:orders:0:ship"`. A path spells out the whole tree on the way to
the component, so a container wrapped around the list breaks it, and a row index silently checks
the wrong row once the order changes. For the testkit's API and what its failure messages ask you
to change, use the `wicket-testkit` skill if it is installed.

```java
package com.acme.shop.ordering;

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
}
```

- `inRowOf(order)` finds the row whose element equals the order. MongoDB documents are records,
  so that works as long as every field reads back unchanged; a JPA entity needs
  `inRowOf(Order.class, o -> o.id().equals(id), "has id " + id)`. MongoDB keeps an `Instant` only
  to the millisecond, so match a document with a timestamp set by its id too.
- `assertRows` compares a list's rows with a table whose header names the `wicket:id`s to read,
  in the order the page shows them. When the order matters, sort in the query.
- Every locator has to match exactly one component. For "none", use `kit.assertCount(locator, 0)`.
- A page the user may not open throws under `WicketTester`; only the running application answers 403:

  ```java
  @Test
  @WithMockUser(roles = "CUSTOMER")
  void givenACustomer_whenTheInvoicesOpen_thenTheyAreRefused(WicketTester tester) {
      // given a customer signed in

      // when
      var outcome = catchThrowable(() -> tester.executeUrl("invoices"));

      // then
      assertThat(outcome).hasRootCauseInstanceOf(AccessDeniedException.class);
  }
  ```
- For a `WicketTester` method the testkit doesn't wrap, pass it `kit.pathOf(locator)`.

The tester runs the application's own `WebApplication` bean, so `WicketApplication` has to be a
`@Component` (see `layout.md`). Without one, the starter's placeholder application answers instead,
and the UI add-on is never installed.

A page in another component's boundary opens by its path: `tester.executeUrl("invoices")`. That
also proves the component's `WicketMounts` bean mounted it.

A form (see "Forms" in `layout.md`) is filled through the testkit's form helper. An Oat field is a
panel that hands its label to the input inside it, so find the input by its label. An
`OatSubmitButton` is an `AjaxButton`, so `submit` sends the form through Ajax:

```java
@Test
void givenTheAddForm_whenTheUserSubmitsARoom_thenTheRoomIsAdded(WicketTester tester) {
    // given
    var kit = WicketTestkit.of(tester);
    tester.startPage(RoomsPage.class);

    // when
    kit.form(locate(Form.class).withId("add"))
        .set(locate(TextField.class).withLabel("Name"), "Atlas")
        .set(locate(TextField.class).withLabel("Capacity"), "8")
        .submit(locate(OatSubmitButton.class).withId("submit"));

    // then
    kit.assertOnAjaxResponse(locate(WebMarkupContainer.class).withId("list"));
    assertThat(rooms.all()).extracting(Room::name, Room::capacity)
        .containsExactly(tuple("Atlas", 8));
}
```

A required field left empty shows its message on the field itself; check it there with
`kit.assertFeedbackOn(locate(TextField.class).withLabel("Name"), "'Name' is required.")`.

## Start page

The root's `StartPage` belongs to no component, so give it a small test of its own. It links by
path, so the test checks both ends: the links are there, and each path opens the page a
component mounts there. Otherwise a mistyped path never shows up in `verify`:

```java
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
}
```

## Sample data

`SampleData`, in the root test package, fills the application for `./mvnw spring-boot:test-run`
and for the screenshot tour: with a sketch's in-memory facades, and after `apply` with the real
database in Docker. It creates every record through the facades, as people would, so the rules
and authorization the facades check apply to it too. It replaces the earlier `DemoData`.

```java
package com.acme.shop;

/// The shop as people would find it after a week: customers, orders, some shipped. Test code only.
@TestConfiguration(proxyBeanMethods = false)
public class SampleData {

    @Bean
    @Primary
    SampleClock sampleClock() {
        return new SampleClock();
    }

    @Bean
    Personas personas() {
        return new Personas().add("Clerk", "clerk@shop.example").add("Customer", "ada@shop.example");
    }

    @Bean
    @ConditionalOnProperty(name = SketchToolbar.SAMPLE_DATA, havingValue = "full", matchIfMissing = true)
    ApplicationRunner placeSampleOrders(Faker faker, SampleClock clock, SignedInAs signedIn, Orders orders) {
        return args -> {
            clock.startAt(Instant.now().minus(Duration.ofDays(7)));
            for (int i = 0; i < 12; i++) {
                signedIn.run("clerk@shop.example", () -> orders.place(faker.company().name(),
                        List.of(new Order.Line(faker.resolve("ordering.product"), faker.number().numberBetween(1, 5)))));
                clock.advance(Duration.ofHours(faker.number().numberBetween(2, 14)));
            }
            clock.live();
        };
    }

    @Bean
    SignedInAs signedInAs(UserDetailsService users) {
        return new SignedInAs(users);
    }
}
```

- **`Faker`** comes from the test starter, seeded (`fullstack4j.faker.seed`, 42 by default), so
  every run, and every screenshot, shows the same data. Its own providers give names, companies,
  addresses; the component's words come from `src/test/resources/faker/<component>.yml`, written
  from the brief's wording:

  ```yaml
  en:
    faker:
      ordering:
        product: ["Widget", "Gadget", "Sprocket", "Stapler"]
  ```

  Nest values that belong together (`problems.<category>`) and read them with
  `faker.resolve("ordering.problems." + category)`, so a record's fields agree with each other.
- **Reference data** that people recognise (categories, statuses) reads better written out than
  generated.
- **`SampleClock`** moves forward while the data is created and follows the real time afterwards
  (`live()`), so records get believable dates. The application reads time from a `Clock` bean.
- **`SignedInAs`** runs a facade call as a user, so `@PreAuthorize` holds; with Spring Security,
  create the personas' accounts first, through the facade that owns users, or while there is none,
  through the sketch's `InMemoryUserDetailsManager` (`layout.md`, Signing in).
- **`Personas`** names who to sign in as, one per actor of the system brief. The sketch toolbar
  and the screenshot tour use them.
- **`fullstack4j.sample-data`** picks the data: `full` (the default here) or `empty`, for the
  blank slates. The toolbar shows which one runs.
- Name the `@Bean` methods differently from the class (`placeSampleOrders`, not `sampleData`), or
  startup fails on two beans called `sampleData`.

`TestShopApplication` passes it in with the sketch toolbar, which adds a bar to every page for
switching persona:

```java
public static void main(String[] args) {
    SpringApplication.from(ShopApplication::main)
        .with(PostgreSqlConfiguration.class, SampleData.class, SketchToolbar.class)
        .run(args);
}
```

Leave out the database configuration while every BC is a sketch. Never import `SampleData` or
the toolbar into requirement or page tests: they start from an empty state of their own.

## The screenshot tour

With the screenshot add-on (`setup.md`), `ScreenTourTests` (copy it from `assets/`) starts the
application on a port with `SampleData` and the toolbar, signs in as a visitor and as each persona,
and visits every page mounted without parameters, plus the stops it names: a page with an id, a
form showing its errors. It only runs for the system document (`-Dfullstack4j.docs`):

```java
ScreenTour.of(application, "http://localhost:" + port)
    .personas(personas)
    .stop("Clerk", "/orders/1", "An order")
    .stop("Clerk", "/orders/new", "An order without lines",
            page -> page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Place")).click())
    .take();
```

A stop locates what it clicks by role and visible name, as a person would. For the blank
slates, a second class runs the same tour with `@TestPropertySource(properties =
"fullstack4j.sample-data=empty")`. The tour records what each persona got on each page (200, 403,
redirected), which the document shows as who may open what: check it against the briefs.

The tour fails when a page answers with a server error, or when a stop gives no screenshot because
its page is missing, refused or redirected. Its message names the persona, the page and the answer.

## Imports

| Type | Package |
|---|---|
| `@ApplicationModuleTest`, `Scenario` | `org.springframework.modulith.test` |
| `@MockitoBean` | `org.springframework.test.context.bean.override.mockito` |
| `AopTestUtils` | `org.springframework.test.util` |
| `TransactionTemplate` | `org.springframework.transaction.support` |
| `@WithMockUser` | `org.springframework.security.test.context.support` |
| `catchThrowable` (static import from `Assertions`) | `org.assertj.core.api` |
| `MongoDbReplicaSetConfiguration`, `PostgreSqlConfiguration` | `dev.jbaby.fullstack4j.springboot.test` |
| `@WicketTest` | `dev.jbaby.wicket.springboot.test` |
| `WicketTester` | `org.apache.wicket.util.tester` |
| `WicketTestkit` | `dev.jbaby.wicket.testkit` |
| `locate` (static import from `Locator`) | `dev.jbaby.wicket.testkit.locator` |
| `OatButton`, `OatSubmitButton` | `dev.jbaby.wicket.oat.components` |

## Architecture and traceability

Copy `ArchitectureTests.java` and `SpecTraceabilityTests.java` from `assets/` into the root test
package once per project, and adjust the `package` line and the application class name.

- `componentsUseOnlyWhatOthersExpose`: Spring Modulith's `verify()`. Fails on cycles between
  components, on any use of a type another component doesn't expose as a named interface (from
  the root too), and on dependencies missing from `allowedDependencies`.
- `followsTheFullstack4jRules`: `Fullstack4jRules` from the test starter, run with Taikai. It
  checks what `verify()` leaves alone and reports every violation in one run; the rules and
  their fixes are under [When the fullstack4j rules fail](#when-the-fullstack4j-rules-fail).
- `documentsTheArchitecture`: writes PlantUML and AsciiDoc module docs to
  `target/spring-modulith-docs`.
- `SpecTraceabilityTests`: one dynamic test per component with requirements, failing on gaps and
  drift.

## When verify fails

| Failure | Meaning and fix |
|---|---|
| `Module 'x' depends on non-exposed type … within module 'y'` | `x` (or the root) uses a type `y` doesn't expose. If `x` should react, listen to an event of `y`'s. If it must ask, call `y`'s control (`@NamedInterface("control")` on its package) and take a record from `y`'s entity, exposed with a type-level `@NamedInterface`. Never expose a document, JPA entity, repository or `y`'s boundary to make it pass. |
| `Module 'x' depends on module 'y' via … Allowed targets: …` | The named interface is missing from `x`'s `allowedDependencies`. Add it (`"y :: control"`, `"y :: events"`) to `@ApplicationModule(allowedDependencies = …)` and record it in the root's `## Components`, but only if the dependency is intended. |
| `No named interface named 'events' found!` | A component's `allowedDependencies` names an interface the other component doesn't have yet. Create the event's record there, or leave the dependency out until you do (`spec.md`, Listening components). |
| `No active transaction` in a listener's test | The test calls the bean itself, without the transaction the listener gets from Spring Modulith. Use the `deliver` helper under [Repeated delivery](#repeated-delivery). |
| `initializationError` in an `@ApplicationModuleTest`, with one of the messages above, while `ArchitectureTests` passes | Not a problem of that test. Spring Modulith checks the modules once per test run and reports a violation in whichever test comes first. Run `./mvnw test -Dtest=ArchitectureTests` to see it there, and fix it as the message says. |
| `Expected status 403 for the last response, but it was 500` | `WicketTester` runs without Spring Security's filters, which turn a refusal into a 403 or the sign-in page. Assert the exception instead, under [Page tests](#page-tests). The screenshot tour shows the real 403. |
| `Cycle detected` | Two components depend on each other. Turn one direction into an event. |
| `[ordering: requirements without a test]` … `R2.3` | Write the test for that id in that component. While you apply several components one by one, the ones you haven't reached yet show up here too; that's expected. |
| `[ordering: tests without a requirement]` … `R4.1` | A test names an id the spec doesn't have. Ask the user: declare it in the spec, or remove the test. |
| `uuidRepresentation has not been specified` | The fullstack4j starter is missing from the pom, or a property overrides its `spring.mongodb.representation.uuid=standard` (see `setup.md`). |
| `Schema validation: missing table [event_publication]`, or `relation "event_publication" does not exist` | The migration with Spring Modulith's table is missing (`layout.md`, The schema). |
| `Schema validation: missing table`, `missing column` or `wrong column type` | An entity and the migrations disagree. Add a migration, or correct the one you haven't shared yet. `missing sequence [orders_seq]`: the entity says `@GeneratedValue` without `strategy = GenerationType.IDENTITY`. After you renamed or deleted a migration, run `./mvnw clean verify`: the old file is still in `target/classes`. |
| `LazyInitializationException` on a page | The page reads a list its facade didn't load. Put `@EntityGraph(attributePaths = …)` on the repository's query (`layout.md`, Entities on pages). |
| `Failed to determine a suitable driver class`, or no connection to `localhost:27017` | The test starts the application without a database. Import `PostgreSqlConfiguration` or `MongoDbReplicaSetConfiguration` (`setup.md`, The first database). |
| `release version 25 not supported` / `class file has wrong version 69.0` / `Unsupported class file major version 69` | The build runs on a JDK older than 25. Switch to JDK 25 or later (see `setup.md`). |
| A listener test sees no effect, or sees it only sometimes | The listener is asynchronous. Use `Scenario.publish(…).andWaitForStateChange(…)`, or call the target bean as shown under [Repeated delivery](#repeated-delivery). |
| `Could not find a valid Docker environment` | Testcontainers needs a running Docker (or compatible) daemon. |
| `Container startup failed for image mongo:8.0`, and the container log says `Linux kernel versions 6.19 and newer has a known incompatibility` | The kernel running Docker is between 6.19 and 7.0.13, which MongoDB 8 refuses (`uname -r`). Not a code problem: tell the user. Until the kernel is 7.0.14 or later, run the build with `FULLSTACK4J_TEST_MONGODB_IMAGE=mongo:7.0`. Don't switch to MongoDB 9.0 or 8.2; they start but have the same bug. |
| `The screenshot tour … got no screenshot of:` | `500`: open that page as that persona and fix it. A stop with `404`, `403` or `redirected to …`: its id doesn't exist in this sample data, or its persona may not open the page. |
| `No ParameterResolver registered for parameter [… WicketTester …]` | The test class has `@SpringBootTest` instead of `@WicketTest`. |
| `MarkupNotFoundException` | The page's HTML is missing, misnamed, or not under `src/main/resources/<package path>/`. A stale copy in `target/classes` can hide this until the next `clean`. |

## When the fullstack4j rules fail

`followsTheFullstack4jRules` fails with `Found N Taikai violations for M rules!`, then one
`Rule: …` line per broken rule, followed by its violations. Find each violation below. Fix the
code: don't exclude classes, drop a rule or edit `ArchitectureTests` to get past it. If a
violation looks deliberate, ask the user.

| Violation | Meaning and fix |
|---|---|
| `… is in component shared, which isn't named after a business capability` | The package is named after a technical layer or an activity (`web`, `shared`, `util`, `config`, `ordermanagement`, …). Move its classes into the component that owns the concept, or propose a component named after a business capability to the user. With a shared page layout, name its component in `ArchitectureTests` (`layout.md`, The shared layout). |
| `… is in ordering.web, but a business component holds only ordering.boundary, ordering.control and ordering.entity` | Move the class to the layer it belongs to (`layout.md`, What goes where). |
| `… is in the base package of billing, which holds only its package-info.java` | Move the class into `billing.boundary`, `billing.control` or `billing.entity`. |
| `… in control uses … in boundary` (or entity using control or boundary) | A lower layer reaches up. Move what it needs down, or let the boundary pass it in. |
| `… uses …, the boundary of ordering` | Another component's boundary is off limits. Call `ordering`'s control instead, or link to its page by path. Only the shared layout's boundary is open to other boundaries. |
| `… is an entity and uses … in the control of ordering` | An entity may use only other entities. Move the call into a control or the boundary. |
| `… is annotated with @Transactional, which belongs in the boundary` (or `@PreAuthorize`, `@Scheduled`, a listener) | Move the annotation to the facade or listener in the boundary that calls this code. Control runs in the boundary's transaction. |
| `Class <…> does not reside in a package '….*.entity..'` | A document, JPA entity or repository is outside its component's entity. Move it there. If another component needs its data, publish an event or answer through control with a record. |
| `… is a Wicket component outside the boundary of billing` | Move the page or component into `billing.boundary`, its markup with it. |
| `no classes that are assignable to org.apache.wicket.Component should depend on classes that are repositories or belong to Spring Data, JPA or the MongoDB driver` | A page uses a repository or the persistence API. Give the facade a method for it and call that. |
| `… listens to …, which is a document` (or `a JPA entity`, or `which isn't a record`) | Listen to an event record from the publishing component's entity. An event carries ids and values, never a persistent object. |
| `… creates com.acme.shop.ordering.entity.OrderShipped, an event of ordering` | Only `ordering` may publish `OrderShipped`. To make `ordering` act, call its control (`layout.md`, Calls between business components). If none fits, ask the user whether the spec is missing an operation. |
| `Field <…Page.order> has raw type a document, a JPA entity or a record that isn't Serializable` | The page keeps a persistent object between requests. Keep its id and load it through the facade or a `LoadableDetachableModel`. A field named `val$order` is a local variable captured by an anonymous component: capture the id instead. |
| `….OrdersPage.refresh() is annotated with @Transactional` (or a page with `@Component`, `@Async`, `@EventListener`) | Spring never manages a page, so the annotation does nothing. Move the work to the facade and call it from the page. |
| `Classes should not have names matching .*(Service\|Impl\|Manager\|Creator\|Control\|Dto)` | Rename the class after what it is about (`Orders`, `OrderBook`, `OrderSummary`). Update the spec's `## Operations` if it names the class. |
| `No fields should be annotated with …Autowired` | Use constructor injection. Pages get beans through `@SpringBean`. |
| `… the self-invocation bypasses the Spring proxy …` | A bean calls its own `@Transactional`, `@Async` or listener method, so the annotation doesn't apply to that call. Move the shared work into a private method and call that from both places. |
| `….Orders.archive(java.lang.String) is a public method of the facade Orders that nothing calls` | No page, listener or tool calls the operation; tests and `SampleData` don't count. Either a screen is missing (add it, or the button on an existing page), or the operation isn't needed: ask the user whether to delete it with its operation and requirements. Don't make the method package-private or call it from a dummy to get past it. |
| `no classes should depend on classes that reside in a package 'net.datafaker..'` | Main code uses Datafaker. Move the sample data into `SampleData` in test code. |
| `Methods should not be annotated with org.junit.jupiter.api.Disabled` (or `Classes …`) | Make the test pass. If its requirement is gone, delete the test and ask the user about the spec. |
