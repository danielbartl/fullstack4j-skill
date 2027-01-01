---
name: fullstack4j
description: Build and change features in a fullstack4j application (Spring Boot, Apache Wicket, Spring Modulith, with MongoDB or JPA), where every feature is one business component with boundary, control and entity packages and its own spec in package-info.java. Use it to add or change a feature, page, document, JPA entity, event or call between components in such a project; to interview people about a system or capability and write its brief; to write, update or review requirements (EARS, ids like R2.3); to sketch screens from a brief; to set up a new fullstack4j project or move an existing Spring MVC application to it; to write a human-readable document of the system; or when ArchitectureTests or SpecTraceabilityTests fail, even if nobody says "fullstack4j". Invoke as `/fullstack4j` with `brief`, `sketch`, `new`, `review`, `apply` or `doc`, and for an existing application first `recover` and `prepare`.
argument-hint: "brief|sketch|new|review|apply|doc|recover|prepare <component-or-feature>"
---

# fullstack4j

fullstack4j lets a small team build business applications in plain Java. One capability is one
**business component** (BC): a Spring Modulith module in boundary-control-entity (BCE) shape,
holding its Wicket pages, its logic, its persistent types and its events. Each BC states what it
promises in its own `package-info.java`, tests prove every promise by its id, and Spring Modulith
and the fullstack4j rules keep the BCs apart. This skill runs that loop: declare the spec with
the user, then change the code until `./mvnw verify` is green.

## The flow

```
brief (system) → brief (capability) → sketch → new → review → apply → doc
```

1. **`brief`** interviews the people who know: first why the system exists and which capabilities it
   has, then what each capability promises. The answers stand in `docs/briefs/` (`system-brief.md`,
   `<component>-brief.md`).
2. **`sketch`** turns a brief into clickable screens before anyone writes the logic (Getting Real's
   "interface first"): the real pages, in Shadwick's hand-drawn skin, over a facade that keeps
   its records in memory, with sample data. People click through it and change the brief or the
   sketch until the screens are right.
3. **`new`** declares the spec, reading the brief and the sketch.
4. **`review`** has somebody who didn't write the spec look for contradictions, missing failures and
   words that mean two things, while changing it is still cheap.
5. **`apply`** replaces the facade's in-memory body with the real logic and persistence, test
   first. The pages and the sample data stay.
6. **`doc`** writes the system document, a static site for stakeholders, developers and
   architects, from the briefs, the specs, the tests and the screenshots. It works at every
   step: before the implementation it shows what is planned and sketched.

Each step may be skipped: a small feature goes from a sentence straight to `new`.

**An existing application** in layers has code but no briefs, and another stack. **`recover`** writes
the briefs from the code, and **`prepare`** brings the current fullstack4j stack in next to the old
code. Then it joins the flow:

```
old code → recover → system brief, capability briefs → prepare → new → apply → doc
```

It then moves over one capability at a time, with `new` and `apply` and the old code running next to
the new. Read [references/migration.md](references/migration.md)
before the first step: it says how the stack comes in, how the spec is won from the old code, and in
which small steps the code moves. `recover` and `prepare` happen once, in either order.

## Skills it works with

This skill is complete for the process, the structure and the Java code. For the page UI, use the
`wicket-oat` or the `shadwick` skill, whichever UI add-on the project has, and for page tests the
`wicket-testkit` skill.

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
   fix, run again. fullstack4j needs JDK 25 or later. Your shell may not keep state between
   commands, so when `./mvnw -v` shows an older JDK, set one on every Maven call:
   `JAVA_HOME=<path to JDK> PATH=<path to JDK>/bin:$PATH ./mvnw verify`
   ([references/setup.md](references/setup.md) shows how to find one).

## Java

Java 25, in the style of [references/java.md](references/java.md). The rules that matter most:

- **Nothing no requirement asks for**: no flag, option, parameter or extension point for a case that
  might come. When a requirement changes, rewrite the code to say the new thing. Only the facade's
  methods, the events and records other BCs see, and stored data change on purpose and in steps.
- **The project's own word for each thing**, the same in the brief, the spec, the page, the code and
  the tests.
- **Tests carry the requirement id** in `@DisplayName`, one test per id, and read as the system's
  executable spec: named `givenX_whenY_thenZ` in the domain's words, with a `// given`, `// when`
  and `// then` block each, one action in the `when`, and assertions only on outcomes a user or
  another component can observe. See "How a test reads" in
  [references/testing.md](references/testing.md).

## Modes

Read the mode and the BC or feature from the invocation (`/fullstack4j apply ordering`). If the
mode is missing, infer it: no spec yet means `new`; a spec whose tests are missing or red means
`apply`; otherwise ask.

### `brief`: the interview

The input is an idea, notes, a document, or an addition to something built. The output is a brief in
`docs/briefs/`: the system brief without a component's name, a capability brief with one. Read
[references/briefs.md](references/briefs.md) first; the templates and the checks are there:

1. **Read what the user gave you and what exists**: the specs, the root's system doc, the briefs.
   Say what you understood and what is there already, and have it corrected. One actor with one goal
   needs no system brief: go straight to the capability.
2. **Ask one question at a time**, each with options and the answer you would pick. Never fill a gap
   yourself: "a few", "fast" and "the usual" are gaps.
3. **For a system, propose the carving** into capabilities with the closest alternative, and get it
   confirmed. For a capability, go through each operation: what it shows or changes, what can go
   wrong, and what must hold even then.
4. **Park what nobody can answer** under `## Open issues`, with what you would suggest.
5. **Check it, show it and save it.** If the file exists and isn't the one you were asked to work
   on, ask before you overwrite it. Suggest the next step: `/fullstack4j sketch` for the app map or
   a component, or the brief of the next capability.

### `recover`: the briefs of an existing application

The input is an application without briefs. The output is `docs/briefs/`: the system brief, one brief
per capability, and `evidence.md`, which says where each statement comes from. It changes no code. Read
[references/recovery.md](references/recovery.md) first; the steps are its own:

1. **Read the application once**: its ways in, actors, words, data, rules and tests.
2. **Group the entry points by goal**: what somebody wants to get done, not one per request.
3. **Propose the carving** of the goals into capabilities, with the closest alternative, and get it
   confirmed.
4. **Compare what each place says about each input**: template, checks when creating and when changing,
   schema, other ways in. Where they agree is a rule; where they don't is an open issue.
5. **Try the doubtful ones** on the running application, started locally on a throwaway database.
6. **Write the briefs** in the format of [references/briefs.md](references/briefs.md), marked as
   recovered.
7. **Report the open issues** and offer to go through them. Mission, success measures and scope come
   from the user, never from the code. Suggest `/fullstack4j prepare` if the stack isn't in yet, or
   else `/fullstack4j new <component>` for the first capability.

### `prepare`: the stack next to the old code

The input is an existing Spring MVC application on Spring Boot. The output is the same application on
the current fullstack4j stack: its old pages do what they did, Wicket answers next to them, and the
checks run. No capability moves. Read [references/migration.md](references/migration.md), Step 1,
first; its steps are the work, this is the frame:

1. **See where it stands**: the build file, the JDK, Spring Boot, the database and who creates its
   schema, the security configuration, the home page, the tests. Stop and say so when something comes
   first that is a project of its own: no Spring Boot, `javax.*`, WebFlux. If the fullstack4j BOM is
   already there, this is an update: compare its version with the current one, and read the notes on
   moving between them before you raise it.
2. **Look up the current versions** ([references/setup.md](references/setup.md), The current
   versions). Never take them from memory, nor from the examples in this skill.
3. **Show the plan and get it confirmed**: each version, from and to, and what people will notice (a
   new JDK on the servers, a new address for the old home page). Ask what only the user can decide:
   Shadwick or Wicket Oat, unless a brief says so, and whether the servers can run the JDK. The
   database stays the one the application has.
4. **Run the old tests** and note the result. On a branch, go through the steps of Step 1 one at a
   time, with the tests after each and a commit for each. When one turns red, fix it before the next,
   and never by changing what an old test expects.
5. **Check it as a user**: `./mvnw verify` is green, the old tests have the result they had, and every
   old page opens in the running application, signed in as each role.
6. **Report** the versions now in use, what changed for users and servers, and what is left on
   `NOT_MOVED_YET`. Name the skill of the chosen UI library to install, and suggest
   `/fullstack4j recover` if there are no briefs, or `/fullstack4j new <component>`.

### `sketch`: the screens before the logic

The input is a capability brief or a BC name with its brief in `docs/briefs/`, or the system brief
for the app map. The output is real boundary code that people click through; the shapes are in
[references/layout.md](references/layout.md), A sketch.

1. **Read the briefs** in `docs/briefs/` and what exists: the root package, the shared layout,
   other BCs' pages.
2. **With the system brief, sketch the app map first**: the shared layout with its navigation,
   and one main page per capability, each saying what it will show. Such a capability's
   `package-info.java` has a `> Planned: …` line carrying the brief's one-liner, so the system
   document doesn't take its page for a sketch. A page only some actors may open refuses the others
   (`layout.md`, The shared layout and Signing in). Get the map confirmed.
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
   Datafaker ([references/testing.md](references/testing.md), Sample data). Name a persona per
   actor.
6. **Run `./mvnw verify`**: the rules hold from the first sketch. Then ask the user to click
   through it with `./mvnw spring-boot:test-run` (the sketch skin, the toolbar to switch persona),
   and, with the screenshot add-on, run `/fullstack4j doc` to show the screenshots.
7. **Feed changes back**: what the user changes about behaviour goes into the brief; what they
   change about the screens, into the sketch. Report the screens, the facade's methods and the
   brief's open issues, and suggest `/fullstack4j new <component>`.

A sketch has no spec yet, so no requirement tests: `SpecTraceabilityTests` ignores a BC without
requirements. Page tests may come with it
([references/testing.md](references/testing.md) shows how they start empty without a repository).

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
   answers, ask only what its `## Open issues` lists, and go on with step 4. If its first line still
   says it was recovered from the code and not confirmed, nobody has agreed to it yet: show the user
   its scenarios and rules, and get them confirmed or corrected first.

   **A sketch** answers more: each public facade method is an operation (challenge each: does a
   screen need it?), the records are the entities, each form's checks are `If … then`
   requirements, and each screen state that matters (the empty list, a refused action) is a
   requirement too. Keep the facade's method names as the operations' methods.

   **Old code** of an application that is moving over answers most of it, and raises questions of its
   own: rules that stand only in a template, or hold for the form and not for the endpoint
   ([references/migration.md](references/migration.md), Step 2). `recover` has asked them already if
   there is a brief.
4. **Write the spec** into the BC's `package-info.java` following
   [references/spec.md](references/spec.md). When extending, add new ids and never renumber or
   reuse old ones.
5. **For a new BC**, create its package with only the `package-info.java`, including the
   `@ApplicationModule` annotation. Write no other code in this mode. An event or control that
   another BC doesn't have yet goes under `## Events` or `## Calls`, but not yet into
   `allowedDependencies`: that would fail the tests of finished BCs too. `apply` adds it.
6. **Update the root `package-info.java`** if BCs now listen to or call each other
   (`## Components`) or if a new shared term appears (`## Ubiquitous language`). A system brief
   seeds it (see `spec.md`).
7. **Report** the operations and requirement ids you declared. Suggest
   `/fullstack4j review <component>` when the spec has more than a handful of requirements or other BCs
   depend on it, else
   `/fullstack4j apply <component>`.

### `review`: a second look before the code

The input is a BC, or a brief; without one, every spec that isn't built yet. The output is a list of
findings. It changes nothing. Read [references/review.md](references/review.md) first:

1. **Give it to a fresh agent** that may only read and hasn't seen this conversation, with the task
   and the files from `review.md`. Without subagents, do it yourself from the files alone, and say
   so.
2. **Check each finding** against the files. Keep those that say what would go wrong, and mark the
   rest as worth a look.
3. **Report** them with a suggested answer each, and let the user decide. What they decide goes into
   the brief, or through `/fullstack4j new <component>` into the spec.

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
     **A sketched BC** already has its facade, and keeps most rules in memory, so its tests may pass the
     first time they run. A test nobody saw fail proves little: break the rules they are about in
     the sketch (drop a check, the order, a `@PreAuthorize`), see those tests fail, and undo it.
     To let the tests start empty, give the sketch a stand-in for the repository
     ([references/testing.md](references/testing.md), Requirement tests).
     Then replace the in-memory body with entities, repositories and control. Keep the pages, the
     mounts, the facade's signatures and `SampleData`; switch the skin back to the application's
     own once no BC is a sketch.
     **A BC that is already built** and gets more requirements: first change only the signatures and
     records the new requirements need, without their logic, in every caller and in the tests and
     `SampleData` too. The old tests must be green again with nothing but the new argument or field
     changed in them (only `SpecTraceabilityTests` still names the new ids). One that needs more than
     that shows an old promise breaking, so ask. Then go test first, as above. A record other BCs see
     changes their code and tests in the same step, even when their own turn comes later. A new
     column gets a new migration, which also decides what existing rows get
     ([references/layout.md](references/layout.md), The schema).
     **A capability moving over from old code**: the facade first passes its calls on to the old
     service, and the tests run against that. They must be green, except for the rules the user
     changed. Only then move the logic ([references/migration.md](references/migration.md), Step 3).
     **An event another BC doesn't publish yet**: create its record in that BC's `entity`, exposed
     as `events`, and add `"<bc> :: events"` to `allowedDependencies` in the same change
     ([references/spec.md](references/spec.md), Listening components).
     **The first BC with data** in a project without a persistence add-on: ask the user which
     database the whole system gets, unless the root `package-info.java` or a brief says so.
     Suggest PostgreSQL with JPA, and say when MongoDB fits better
     ([references/setup.md](references/setup.md), The first database, which also lists what to
     change).
   - **Code to spec:** a public method on the BC's facade or control with no operation, a test
     naming an id the spec doesn't have, or a document or JPA entity missing from
     `## Entities`. Don't add it to the spec yourself. Report it and let the user decide whether
     to declare it (`/fullstack4j new`) or delete it.
4. Run `./mvnw verify` again. Repeat steps 3 and 4 at most three times; after that, report what
   is still failing, quoting the actual output.
5. **Compare the BC's pages with its spec.** A test proves what the component does, not that a page
   offers nothing else: a requirement says pages of 20, its test passes, and a "Rows per page"
   picker left from the sketch still shows 50. Go through every control, column and URL parameter
   of each page, and look for a requirement it contradicts. Report what you find and let the user
   decide whether the page or the spec changes.

When `new` declared several BCs, apply them one at a time, starting with the BCs others call or
listen to. While you work on one, run just its tests for quick feedback
(`./mvnw test -Dtest=OrdersTests`); `SpecTraceabilityTests` keeps failing for the BCs you haven't
applied yet, and that's expected until the last one is done. The definition of done is still a
green `./mvnw verify` for the whole project.

### `doc`: the system document

1. Run `./mvnw verify -Dfullstack4j.docs`. It runs every test and writes
   `target/fullstack4j-docs/index.html`; with the screenshot add-on, the tour adds the screens
   ([references/testing.md](references/testing.md), The screenshot tour). When the tour fails, a
   page is broken or a stop is wrong: fix that first, or its screens are missing.
2. Read `gaps.html` and report it: planned capabilities, sketches without a spec, requirements
   not proved, the briefs' open issues. Give the user the path to `index.html`.

The document reads what the project already holds, so a gap is fixed at its source: a brief, a
spec, a test or a page, never in the document.

Outside the modes, for a quick fix or a refactoring, the same rules apply. If a change alters
behaviour, the spec and its test change with it in the same commit.

**A bug** is a requirement the code breaks, or one nobody wrote. Name it by its id; if none covers
the case, ask the user what should happen and add it first. Then write the test that fails because
of the bug, make the smallest change that turns it green, and run `./mvnw verify`. Report other bugs
you see on the way; don't fix them in passing.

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
├── TestShopApplication.java   ./mvnw spring-boot:test-run, with SampleData and the toolbar
├── SampleData.java            records created through the facades, personas
└── ordering/OrdersTests.java  one @Test per requirement id
src/test/resources/faker/ordering.yml   the component's words, for Datafaker
docs/briefs/                   system-brief.md, ordering-brief.md; evidence.md while moving over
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
  excluded, no rule removed, no test disabled. The one exception is the shrinking `NOT_MOVED_YET`
  list of an application that is moving over.
- What a BC exposes, it exposes on purpose: its control for other BCs' calls, and the records and
  events they need. Nothing got a `@NamedInterface` just to silence `verify()`.
- Every public facade method has a caller in main code (a page, a listener, a tool), and sample
  data stays in test code.
- No page offers what the spec rules out, or you reported it.
- The spec still describes what the code does. Anything you found that the spec doesn't cover is
  in your report as a question for the user, not quietly added.

## Reference files

Read them when the step calls for them, not all up front.

- [references/briefs.md](references/briefs.md): the interview, and the two briefs with their checks.
  Read before `brief`, and before `recover` writes them.
- [references/spec.md](references/spec.md): the spec format, EARS patterns, ids, the root package's
  system doc, and how briefs map onto them. Read before writing or changing any spec.
- [references/review.md](references/review.md): who reviews a spec or a brief, what they look for,
  and what counts as a finding. Read before `review`.
- [references/java.md](references/java.md): how the Java code reads. Read before writing any.
- [references/layout.md](references/layout.md): BC anatomy, naming, and the code shape of facades,
  control, documents, JPA entities, repositories, pages, mounts, events, listeners and calls between
  BCs; the shared layout. Read before adding classes to a BC or wiring BCs together.
- [references/recovery.md](references/recovery.md): writing the briefs of an existing application
  from its code: goals, capabilities, the rules nobody wrote down, and the evidence. Read before
  `recover`.
- [references/migration.md](references/migration.md): moving an existing Spring MVC application
  over: the stack first, then one capability at a time, and what goes wrong on the way. Read before
  `prepare`, and before touching such an application.
- [references/testing.md](references/testing.md): test recipes (requirement tests, events,
  asynchronous listeners, calls to another BC, pages) and what common failures mean, each
  fullstack4j rule included. Read before writing tests or when `verify` fails.
- [references/setup.md](references/setup.md): starting a new project, the JDK, the pom with its
  add-ons, the databases in tests, sample data, the screenshot add-on and the system document. Read
  when setting up a project or when the build itself breaks.
- `assets/`: `ArchitectureTests.java`, `SpecTraceabilityTests.java` and `ScreenTourTests.java`,
  ready to copy into a project's root test package. Adjust the `package` line, the application class
  name, and in `ScreenTourTests` the database configuration and the stops.

The briefs, the spec format and the code layout are adapted from Adam Bien's airails skills (MIT), and
the requirements use EARS by Alistair Mavin. `recover` and `review` derive from the AI Unified Process
Marketplace by Simon Martinelli (Apache-2.0). Details and licenses: [licenses/](licenses/README.md).
