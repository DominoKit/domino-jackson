![logoimage](https://raw.githubusercontent.com/DominoKit/DominoKit.github.io/master/logo/128.png)

<a title="Gitter" href="https://gitter.im/DominoKit/domino"><img src="https://badges.gitter.im/Join%20Chat.svg"></a>
[![Development Build Status](https://github.com/DominoKit/domino-jackson/actions/workflows/deploy.yaml/badge.svg?branch=development)](https://github.com/DominoKit/domino-jackson/actions/workflows/deploy.yaml/badge.svg?branch=development)
![Maven Central](https://img.shields.io/badge/Release-1.0.0--RC3-green)
![Sonatype Nexus (Snapshots)](https://img.shields.io/badge/Snapshot-HEAD--SNAPSHOT-orange)
![GWT3/J2CL compatible](https://img.shields.io/badge/GWT3/J2CL-compatible-brightgreen.svg)

# Domino-jackson

[Domino-jackson](https://dominokit.com/solutions/domino-jackson/v1) is an annotation-processor-based JSON mapper for the JVM, [GWT](http://www.gwtproject.org/), [J2CL](https://github.com/google/j2cl), and [TeaVM](#teavm) through an opt-in adapter. It is based on [gwt-jackson](https://github.com/nmorel/gwt-jackson); thanks to [Nicolas Morel](https://github.com/nmorel) for the original work.

The same generated mappers can be used on the server and in the browser, enabling shared DTOs, easier testing, and consistent JSON behavior across environments.

## Contents

- [Overview](#overview)
- [Modules](#modules)
- [Requirements](#requirements)
- [Install](#install)
- [TeaVM](#teavm)
- [Quick example](#quick-example)
- [Annotations](#annotations)
- [Registry generation](#registry-generation)
- [Custom serializers and deserializers](#custom-serializers-and-deserializers)
- [Runtime contexts](#runtime-contexts)
- [Build and test](#build-and-test)
- [Documentation](#documentation)
- [License](#license)

## Overview

Domino-jackson generates JSON mappers, readers, and writers at compile time. It avoids runtime reflection (important for GWT/J2CL) and provides a small runtime API that works the same on JVM and browser targets.

Core capabilities include:

- Compile-time generation of `ObjectMapper`, `ObjectReader`, and `ObjectWriter` implementations.
- Optional registry generation for type-safe mapper lookups.
- Custom serializers/deserializers via annotations.
- Consistent behavior across JVM, GWT, and J2CL.

## Modules

- `domino-jackson`: runtime library, JSON reader/writer APIs, and GWT module resources.
- `domino-jackson-processor`: annotation processor that generates mapper implementations and registries.
- `domino-jackson-teavm`: opt-in runtime adapter for TeaVM JavaScript and WebAssembly GC (Wasm GC) output.

## Requirements

- Java 11+ for builds (the parent POM sets `maven.compiler.release` to 11).
- Maven 3.6.0+ (matches the project documentation).
- A build that runs annotation processing (Maven or Gradle).
- For GWT/J2CL usage, include the GWT module `org.dominokit.jackson.Jackson` (see `domino-jackson/src/main/module.gwt.xml`).

## Install

Add the runtime dependency and the processor. Replace `VERSION` with a release or snapshot:

```xml
<properties>
  <domino.jackson.version>VERSION</domino.jackson.version>
</properties>

<dependencies>
  <dependency>
    <groupId>org.dominokit</groupId>
    <artifactId>domino-jackson</artifactId>
    <version>${domino.jackson.version}</version>
  </dependency>
  <dependency>
    <groupId>org.dominokit</groupId>
    <artifactId>domino-jackson-processor</artifactId>
    <version>${domino.jackson.version}</version>
    <scope>provided</scope>
  </dependency>
</dependencies>
```

For Maven annotation processing (recommended):

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>org.dominokit</groupId>
        <artifactId>domino-jackson-processor</artifactId>
        <version>${domino.jackson.version}</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

If you use GWT, add the module inherit:

```xml
<inherits name="org.dominokit.jackson.Jackson"/>
```

## TeaVM

Add the adapter dependency to the application you compile with TeaVM. Use the same Domino-jackson version for the adapter and annotation processor.

```xml
<dependency>
  <groupId>org.dominokit</groupId>
  <artifactId>domino-jackson-teavm</artifactId>
  <version>${domino.jackson.version}</version>
</dependency>
```

The adapter supports JavaScript and WebAssembly GC (Wasm GC) output. Call `TeaVMJackson.install()` at the start of the TeaVM entry point, before the first call to `JacksonContextProvider.get()` or any use of Jackson components. This includes static initialization that accesses a generated mapper or registry.

```java
import org.dominokit.jackson.teavm.TeaVMJackson;

public class App {
  public static void main(String[] args) {
    TeaVMJackson.install();
    PersonMapper mapper = PersonMapperImpl.INSTANCE;
  }
}
```

## Quick example

Define a POJO and a mapper interface, then use the generated implementation:

```java
public class Person {
  public String firstName;
  public String lastName;
}

@JSONMapper
public interface PersonMapper extends ObjectMapper<Person> {}

PersonMapper mapper = PersonMapperImpl.INSTANCE;
Person person = mapper.read("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\"}");
String json = mapper.write(person);
```

Alternatively, annotate the POJO directly:

```java
@JSONMapper
public class Person {
  public String firstName;
  public String lastName;
}

Person person = new Person();
person.firstName = "Ada";
person.lastName = "Lovelace";

String json = Person_MapperImpl.INSTANCE.write(person);
```

The processor generates `PersonMapperImpl` (for interface-based mappers) or `Person_MapperImpl` (for POJO-based mappers), each with a public `INSTANCE` singleton.

## Annotations

- `@JSONMapper` on a POJO or on an interface that extends `ObjectMapper<T>` generates a mapper.
- `@JSONReader` on an interface that extends `ObjectReader<T>` generates a reader-only mapper.
- `@JSONWriter` on an interface that extends `ObjectWriter<T>` generates a writer-only mapper.
- `@JSONRegistration("Prefix")` on a package generates a registry named `PrefixJsonRegistry`.

## Supported Jackson annotations

Domino-jackson supports the following Jackson annotations (with noted limitations):

- `@JsonIgnoreProperties(ignoreUnknown = true)`
- `@JsonIgnore`
- `@JsonProperty` (including `access` on fields: `READ_ONLY` serializes only, `WRITE_ONLY` deserializes only, and `READ_WRITE` allows both; `AUTO` keeps the default behavior)
- `@JsonFormat`
- `@JsonInclude`
- `@JsonDeserialize(builder = SomeBuilder.class)`
- `@JsonPOJOBuilder(buildMethodName = "create")`
- `@JsonIdentityInfo` (limited: `@JsonIdentityReference` is not supported)
- `@JsonTypeInfo` (partial support; see Polymorphism)
- `@JsonSubTypes`
- `@JsonFilter` for runtime property selection using Domino's filter provider API (serialization only; see below).
- `@JsonSerialize(using = ...)` and `@JsonSerialize(contentUsing = ...)` on a property, through a
  Domino serializer registered for the named class (see Custom serializers and deserializers).
- `@JsonDeserialize(using = ...)` and `@JsonDeserialize(contentUsing = ...)` on a property, through a
  Domino deserializer registered for the named class (same section).

`@JsonProperty(access = ...)` is applied by generated serializers and deserializers for field-backed
properties. `@JsonIgnore` continues to take precedence. Creator parameters, builder properties, and
method-only `@JsonProperty(access = ...)` declarations use separate processor paths and are not
covered by this support. `READ_WRITE` uses Domino's existing generated field/getter/setter access;
it does not add runtime reflection to reach otherwise inaccessible members.

### Runtime property filters

Annotate a mapper target type with Jackson's standard `@JsonFilter` and register the matching
Domino filter on the serialization context. Filters receive the final JSON property name, so
renamed properties can be selected by their serialized name.

```java
@JSONMapper
@JsonFilter("public-view")
public class Account {
  public String name;
  public String accessToken;
}

JsonSerializationContext context = DefaultJsonSerializationContext.builder()
    .filterProvider(id -> "public-view".equals(id)
        ? (bean, propertyName, ctx) -> !"accessToken".equals(propertyName)
        : null)
    .build();

String json = Account_MapperImpl.INSTANCE.write(account, context);
// {"name":"Ada"}
```

If a bean declares `@JsonFilter` and its ID does not resolve to a `JsonPropertyFilter`, serialization
fails with `JsonSerializationException`. The provider belongs to the serialization context, so
different operations can use different filters without mutating generated serializers.

This Domino adapter supports deciding whether a bean property is included. It does not expose
Jackson Databind's `PropertyFilter` writing or schema callbacks, does not filter `@JsonAnyGetter`
entries, and does not suppress object identity metadata written separately from bean properties.
Filtering is not applied during deserialization.

## Supported data types

Domino-jackson supports any composition of the following:

- Primitives and boxed types, plus `String`.
- Special types: `BigInteger`, `BigDecimal`, `Date`, `java.sql.Date`, `Time`, `Timestamp`, `Void`.
- `Optional<T>`, `OptionalInt`, `OptionalLong`, and `OptionalDouble`. Present optionals use the
  contained JSON value; empty optionals serialize as `null`, and JSON `null` deserializes to an empty
  optional. `@JsonInclude(NON_ABSENT)` omits empty optionals. Missing mutable properties retain their
  Java default, while missing `@JsonCreator` optional parameters default to empty.
- Enums.
- 1D and 2D arrays of primitives, boxed types, and special types.
- Collections: `List`, `Set`, `Queue`, `Stack`, `Vector`, `SortedSet`, `Abstract*` collections, and common concrete types.
- Maps: `Map`, `SortedMap`, `EnumMap`, `HashMap`, `TreeMap`, `LinkedHashMap`, `IdentityHashMap`, and other common variants.
- Nested POJOs (beans) composed of the above.

### Custom map key codecs

JSON object property names are strings. For a map whose key type is not one of the built-in key
types, select Domino Jackson key codecs on the map property with Jackson's standard annotations:

```java
import java.util.Map;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import org.dominokit.jackson.JsonDeserializationContext;
import org.dominokit.jackson.JsonSerializationContext;
import org.dominokit.jackson.annotation.JSONMapper;
import org.dominokit.jackson.deser.map.key.KeyDeserializer;
import org.dominokit.jackson.ser.map.key.KeySerializer;

@JSONMapper
public class UserKey {
  public String id;
}

public class UserKeySerializer extends KeySerializer<UserKey> {
  @Override
  protected String doSerialize(UserKey key, JsonSerializationContext context) {
    return key.id;
  }
}

public class UserKeyDeserializer extends KeyDeserializer<UserKey> {
  @Override
  protected UserKey doDeserialize(String text, JsonDeserializationContext context) {
    UserKey key = new UserKey();
    key.id = text;
    return key;
  }
}

@JSONMapper
public class UserDirectory {
  @JsonSerialize(keyUsing = UserKeySerializer.class)
  @JsonDeserialize(keyUsing = UserKeyDeserializer.class)
  public Map<UserKey, String> users;
}
```

The example writes keys as JSON property names such as `"user-7"`. `@JSONMapper` on `UserKey`
continues to control how it is written when used as a normal JSON value; `keyUsing` applies
only to the annotated map property. Codec classes must be public, have public no-argument
constructors, and match the declared map key type.

The selected classes extend Domino Jackson's `KeySerializer` and `KeyDeserializer`. Those classes
also implement Jackson Databind's key codec contracts, and the generated Domino mapper calls the
Domino methods directly. This keeps map key conversion cross-platform without reflection. Jackson
Databind-only custom key codecs that do not extend Domino's classes are not used by Domino Jackson's
processor. When Jackson Databind itself invokes these codecs, the bridge supplies a default Domino
context; Jackson's `SerializerProvider` and `DeserializationContext` are not exposed as Domino
contexts. Domino-generated mappers receive their normal operation contexts.

## Registry generation

Use `@JSONRegistration` to generate a `JsonRegistry` that maps `TypeToken` to mappers/readers/writers:

```java
@JSONRegistration("App")
package com.example.app;

import org.dominokit.jackson.annotation.JSONRegistration;
```

```java
JsonRegistry registry = AppJsonRegistry.getInstance();
ObjectMapper<Person> mapper = registry.getMapper(TypeToken.of(Person.class));
```

For parameterized types in GWT/J2CL, use nested `TypeToken` values:

```java
TypeToken<List<Map<Integer, Person>>> type =
    new TypeToken<List<Map<Integer, Person>>>(
        List.class,
        new TypeToken<Map<Integer, Person>>(
            Map.class,
            TypeToken.of(Integer.class),
            TypeToken.of(Person.class)) {}) {};
```

## Generics

The processor can handle generic types when concrete type arguments are available at compile time. A common pattern is:

- Define a generic base class.
- Annotate the concrete subclass with `@JSONMapper`.

Annotating the generic base type alone does not provide enough type information for code generation. Avoid mapper definitions that use unbound type variables (e.g., `ObjectMapper<T>`).

## Custom serializers and deserializers

Provide custom implementations by extending `JsonSerializer<T>` or `JsonDeserializer<T>` and annotating them:

```java
@CustomSerializer(Employee.class)
public class EmployeeSerializer extends JsonSerializer<Employee> {
  @Override
  protected void doSerialize(JsonWriter writer, Employee value, JsonSerializationContext ctx,
      JsonSerializerParameters params) {
    writer.value(value.getId() + "," + value.getName());
  }
}
```

```java
@CustomDeserializer(Employee.class)
public class EmployeeDeserializer extends JsonDeserializer<Employee> {
  @Override
  protected Employee doDeserialize(JsonReader reader, JsonDeserializationContext ctx,
      JsonDeserializerParameters params) {
    String[] parts = reader.nextString().split(",");
    Employee employee = new Employee();
    employee.setId(Long.parseLong(parts[0]));
    employee.setName(parts[1]);
    return employee;
  }
}
```

### Property serializers from `@JsonSerialize(using = ...)`

A model shared with a Jackson server often names a Jackson databind serializer on a property:
`@JsonSerialize(using = ...)`, or `contentUsing = ...` for the elements of a collection, an array or
the values of a map. That class cannot run in the browser, so register a Domino serializer for it:
`@CustomSerializer` takes the Jackson serializer class instead of the bean type.

```java
// shared model
public class Order {
  @JsonSerialize(using = CustomerSummarySerializer.class) // a Jackson JsonSerializer
  private Customer customer;

  @JsonSerialize(contentUsing = CustomerSummarySerializer.class)
  private List<Customer> contacts;
}

// client code
@CustomSerializer(CustomerSummarySerializer.class)
public class CustomerSummaryDominoSerializer extends JsonSerializer<Customer> {
  private static final CustomerSummaryDominoSerializer INSTANCE = new CustomerSummaryDominoSerializer();

  public static CustomerSummaryDominoSerializer getInstance() {
    return INSTANCE;
  }

  @Override
  protected void doSerialize(JsonWriter writer, Customer value, JsonSerializationContext ctx,
      JsonSerializerParameters params) {
    writer.beginObject();
    writer.name("id").value(value.getId());
    writer.name("name").value(value.getName());
    writer.endObject();
  }
}
```

Generated serializers then write `Order.customer` and the elements of `Order.contacts` with
`CustomerSummaryDominoSerializer`. A `using` or `contentUsing` class with no registered Domino
serializer is reported as a warning and the property gets the default serializer of its type.
`contentUsing` on a property that is not a collection, an array or a map is an error (Jackson
ignores it there; `using` was most likely meant).

`@JsonDeserialize(using = ...)` and `@JsonDeserialize(contentUsing = ...)` work the same way: register
a Domino deserializer for the Jackson deserializer class with `@CustomDeserializer`.

```java
// shared model
public class Order {
  @JsonDeserialize(using = CustomerCodeDeserializer.class) // a Jackson JsonDeserializer
  private Customer customer;
}

// client code
@CustomDeserializer(CustomerCodeDeserializer.class)
public class CustomerCodeDominoDeserializer extends JsonDeserializer<Customer> {
  private static final CustomerCodeDominoDeserializer INSTANCE = new CustomerCodeDominoDeserializer();

  public static CustomerCodeDominoDeserializer getInstance() {
    return INSTANCE;
  }

  @Override
  protected Customer doDeserialize(JsonReader reader, JsonDeserializationContext ctx,
      JsonDeserializerParameters params) {
    return new Customer(reader.nextString());
  }
}
```

The same rules apply: an unregistered class is reported as a warning and the default deserializer
is kept, and `contentUsing` on a property that is not a collection, an array or a map is an error.

If your custom mappers live in a different module or external JAR, you can register them via `CustomMappersLoader` and Java service loading:

```java
@AutoService(CustomMappersLoader.class)
public class PersonCustomMappersLoader implements CustomMappersLoader {
  @Override
  public void register(RegistryWrapper registry) {
    registry.registerSerializer(
        Person.class.getCanonicalName(), PersonCustomBeanSerializer.class);
    registry.registerDeserializer(
        Person.class.getCanonicalName(), PersonCustomBeanDeserializer.class);
  }
}
```

## Inheritance

Fields declared in superclasses are included during serialization/deserialization. The inheritance tree can be as deep as needed as long as concrete types are resolvable by the processor.

Fields declared by `java.lang.Throwable` are excluded when mapping custom exception classes. This avoids mapping JVM-managed state such as causes, stack traces, and internal backtrace data. Put application data on the custom exception itself and provide public setters for values that must be deserialized; the inherited `Throwable` detail message is not mapped automatically.

## Polymorphism

Domino-jackson supports polymorphic hierarchies using `@JsonTypeInfo` and `@JsonSubTypes` with these limitations:

- Supported type ID strategies are `Id.NAME`, `Id.CLASS`, and `Id.MINIMAL_CLASS`.
- Supported inclusion modes are `As.PROPERTY`, `As.WRAPPER_OBJECT`, `As.WRAPPER_ARRAY`, and `As.EXISTING_PROPERTY`.
- `As.EXTERNAL_PROPERTY` is supported only when declared on a singular bean-valued property; collections, arrays, and maps are not supported.
- `Id.CUSTOM` is not supported. Correct support needs a resolver contract that works on JVM, GWT, and TeaVM without depending on Jackson databind runtime APIs, generated code that restricts resolution to the declared `@JsonSubTypes` set without runtime class discovery, and cross-target tests for serialization and deserialization. Until that exists, the annotation processor reports an error instead of silently generating a mapper without type IDs.
- Base and subtypes must not be generic types.
- Unbounded wildcards are not supported.
- Mapper definitions cannot use wildcards or type variables in the mapped type.
- Bounded wildcards are supported inside generic collections when bounds are part of the `@JsonTypeInfo`/`@JsonSubTypes` contract.
- Bounded wildcards are not supported for member fields of custom generic classes.

## Runtime contexts

Use `DefaultJsonSerializationContext.builder()` to set serialization options and an optional
`JsonFilterProvider`. A provider returns a `JsonPropertyFilter` for a filter ID or `null` when the
ID is not registered.

`JacksonContextProvider` returns the installed context or lazily creates the default context for JVM and GWT/J2CL builds.

- On the JVM, the default context is `ServerJacksonContext`.
- In GWT/J2CL builds, the default context uses the inherited `JsJacksonContext` implementation, including native `JSON.stringify`.
- In TeaVM builds, `TeaVMJackson.install()` explicitly installs the TeaVM context.

You can pass `JsonSerializationContext` and `JsonDeserializationContext` to control per-call options.

## Build and test

Typical commands:

- `mvn test` to run the default unit tests.
- `mvn -pl domino-jackson -am test` to focus on runtime tests.
- `mvn -pl domino-jackson-processor -am test` to focus on annotation processor tests.
- `mvn spotless:check` to verify Java formatting.
- `mvn spotless:apply` to rewrite sources using the configured formatter.

There are additional profiles such as `java17-tests` (adds `src/it/java`) and `java23-processors`
for newer JDK-specific processor behavior.

### TeaVM tests

Run the TeaVM module and its reactor dependencies from the repository root with JDK 17 or newer.

```sh
mvn -pl domino-jackson-teavm -am test -B
```

To run only the generated mapper tests in that reactor, use the following command.

```sh
mvn -pl domino-jackson-teavm -am -Dtest=GeneratedMapperTest -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false test -B
```

The `teavm-browser-tests` profile activates automatically on JDK 17+. It uses TeaVM 0.16.0 and the `browser-chrome` runner for both JavaScript and Wasm GC. On Linux, make sure `google-chrome-stable` is on `PATH`. The runner starts headless Chrome and serves the compiled tests over local HTTP, so allow local HTTP and WebSocket connections. Test output is under `domino-jackson-teavm/target/teavm-tests`.

The module runs all 969 current runtime test cases on both browser targets: 482 server tests, 484 GWT tests, two provider tests, and one date-key parser test. It also runs TeaVM adapter tests. The existing annotation-processor tests stay on the JVM because they use the host Java compiler APIs. The TeaVM bridge generates wrappers around the existing runtime tests; it does not change their test source files.

See the [runnable TeaVM browser sample](examples/teavm-sample/README.md) for JavaScript and Wasm GC builds and a page that displays a generated mapper round trip.

To run just the complete runtime suite and TeaVM adapter tests:

```sh
mvn -pl domino-jackson-teavm -am '-Dtest=Runtime*Test,TeaVMConversionsTest,GeneratedMapperTest,JvmDateDispatchTest' -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false test -B
```

Run the full reactor verification from the repository root on either JDK.

```sh
mvn verify -B -e
```

On JDK 11, the reactor builds the Java 11 adapter JAR and runs the existing JVM, GWT, and processor tests. TeaVM module test compilation and execution are skipped on that JDK. On JDK 17+, the same command also runs the TeaVM module tests, including both browser targets.

## Documentation

Checkout the [Quick start guide](https://dominokit.com/solutions/domino-jackson/v1/docs/getting-started/quick-start)
and visit our [documentation](https://dominokit.com/solutions/domino-jackson/v1/docs/getting-started) for more details.

## License

Apache License 2.0. See `LICENSE`.
 
