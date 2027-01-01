# The sketch: screens before the logic

`/fullstack4j sketch` turns a brief into pages people can click through, before anyone writes the
logic. The input is a capability brief or a component with its brief in `docs/briefs/`, or the system
brief for the app map. The output is real boundary code.

## Contents

- [The steps](#the-steps)
- [What a sketch looks like](#what-a-sketch-looks-like)

## The steps

1. **Read the briefs** in `docs/briefs/` and what exists: the root package, the shared layout,
   other BCs' pages.
2. **With the system brief, sketch the app map first**: the shared layout with its navigation,
   and one main page per capability, each saying what it will show. Such a capability's
   `package-info.java` has a `> Planned: …` line carrying the brief's one-liner, so the system
   document doesn't take its page for a sketch. A page only some actors may open refuses the others
   ([layout.md](layout.md), The shared layout and Signing in). Get the map confirmed.
3. **Propose the screens** from the brief's main scenario, one per step that needs one, the
   epicenter first: the screen the capability exists for. Name each screen's states: full, empty
   (the blank slate a new user sees first), and the errors its inputs can have. Get them
   confirmed before writing code.
4. **Write the sketch** in the BC: a `package-info.java` with the title, a `> Sketch: …` line
   carrying the brief's one-liner (in place of the app map's `> Planned: …`), and
   `@ApplicationModule`; pages and markup in `boundary`, the bean that mounts them, the records the
   pages show in `entity`, and a facade with the methods the real one will have, keeping its
   records in memory. Logic other BCs will call goes in `control`, in memory too. No persistence,
   no Flyway. Put the authorization (`@PreAuthorize`) where it will stay.
5. **Write the sample data**: the BC's part of `SampleData` (test code) creates records through
   the facade, and `src/test/resources/faker/<component>.yml` holds the brief's own words for
   Datafaker ([testing.md](testing.md), Sample data). Name a persona per
   actor.
6. **Run `./mvnw verify`**: the rules hold from the first sketch. Then ask the user to click
   through it with `./mvnw spring-boot:test-run` (the sketch skin, the toolbar to switch persona),
   and, with the screenshot add-on, run `/fullstack4j doc` to show the screenshots.
7. **Feed changes back**: what the user changes about behaviour goes into the brief; what they
   change about the screens, into the sketch. Report the screens, the facade's methods and the
   brief's open issues, and suggest `/fullstack4j new <component>`.

A sketch has no spec yet, so no requirement tests: `SpecTraceabilityTests` ignores a BC without
requirements. Page tests may come with it
([testing.md](testing.md) shows how they start empty without a repository).

## What a sketch looks like

A sketch is real code in the BC's real places; only the facade's body is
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
  project is on MongoDB ([setup.md](setup.md), The first database).
- **State lives where the real logic will**: in the facade when only its pages use it, in
  `control` when other BCs will call it (expose that control as usual).
- **Time comes from a `Clock` bean** (a `ClockConfiguration` in the root package), so sample data
  can give records believable dates.
- **Authorization is real** from the start: `@PreAuthorize` on the facade, as it will stay, and
  `onlyFor(…)` on the pages only some roles may open, the app map's included
  ([layout.md](layout.md), The shared layout). `SecurityConfiguration` keeps the accounts in memory
  until the BC that owns users is applied ([layout.md](layout.md), Signing in).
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
