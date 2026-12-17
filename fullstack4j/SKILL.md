---
name: fullstack4j
description: Build and change features in a fullstack4j application (Spring Boot, Apache Wicket, Spring Modulith, with MongoDB or JPA), where every feature is one business component in boundary-control-entity (BCE) shape that carries its own spec in package-info.java. Use it whenever you add or change a feature, page, use case, document or JPA entity, event or call between business components in such a project; when you write or update requirements (EARS statements with ids like R2.3); when you turn a capability brief into a spec; when you set up a new fullstack4j project; or when ArchitectureTests or SpecTraceabilityTests fail, even if the user never says "fullstack4j". You can recognise such a project by Spring Modulith modules with boundary, control and entity packages, Wicket pages in the boundary, and package-info.java files with a "## Requirements" section. Invoke as `/fullstack4j new <component-or-feature>` to declare a spec, or `/fullstack4j apply <component>` to make the code match it.
argument-hint: "new|apply <component-or-feature>"
---

# fullstack4j

fullstack4j lets a small team build business applications in plain Java. One capability is one
**business component** (BC): a Spring Modulith module in boundary-control-entity (BCE) shape,
holding its Wicket pages, its logic, its persistent types and its events. Each BC states what it
promises in its own `package-info.java`, tests prove every promise by its id, and Spring Modulith
and the fullstack4j rules keep the BCs apart. This skill runs that loop: declare the spec with
the user, then change the code until `./mvnw verify` is green.

## Skills it composes

fullstack4j specializes skills from [airails](https://airails.dev) by Adam Bien. Where they are
installed, read them; where this skill says something different, this skill wins, as they
provide.

- **`bce`** defines the pattern: what boundary, control and entity hold, how BCs depend on each
  other, how to name them. fullstack4j specializes it for Spring Boot, Wicket and Spring Modulith
  (rule 3 below), and adds two constraints: no cycles between BCs, and only the records and events
  other BCs need cross a BC's border.
- **`java-conventions`** is the code style, with the overrides listed under
  [Java conventions](#java-conventions).
- **`system-brief`** and **`capability-brief`** run the stakeholder interview before a spec
  exists. A capability brief is a finished input for `new` (see below). The briefs hand off to
  `/sbce new`; in a fullstack4j project that is `/fullstack4j new`.

For the page UI, use the `wicket-oat` or the `shadwick` skill, whichever UI add-on the project
has, and for page tests the `wicket-testkit` skill.

## The rules, and why they exist

1. **One capability, one business component.** A BC is a direct subpackage of the application's
   base package (`com.acme.shop.ordering`) and a Spring Modulith module. Name it after a business
   capability, as one lowercase word (`ordering`, `billing`), never after a technical layer or an
   activity (`web`, `shared`, `util`, `ordermanagement`). One person can then own a feature from
   button to database without waiting on anyone else's layer.
2. **The spec lives in the BC.** The BC's `package-info.java` holds its spec as `///` Markdown:
   purpose, operations, numbered requirements, events, entities, out of scope. It is the source
   of truth. When code and spec disagree, change the code, or ask the user whether the spec
   should change; never quietly edit the spec to match the code. The base package holds nothing
   else. Format: [references/spec.md](references/spec.md).
3. **Boundary, control, entity.**
   - `boundary` is where the outside reaches the BC: its pages, the bean that mounts them, its
     listeners and schedules, and a **facade** (`Orders`) that opens the transaction and checks
     who may do what. Nothing outside the BC uses its boundary.
   - `control` holds logic other BCs call, or logic too big for the facade. It runs inside the
     caller's transaction and carries no `@Transactional`. Other BCs call it.
   - `entity` holds documents or JPA entities with their behaviour, repositories, and the records
     and events other BCs see.

   Dependencies point from boundary to control to entity, within a BC and across BCs. Control
   appears only when needed. Spring Modulith hides everything a BC doesn't expose: expose
   `control` with `@NamedInterface("control")` on its `package-info.java`, and each record or
   event others use with a type-level `@NamedInterface`. `verify()` fails on anything else, and
   the fullstack4j rules in `ArchitectureTests` fail on the rest of the shape. Test code is
   exempt: a BC's tests use any of its types.
4. **Events first, calls to control when needed.** BCs react to each other's events, so the
   publisher never needs to know who listens. When an event doesn't fit (a page has to show
   another BC's data right now), the caller's boundary or control calls the other BC's control,
   which answers with records. Documents and JPA entities never cross a BC's border, so each BC
   can change its storage without breaking anyone.
5. **Every requirement has a test, every test has a requirement.** Each id `Rn.m` in a spec has
   at least one test whose `@DisplayName` starts with that id, and no test names an id the spec
   doesn't have. `SpecTraceabilityTests` checks both directions and fails the build on a gap or
   on drift. Fix a failing test or delete it with its requirement; never switch it off.
   `ArchitectureTests` fails on `@Disabled`, because a disabled test would still count as
   proving its id.
6. **Done means `./mvnw verify` is green.** Not your own judgement: run it, read the failures,
   fix, run again. Wicket 11 needs JDK 21 or later. Your shell may not keep state between
   commands, so when `./mvnw -v` shows an older JDK, set one on every Maven call:
   `JAVA_HOME=<path to JDK> PATH=<path to JDK>/bin:$PATH ./mvnw verify`
   ([references/setup.md](references/setup.md) shows how to find one).

## Java conventions

Follow `java-conventions`, except where Spring Boot and Wicket need otherwise:

- **Spring beans are classes** with a package-private constructor taking their dependencies into
  `private final` fields, not interfaces with static methods: Spring creates and proxies them.
- **Wicket components are subclassed anonymously** (`new ListView<>(…) { populateItem … }`) and
  built with lambda factories (`OatButton.onClick(…)`): that is Wicket's way to say what a
  component does, and a named class per list row hides it. Injected beans in pages are
  `@SpringBean private` fields.
- **Logging is SLF4J** (`LoggerFactory.getLogger`), which Spring Boot configures, not
  `System.Logger`.
- **The application class keeps Spring Boot's `public static void main(String[] args)`**.
- **Framework getters stay**: Wicket's `getModelObject()`, and getters on JPA entities, which
  Hibernate reads. Records and your own types follow the record-style names.
- **Tests carry the requirement id** in `@DisplayName`, one test per id (see
  [references/testing.md](references/testing.md)), rather than one parameterized test per group.
- **Tests read as the system's executable spec**: named `givenX_whenY_thenZ` in the domain's
  words, with a `// given`, `// when` and `// then` block each (the one kind of comment every test
  has), one action in the `when`, and assertions only on outcomes a user or another component can
  observe, never on how the code got there. See "How a test reads" in
  [references/testing.md](references/testing.md).

## Modes

Read the mode and the BC or feature from the invocation (`/fullstack4j apply ordering`). If the
mode is missing, infer it: no spec yet means `new`; a spec whose tests are missing or red means
`apply`; otherwise ask.

### `new`: declare a business component or extend one

The input is a BC name (`/fullstack4j new returns`), a feature description in plain words, or a
capability brief.

1. **Read what exists.** Read every BC's `package-info.java` and the root package's
   `package-info.java`. Decide whether the feature is a new BC, an extension of an existing one,
   or spans several.
2. **Propose the carving and get it confirmed** before writing anything: the BC names, a one-line
   purpose for each, and whether each is new or extended. No test can tell you whether a carving
   is right, so the user decides. A system brief's capability list is a carving the user already
   confirmed.
3. **Clarify until the spec writes itself.** For each operation: what triggers it, what it
   returns or changes, which inputs are invalid, which states forbid it. Across the BC: the
   entities and their fields, what is in and out of scope, which events it publishes or listens
   to, and whether it calls another BC's control. Ask one specific question at a time and offer
   options. If you would lean on a default, name it ("I'd assume an order can't be edited after
   shipping; right?") instead of assuming silently. Stop when another engineer would write the
   same spec from the answers. For a small, well-understood feature you may instead show a
   complete draft spec with every default you chose marked, and let the user correct it.

   **A capability brief** is this step already done: take its scenarios, rules and data as the
   answers, ask only what its `## Open issues` lists, and go on with step 4.
4. **Write the spec** into the BC's `package-info.java` following
   [references/spec.md](references/spec.md). When extending, add new ids and never renumber or
   reuse old ones.
5. **For a new BC**, create its package with only the `package-info.java`, including the
   `@ApplicationModule` annotation. Write no other code in this mode.
6. **Update the root `package-info.java`** if BCs now listen to or call each other
   (`## Components`) or if a new shared term appears (`## Ubiquitous language`). A system brief
   seeds it (see `spec.md`).
7. **Report** the operations and requirement ids you declared, and suggest
   `/fullstack4j apply <component>`.

### `apply`: make the code match the spec

1. Find the BC's `package-info.java`. If there is none, suggest `/fullstack4j new` and stop.
2. Run `./mvnw verify`. If it is green and there is no gap in either direction (below), report
   that the BC already matches its spec and stop.
3. Read the gap in both directions and close it:
   - **Spec to code:** an operation with no method, or a requirement id with no test. Work test
     first: write the test named by the id ([references/testing.md](references/testing.md)),
     check it fails for the right reason, then write the code
     ([references/layout.md](references/layout.md) says where it goes and how it looks). In a
     brand-new BC, first create the facade and entities with methods that throw
     `UnsupportedOperationException`, so the tests compile and fail for the right reason.
   - **Code to spec:** a public method on the BC's facade or control with no operation, a test
     naming an id the spec doesn't have, or a document or JPA entity missing from
     `## Entities`. Don't add it to the spec yourself. Report it and let the user decide whether
     to declare it (`/fullstack4j new`) or delete it.
4. Run `./mvnw verify` again. Repeat steps 3 and 4 at most three times; after that, report what
   is still failing, quoting the actual output.

When `new` declared several BCs, apply them one at a time, starting with the BCs others call or
listen to. While you work on one, run just its tests for quick feedback
(`./mvnw test -Dtest=OrdersTests`); `SpecTraceabilityTests` keeps failing for the BCs you haven't
applied yet, and that's expected until the last one is done. The definition of done is still a
green `./mvnw verify` for the whole project.

Outside the two modes, for a quick fix or a refactoring, the same rules apply. If a change alters
behaviour, the spec and its test change with it in the same commit.

## Where things go

```
src/main/java/com/acme/shop/
├── ShopApplication.java       Spring Boot main class
├── WicketApplication.java     installs the UI add-on; mounts no page itself
├── StartPage.java             links to each BC's pages by their paths
├── package-info.java          the system: BCs, how they talk, shared words
├── ordering/                  one BC = one Spring Modulith module
│   ├── package-info.java      the spec + @ApplicationModule, nothing else
│   ├── boundary/              where the outside reaches ordering
│   │   ├── Orders.java        facade: @Component @Transactional, the operations
│   │   ├── OrdersPage.java    Wicket page, @SpringBean Orders
│   │   └── OrderMounts.java   WicketMounts bean: where the pages live
│   ├── control/               only when needed: logic other BCs call
│   └── entity/
│       ├── Order.java         MongoDB document (a record) or JPA entity, with its rules
│       ├── OrderRepository.java
│       └── OrderShipped.java  event record, @NamedInterface("events")
└── billing/
src/main/resources/com/acme/shop/ordering/boundary/OrdersPage.html    markup, same package as the page
src/test/java/com/acme/shop/
├── ArchitectureTests.java     Spring Modulith verify() + the fullstack4j rules
├── SpecTraceabilityTests.java every Rn.m has a test, every test has an Rn.m
└── ordering/OrdersTests.java  one @Test per requirement id
```

Wicket markup goes under `src/main/resources`, because the build only copies resources from
there. Details, naming and code shapes are in [references/layout.md](references/layout.md).

## Before you report "done"

- `./mvnw verify` is green, and you ran it after your last change.
- Every requirement id in the spec has a test, and every test id is in the spec
  (`SpecTraceabilityTests` passed).
- Every test you wrote or changed reads as given/when/then and asserts outcomes only.
- `ArchitectureTests` passed: no code uses another BC's boundary or anything a BC doesn't expose,
  and the fullstack4j rules hold. You fixed what they reported and silenced nothing: no class
  excluded, no rule removed, no test disabled.
- What a BC exposes, it exposes on purpose: its control for other BCs' calls, and the records and
  events they need. Nothing got a `@NamedInterface` just to silence `verify()`.
- The spec still describes what the code does. Anything you found that the spec doesn't cover is
  in your report as a question for the user, not quietly added.

## Reference files

Read them when the step calls for them, not all up front.

- [references/spec.md](references/spec.md): the spec format, EARS patterns, ids, the root
  package's system doc, and how briefs map onto them. Read before writing or changing any spec.
- [references/layout.md](references/layout.md): BC anatomy, naming, and the code shape of
  facades, control, documents, JPA entities, repositories, pages, mounts, events, listeners and
  calls between BCs; the shared layout; moving a Spring MVC application over. Read before adding
  classes to a BC or wiring BCs together.
- [references/testing.md](references/testing.md): test recipes (requirement tests, events,
  asynchronous listeners, calls to another BC, pages) and what common failures mean, each
  fullstack4j rule included. Read before writing tests or when `verify` fails.
- [references/setup.md](references/setup.md): starting a new project, the JDK, the pom with its
  add-ons, the databases in tests. Read when setting up a project or when the build itself breaks.
- `assets/`: `ArchitectureTests.java` and `SpecTraceabilityTests.java`, ready to copy into a
  project's root test package. Adjust the `package` line and the application class name.

The spec format follows SBCE by Adam Bien (sbce.space), the code layout his BCE, and the
requirements use EARS by Alistair Mavin.
