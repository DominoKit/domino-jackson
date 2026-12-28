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
package org.dominokit.jackson.processor;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.beans.Introspector;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;

/**
 * Bean properties declared only through accessor methods, following the Jackson rules.
 *
 * <p>By default domino-jackson builds bean properties from fields only. When the processor option
 * {@value #OPTION} is {@code true}, it also does what Jackson does with its default visibility:
 *
 * <ul>
 *   <li>a public getter ({@code getX()}, or {@code isX()} returning {@code boolean}) or a public
 *       setter ({@code setX(value)}, any return type) without a matching field defines a property:
 *       it is serialized when there is a getter and deserialized when there is a setter;
 *   <li>{@link JsonIgnore} on a field, its getter or its setter (including overridden methods)
 *       removes the whole property, unless another of them has an explicit {@link JsonProperty}.
 * </ul>
 *
 * <p>Fields keep their current behavior: a field without accessors is still serialized and
 * deserialized directly.
 */
public final class AccessorProperties {

  /** Processor option that enables accessor based properties. */
  public static final String OPTION = "domino.jackson.accessorProperties";

  private static final Map<String, Map<String, AccessorProperty>> CACHE = new HashMap<>();

  private AccessorProperties() {}

  /** A property declared by a getter and/or a setter, without a field. */
  public static final class AccessorProperty {
    private final String name;
    private final ExecutableElement getter;
    private final ExecutableElement setter;
    private final TypeMirror type;

    AccessorProperty(
        String name, ExecutableElement getter, ExecutableElement setter, TypeMirror type) {
      this.name = name;
      this.getter = getter;
      this.setter = setter;
      this.type = type;
    }

    /**
     * @return the JSON property name
     */
    public String getName() {
      return name;
    }

    /**
     * @return the getter, if any
     */
    public Optional<ExecutableElement> getGetter() {
      return Optional.ofNullable(getter);
    }

    /**
     * @return the setter, if any
     */
    public Optional<ExecutableElement> getSetter() {
      return Optional.ofNullable(setter);
    }

    /**
     * @return the property type
     */
    public TypeMirror getType() {
      return type;
    }

    /**
     * @return the element that stands for the property: the getter, otherwise the setter
     */
    public ExecutableElement getElement() {
      return nonNull(getter) ? getter : setter;
    }
  }

  /** Accessors of one property name collected over the type hierarchy. */
  private static final class Candidates {
    private ExecutableElement getter;
    private final List<ExecutableElement> setters = new ArrayList<>();
    private final List<ExecutableElement> all = new ArrayList<>();
  }

  /**
   * @return whether accessor based properties are enabled
   */
  public static boolean isEnabled() {
    ProcessingEnvironment environment = AbstractMapperProcessor.environment;
    return nonNull(environment) && Boolean.parseBoolean(environment.getOptions().get(OPTION));
  }

  /** Clears the collected properties, at the start and at the end of a compilation. */
  public static void reset() {
    CACHE.clear();
  }

  /**
   * Properties of the bean type that have accessors but no field, in declaration order, most
   * derived type first. Empty when the option is disabled.
   *
   * @param beanType the bean type
   * @return the properties by JSON name
   */
  public static Map<String, AccessorProperty> of(TypeMirror beanType) {
    if (!isEnabled() || beanType.getKind() != TypeKind.DECLARED || Type.isRecord(beanType)) {
      return Collections.emptyMap();
    }
    return CACHE.computeIfAbsent(beanType.toString(), k -> collect((DeclaredType) beanType));
  }

  /**
   * Finds the accessor based property that the given element stands for.
   *
   * @param beanType the bean type
   * @param element the getter or setter returned by {@link AccessorProperty#getElement()}
   * @return the property
   */
  public static Optional<AccessorProperty> find(TypeMirror beanType, Element element) {
    if (element.getKind() != ElementKind.METHOD) {
      return Optional.empty();
    }
    return of(beanType).values().stream().filter(p -> p.getElement().equals(element)).findFirst();
  }

  /**
   * Whether a field based property is ignored through its accessors: its getter or setter has
   * {@link JsonIgnore} while neither the field nor an accessor has an explicit {@link
   * JsonProperty}. Always false when the option is disabled.
   *
   * @param beanType the bean type
   * @param field the field
   * @return true if the accessors ignore the property
   */
  public static boolean isIgnoredByAccessors(TypeMirror beanType, Element field) {
    if (!isEnabled()
        || beanType.getKind() != TypeKind.DECLARED
        || Type.isRecord(beanType)
        || field.getKind() != ElementKind.FIELD
        || nonNull(field.getAnnotation(JsonProperty.class))) {
      return false;
    }
    String fieldName = field.getSimpleName().toString();
    List<ExecutableElement> accessors = new ArrayList<>();
    for (TypeElement type : hierarchy((DeclaredType) beanType)) {
      for (Element e : type.getEnclosedElements()) {
        if (isAccessorCandidate(e)) {
          ExecutableElement method = (ExecutableElement) e;
          String name = baseName(method);
          if (nonNull(name) && matchesField(name, method, fieldName)) {
            accessors.add(method);
          }
        }
      }
    }
    return isIgnored(accessors);
  }

  private static Map<String, AccessorProperty> collect(DeclaredType beanType) {
    Set<String> fieldNames = new HashSet<>();
    Map<String, Candidates> candidates = new LinkedHashMap<>();
    for (TypeElement type : hierarchy(beanType)) {
      for (Element e : type.getEnclosedElements()) {
        if (e.getKind() == ElementKind.FIELD && !e.getModifiers().contains(Modifier.STATIC)) {
          fieldNames.add(e.getSimpleName().toString());
        }
        if (!isAccessorCandidate(e)) {
          continue;
        }
        ExecutableElement method = (ExecutableElement) e;
        String name = baseName(method);
        if (isNull(name)) {
          continue;
        }
        Candidates c = candidates.computeIfAbsent(name, k -> new Candidates());
        c.all.add(method);
        if (method.getParameters().isEmpty()) {
          // The most derived getter wins: overridden getters only contribute annotations.
          if (isNull(c.getter)) {
            c.getter = method;
          }
        } else if (c.setters.stream().noneMatch(s -> sameParameter(s, method))) {
          c.setters.add(method);
        }
      }
    }

    Map<String, AccessorProperty> result = new LinkedHashMap<>();
    candidates.forEach(
        (name, c) -> {
          if (isBackedByField(name, c, fieldNames) || isIgnored(c.all)) {
            return;
          }
          ExecutableElement setter = selectSetter(beanType, name, c);
          if (isNull(c.getter) && isNull(setter)) {
            return;
          }
          AccessorProperty property =
              new AccessorProperty(
                  explicitName(c.all).orElse(name),
                  c.getter,
                  setter,
                  propertyType(beanType, c.getter, setter));
          result.putIfAbsent(property.getName(), property);
        });
    return result;
  }

  private static List<TypeElement> hierarchy(DeclaredType beanType) {
    List<TypeElement> result = new ArrayList<>();
    TypeMirror current = beanType;
    while (current.getKind() == TypeKind.DECLARED) {
      TypeElement element = (TypeElement) ((DeclaredType) current).asElement();
      String qualifiedName = element.getQualifiedName().toString();
      // JDK types (Object, Throwable, collections...) are not bean properties holders.
      if (qualifiedName.startsWith("java.") || qualifiedName.startsWith("javax.")) {
        break;
      }
      result.add(element);
      current = element.getSuperclass();
    }
    return result;
  }

  private static boolean isAccessorCandidate(Element e) {
    if (e.getKind() != ElementKind.METHOD
        || !e.getModifiers().contains(Modifier.PUBLIC)
        || e.getModifiers().contains(Modifier.STATIC)) {
      return false;
    }
    ExecutableElement method = (ExecutableElement) e;
    return method.getTypeParameters().isEmpty() && method.getParameters().size() <= 1;
  }

  /**
   * The name Jackson derives from an accessor name (legacy mangling, the Jackson 2 default): the
   * prefix is removed and the leading upper case characters are lower cased, so {@code getURL}
   * becomes {@code url}.
   */
  private static String baseName(ExecutableElement method) {
    String methodName = method.getSimpleName().toString();
    if (method.getParameters().isEmpty()) {
      if (method.getReturnType().getKind() == TypeKind.VOID) {
        return null;
      }
      if (methodName.startsWith("get") && methodName.length() > 3) {
        return mangle(methodName.substring(3));
      }
      if (methodName.startsWith("is")
          && methodName.length() > 2
          && method.getReturnType().getKind() == TypeKind.BOOLEAN) {
        return mangle(methodName.substring(2));
      }
      return null;
    }
    if (methodName.startsWith("set") && methodName.length() > 3) {
      return mangle(methodName.substring(3));
    }
    return null;
  }

  private static String mangle(String name) {
    StringBuilder sb = new StringBuilder(name.length());
    int i = 0;
    for (; i < name.length(); i++) {
      char upper = name.charAt(i);
      char lower = Character.toLowerCase(upper);
      if (upper == lower) {
        break;
      }
      sb.append(lower);
    }
    return sb.append(name, i, name.length()).toString();
  }

  /** Field based accessor lookup uses {@link Introspector#decapitalize}: accept both names. */
  private static boolean matchesField(String name, ExecutableElement method, String fieldName) {
    if (name.equals(fieldName)) {
      return true;
    }
    String methodName = method.getSimpleName().toString();
    int prefix = methodName.startsWith("is") ? 2 : 3;
    return Introspector.decapitalize(methodName.substring(prefix)).equals(fieldName);
  }

  private static boolean isBackedByField(String name, Candidates c, Set<String> fieldNames) {
    return c.all.stream()
        .anyMatch(m -> fieldNames.stream().anyMatch(f -> matchesField(name, m, f)));
  }

  private static boolean isIgnored(List<? extends Element> accessors) {
    boolean ignored =
        accessors.stream()
            .map(a -> a.getAnnotation(JsonIgnore.class))
            .anyMatch(a -> nonNull(a) && a.value());
    boolean explicit =
        accessors.stream().anyMatch(a -> nonNull(a.getAnnotation(JsonProperty.class)));
    return ignored && !explicit;
  }

  private static Optional<String> explicitName(List<ExecutableElement> accessors) {
    return accessors.stream()
        .map(a -> a.getAnnotation(JsonProperty.class))
        .filter(a -> nonNull(a) && !JsonProperty.USE_DEFAULT_NAME.equals(a.value()))
        .map(JsonProperty::value)
        .findFirst();
  }

  private static boolean sameParameter(ExecutableElement a, ExecutableElement b) {
    return AbstractMapperProcessor.typeUtils.isSameType(
        AbstractMapperProcessor.typeUtils.erasure(a.getParameters().get(0).asType()),
        AbstractMapperProcessor.typeUtils.erasure(b.getParameters().get(0).asType()));
  }

  /** One setter: the only one, or the one taking the getter type, as Jackson resolves overloads. */
  private static ExecutableElement selectSetter(DeclaredType beanType, String name, Candidates c) {
    if (c.setters.isEmpty()) {
      return null;
    }
    if (c.setters.size() == 1) {
      return c.setters.get(0);
    }
    if (nonNull(c.getter)) {
      TypeMirror getterType =
          AbstractMapperProcessor.typeUtils.erasure(memberType(beanType, c.getter).getReturnType());
      for (ExecutableElement setter : c.setters) {
        TypeMirror setterType =
            AbstractMapperProcessor.typeUtils.erasure(
                memberType(beanType, setter).getParameterTypes().get(0));
        if (AbstractMapperProcessor.typeUtils.isSameType(getterType, setterType)) {
          return setter;
        }
      }
    }
    AbstractMapperProcessor.messager.printMessage(
        Diagnostic.Kind.WARNING,
        "Conflicting setters for property [" + name + "] of [" + beanType + "], skipped",
        c.setters.get(0));
    return null;
  }

  private static TypeMirror propertyType(
      DeclaredType beanType, ExecutableElement getter, ExecutableElement setter) {
    return nonNull(getter)
        ? memberType(beanType, getter).getReturnType()
        : memberType(beanType, setter).getParameterTypes().get(0);
  }

  private static ExecutableType memberType(DeclaredType beanType, ExecutableElement method) {
    try {
      return (ExecutableType) AbstractMapperProcessor.typeUtils.asMemberOf(beanType, method);
    } catch (IllegalArgumentException e) {
      return (ExecutableType) method.asType();
    }
  }
}
