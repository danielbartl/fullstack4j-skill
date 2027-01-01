# Java in a fullstack4j project

How the code reads, inside the shape that [layout.md](layout.md) gives it. Java 25, no preview
features. Code that is there already wins: follow the project's habits before these.

## Say what the requirement says, and nothing more

- **No option nobody asked for**: no flag, extension point, optional parameter or setting for a case
  no requirement states. A parameter that every caller fills with the same value is one too. When a
  requirement changes, rewrite the code to say the new thing; don't add a switch between old and
  new.
- **Three things change only on purpose**, because others rely on them: the facade's methods, the
  events and records other BCs see, and stored data, which needs a migration.
- **The project's own word for each thing, everywhere**: in the brief, the spec, the page, the code
  and the tests. Not a second word for variety, and no `data`, `info`, `item`, `result`, `process`
  or `handle` where the business has a name for it. Wicket's own names (`ListItem<Order> item`) are
  fine.

## Types

- **Records for everything that only carries data.** Classes where a framework needs them: Spring
  beans, Wicket pages and JPA entities.
- **A value with a rule or a unit is a record that checks itself** in its compact constructor:
  `Money`, `Iban`. Don't wrap a value that has neither. Don't add such a check to a record that is
  already stored in MongoDB: old documents that break it could no longer be read.
- **A business number has a name and its unit**: `PAYMENT_TERM = Duration.ofDays(30)`, never a bare
  `30`.
- The type that fits: `Duration`, `LocalDate`, `Instant`, `URI`, an enum, rather than `String` or
  `long`. A closed set of variants is a sealed interface.
- **No interface with one implementation**, and no `*Impl`.
- `Optional` only as a return type. An empty list, never `null`.

## State and dependencies

- Fields are `private`; what a bean gets through its constructor is `private final`. Tests go
  through the facade, never into a field.
- Spring beans are classes with a package-private constructor: Spring creates and proxies them.
- A change of state is an operation with the business's name, `order.ship()`, never a setter
  ([layout.md](layout.md), Documents, JPA entities and repositories).

## Methods

- `var` where the right side shows the type; pattern matching and arrow `switch`; text blocks for
  text over several lines.
- Return early instead of nesting. Give a complicated condition or calculation a name of its own.
- Streams with `.toList()` where they read better than a loop; a loop is fine.
- No `get` prefix on your own methods: `customer()`, not `getCustomer()`. JPA entities too:
  Hibernate reads their fields. Framework getters stay (`getModelObject()`).
- **Wicket components are subclassed anonymously** (`new ListView<>(…) { populateItem … }`) and
  built with lambdas (`OatButton.onClick(…)`), also with several statements: that shows what a
  component does where it stands. Elsewhere, a lambda that needs more than one statement is a
  method.
- Injected beans in pages are `@SpringBean private` fields.

## Errors and logging

- Throw a specific unchecked exception, never a bare `RuntimeException`. Refusals have their own
  shape ([layout.md](layout.md), Rejections).
- Never swallow an exception. Name one you really don't need `_`.
- Log with SLF4J (`LoggerFactory.getLogger`), which Spring Boot configures; never `System.out`.

## Comments

None by default. Write one only for a *why* the code can't show: a hidden constraint, a workaround,
something that would surprise a reader. Javadoc is Markdown (`///`). Two exceptions: the spec in
`package-info.java`, and the `// given`, `// when` and `// then` in every test
([testing.md](testing.md), which also has the rules for tests).

Ordinary imports, one type each, no module imports: they say what the class uses.
