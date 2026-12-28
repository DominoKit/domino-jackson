/*
 * Copyright © 2019 Dominokit
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.dominokit.jackson.processor.accessor;

import static com.google.common.truth.Truth.assertThat;
import static com.google.testing.compile.Compiler.javac;

import com.google.testing.compile.Compilation;
import com.google.testing.compile.CompilationSubject;
import com.google.testing.compile.JavaFileObjects;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import javax.tools.JavaFileObject;
import org.dominokit.jackson.processor.AccessorProperties;
import org.dominokit.jackson.processor.ObjectMapperProcessor;
import org.junit.Test;

/** Properties declared only by getters and setters, enabled by {@link AccessorProperties}. */
public class AccessorPropertiesTest {

  private static final String ENABLED = "-A" + AccessorProperties.OPTION + "=true";

  /** A person whose data lives in a holder, exposed through delegating accessors. */
  private static final String PERSON =
      "package test;\n"
          + "import com.fasterxml.jackson.annotation.JsonIgnore;\n"
          + "import org.dominokit.jackson.annotation.JSONMapper;\n"
          + "class Name { public String last; public boolean resident = true; }\n"
          + "@JSONMapper class Person {\n"
          + "  private Name name = new Name();\n"
          + "  @JsonIgnore private String received;\n"
          + "  @JsonIgnore public Name getName() { return name; }\n"
          + "  @JsonIgnore public void setName(Name name) { this.name = name; }\n"
          + "  public String getLast() { return name.last; }\n"
          + "  public Person setLast(String last) { name.last = last; return this; }\n"
          + "  public boolean isResident() { return name.resident; }\n"
          + "  public void setResident(boolean resident) { name.resident = resident; }\n"
          + "  public String getComputed() { return \"computed\"; }\n"
          + "  public void setWriteOnly(String value) { this.received = value; }\n"
          + "  public String received() { return received; }\n"
          + "}\n";

  @Test
  public void accessorsWithoutFieldsAreSerialized() {
    Loaded loaded = compile("test.Person", PERSON, ENABLED);
    Object person = newInstance(loaded, "test.Person");
    invoke(person, "setLast", "Doe");
    invoke(person, "setResident", false);

    String json = write(loaded, "test.Person", person);

    assertThat(json).contains("\"last\":\"Doe\"");
    assertThat(json).contains("\"resident\":false");
    assertThat(json).contains("\"computed\":\"computed\"");
    // Ignored through its accessors, and a setter alone is not serialized.
    assertThat(json).doesNotContain("\"name\"");
    assertThat(json).doesNotContain("writeOnly");
    assertThat(json).doesNotContain("received");
  }

  @Test
  public void accessorsWithoutFieldsAreDeserialized() {
    Loaded loaded = compile("test.Person", PERSON, ENABLED);

    Object person =
        read(
            loaded,
            "test.Person",
            "{\"last\":\"Doe\",\"resident\":false,\"computed\":\"x\",\"writeOnly\":\"w\"}");

    assertThat(invoke(person, "getLast")).isEqualTo("Doe");
    assertThat(invoke(person, "isResident")).isEqualTo(false);
    assertThat(invoke(person, "received")).isEqualTo("w");
  }

  @Test
  public void withoutTheOptionOnlyFieldsAreProperties() {
    Loaded loaded = compile("test.Person", PERSON);
    Object person = newInstance(loaded, "test.Person");
    invoke(person, "setLast", "Doe");

    String json = write(loaded, "test.Person", person);

    assertThat(json).contains("\"name\":{\"last\":\"Doe\"");
    assertThat(json).doesNotContain("\"computed\"");
  }

  @Test
  public void subtypePropertiesAreReadThroughTheBaseDeserializer() {
    String source =
        "package test;\n"
            + "import com.fasterxml.jackson.annotation.JsonIgnore;\n"
            + "import com.fasterxml.jackson.annotation.JsonSubTypes;\n"
            + "import com.fasterxml.jackson.annotation.JsonTypeInfo;\n"
            + "import org.dominokit.jackson.annotation.JSONMapper;\n"
            + "class Holder { public String last; }\n"
            + "@JSONMapper\n"
            + "@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY,"
            + " property = \"type\")\n"
            + "@JsonSubTypes({@JsonSubTypes.Type(value = Base.class, name = \"none\"),\n"
            + "    @JsonSubTypes.Type(value = Child.class, name = \"child\")})\n"
            + "class Base {\n"
            + "  private Integer price;\n"
            + "  public Integer getPrice() { return price; }\n"
            + "  public Base setPrice(Integer price) { this.price = price; return this; }\n"
            + "}\n"
            + "class Child extends Base {\n"
            + "  private Holder holder = new Holder();\n"
            + "  @JsonIgnore public Holder getHolder() { return holder; }\n"
            + "  @JsonIgnore public void setHolder(Holder holder) { this.holder = holder; }\n"
            + "  public String getLast() { return holder.last; }\n"
            + "  public Child setLast(String last) { holder.last = last; return this; }\n"
            + "}\n";
    Loaded loaded = compile("test.Base", source, ENABLED);

    Object child = read(loaded, "test.Base", "{\"type\":\"child\",\"price\":10,\"last\":\"Doe\"}");

    assertThat(child.getClass().getName()).isEqualTo("test.Child");
    assertThat(invoke(child, "getPrice")).isEqualTo(10);
    assertThat(invoke(child, "getLast")).isEqualTo("Doe");
    String json = write(loaded, "test.Base", child);
    assertThat(json).contains("\"type\":\"child\"");
    assertThat(json).contains("\"last\":\"Doe\"");
    assertThat(json).doesNotContain("holder");
  }

  @Test
  public void namesFollowJacksonRules() {
    String source =
        "package test;\n"
            + "import com.fasterxml.jackson.annotation.JsonIgnore;\n"
            + "import com.fasterxml.jackson.annotation.JsonProperty;\n"
            + "import org.dominokit.jackson.annotation.JSONMapper;\n"
            + "@JSONMapper class Names {\n"
            + "  @JsonIgnore private String label;\n"
            + "  private String hidden = \"hidden\";\n"
            + "  public String getURLValue() { return \"u\"; }\n"
            + "  @JsonProperty(\"title\") public String getText() { return label; }\n"
            + "  public void setText(String text) { this.label = text; }\n"
            + "  public String getHidden() { return hidden; }\n"
            + "  @JsonIgnore public void setHidden(String hidden) { this.hidden = hidden; }\n"
            + "}\n";
    Loaded loaded = compile("test.Names", source, ENABLED);

    Object names = read(loaded, "test.Names", "{\"title\":\"t\",\"hidden\":\"h\"}");

    assertThat(invoke(names, "getText")).isEqualTo("t");
    // @JsonIgnore on the setter ignores the field based property as a whole, as in Jackson.
    assertThat(invoke(names, "getHidden")).isEqualTo("hidden");
    String json = write(loaded, "test.Names", names);
    // Jackson lower cases the leading upper case run: getURLValue -> urlvalue.
    assertThat(json).contains("\"urlvalue\":\"u\"");
    assertThat(json).contains("\"title\":\"t\"");
    assertThat(json).doesNotContain("\"text\"");
    assertThat(json).doesNotContain("hidden");
  }

  @Test
  public void overloadedSettersUseTheGetterType() {
    String source =
        "package test;\n"
            + "import com.fasterxml.jackson.annotation.JsonIgnore;\n"
            + "import org.dominokit.jackson.annotation.JSONMapper;\n"
            + "@JSONMapper class Overloads {\n"
            + "  @JsonIgnore private Object stored;\n"
            + "  public String getValue() { return (String) stored; }\n"
            + "  public void setValue(Integer value) { this.stored = \"int:\" + value; }\n"
            + "  public void setValue(String value) { this.stored = value; }\n"
            + "}\n";
    Loaded loaded = compile("test.Overloads", source, ENABLED);

    Object bean = read(loaded, "test.Overloads", "{\"value\":\"text\"}");

    assertThat(invoke(bean, "getValue")).isEqualTo("text");
  }

  @Test
  public void genericAccessorsAreResolvedForTheBeanType() {
    String source =
        "package test;\n"
            + "import com.fasterxml.jackson.annotation.JsonIgnore;\n"
            + "import java.util.List;\n"
            + "import org.dominokit.jackson.annotation.JSONMapper;\n"
            + "class Box<T> {\n"
            + "  @JsonIgnore private Object content;\n"
            + "  @SuppressWarnings(\"unchecked\") public T getItem() { return (T) content; }\n"
            + "  public void setItem(T item) { this.content = item; }\n"
            + "}\n"
            + "@JSONMapper class Numbers extends Box<List<Integer>> {}\n";
    Loaded loaded = compile("test.Numbers", source, ENABLED);

    Object bean = read(loaded, "test.Numbers", "{\"item\":[1,2]}");

    assertThat(invoke(bean, "getItem").toString()).isEqualTo("[1, 2]");
    assertThat(write(loaded, "test.Numbers", bean)).isEqualTo("{\"item\":[1,2]}");
  }

  private static Loaded compile(String name, String source, String... options) {
    Compilation compilation =
        javac()
            .withProcessors(new ObjectMapperProcessor())
            .withOptions((Object[]) options)
            .compile(JavaFileObjects.forSourceString(name, source));
    CompilationSubject.assertThat(compilation).succeeded();
    return new Loaded(compilation);
  }

  private static Object newInstance(Loaded loaded, String className) {
    try {
      java.lang.reflect.Constructor<?> constructor =
          loaded.loadClass(className).getDeclaredConstructor();
      constructor.setAccessible(true);
      return constructor.newInstance();
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static String write(Loaded loaded, String className, Object bean) {
    return (String) invoke(mapper(loaded, className), "write", bean);
  }

  private static Object read(Loaded loaded, String className, String json) {
    return invoke(mapper(loaded, className), "read", json);
  }

  private static Object mapper(Loaded loaded, String className) {
    try {
      return loaded.loadClass(className + "_MapperImpl").getField("INSTANCE").get(null);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static Object invoke(Object target, String methodName, Object... args) {
    for (Method method : allMethods(target.getClass())) {
      if (method.getName().equals(methodName) && method.getParameterCount() == args.length) {
        try {
          method.setAccessible(true);
          return method.invoke(target, args);
        } catch (IllegalArgumentException e) {
          // Overload with other parameter types: try the next one.
        } catch (ReflectiveOperationException e) {
          throw new IllegalStateException(e);
        }
      }
    }
    throw new IllegalArgumentException("No method " + methodName + " on " + target.getClass());
  }

  private static java.util.List<Method> allMethods(Class<?> type) {
    java.util.List<Method> methods = new java.util.ArrayList<>();
    for (Class<?> c = type; c != null; c = c.getSuperclass()) {
      methods.addAll(java.util.Arrays.asList(c.getDeclaredMethods()));
    }
    return methods;
  }

  /** Loads the classes produced by a compilation, the generated mappers included. */
  private static final class Loaded extends ClassLoader {
    private final Map<String, byte[]> classes = new HashMap<>();

    Loaded(Compilation compilation) {
      super(AccessorPropertiesTest.class.getClassLoader());
      for (JavaFileObject file : compilation.generatedFiles()) {
        if (file.getKind() == JavaFileObject.Kind.CLASS) {
          String path = file.toUri().getPath();
          String binaryName =
              path.substring(path.indexOf("CLASS_OUTPUT/") + "CLASS_OUTPUT/".length())
                  .replace(".class", "")
                  .replace('/', '.');
          classes.put(binaryName, bytes(file));
        }
      }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
      byte[] bytes = classes.get(name);
      if (bytes == null) {
        throw new ClassNotFoundException(name);
      }
      return defineClass(name, bytes, 0, bytes.length);
    }

    private static byte[] bytes(JavaFileObject file) {
      try (InputStream in = file.openInputStream()) {
        return in.readAllBytes();
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }
}
