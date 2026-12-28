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

import static java.util.Objects.nonNull;
import static org.dominokit.jackson.processor.ObjectMapperProcessor.typeUtils;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonTypeInfo.As;
import com.squareup.javapoet.*;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.annotation.processing.Filer;
import javax.lang.model.element.*;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import org.dominokit.jackson.deser.bean.TypeDeserializationInfo;
import org.dominokit.jackson.ser.bean.TypeSerializationInfo;

/**
 * An abstract Annotation processor to generate mappers for a type. The implementations of this
 * class will generate either a Serializer of a Deserializer for the target bean type.
 */
public abstract class AbstractJsonMapperGenerator {

  protected final TypeMirror beanType;

  protected final SubTypesInfo subTypesInfo;

  protected final String packageName;

  private final Filer filer;

  /**
   * Constructor for AbstractJsonMapperGenerator.
   *
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object.
   * @param packageName a {@link java.lang.String} object.
   * @param filer a {@link javax.annotation.processing.Filer} object.
   */
  public AbstractJsonMapperGenerator(String packageName, TypeMirror beanType, Filer filer) {
    this.beanType = beanType;
    this.subTypesInfo = Type.getSubTypes(beanType);
    this.packageName = packageName;
    this.filer = filer;
  }

  /**
   * The entry method for generating a Mapper class.
   *
   * @throws java.io.IOException if any.
   */
  protected void generate() throws IOException {
    String classNameString = Type.stringifyType(beanType) + namePostfix();
    FieldSpec instance =
        FieldSpec.builder(ClassName.bestGuess(classNameString), "INSTANCE")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer(
                CodeBlock.builder().add("new $T()", ClassName.bestGuess(classNameString)).build())
            .build();

    MethodSpec getInstanceMethod =
        MethodSpec.methodBuilder("getInstance")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(ClassName.bestGuess(classNameString))
            .addStatement("return INSTANCE")
            .build();

    MethodSpec constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC).build();

    final TypeSpec.Builder builder =
        TypeSpec.classBuilder(classNameString)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .superclass(superClass())
            .addField(instance)
            .addMethod(getInstanceMethod)
            .addMethod(constructor)
            .addMethod(targetTypeMethod());

    moreMethods().forEach(builder::addMethod);

    Optional<MethodSpec> initMethod = initMethod();
    initMethod.ifPresent(builder::addMethod);
    if (subTypesInfo.hasSubTypes()
        || (getMapperType().equals(TypeDeserializationInfo.class)
            && subTypesInfo.getDefaultImpl() != null)) {
      builder.addMethod(buildInitTypeInfoMethod());
      builder.addMethod(initSubtypesMethod());
    }

    JavaFile.builder(packageName, builder.build()).build().writeTo(filer);
  }

  private MethodSpec targetTypeMethod() {
    return MethodSpec.methodBuilder(targetTypeMethodName())
        .addModifiers(Modifier.PUBLIC)
        .addAnnotation(Override.class)
        .returns(ClassName.get(Class.class))
        .addStatement(
            "return $T.class", TypeName.get(ObjectMapperProcessor.typeUtils.erasure(beanType)))
        .build();
  }

  /**
   * The super class for the generated mapper.
   *
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  protected abstract TypeName superClass();

  /**
   * The generated mapper name postfix.
   *
   * @return a {@link java.lang.String} object.
   */
  protected abstract String namePostfix();

  /**
   * The generated mapper method name.
   *
   * @return a {@link java.lang.String} object.
   */
  protected abstract String targetTypeMethodName();

  /**
   * An entry point to generate more methods into the generated mapper.
   *
   * @return a {@link java.util.Set} object.
   */
  protected Set<MethodSpec> moreMethods() {
    return Collections.emptySet();
  }

  /**
   * The entry point to generate the method for initializing the generated mapper.
   *
   * @return a {@link com.squareup.javapoet.MethodSpec} object.
   */
  protected abstract Optional<MethodSpec> initMethod();

  /**
   * The entry point to generate the method for initializing SubTypes.
   *
   * @return a {@link com.squareup.javapoet.MethodSpec} object.
   */
  protected abstract MethodSpec initSubtypesMethod();

  /**
   * Search a pop recursively and list all fields that can be part of the mapper.
   *
   * @return a {@link java.util.List} object.
   */
  protected Map<Element, TypeMirror> orderedFields() {
    if (beanType.getKind() != TypeKind.DECLARED) {
      return Collections.emptyMap();
    }
    Map<Element, TypeMirror> fields = getOrderedFields(((DeclaredType) beanType));
    Map<String, AccessorProperties.AccessorProperty> accessorProperties =
        AccessorProperties.of(beanType);
    if (accessorProperties.isEmpty()) {
      return fields;
    }
    // Accessor based properties (see AccessorProperties) come after the field based ones. The
    // getter, or the setter when there is no getter, stands for the property.
    Set<String> names =
        fields.keySet().stream().map(this::propertyName).collect(Collectors.toSet());
    Map<Element, TypeMirror> result = new LinkedHashMap<>(fields);
    accessorProperties.values().stream()
        .filter(property -> !names.contains(property.getName()))
        .forEach(property -> result.put(property.getElement(), property.getType()));
    return result;
  }

  private String propertyName(Element field) {
    JsonProperty annotation = field.getAnnotation(JsonProperty.class);
    return nonNull(annotation) && !JsonProperty.USE_DEFAULT_NAME.equals(annotation.value())
        ? annotation.value()
        : field.getSimpleName().toString();
  }

  /**
   * The accessor based property the element stands for, if the element is one.
   *
   * @param element a field or an accessor method from {@link #orderedFields()}
   * @return the property, empty for a field
   */
  protected Optional<AccessorProperties.AccessorProperty> accessorProperty(Element element) {
    return AccessorProperties.find(beanType, element);
  }

  private Map<Element, TypeMirror> getOrderedFields(DeclaredType enclosingType) {
    TypeElement enclosingElement = ((TypeElement) enclosingType.asElement());
    // Throwable's fields are JVM-managed implementation state (cause, stack trace, backtrace,
    // suppressed exceptions), not ordinary bean properties. Processing them can also trigger
    // mapper generation for java.lang.Object and inaccessible JDK implementation types.
    if ("java.lang.Throwable".contentEquals(enclosingElement.getQualifiedName())) {
      return new HashMap<>();
    }

    TypeMirror superclass = enclosingElement.getSuperclass();
    if (superclass.getKind().equals(TypeKind.NONE)) {
      return new HashMap<>();
    }

    final List<Element> orderedProperties = new ArrayList<>();

    final List<Element> enclosedFields =
        enclosingElement.getEnclosedElements().stream()
            .filter(
                e ->
                    ElementKind.FIELD.equals(e.getKind())
                        && isEligibleForSerializationDeserialization(e))
            .collect(Collectors.toList());

    Optional.ofNullable(typeUtils.asElement(beanType).getAnnotation(JsonPropertyOrder.class))
        .ifPresent(
            jsonPropertyOrder -> {
              final List<String> orderedFieldsNames = Arrays.asList(jsonPropertyOrder.value());
              orderedProperties.addAll(
                  enclosedFields.stream()
                      .filter(f -> orderedFieldsNames.contains(f.getSimpleName().toString()))
                      .collect(Collectors.toList()));

              enclosedFields.removeAll(orderedProperties);
              if (jsonPropertyOrder.alphabetic()) {
                enclosedFields.sort(Comparator.comparing(f -> f.getSimpleName().toString()));
              }

              enclosedFields.addAll(0, orderedProperties);
            });

    List<? extends TypeParameterElement> typeParameters = enclosingElement.getTypeParameters();
    List<? extends TypeMirror> typeArguments = enclosingType.getTypeArguments();
    final Map<? extends TypeParameterElement, ? extends TypeMirror> typeParameterMap =
        IntStream.range(0, typeParameters.size())
            .boxed()
            .collect(Collectors.toMap(typeParameters::get, typeArguments::get));

    Map<Element, TypeMirror> res =
        enclosedFields.stream()
            .collect(
                Collectors.toMap(
                    fieldElement -> fieldElement,
                    fieldElement -> Type.getDeclaredType(fieldElement.asType(), typeParameterMap),
                    (u, v) -> {
                      throw new IllegalStateException(String.format("Duplicate key %s", u));
                    },
                    LinkedHashMap::new));

    if (superclass.getKind() == TypeKind.DECLARED)
      res.putAll(
          getOrderedFields((DeclaredType) Type.getDeclaredType(superclass, typeParameterMap)));

    return res;
  }

  /** A class that hold a field accessor info */
  public static class AccessorInfo {

    public Optional<ExecutableElement> method;
    private String name;

    /**
     * Constructor
     *
     * @param method a {@link Optional} of {@link ExecutableElement} that represent an accessor
     *     method.
     */
    public AccessorInfo(Optional<ExecutableElement> method) {
      this.method = method;
    }

    /**
     * Constructor
     *
     * @param name a {@link String} that represent a field name.
     */
    public AccessorInfo(String name) {
      this.name = name;
      this.method = Optional.empty();
    }

    /**
     * @return a {@link String} that represent an accessor name, this is either the field name or an
     *     accessor method name if exists.
     */
    public String getName() {
      if (method.isPresent()) {
        return method.get().getSimpleName().toString();
      }
      return name;
    }
  }

  /**
   * isNotStatic
   *
   * <p>Check if given field has static modifier
   *
   * @param field {@link javax.lang.model.element.Element} object
   * @return boolean true if the field is not static
   */
  protected boolean isNotStatic(Element field) {
    return !field.getModifiers().contains(Modifier.STATIC);
  }

  /**
   * isIgnored
   *
   * <p>Check if given field has been annotated with {@link JsonIgnore} present and its value is
   * true
   *
   * @param field {@link javax.lang.model.element.Element} object
   * @return boolean true only if {@link JsonIgnore} is present and its value is true
   */
  protected boolean isIgnored(Element field) {
    JsonIgnore annotation = field.getAnnotation(JsonIgnore.class);
    return (nonNull(annotation) && annotation.value())
        || AccessorProperties.isIgnoredByAccessors(beanType, field);
  }

  /**
   * isEligibleForSerializationDeserialization
   *
   * <p>Check if given field is not static and is not ignored.
   *
   * @param field {@link javax.lang.model.element.Element} object
   * @return boolean true only if the field is non-static and not ignored
   */
  protected boolean isEligibleForSerializationDeserialization(Element field) {
    return isNotStatic(field) && !isIgnored(field);
  }

  /** Returns whether a field should be emitted by the generated serializer. */
  protected boolean isEligibleForSerialization(Element field) {
    if (!isEligibleForSerializationDeserialization(field)) {
      return false;
    }
    Optional<AccessorProperties.AccessorProperty> accessorProperty = accessorProperty(field);
    if (accessorProperty.isPresent() && !accessorProperty.get().getGetter().isPresent()) {
      return false;
    }
    JsonProperty property = field.getAnnotation(JsonProperty.class);
    return null == property || property.access() != JsonProperty.Access.WRITE_ONLY;
  }

  /** Returns whether a field should be accepted by the generated deserializer. */
  protected boolean isEligibleForDeserialization(Element field) {
    if (!isEligibleForSerializationDeserialization(field)) {
      return false;
    }
    Optional<AccessorProperties.AccessorProperty> accessorProperty = accessorProperty(field);
    if (accessorProperty.isPresent() && !accessorProperty.get().getSetter().isPresent()) {
      return false;
    }
    JsonProperty property = field.getAnnotation(JsonProperty.class);
    return null == property || property.access() != JsonProperty.Access.READ_ONLY;
  }

  /** Returns whether an input property should be silently ignored. */
  protected boolean isIgnoredForDeserialization(Element field) {
    if (isIgnored(field)) {
      return true;
    }
    JsonProperty property = field.getAnnotation(JsonProperty.class);
    return null != property && property.access() == JsonProperty.Access.READ_ONLY;
  }

  /**
   * isAbstract
   *
   * <p>Check if given type is abstract.
   *
   * @param beanType {@link TypeMirror} object
   * @return boolean true only if beanType is abstract.
   */
  public boolean isAbstract(TypeMirror beanType) {
    return typeUtils.asElement(beanType).getModifiers().contains(Modifier.ABSTRACT);
  }

  protected abstract Class<?> getMapperType();

  /**
   * Build the code to initialize a {@link TypeSerializationInfo} or {@link
   * TypeDeserializationInfo}.
   *
   * @return the code built
   */
  protected final CodeBlock generateTypeInfo() {
    final Class<?> type = getMapperType();
    CodeBlock.Builder builder = CodeBlock.builder().indent().indent();

    if (type.equals(TypeDeserializationInfo.class)) {
      CodeBlock defaultImpl =
          subTypesInfo.getDefaultImpl() == null
              ? CodeBlock.of("null")
              : CodeBlock.of("$T.class", TypeName.get(subTypesInfo.getDefaultImpl()));
      builder.add(
          "new $T($T.$L, $S, $L, $L)",
          type,
          As.class,
          subTypesInfo.getInclude(),
          subTypesInfo.getPropertyName(),
          subTypesInfo.isVisible(),
          defaultImpl);
    } else {
      builder.add(
          "new $T($T.$L, $S)",
          type,
          As.class,
          subTypesInfo.getInclude(),
          subTypesInfo.getPropertyName());
    }

    for (Map.Entry<String, TypeMirror> entry : subTypesInfo.getSubTypes().entrySet()) {
      builder.add("\n.addTypeInfo($T.class, $S)", entry.getValue(), entry.getKey());
    }

    return builder.unindent().unindent().build();
  }

  private MethodSpec buildInitTypeInfoMethod() {
    final Class<?> type = getMapperType();

    return MethodSpec.methodBuilder("initTypeInfo")
        .addModifiers(Modifier.PROTECTED)
        .addAnnotation(Override.class)
        .returns(ParameterizedTypeName.get(ClassName.get(type), TypeName.get(beanType)))
        .addStatement("return $L", generateTypeInfo())
        .build();
  }
}
