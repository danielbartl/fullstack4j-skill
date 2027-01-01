# Setting up a fullstack4j project

## Contents

- [Generate the project](#generate-the-project)
- [The JDK](#the-jdk)
- [The current versions](#the-current-versions)
- [The pom](#the-pom)
- [The first database](#the-first-database)
- [The databases in tests and while developing](#the-databases-in-tests-and-while-developing)
- [The root package](#the-root-package)
- [Sample data, screenshots and the system document](#sample-data-screenshots-and-the-system-document)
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

**To start with sketches**, pick no database: a sketch keeps its records in memory, and the first
`apply` adds one ([The first database](#the-first-database)). Take `shadwick` for the sketch skin,
and `security` for the personas: `-d dependencies=fullstack4j,shadwick,security`. The generator then
creates no `TestShopApplication`, and its `HELP.md` asks for a database; ignore that, and write the
class yourself in the root test package:

```java
class TestShopApplication {

    public static void main(String[] args) {
        SpringApplication.from(ShopApplication::main)
            .with(SampleData.class, SketchToolbar.class)
            .run(args);
    }
}
```

Then check the pom against [The pom](#the-pom). A generator that still produces the starters 0.7.x
(a `<version>0.7.…</version>` on `fullstack4j-spring-boot-starter`, no `fullstack4j-dependencies`)
predates business components and add-ons: update the pom as below before writing any code.

## The JDK

fullstack4j needs **JDK 25 or later**: 25 is the first LTS release with Markdown Javadoc, which the
specs are written in, and the starters are compiled for it. Check before building:

```bash
./mvnw -v              # the JDK Maven uses; must say 25 or later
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
    <!-- fullstack4j needs Java 25: fail fast with a clear message instead of in the compiler -->
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-enforcer-plugin</artifactId>
    <executions>
        <execution>
            <id>require-jdk-25</id>
            <goals>
                <goal>enforce</goal>
            </goals>
            <configuration>
                <rules>
                    <requireJavaVersion>
                        <version>[25,)</version>
                        <message>Build with JDK 25 or later: fullstack4j needs it.</message>
                    </requireJavaVersion>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

Spring Boot's parent pom manages the plugin's version.

## The current versions

This skill was written with the starters 0.8.1. Before you add them to a project, look up what is
current, in this order, because each answer decides the next:

```bash
M=https://repo1.maven.org/maven2
# 1. the starters and the BOM, always the same version
curl -s $M/dev/jbaby/fullstack4j-dependencies/maven-metadata.xml | grep '<release>'
# 2. what they were built for and pin (with the version from 1)
curl -s $M/dev/jbaby/fullstack4j-spring-boot-starter-parent/0.8.1/fullstack4j-spring-boot-starter-parent-0.8.1.pom \
  | grep -E '<(spring-boot|spring-modulith|wicket|wicket-oat|shadwick)\.version>'
# 3. the newest patch of that Spring Boot line, here 4.2, for the application's parent
curl -s $M/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml \
  | grep -E '<version>4\.2\.[0-9]+<' | tail -1
```

Stay on the Spring Boot line the starters were built for, even if a newer one is out. When the
starters are newer than 0.8, read the "Moving from" part of
[their README](https://github.com/danielbartl/fullstack4j-spring-boot-starter) first: where it
differs from this skill, the README is right. Without access to Maven Central, ask the user for the
versions instead of guessing.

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
            <version>0.8.1</version>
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
| Screenshots | | `com.microsoft.playwright:playwright` |

A project of sketches (`sketch.md`) has a UI add-on and no persistence add-on yet; with
Spring Security for its personas, add `org.springframework.boot:spring-boot-starter-security`, and
`org.springframework.boot:spring-boot-starter-security-test` in test scope for `@WithMockUser`.

The persistence add-on also brings Spring Modulith's event publication registry, and with it
`@ApplicationModuleListener`: without one, listeners don't compile.

**The same with Gradle**: the Spring Dependency Management plugin imports the BOM with
`mavenBom "dev.jbaby:fullstack4j-dependencies:<version>"`, and the starters and add-ons go under
`implementation`, `runtimeOnly` (the JDBC driver) and `testImplementation`, without a version. The
commands in this skill are Maven's: `./gradlew build` stands for `./mvnw verify` there. The system
document has only been built with Maven so far.

Keep both starters and the BOM on the same version, and give none of the libraries they manage a
version of its own: a second version can pull a Wicket or Spring Modulith artifact off the one
the starters were built with.

A project on the starters 0.7.x moves over like this: import the BOM, drop the versions from both
starters, and add the MongoDB and Wicket Oat add-ons, which 0.7 brought by itself. Move the parent
to Spring Boot 4.2 and `java.version` to 25, and replace a `[25,26)` JDK check with the one above. The code then moves from
`internal` to boundary, control and entity (`layout.md`); the fullstack4j rules list every class
still in the old place.

## The first database

A project of sketches gets its database when the first BC with data is applied. It is one database
for the whole system, so the user chooses, once:

- **PostgreSQL with JPA**, the suggestion when nothing speaks against it: records that refer to each
  other, rules the database should guard (a name that is taken once), lists that filter and count.
- **MongoDB**, when each record is read and written as a whole, with its parts inside, and its shape
  changes often or differs from one to the next.

The choice decides the type of the ids: `Long` with JPA, `String` with MongoDB. A sketch uses
`Long` unless the user already chose MongoDB; choosing it later changes the ids in the facade's
signatures, the pages and `SampleData` of every sketch, so say that when you ask.

Then, once for the project:

1. Add the add-on's dependencies ([The pom](#the-pom)).
2. With JPA, write the first migration and the settings (`layout.md`, The schema).
3. Pass `PostgreSqlConfiguration.class` or `MongoDbReplicaSetConfiguration.class` to `.with(…)` in
   `TestShopApplication`, and import it in every test that starts the application, the page tests of
   other sketches and `ScreenTourTests` included: the application now needs a database to start.
4. Note the choice in the root `package-info.java`, under `## Stack`.

The BCs that are still sketches stay in memory until it is their turn.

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

To have something to click on, pass `SampleData` (records created through the facades, see
`testing.md`, Sample data) and the sketch toolbar to `.with(…)` as well. Both live in test code, so
they never ship:

```java
SpringApplication.from(ShopApplication::main)
    .with(MongoDbReplicaSetConfiguration.class, SampleData.class, SketchToolbar.class)
    .run(args);
```

`./mvnw spring-boot:test-run` starts a fresh database each time, so the sample data never mixes
with data of your own. Run it against an empty start with
`./mvnw spring-boot:test-run -Dspring-boot.run.arguments=--fullstack4j.sample-data=empty`.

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

For a project that didn't come from the generator (an application that is moving over also needs
[migration.md](migration.md)), create the same yourself: `WicketApplication`
and `StartPage` as shown in `layout.md`, the system doc as in `spec.md`, and `StartPageTests` as
in `testing.md`. Copy `assets/ArchitectureTests.java` and `assets/SpecTraceabilityTests.java`
into the root test package. In `ArchitectureTests`, adjust the `package` line and
`ShopApplication.class`; `SpecTraceabilityTests` only needs the `package` line. The fullstack4j
rules pass on a project without components, so `ArchitectureTests` is green from the first
build.

## Sample data, screenshots and the system document

The test starter brings [Datafaker](https://www.datafaker.net) and a seeded `Faker` bean for
`SampleData`, the sketch toolbar, and the system document (`dev.jbaby.fullstack4j.springboot.test`,
packages `sample`, `sketch` and `docs`):

| Property | Default | |
|---|---|---|
| `fullstack4j.faker.seed` | `42` | The same data, and the same screenshots, on every run |
| `fullstack4j.faker.locale` | `en` | The language of Datafaker's own words |
| `fullstack4j.sample-data` | `full` | Which sample data `SampleData` creates: `full` or `empty` |

The `Faker` bean also reads every `src/test/resources/faker/*.yml`.

**The system document**: `./mvnw verify -Dfullstack4j.docs` writes `target/fullstack4j-docs/`, a
static site from the briefs in `docs/briefs/`, the specs, the test results, the entity classes
(starters 0.8.2 and later) and the screenshots (`spec.md`, What the system document reads). Open `index.html` in a browser; it makes no
requests of its own, so it can be zipped and sent, or published by CI.

**Screenshots** are an add-on: add `com.microsoft.playwright:playwright` in test scope (the BOM
pins it), copy `assets/ScreenTourTests.java` into the root test package, and install the browser
once per machine:

```bash
./mvnw exec:java -e -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
```

The tour only runs for the document, so a plain `./mvnw verify` needs no browser. Without the
add-on, the document has no screenshots and no access matrix.

## First green build

```bash
./mvnw verify
```

Docker must be running for the Testcontainers tests. Once it is green, the project is ready for
`/fullstack4j new <first component>`, or for `/fullstack4j new` with a capability brief.
