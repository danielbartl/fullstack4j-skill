# Setting up a fullstack4j project

## Contents

- [Generate the project](#generate-the-project)
- [The JDK](#the-jdk)
- [The pom](#the-pom)
- [The databases in tests and while developing](#the-databases-in-tests-and-while-developing)
- [The root package](#the-root-package)
- [First green build](#first-green-build)

## Generate the project

Use the fullstack4j generator, a Spring Initializr with the fullstack4j stack on board:

```bash
curl https://start.fullstack4j.dev/starter.zip -o shop.zip \
     -d javaVersion=25 -d dependencies=fullstack4j,data-mongodb,wicket-oat \
     -d groupId=com.acme -d artifactId=shop -d name=shop -d packageName=com.acme.shop
unzip shop.zip
```

Or pick the same options at https://start.fullstack4j.dev. Pass the Java version explicitly. Put
the project's own group, name and package in the last line; with the ones above, the generated
classes are the `ShopApplication` and `TestShopApplication` this guide uses. Besides `fullstack4j`,
pick one database, `data-mongodb` (Spring Data MongoDB) or `data-jpa` (Spring Data JPA, on
PostgreSQL), and one UI library, `wicket-oat` or `shadwick`. The generator turns them into the
add-ons below. Don't pick Wicket, Spring Modulith or Testcontainers as well: the starters and their
add-ons bring them.

Then check the pom against [The pom](#the-pom). A generator that still produces the starters 0.7.x
(a `<version>0.7.…</version>` on `fullstack4j-spring-boot-starter`, no `fullstack4j-dependencies`)
predates business components and add-ons: update the pom as below before writing any code.

## The JDK

Wicket 11 needs **JDK 21 or later**. Check before building:

```bash
./mvnw -v              # the JDK Maven uses; must say 21 or later
```

If it doesn't, find a newer JDK (with SDKMAN under `~/.sdkman/candidates/java/`, on Linux often
under `/usr/lib/jvm/`, on macOS under `/Library/Java/JavaVirtualMachines/`) and set it on the
command itself. That works in any shell, including one that keeps no state between commands
(the path below is an example; use the one you found):

```bash
JAVA_HOME=~/.sdkman/candidates/java/25.0.4-tem PATH=~/.sdkman/candidates/java/25.0.4-tem/bin:$PATH ./mvnw verify
```

`sdk use java …` only works in an interactive shell where SDKMAN is initialised. For people
using SDKMAN, a `.sdkmanrc` with `java=<identifier>` in the project root lets `sdk env` switch
automatically.

Make the build refuse an older JDK, so it fails at once with a clear message instead of in the
compiler:

```xml
<plugin>
    <!-- Wicket 11 needs Java 21: fail fast with a clear message instead of in the compiler -->
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-enforcer-plugin</artifactId>
    <executions>
        <execution>
            <id>require-jdk-21</id>
            <goals>
                <goal>enforce</goal>
            </goals>
            <configuration>
                <rules>
                    <requireJavaVersion>
                        <version>[21,)</version>
                        <message>Build with JDK 21 or later: Wicket 11 needs it.</message>
                    </requireJavaVersion>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

Spring Boot's parent pom manages the plugin's version.

## The pom

The parent is `spring-boot-starter-parent` 4.2.x; the starters 0.8.x are built for Spring Boot
4.2. Check that the pom has the following, and add what's missing:

```xml
<properties>
    <java.version>25</java.version>
</properties>

<!-- Pins the starters, Spring Modulith, Wicket and the add-ons: nothing below names a version -->
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>dev.jbaby</groupId>
            <artifactId>fullstack4j-dependencies</artifactId>
            <version>0.8.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <!-- Wicket with the Wicket Spring Boot Starter, Spring Modulith, and WicketMounts -->
    <dependency>
        <groupId>dev.jbaby</groupId>
        <artifactId>fullstack4j-spring-boot-starter</artifactId>
    </dependency>

    <!-- Tests: WicketTester and @WicketTest, wicket-testkit, Spring Modulith's test support,
         Testcontainers, the database configurations and the fullstack4j rules -->
    <dependency>
        <groupId>dev.jbaby</groupId>
        <artifactId>fullstack4j-spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

Then **one persistence add-on** and **one UI add-on**, each a few dependencies without a version:

| Add-on | Add to `dependencies` | Add in test scope |
|---|---|---|
| MongoDB | `org.springframework.boot:spring-boot-starter-data-mongodb`, `org.springframework.modulith:spring-modulith-starter-mongodb` | `org.testcontainers:testcontainers-mongodb` |
| JPA | `org.springframework.boot:spring-boot-starter-data-jpa`, `org.springframework.modulith:spring-modulith-starter-jpa`, a JDBC driver (`org.postgresql:postgresql`), `org.springframework.boot:spring-boot-starter-flyway` with `org.flywaydb:flyway-database-postgresql` | `org.testcontainers:testcontainers-postgresql` |
| Wicket Oat | `dev.jbaby:wicket-oat-core` | |
| Shadwick | `dev.jbaby:shadwick` | |

The persistence add-on also brings Spring Modulith's event publication registry, and with it
`@ApplicationModuleListener`: without one, listeners don't compile.

Keep both starters and the BOM on the same version, and give none of the libraries they manage a
version of its own: a second version can pull a Wicket or Spring Modulith artifact off the one
the starters were built with.

A project on the starters 0.7.x moves over like this: import the BOM, drop the versions from both
starters, and add the MongoDB and Wicket Oat add-ons, which 0.7 brought by itself. Move the parent
to Spring Boot 4.2, and replace a `[25,26)` JDK check with the one above. The code then moves from
`internal` to boundary, control and entity (`layout.md`); the fullstack4j rules list every class
still in the old place.

## The databases in tests and while developing

Tests and the development run get their database from Docker, through the test starter
(package `dev.jbaby.fullstack4j.springboot.test`):

- **`MongoDbReplicaSetConfiguration`** starts `mongo:8.0` as a **replica set**. MongoDB only
  supports transactions on a replica set, and Spring Modulith runs every
  `@ApplicationModuleListener` in a transaction. To run another image, set
  `fullstack4j.test.mongodb.image`, or `FULLSTACK4J_TEST_MONGODB_IMAGE` for one machine.
- **`PostgreSqlConfiguration`** starts `postgres:18`. The schema is yours, created by Flyway as in
  production; `fullstack4j.test.postgresql.image` (or `FULLSTACK4J_TEST_POSTGRESQL_IMAGE`) runs
  another image.

Every test that touches the database imports the one for the project's add-on, for example
`@Import(MongoDbReplicaSetConfiguration.class)` (see `testing.md`). Don't write a container
configuration of your own; if the project already has one, such as a `TestcontainersConfiguration`
from an earlier setup, delete it and import the starter's wherever it was imported.

With MongoDB, Spring Modulith's event publication registry stores UUIDs, and the driver refuses to
write them until the UUID representation is set. The starter sets
`spring.mongodb.representation.uuid=standard` as a default, so `application.properties` needs
nothing for it; a value set there still wins. If publishing the first event fails with "The
uuidRepresentation has not been specified", the starter is missing or something overrides the
setting.

`TestShopApplication` (generated in the root test package) starts the app on a throwaway database
in Docker:

```java
public static void main(String[] args) {
    SpringApplication.from(ShopApplication::main)
        .with(MongoDbReplicaSetConfiguration.class)
        .run(args);
}
```

```bash
./mvnw spring-boot:test-run      # http://localhost:8080
```

To have something to click on, add a test-only configuration that places a few records through
the components' facades, and pass it to `.with(…)` as well. It lives in test code, so it never
ships and `verify()` doesn't mind which types it uses:

```java
/// A few orders for `TestShopApplication`, so the pages have something to show.
/// One of them ships, so `billing` raises an invoice for it. Test code only.
@TestConfiguration(proxyBeanMethods = false)
class DemoData {

    @Bean
    ApplicationRunner placeDemoOrders(Orders orders) {
        return args -> {
            orders.place("ACME", List.of(new Order.Line("Widget", 3)));
            var shipped = orders.place("Initech", List.of(new Order.Line("Stapler", 1)));
            orders.ship(shipped.id());
        };
    }
}
```

```java
SpringApplication.from(ShopApplication::main)
    .with(MongoDbReplicaSetConfiguration.class, DemoData.class)
    .run(args);
```

Give the `@Bean` method a name that differs from the class name in lower camel case: a class
`SampleData` with a bean method `sampleData()` fails at startup because both register a bean
called `sampleData`.

## The root package

The generator already creates the root package of a project with a database and a UI library:

- `WicketApplication`, which installs the UI add-on (`WicketOats.install(this)` or
  `Shadwick.install(this)`) and mounts nothing.
- `StartPage` with its markup: a heading and an empty `<nav>`, to which each component adds its
  link later.
- The system doc in the base package's `package-info.java`: a placeholder purpose, no components
  yet, and the stack.
- In the root test package: `ArchitectureTests` and `SpecTraceabilityTests` (copies of `assets/`)
  and `StartPageTests`.

The generated `ShopApplication` stays as it is. Fill in the system doc's purpose before the first
component, from a system brief if there is one (`spec.md`, From briefs to specs).

For a project that didn't come from the generator, create the same yourself: `WicketApplication`
and `StartPage` as shown in `layout.md`, the system doc as in `spec.md`, and `StartPageTests` as
in `testing.md`. Copy `assets/ArchitectureTests.java` and `assets/SpecTraceabilityTests.java`
into the root test package. In `ArchitectureTests`, adjust the `package` line and
`ShopApplication.class`; `SpecTraceabilityTests` only needs the `package` line. The fullstack4j
rules pass on a project without components, so `ArchitectureTests` is green from the first
build.

## First green build

```bash
./mvnw verify
```

Docker must be running for the Testcontainers tests. Once it is green, the project is ready for
`/fullstack4j new <first component>`, or for `/fullstack4j new` with a capability brief.
