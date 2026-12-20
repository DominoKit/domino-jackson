# TeaVM Adapter Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an opt-in TeaVM runtime adapter and prove generated mapper round trips on TeaVM JavaScript and WebAssembly GC.

**Architecture:** Add a public context installation method to `JacksonContextProvider` while retaining its current lazy JVM default. Put TeaVM-specific context/bootstrap and runtime tests in a separate Maven module, using existing Java implementations where TeaVM supports them. Keep the GWT module and tests unchanged; J2CL testing remains deferred.

**Tech Stack:** Java 11 source, Maven reactor, TeaVM 0.16.0, TeaVM JUnit, JavaScript and Wasm GC browser runners.

**Spec:** User-approved Option 1 TeaVM adapter; defer J2CL test setup and assume GWT behavior remains representative for J2CL.

## Global Constraints

- Existing JVM and GWT behavior must remain unchanged unless TeaVM explicitly installs its context.
- Existing repository tests must pass without modifying their test sources.
- TeaVM context installation must happen before the first `JacksonContextProvider.get()` call.
- The TeaVM module and dependencies must not add TeaVM APIs to the existing GWT module.
- Root `mvn verify` must remain usable on the repository's Java 11 CI lane; TeaVM browser tests run on JDK 17 or newer.
- Cover generated mapper serialization and deserialization on both TeaVM JavaScript and Wasm GC.

## Review Focus

- Existing mapper initialization might fetch the context before bootstrap: test a generated mapper after explicit TeaVM bootstrap.
- A nullable or late provider install can make behavior ambiguous: reject null and document the ordering contract.
- Existing server implementations may use unsupported Java APIs: compile and execute representative date, collection, and string cases on both targets.
- Wasm GC test artifacts may need a browser runner and HTTP serving: configure and document the exact runner requirements.
- Reactor changes could disturb current builds: run the unchanged root `mvn verify -B -e` command.

---

### Task 1: Add context installation seam

**Files:**
- Modify: `domino-jackson/src/main/java/org/dominokit/jackson/JacksonContextProvider.java`
- Test: `domino-jackson/src/test/java/org/dominokit/jackson/server/JacksonContextProviderTest.java`
- Test: existing JVM/GWT suites, unchanged

**Interfaces:**
- Produces: `public static void install(JacksonContext context)`; rejects null and replaces the cached context.
- Existing `get()` continues to lazily create `ServerJacksonContext` when no context was installed.

- [ ] Add `install(JacksonContext)` with null validation and Javadoc specifying that callers install before first provider access.
- [ ] Add a JVM unit test that installing a context makes `get()` return the same instance and null installation throws `NullPointerException`.
- [ ] Run `mvn -pl domino-jackson -am test` and confirm current tests pass.

### Task 2: Add TeaVM module and generated mapper round-trip coverage

**Files:**
- Create: `domino-jackson-teavm/pom.xml`
- Create: `domino-jackson-teavm/src/main/java/org/dominokit/jackson/teavm/TeaVMJacksonContext.java`
- Create: `domino-jackson-teavm/src/main/java/org/dominokit/jackson/teavm/TeaVMJackson.java`
- Create: `domino-jackson-teavm/src/main/java/org/dominokit/jackson/teavm/TeaVMDateFormat.java`
- Create: TeaVM context-factory substitution and service registration under `domino-jackson-teavm/src/main/`
- Create: `domino-jackson/src/main/java/org/dominokit/jackson/DefaultContextFactory.java`
- Create: TeaVM JUnit test fixture and mapper model under `domino-jackson-teavm/src/test/java/`
- Create: `domino-jackson-teavm/src/test/java/org/dominokit/jackson/teavm/JvmDateDispatchTest.java`
- Create: `domino-jackson-teavm/src/main/java/org/dominokit/jackson/teavm/TeaVMDateFormat.java` to use TeaVM-supported millisecond conversions without changing JVM `Date.toInstant()` dispatch
- Modify: `domino-jackson/src/main/java/org/dominokit/jackson/deser/map/key/DefaultDateKeyParser.java` to use TeaVM-supported millisecond conversions and accept the library's own formatted date-key output
- Modify: `domino-jackson/src/main/java/org/dominokit/jackson/deser/bean/AbstractBeanJsonDeserializer.java` to safely handle an empty required-properties set
- Modify: root `pom.xml` to include the new module

**Interfaces:**
- `TeaVMJackson.install()` installs the module's `JacksonContext` through `JacksonContextProvider.install`.
- The test fixture calls `TeaVMJackson.install()` before generated mapper use.
- Test generated mapper serialization/deserialization of representative scalar, enum, date, array/list/map (including a date-keyed map), nested bean, null, and object identity fields.

- [ ] Add the independent Maven module and TeaVM 0.16.0 JavaScript/Wasm GC JUnit test configuration.
- [ ] Isolate TeaVM test tooling behind a JDK 17+ profile so the Java 11 root CI lane remains buildable.
- [ ] Implement a context with TeaVM-compatible implementations; avoid extending `JsJacksonContext`.
- [ ] Keep TeaVM millisecond conversions in `TeaVMDateFormat`; preserve the JVM default formatter's virtual `Date.toInstant()` behavior. Substitute the provider's lazy default factory at TeaVM compile time so the JVM-only server context is not reachable there.
- [ ] Replace the unsupported `Date.from(Instant)` call in `DefaultDateKeyParser` with an equivalent millisecond conversion.
- [ ] Add date-key parsing for the default `DefaultDateFormat` output (`yyyy-MM-dd'T'HH:mm:ss.SSSZ`) so a `Map<Date, ...>` generated mapper round trip works with default settings.
- [ ] Skip required-property removal when the set is empty, since `Collections.emptySet().remove()` throws in TeaVM; retain missing-required-property validation.
- [ ] Reject malformed date map keys when TeaVM's RFC parser returns null, and assert the mapper reports a deserialization error on JS and Wasm GC.
- [ ] Assert that JVM date subclasses retain their `toInstant()` overrides, including `java.sql.Date` through the timezone overload.
- [ ] Add a small annotated model and assert serialization and deserialization results through generated mapper APIs.
- [ ] Run TeaVM JUnit tests in JavaScript and Wasm GC browser modes.

### Task 3: Document opt-in use and run regression gate

**Files:**
- Modify: `domino-jackson/src/main/java/org/dominokit/jackson/ServerJacksonContext.java` to keep its class documentation consistent with the install hook
- Modify: `README.md`

- [ ] Update `ServerJacksonContext` class documentation to describe it as the default context rather than the unconditional provider result.
- [ ] Document the TeaVM module, explicit `TeaVMJackson.install()` bootstrap ordering, supported output targets, and commands to run the TeaVM tests.
- [ ] Run `mvn verify -B -e` from the repository root and confirm existing JVM/GWT checks plus the new module pass.

