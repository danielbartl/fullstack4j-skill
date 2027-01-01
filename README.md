# fullstack4j skill

An agent skill for building features in a [fullstack4j](https://fullstack4j.dev) application:
Spring Boot, Apache Wicket and Spring Modulith, on MongoDB or JPA, with one business component per
capability in boundary-control-entity (BCE) shape, each carrying its own spec in
`package-info.java`. It is a plain `SKILL.md` with a
`references/` folder, so it works with Claude Code and any other agent that loads
directory-based skills.

fullstack4j is an offering of [allwerker eG](https://allwerker.com/en/), a Munich cooperative of
senior engineers, which sets up, staffs and coaches small teams building this way.

## See it run

The app in [`example/`](example/) follows every rule the skill teaches. It has two business
components, `ordering` and `billing`, that know nothing of each other beyond one event.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/orders-dark.png">
  <img src="docs/screenshots/orders-light.png" width="720" alt="The ordering component's page lists two open orders, ACME and Globex, each with a Ship button.">
</picture>

**1.** `ordering` lists the open orders: a plain Wicket page with Oat components and no
JavaScript build.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/shipped-dark.png">
  <img src="docs/screenshots/shipped-light.png" width="720" alt="After clicking Ship, ACME is gone from the list and a toast says Shipped.">
</picture>

**2.** "Ship" updates the list through Ajax, shows a toast and publishes `OrderShipped`.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/invoices-dark.png">
  <img src="docs/screenshots/invoices-light.png" width="720" alt="The billing component's page lists two invoices, one per shipped order.">
</picture>

**3.** `billing` listened to `OrderShipped` and raised an invoice. It never calls `ordering`.

## What the skill does

- **`/fullstack4j brief`** interviews the people who know the business: first about the whole
  system, why it exists, who uses it and which capabilities it has; then, with a component's name,
  about one capability. It asks one question at a time with a suggested answer, guesses nothing, and
  lists what nobody could answer. The briefs stand in `docs/briefs/`.
- **`/fullstack4j sketch <component>`** turns a capability brief into clickable screens before any
  logic exists: the real pages in Shadwick's hand-drawn skin, over a facade that keeps its records
  in memory, with sample data from Datafaker and a toolbar to switch persona. Given the system
  brief, it sketches the app map first.
- **`/fullstack4j new <feature>`** asks you about the feature until the rules are clear, proposes
  which business components it belongs to, and writes the spec into the component's
  `package-info.java`: its operations, numbered requirements in EARS, events, entities and what's
  out of scope. No code yet. Given a capability brief, it asks only the brief's open issues; given a
  sketch, it turns its facade methods, records and screen states into the spec.
- **`/fullstack4j review <component>`** has a fresh agent read the spec before it turns into code.
  It looks for contradictions, missing failures, rules no test could check and words that mean two
  things, and says what would go wrong. It changes nothing; you decide.
- **`/fullstack4j apply <component>`** writes a test for every requirement id, then the code, and
  runs `./mvnw verify` until it is green. After three rounds it stops and shows you what still
  fails. A sketched component keeps its pages and sample data; only the facade's body changes.
- **`/fullstack4j doc`** writes the system document: a static site for stakeholders, developers and
  architects, built from the briefs, the specs, the test results and the screenshots, with what is
  planned, sketched, specified or built, and the gaps. From the starters 0.8.2 on it also draws who
  does what, and what each component keeps.
- **`/fullstack4j recover`** writes the briefs of an application that has none, from its code: the
  goals behind its pages and endpoints, the capabilities they form, and the rules nobody wrote down.
  It compares what the form, the checks and the schema say about each input, tries the doubtful ones
  on the running application, and lists what it can't know as open issues for you.
- **`/fullstack4j prepare`** brings the stack into an application that has another one: it looks up
  the current fullstack4j release and the Spring Boot and Java it needs, shows you the plan, and
  adds the starters, the database and UI add-ons, Flyway and the checks in small steps, with the old
  tests after each. The old pages keep working, and Wicket answers next to them.
- **An existing Spring MVC application** then moves over one capability at a time with the same two
  commands, `new` and `apply`, while its old pages keep running next to the new ones. The skill
  first reads the rules from the old code, asks about the doubtful ones, and runs the new tests
  against the old code before it moves anything.
- For any other change in a fullstack4j project, it applies the same rules without being asked.

A spec looks like this, and every `R…` id in it has a test with that id in its `@DisplayName`:

```java
/// # Ordering
/// > Take a customer's order and see it through until it ships.
///
/// ## Operations
/// - `ship-order`: hand an open order over to shipping (`Orders.ship`)
///
/// ## Requirements
/// ### R2: Ship an order
/// - R2.1 — When an open order is shipped, the component shall no longer
///   list it as open.
/// - R2.2 — When an open order is shipped, the component shall publish
///   `OrderShipped`.
/// - R2.3 — If the order has already shipped, then the component shall
///   reject the request.
@ApplicationModule(displayName = "Ordering", allowedDependencies = {})
package com.acme.shop.ordering;
```

The rules it works by:

- One capability is one business component, and one Spring Modulith module. Its base package
  holds only its spec.
- Below it, `boundary` holds the pages, their mounts, listeners and a transactional facade;
  `control` the logic other components call; `entity` the documents or JPA entities, records and
  events. Dependencies point from boundary to control to entity, and no component uses another's
  boundary.
- Components talk through events first. When one has to ask another, it calls its control, which
  answers with records, never with documents or entities. `verify()` fails on anything a
  component doesn't expose.
- Every requirement has a test and every test has a requirement; `SpecTraceabilityTests` fails
  the build on a gap or drift.
- `ArchitectureTests` runs `verify()` and the fullstack4j rules from the starter's test starter.
  They check component names, the BCE layers and their direction, where transactions and
  persistent types live, how events travel, what pages keep between requests, and that no test
  is switched off.
- Done means `./mvnw verify` is green.

## Install

With Claude Code, as a plugin from this repository's marketplace:

```bash
claude plugin marketplace add danielbartl/fullstack4j-skill
claude plugin install fullstack4j@fullstack4j
```

Inside a session, `/plugin marketplace add danielbartl/fullstack4j-skill` and
`/plugin install fullstack4j@fullstack4j` do the same. Invoke the skill as
`/fullstack4j new <component>` or `/fullstack4j apply <component>`, or just describe the feature:
Claude picks the skill up by itself. If another command is already called `fullstack4j`, use
`/fullstack4j:fullstack4j`.

The skill is complete for the process, the structure and the Java code. The plugin also brings
[wicket-testkit](https://github.com/danielbartl/wicket-testkit) for the page tests, which find
components by type, `wicket:id`, label and row instead of by WicketTester paths. It is the skill of
wicket-testkit 0.5.0, the version the fullstack4j test starter 0.8.1 brings.

Install the skill for your UI add-on next to it: `claude plugin install wicket-oat@fullstack4j`
([Wicket Oat](https://github.com/danielbartl/wicket-oat) 0.9.0) or
`claude plugin install shadwick@fullstack4j` ([Shadwick](https://github.com/danielbartl/shadwick)
0.4.1). These skills are pinned to a release in the marketplace, and a weekly job opens an issue
when a newer one is out.

For Wicket projects that don't follow fullstack4j, install the wicket-testkit skill on its own
with `claude plugin install wicket-testkit@fullstack4j`, and add
`dev.jbaby:wicket-testkit:0.5.0` in test scope to the project.

### Update

Claude Code doesn't update a plugin from this marketplace by itself unless you say so:

- **Once:** run `/plugin`, go to **Marketplaces**, choose `fullstack4j`, and pick
  **Update marketplace**. That updates every skill you installed from it.
- **Always:** turn on auto-update in the same place. Claude Code then updates them when it starts.
- **For a team:** set it in the project's `.claude/settings.json`, committed with the code:

  ```json
  {
    "extraKnownMarketplaces": {
      "fullstack4j": {
        "source": { "source": "github", "repo": "danielbartl/fullstack4j-skill" },
        "autoUpdate": true
      }
    },
    "enabledPlugins": { "fullstack4j@fullstack4j": true }
  }
  ```

- **One skill, from the terminal:** `claude plugin update fullstack4j@fullstack4j`. The command
  `claude plugin marketplace update` alone only refreshes the list of what is available.

Then run `/reload-plugins`, or start a new session. An update to the skill changes nothing in your
project: the starters move when you raise their version in the pom, or ask for `/fullstack4j prepare`.

**If you installed the skill before January 2027**, four others came with it or stood next to it: `bce`,
`java-conventions`, `system-brief` and `capability-brief` by Adam Bien. What a fullstack4j project needs
from them is part of the skill now, and `/fullstack4j brief` replaces `/system-brief` and
`/capability-brief`. Briefs you have keep working. After the update Claude Code
reports the four as failed to load; that does no harm, and removing them ends it:

```bash
for old in bce java-conventions system-brief capability-brief; do claude plugin uninstall $old@fullstack4j; done
```

Without the plugin, copy the skill folder instead:

```bash
# for all your projects
cp -r fullstack4j ~/.claude/skills/fullstack4j

# or for one project, committed with it
cp -r fullstack4j <your-project>/.claude/skills/fullstack4j
```

To update such a copy, pull this repository and copy the folder again.

Add the skills it works with (above) the same way. Other agents:
point them at the `fullstack4j/` folder, or copy it to wherever your agent looks for skills.

## What's in here

```
.claude-plugin/
└── marketplace.json    the marketplace: the fullstack4j plugin, and the skills it works with, pinned
fullstack4j/            the skill, and the plugin
├── .claude-plugin/
│   └── plugin.json     plugin metadata, with wicket-testkit as a dependency
├── SKILL.md            the rules and the modes, from brief to doc
├── references/         one file per step: briefs, sketch, spec, review, layout, Java, testing, setup, …
├── assets/             ArchitectureTests, SpecTraceabilityTests, ScreenTourTests
└── licenses/           what was adapted from others, and their licenses
example/                the shop from the screenshots, built with the skill's rules
docs/screenshots/
.github/                the example's build, and a weekly look at pinned skills and sources
```

CI builds the example and checks that the files in `fullstack4j/assets/` are identical to the
example's, so what the skill hands out is what passes there. It also validates the plugin and
the marketplace with `claude plugin validate`.

## How it was tested

Besides the example, the skill was given to a fresh agent with nothing else to go on: a project
straight from the generator and the request "a small app for booking meeting rooms". Following
the skill, it set the project up, declared two slices, as components were called then (`rooms`
and `bookings`, 26 requirement ids between them, linked by a `RoomRetired` event and a
`BookableRooms` interface), and built them until `./mvnw verify` passed with 39 tests. Its notes on where the skill was unclear went
straight back into it.

The migration guide was written while moving a small lending desk over: controllers, services, JPA
entities, Thymeleaf templates, a REST endpoint and Spring Security, with data in PostgreSQL. Its
three capabilities moved one after the other until the old code was gone and the build green. It
hasn't been tried on a large application or on one with MongoDB.

## Run the example

You need JDK 25 or later and Docker.

```bash
cd example
./mvnw verify                  # 19 tests: requirements, pages, architecture, spec traceability
./mvnw spring-boot:test-run    # http://localhost:8080 on a throwaway MongoDB, with sample orders

# the system document in target/fullstack4j-docs, with screenshots; install the browser once:
./mvnw exec:java -e -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
./mvnw verify -Dfullstack4j.docs
```

## Related

- [fullstack4j.dev](https://fullstack4j.dev): the approach and the offering
- [fullstack4j start](https://github.com/danielbartl/fullstack4j-start): the project generator
- [fullstack4j Spring Boot Starter](https://github.com/danielbartl/fullstack4j-spring-boot-starter):
  the whole stack in two dependencies and a BOM, with add-ons for MongoDB, JPA, Wicket Oat and
  Shadwick
- [Wicket Spring Boot Starter](https://github.com/danielbartl/wicket-spring-boot-starter)
- [Wicket Oat](https://github.com/danielbartl/wicket-oat): components and themes for Wicket
- [Shadwick](https://github.com/danielbartl/shadwick): shadcn/ui's look for Wicket
- [wicket-testkit](https://github.com/danielbartl/wicket-testkit): Wicket tests by locators
  instead of paths

## Credits

- **Adam Bien**, [airails](https://airails.dev) (MIT): keeping each component's spec in its own
  `package-info.java` with numbered requirements that each have a test ([SBCE](https://sbce.space)),
  the boundary-control-entity layout, the two briefs and much of the Java style are adapted from his
  skills.
- **Simon Martinelli**, [AI Unified Process
  Marketplace](https://github.com/AI-Unified-Process/marketplace) (Apache-2.0): how `recover` reads
  an application, what `review` looks for, and the guarantees in a capability brief derive from his
  skills.
- **Alistair Mavin**: the requirement patterns are [EARS](https://alistairmavin.com/ears/).

What was adapted, and the license texts, are in
[`fullstack4j/licenses`](fullstack4j/licenses/README.md). We keep our own version, rewritten for
this stack. A weekly job opens an issue when one of the parts we adapted changes at its source
(`.github/sources.json`). Somebody then reads the changes, and takes over what helps a fullstack4j
project.

## License

[MIT](LICENSE). Adapted parts: see [`fullstack4j/licenses`](fullstack4j/licenses/README.md).
