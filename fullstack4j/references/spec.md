# The spec

Each business component's spec is the `///` Markdown Javadoc (JEP 467) of its base
package's `package-info.java`, the only file in that package:

```
src/main/java/<base package>/<component>/package-info.java
```

It travels with the code it describes, refactors with it, and renders with `javadoc`. There is no
separate `specs/` folder and no Markdown copy to keep in sync.

## Contents

- [A complete spec](#a-complete-spec)
- [Sections](#sections)
- [Requirements in EARS](#requirements-in-ears)
- [Ids](#ids)
- [Listening components](#listening-components)
- [Calls to control](#calls-to-control) (offering and using them)
- [The system doc in the root package](#the-system-doc-in-the-root-package)
- [From briefs to specs](#from-briefs-to-specs)
- [From a sketch to a spec](#from-a-sketch-to-a-spec)
- [What the build checks](#what-the-build-checks)
- [What the system document reads](#what-the-system-document-reads)

## A complete spec

```java
/// # Ordering
/// > Take a customer's order and see it through until it ships.
///
/// ## Operations
/// - `place-order`: take an order for a customer (`Orders.place`)
/// - `open-orders`: list what still has to ship (`Orders.open`)
/// - `ship-order`: hand an open order over to shipping (`Orders.ship`)
///
/// ## Requirements
/// ### R1: Place an order
/// - R1.1 — When a customer places an order with at least one line,
///   the component shall list it as open.
/// - R1.2 — If an order has no lines, then the component shall reject it.
///
/// ### R2: Ship an order
/// - R2.1 — When an open order is shipped, the component shall no longer
///   list it as open.
/// - R2.2 — When an open order is shipped, the component shall publish
///   `OrderShipped`.
/// - R2.3 — If the order has already shipped, then the component shall
///   reject the request.
///
/// ## Events
/// - publishes `OrderShipped` (R2.2)
/// - listens to nothing
///
/// ## Entities
/// - `Order`: one document with its customer, lines and status
///
/// ## Out of scope
/// - prices and invoices (`billing`)
/// - parcels and carriers (`shipping`)
@ApplicationModule(displayName = "Ordering", allowedDependencies = {})
package com.acme.shop.ordering;

import org.springframework.modulith.ApplicationModule;
```

## Sections

In this order:

1. **`# Title`** and a `>` line: what the component is for, in one sentence. If the sentence
   needs an "and" between two unrelated jobs, it is probably two components.
2. **`## Operations`**: what the component offers, one bullet per operation. Each has a verb-noun id
   that says nothing about transport (`place-order`, not `POST /orders` or `onSubmit`), a short
   description, and the method that carries it out in backticks: the boundary's facade
   (`Orders.place`), or the control for an operation other components call (`OrderBook.summary`). Every
   operation is covered by at least one requirement group. Pages are not operations: they are
   one way to reach the operations. The spec says nothing about the UI unless a requirement is
   genuinely about it, so page tests normally carry no requirement id.
3. **`## Requirements`**: groups `### Rn: <title>`, each with statements `- Rn.m — <EARS
   statement>`. See below.
4. **`## Events`**: `publishes <Event> (<ids>)` and `listens to <Event> from <component> (<ids>)`,
   or `publishes nothing` / `listens to nothing`. Write both lines even when one is "nothing",
   so a reader knows the question was considered.
5. **`## Calls`**, only if the component calls another component's control: one line per method
   it uses, with the requirements that need it, for example
   ``- `OrderBook.summary` from `ordering` (R3)``. A reader of this one spec then sees
   everything the component depends on.
6. **`## Entities`**: the documents or JPA entities the component owns, each with a one-line
   description. Types that live only in code (a value record, an enum) don't need to be listed.
7. **`## Out of scope`**: what this component deliberately does not do, naming the component
   that does if there is one. This is where most scope arguments end.
8. **`## Decisions`**, only when there is one worth keeping: `- D1 — <choice> (not <rejected
   alternative>, because <reason>)`. It stops the next person from reopening the question.

Below the doc comes the module annotation:

```java
@ApplicationModule(displayName = "Ordering", allowedDependencies = {})
```

`allowedDependencies` lists the named interfaces of other components this one may use: `{}` for
none, `"ordering :: events"` to listen to `OrderShipped`, `"ordering :: control"` and
`"ordering :: summaries"` to call `ordering`'s control and read its records. Keep it exact.
`verify()` then fails on any dependency nobody declared. It also fails on a named interface that
doesn't exist (`No named interface named 'events' found!`), and so do the tests of components
that are finished. So while the other component lacks the event or the control, name it only in the
spec; `apply` adds the dependency together with the type.

A spec says *what* the component promises, never *how*: no class names beyond the operation's
method and the entity names, no MongoDB, JPA, Wicket or Spring terms, no field-by-field data
model.

## Requirements in EARS

Every statement follows one of the six EARS patterns, with "the component" as the system:

| Pattern | Template |
|---|---|
| Ubiquitous | The component shall `<response>`. |
| Event-driven | When `<trigger>`, the component shall `<response>`. |
| State-driven | While `<state>`, the component shall `<response>`. |
| Unwanted behaviour | If `<trigger>`, then the component shall `<response>`. |
| Optional feature | Where `<feature is included>`, the component shall `<response>`. |
| Complex | While `<state>`, when `<trigger>`, the component shall `<response>`. |

- Every statement uses **shall**, is mandatory, and has a test. There is no "should" or "may":
  a test either passes or it doesn't. Express optional behaviour with the `Where` pattern.
- Cover the unhappy paths. Most bugs live in `If … then` (invalid input, wrong state, duplicate
  delivery) and `While …` (rules that only apply in some states).
- One behaviour per statement. If a statement needs "and" to describe two outcomes that could be
  tested separately, split it.
- A statement may end with `_(why: …)_`, a short note on where the rule comes from. It is not
  tested and not traced; it explains the rule to the next reader:

  ```java
  /// - R1.2 — If the shipped order has an invoice already, then the component
  ///   shall not raise a second one.
  ///   _(why: events are delivered at least once)_
  ```

## Ids

- `Rn` names a group, `Rn.m` a statement inside it. Groups usually follow operations
  (`R1: Place an order`, `R2: Ship an order`).
- The id is the first thing on its bullet: `/// - R2.3 — …`. The traceability test finds
  requirements by exactly that shape.
- Ids are stable. Never renumber when you reorder or insert; add the next free number instead.
  A removed statement's id is retired and never reused, because a test or a commit somewhere may
  still name it.

## Listening components

A component that reacts to another component's event names the operation after what it does, and points
to the listener method:

```java
/// # Billing
/// > Bill every order that ships.
///
/// ## Operations
/// - `bill-order`: raise an invoice for a shipped order (`Invoices.on(OrderShipped)`)
/// - `list-invoices`: list every invoice raised so far (`Invoices.all`)
///
/// ## Requirements
/// ### R1: Bill a shipped order
/// - R1.1 — When an order is shipped, the component shall raise an invoice
///   for it.
/// - R1.2 — If the shipped order has an invoice already, then the component
///   shall not raise a second one.
///   _(why: events are delivered at least once)_
///
/// ## Events
/// - publishes nothing
/// - listens to `OrderShipped` from `ordering` (R1)
///
/// ## Entities
/// - `Invoice`: one document per shipped order
///
/// ## Out of scope
/// - prices and payments
/// - sending invoices to customers
@ApplicationModule(displayName = "Billing", allowedDependencies = "ordering :: events")
package com.acme.shop.billing;
```

Events are delivered at least once, so a listening component almost always needs an `If … then`
statement for a repeated delivery.

**When the publisher isn't built yet**, build it first if you can. If the listener comes first,
its `apply` creates the event's record in the publisher's `entity`, with
`@NamedInterface("events")` and the data the listener needs, and only then adds
`"ordering :: events"` to `allowedDependencies`. Until the publisher is built, only tests publish
the event. Say so in your report, and record the event under the root's `## Components`: that is
where `new` for the publisher finds it, to declare it there.

## Calls to control

When another component has to ask this one something directly (see `layout.md`), the control
method is an operation of the called component like any other, with requirements and tests:

```java
/// - `find-order`: tell other components who an order is for (`OrderBook.summary`)
```

The calling component lists the call under `## Calls`, adds the called component's named
interfaces to its `allowedDependencies`, and the root's system doc records the call under
`## Components`. A call needs a reason; if an event would do, use the event.

## The system doc in the root package

The application's root `package-info.java` describes what spans components. Keep it short, and add a
section only when there is something real to put in it:

```java
/// # Shop
/// > Take customers' orders, bill them and ship them.
///
/// ## Components
/// - `billing` listens to `ordering`'s `OrderShipped`; `ordering` knows no other component.
/// - The root links to each component's pages by their paths, and uses nothing else in them.
///
/// ## Ubiquitous language
/// - Order — what a customer asked for, line by line. Owned by `ordering`.
/// - Invoice — what a shipped order is billed with. Owned by `billing`.
///
/// ## Stack
/// - fullstack4j · base package `com.acme.shop`
package com.acme.shop;
```

- **Components**: who listens to whom and who calls whom. It is the human-readable side of the
  `allowedDependencies` annotations; keep the two in step.
- **Ubiquitous language**: domain words used by more than one component, each defined once with
  the component that owns it.
- **Stack**: tells the next agent which skill, add-ons and base package this project uses
  (`fullstack4j · MongoDB · Wicket Oat · base package com.acme.shop`).

Three more sections, only when a system brief or a decision gives them content:

- **`## Vision`**: one sentence, the outcome the system works toward, under the `>` mission line.
- **`## System invariants`**: rules that hold across components, as EARS statements with ids
  `I1`, `I2`, … (`I1 — The system shall bill a shipped order once.`). Each is enforced by
  requirements of the components involved; name them (`billing` R1.2). They are not `Rn.m` ids,
  so `SpecTraceabilityTests` leaves them alone.
- **`## Decisions`**: `- D1 — <choice> (not <rejected alternative>, because <reason>)`.

Don't list the components with their one-liners here. That list drifts; each component's own `>`
line is the source.

## From briefs to specs

Before a spec exists, `/fullstack4j brief` may have run the interview with the people who know
([briefs.md](briefs.md)). Its output lives in `docs/briefs/`, as `system-brief.md` and
`<component>-brief.md` (`<component>-<addition>-brief.md` for an addition to an existing one), so
the system document finds them. It maps onto fullstack4j like this:

| System brief | fullstack4j |
|---|---|
| System (name, mission, vision) | the root doc's `# Title`, `>` line and `## Vision` |
| Capabilities | the carving `/fullstack4j new` proposes: one business component per `new` line; `extends` lines grow an existing one |
| Interactions | the root doc's `## Components`, and each component's `## Events` and `## Calls` |
| Language | the root doc's `## Ubiquitous language` |
| Invariants | the root doc's `## System invariants`, as EARS |
| Decisions | the root doc's `## Decisions` |
| Actors, success measures, out of scope | context for the capability briefs; nothing to copy |

| Capability brief | The component's spec |
|---|---|
| Capability | the `# Title` and `>` line |
| Main scenario | `## Operations`, each step a `When … shall` statement |
| Inputs, extensions | `If … then` statements; optional paths `Where …` |
| Guarantees | part of the `If … then` statement of each failure that could break it ("… shall refuse it and leave the item available"), or a statement of its own |
| Lifecycle | `While …` statements |
| Measurable limits | no requirement: a test on time fails by chance. They stay in the brief and are measured apart from `verify` |
| Entities | `## Entities` |
| Out of scope | `## Out of scope` |
| Decisions | `## Decisions` |
| Open issues | the only questions `/fullstack4j new` still asks |
| Notes | for the step they name |

A brief written as a user story works the same way: each acceptance criterion is a statement, Given
as `While …`, When as `When …` or `If …`, Then as what the component shall do.

After a brief, run `/fullstack4j sketch`, or `/fullstack4j new` to skip the sketch. Keep the briefs
after the spec exists: they hold the why that the spec leaves out, and the document shows them.

For an existing application, `/fullstack4j recover` writes both briefs from the code
([recovery.md](recovery.md)). A brief that starts with `> Recovered from the code, not confirmed`
is a draft: get it confirmed before you write a spec from it.

## From a sketch to a spec

A sketch ([sketch.md](sketch.md)) already answers most of what `new` asks:

| Sketch | The spec |
|---|---|
| Each public facade method | an operation, with that method; ask whether a screen needs it before declaring it |
| The records the pages show | `## Entities` |
| A form's checks (a required field, a range) | `If … then` requirements |
| A screen state that matters: the empty list, a refused action, what one role sees and another doesn't | a requirement, proved by a page test with WicketTester |
| `@PreAuthorize` on a method | `While`/`If` requirements about who may do it |
| What the user changed while clicking through | the brief first, then the spec |

The spec has no section for screens. A screen is one way to reach the operations; what matters
about it becomes a requirement, and the sketch's pages stay as they are.

## What the build checks

`SpecTraceabilityTests` (in `assets/`) walks `src/main/java` for `package-info.java` files that
contain requirement ids and, for each such component, compares them with the `@DisplayName` ids of
the tests under the same package in `src/test/java`:

- an id in the spec with no test is a **gap**: "requirements without a test";
- an id in a test that the spec doesn't have is **drift**: "tests without a requirement".

Either one fails the build. Operations and entities are not checked mechanically; keeping them
in step with the code is your job during `apply`. The fullstack4j rules check one direction from
the code: every public method of a facade has a caller in main code.

## What the system document reads

`./mvnw verify -Dfullstack4j.docs` writes the system document (`setup.md`) from:

- the system brief: its `## System` lines `- mission:` and `- vision:`, `## Capabilities` (``1.
  `name` — new — what it does``), `## Actors`, `## Success measures`, `## Language`,
  `## Interactions`, `## Invariants`, `## Decisions`, `## Open issues`;
- each capability brief: shown whole, and its `## Open issues` on the gaps page;
- the root doc: the `>` line when there is no system brief, `## Components`,
  `## Ubiquitous language`, `## System invariants`, `## Decisions`, `## Stack`;
- each spec: the `# Title`, the `>` line, `## Operations`, the requirement groups and statements,
  `## Entities`, `## Out of scope`;
- the tests: a requirement is proved when a test in the component's test package whose display
  name starts with its id passes.

Each capability gets a status: **planned** (in the system brief, with no code yet or only its page
in the app map, whose `>` line starts with `Planned:`), **sketched** (code, and a spec whose `>`
line starts with `Sketch:`), **no spec** (code without requirements), **layout** (the shared
layout, which needs none), **specified** (requirements, not all proved) or **built** (every
requirement proved). With a system brief, its capabilities are the capabilities; the other
components are listed around them.

So the document is right when the briefs and specs follow these formats; a section with another
name is left out.

### The diagrams

From the starters 0.8.2 on, the document draws two diagrams, each with the same content as a table.
Nobody draws or edits them: when one is wrong, its source is.

| Diagram | Where | Drawn from |
|---|---|---|
| **Who does what**: the actors, what each capability offers them, the external systems it relies on | The start page; a component's own part on its page | The briefs: `## Actors`, the operations' ids in `## Capability` and `## Main scenario`, and the system brief's `## Interactions`. Without a capability brief, the spec's `## Operations` |
| **Entities**: what a component keeps, and what belongs to what | The component's page, below the spec's `## Entities` | The compiled JPA entities and MongoDB documents |

- A use case has the names of those who do it when its step in the brief begins with them and they
  are not all of the capability's actors: ``3. `list-loans` — the librarian asks what is out``.
- An operation that is in a brief but not in the spec yet has a dashed outline. One that only the
  spec has is left out when there is a brief: most of those serve other components.
- An entity of another component appears when its id is kept in a field named after it:
  `orderId` for `Order` or `OrderEntity`, with the same type as that entity's id. An id type of its
  own, such as `OrderId`, works under any field name. `createdBy` with a plain `Long` stays a plain
  field: say in the spec's `## Entities` whose id it is.
- Don't rename a field of an existing application only for the diagram.
