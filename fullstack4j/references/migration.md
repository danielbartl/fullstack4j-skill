# Moving an existing application over

For a Spring Boot application in layers (`controller`, `service`, `repository`, `model`), with
templates and a database in use. It moves one capability at a time. After step 1, and after each
capability, the build is green and the application can be released, so the move can take weeks and
stop in between.

## Contents

- [The order of things](#the-order-of-things)
- [Step 1: the stack next to the old code](#step-1-the-stack-next-to-the-old-code)
- [Step 2: the spec, from what the old code does](#step-2-the-spec-from-what-the-old-code-does)
- [Step 3: the code, one capability at a time](#step-3-the-code-one-capability-at-a-time)
- [Step 4: the end of the old code](#step-4-the-end-of-the-old-code)
- [What becomes what](#what-becomes-what)
- [What goes wrong](#what-goes-wrong)

## The order of things

1. **`/fullstack4j prepare`**, once: the stack. Wicket, Spring Modulith and the checks, next to the
   untouched old code.
2. **`/fullstack4j recover`**, once: the briefs, from what the old code does, and the questions it
   raises ([recovery.md](recovery.md)). It changes no code, so it can also come first, to see what
   there is before deciding to move. For one small capability, go straight to 3.
3. **`/fullstack4j new <capability>`**: the spec, from its brief and the answers.
4. **`/fullstack4j apply <capability>`**: the code moves, in four small steps.
5. Again from 3 with the next capability, and at the end the old packages, templates and
   dependencies go.

The old tests keep running until the code they cover has moved. If a capability has none, the
requirement tests of step 3 are its first, and they run against the old code before it changes.

Commit after every step, the small ones too. Don't mix a step with a new feature: when a test turns
red, the move must be the only possible reason.

## Step 1: the stack next to the old code

`/fullstack4j prepare` does this step. Afterwards it is the same application on the current stack: its old
pages do what they did, Wicket answers next to them, and the checks run. No capability moves.

1. **See where it stands**: the build file, the JDK, Spring Boot, the database and who creates its
   schema, the security configuration, the home page, the tests. Stop and say so when something comes
   first that is a project of its own: no Spring Boot, `javax.*`, WebFlux. If the fullstack4j BOM is
   already there, this is an update: compare its version with the current one, and read the notes on
   moving between them before you raise it.
2. **Look up the current versions** ([setup.md](setup.md), The current versions). Never take them
   from memory, nor from the examples in this skill.
3. **Show the plan and get it confirmed**: each version, from and to, and what people will notice (a
   new JDK on the servers, a new address for the old home page). Ask what only the user can decide:
   Shadwick or Wicket Oat, unless a brief says so, and whether the servers can run the JDK. The
   database stays the one the application has.
4. **Go through [the changes](#the-changes)** on a branch, one at a time, with the tests after each
   and a commit for each. When one turns red, fix it before the next,
   and never by changing what an old test expects.
5. **Check it as a user**: `./mvnw verify` is green, the old tests have the result they had, and every
   old page opens in the running application, signed in as each role.
6. **Report** the versions now in use, what changed for users and servers, and what is left on
   `NOT_MOVED_YET`. Name the skill of the chosen UI library to install, and suggest
   `/fullstack4j recover` if there are no briefs, or `/fullstack4j new <component>`.

### The changes

Nothing of the old application changes but its pom, its home page's address and one migration. 25 and
4.2 are what the starters 0.8 need; a later one may ask for more.

1. **Run the old tests** and note the result, so you know what was red before.
2. **Move to Java 25** by itself: the JDK of the build, of the servers and of their images, and
   `java.version`. Run the tests again. Spring Boot 3.5 and 4 run on it; from an older one, upgrade
   Spring Boot first. A library that reads class files, such as Lombok or a coverage agent, may need
   a newer version.
3. **Upgrade the parent to Spring Boot 4.2** by itself, and run them again. From Spring Boot 3, or
   from `javax.*`, that upgrade is a project of its own; do it first, with its own release.
4. **Add the stack** (`setup.md`, The pom, also for Gradle): the BOM, both starters, the persistence add-on for the
   database the application already has, and a UI add-on. Drop the versions of what the BOM manages.
5. **Let Flyway own the schema** (`layout.md`, The schema), with Spring Modulith's
   `event_publication` as the next migration. If Hibernate created the schema until now
   (`ddl-auto=update`), dump the production schema into `V1__schema.sql`, set
   `spring.flyway.baseline-on-migrate=true`, and number everything new from `V2`. A database that
   already has the tables then skips `V1`; an empty one, in tests, runs it. Without that setting
   Flyway refuses to start on it (`Found non-empty schema(s) … but no schema history table`).
6. **Create the root package** by hand (`setup.md`, The root package). Wicket answers `/` from now
   on, so map the old home page to a path of its own (`/home`) and send people there until it has
   moved:

   ```java
   public class StartPage extends WebPage {

       public StartPage() {
           throw new RedirectToUrlException("home");   // org.apache.wicket.request.flow
       }
   }
   ```

7. **Move the security configuration into the root package**, with `@EnableMethodSecurity`. A
   component's tests load the root package and the component, and nothing else. In a `config` package
   the configuration would be missing there, and `@PreAuthorize` would do nothing.
8. **List the old packages** in `ArchitectureTests`. Both checks would otherwise report every old
   class:

   ```java
   /// The old application, until its code has moved into business components.
   /// This list only gets shorter: no new package goes in, and one that is
   /// empty goes out.
   static final String[] NOT_MOVED_YET = {
       "com.acme.shop.controller..",
       "com.acme.shop.model..",
       "com.acme.shop.repository..",
       "com.acme.shop.service..",
   };

   ApplicationModules modules = ApplicationModules.of(ShopApplication.class,
       resideInAnyPackage(NOT_MOVED_YET));   // JavaClass.Predicates, com.tngtech.archunit.core.domain
   ```

   and in `followsTheFullstack4jRules`, `.excludeClasses(NOT_MOVED_YET)` before `.build()`. This is
   the one exclusion the skill allows. Never put a new package on the list.

Then start the application and open its old pages, signed in as each role: the old tests may not
cover that they still render.

## Step 2: the spec, from what the old code does

With briefs from `/fullstack4j recover`, the carving is confirmed and the questions below are asked:
`new` asks what is still open and writes the spec. An answer marked `changes today's behaviour` in
`evidence.md` is an id whose test has to be red against the old code.

Without them, `/fullstack4j new` runs as usual; the old code gives most of the answers. Read everything the
capability touches: controllers, services, templates, form objects, queries, constraints in the
schema, scheduled jobs, REST endpoints and tests.

**Carve by capability, not by layer**, and confirm it with the user. Start with what others depend on
and what depends on little itself. Two services that use each other are the usual knot: decide which
of the two owns the state. In a lending desk, "is the item out?" was a query on loans, asked by the
items; once `items` keeps that itself, and `loans` tells it through `items`' control, the cycle is
gone.

**Look for the rules nobody wrote down.** They go to the user as questions, one at a time, each
with what the code does today:

| Look for | Ask |
|---|---|
| a button hidden in a template for some roles, while the service checks nothing | Is it a rule? Then the component enforces it. |
| a check in the web form that the REST endpoint or the import skips | Does it hold everywhere? |
| a constraint only the database has, or only the code | Should people get a message for it? |
| code that nothing calls, a status that is never set | Leave it behind? |
| behaviour that looks like a mistake | Keep it, or correct it with the move? |

Don't put "as the old system does" into a requirement. Write what it does. A rule the user wants
changed is written as it shall be, and you note the id: its test has to be red against the old code.

## Step 3: the code, one capability at a time

`/fullstack4j apply`, in four steps:

### a. Entity and repository

Move them with `git mv` into the component's `entity` package, unchanged except for the package.
The old code follows with new imports. The old tests are green; only `SpecTraceabilityTests` is
red, for the new ids, and stays so until b is done.

### b. The facade, and the tests against the old code

Write the facade with the operations of the spec, each passing its call on to the old service, and
the control other components need. Then write the requirement tests through the facade.

This is the step that shows whether the spec is right. Every test must be **green**, except for the
ids whose rule the user changed and for operations the old code didn't have; those must be **red**.
Anything else means the spec is wrong about the old system: find out which, and ask if the
difference matters. Don't go on with a test that surprises you.

While the facade needs the old service, its tests are `@SpringBootTest`: `@ApplicationModuleTest`
doesn't load the old packages.

### c. The logic

Move the rules into the entity, the facade and the control, until every test is green. Then:

- **Delete the old service.** The old controllers call the facade, and other old services call the
  component's control. There is never a second copy of a rule.
- **State that moves to another owner** gets a column and a migration that fills it from the
  existing rows, in the same commit as the code that keeps it up to date:

  ```sql
  alter table item add column is_out boolean not null default false;

  update item set is_out = true
  where exists (select 1 from loan where loan.item_id = item.id and loan.returned_on is null);
  ```

- **A reference to another component's entity** (`@ManyToOne Item item`) becomes its id
  (`Long itemId`), once the class holding it moves. The column is the same, so this needs no
  migration, and the foreign key may stay. Where the page showed `loan.item.name`, the facade asks
  the other component's control for the names of all the ids at once.
- **The tests become `@ApplicationModuleTest(verifyAutomatically = false)`**. The check that comes
  with the annotation doesn't know the `NOT_MOVED_YET` list; `ArchitectureTests` does it meanwhile.
- **Look for old code the component still uses.** No check reports it, because the old packages are
  excluded:

  ```bash
  grep -rnE 'com\.acme\.shop\.(controller|service|repository|model|util)\b' src/main/java/com/acme/shop/ordering
  ```

### d. The pages and endpoints

- **Mount the Wicket page at the old address**, then delete the old controller, its template and its
  form object. Bookmarks keep working, parameters too, if the page reads them:
  `getPageParameters().get("q").toString("")`.
- **The shared layout** (`layout.md`, The shared layout) comes with the first page. Its navigation
  links to the old pages by path, and the old layout's links lead to the new page, so people move
  between both without noticing more than the new look.
- **A role the old configuration asked for by address** (`/members/**`) is now asked for by the page
  and the facade (`layout.md`, Signing in). Then the rule on the address can go.
- **A `@RestController` moves into the boundary** with the same paths and the same JSON; a
  record next to it holds the shape, so a change to the entity can't change the API.
- **Old tests of the moved page go**, and page tests take their place: `MockMvc` doesn't reach
  Wicket's pages. The tests of the REST endpoint stay.

Take the packages that are empty now off `NOT_MOVED_YET`, and delete their directories: `git mv`
leaves them behind, and the system document would show them as components without a spec.

Then run `./mvnw verify`, start the application and use it across the border: something done on
an old page has to show on the new one, and the other way round.

## Step 4: the end of the old code

When the last capability has moved:

- `NOT_MOVED_YET` is empty: delete it, and copy `assets/ArchitectureTests.java` again.
- Every `@ApplicationModuleTest(verifyAutomatically = false)` becomes `@ApplicationModuleTest`.
- `StartPage` becomes a real page with links to the components.
- The template engine, its Spring Security extras and Testcontainers dependencies of your own leave
  the pom, with the old templates and styles.
- The root `package-info.java` says which components there are and who calls whom.
- `./mvnw clean verify -Dfullstack4j.docs`: `gaps.html` lists no code without a spec.

## What becomes what

| Old | fullstack4j |
|---|---|
| `@Controller` with templates | a Wicket page in the boundary, its markup next to it under `src/main/resources` |
| `@Service` with `@Transactional` and `@PreAuthorize` | the facade in the boundary; what other BCs call moves to control |
| checks at the start of a service method | the entity's constructor and methods |
| DTOs and form objects | records in entity, or a small mutable class bound with a `CompoundPropertyModel` for a form |
| `@RestController` | stays a controller, in the boundary |
| `@Scheduled` on a service | a bean of its own in the boundary, calling the facade |
| `@EventListener` on a service | `@ApplicationModuleListener` in the listening BC's boundary |
| `@ManyToOne` to another BC's entity | its id, and a question to that BC's control |
| a query joining another BC's table | state of its own, or a question to that BC's control |
| a `common` or `util` package | the BC that owns the concept, or a realization package named after it |

## What goes wrong

| Failure | Meaning and fix |
|---|---|
| `Schema validation: missing table [event_publication]` | Step 1.5: the migration is missing. |
| The old home page is gone, `/` shows `StartPage` | Step 1.6: Wicket answers `/`. |
| A test of a refusal fails with `Expecting actual not to be null` | Nothing was refused. `@EnableMethodSecurity` is missing, or the security configuration isn't in the root package (step 1.7). |
| `initializationError` in an `@ApplicationModuleTest`: `Module 'model' depends on non-exposed type …` | The check ran without the list. Set `verifyAutomatically = false` until step 4. |
| `deleteAll()` fails on a foreign key | Old tables refer to this one, and old migrations may have put rows into them. Reset with `jdbc.execute("truncate item cascade")` (`JdbcTemplate`). |
| `insert … violates foreign key constraint` in a test whose other components are mocks | The old foreign key is still there, and the mock has no row. Insert the row by SQL in the `given`, or drop the constraint in a migration. |
| A change made through control isn't saved in its test | Control runs in its caller's transaction, and the test has none. Call it inside `TransactionTemplate.executeWithoutResult(…)`. |
| An old page shows an error after an entity's getters were renamed | Java code fails to compile, templates fail only when they render. Thymeleaf reads `item.name` from `name()` too; other engines may need the getter until their page has moved. |
| A query in an old repository fails at startup | JPQL names entities and fields in a string, which no check and no rename follows. Search the `@Query` strings for the names you changed. |
