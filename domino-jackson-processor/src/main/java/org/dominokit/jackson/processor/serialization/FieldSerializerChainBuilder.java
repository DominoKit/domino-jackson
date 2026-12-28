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
package org.dominokit.jackson.processor.serialization;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.google.auto.common.MoreElements;
import com.google.auto.common.MoreTypes;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import java.util.Deque;
import java.util.LinkedList;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import org.dominokit.jackson.processor.MappersChainBuilder;
import org.dominokit.jackson.processor.ObjectMapperProcessor;
import org.dominokit.jackson.processor.Type;
import org.dominokit.jackson.processor.TypeRegistry;
import org.dominokit.jackson.ser.CollectionJsonSerializer;
import org.dominokit.jackson.ser.EnumJsonSerializer;
import org.dominokit.jackson.ser.IterableJsonSerializer;
import org.dominokit.jackson.ser.OptionalJsonSerializer;
import org.dominokit.jackson.ser.array.ArrayJsonSerializer;
import org.dominokit.jackson.ser.array.dd.Array2dJsonSerializer;
import org.dominokit.jackson.ser.bean.AsTypeJsonSerializer;
import org.dominokit.jackson.ser.map.MapJsonSerializer;
import org.dominokit.jackson.ser.map.key.KeySerializer;

/**
 * Generate recursively a chain of Serializers for a specific type. for example for the <code>
 * List&lt;Long&gt;[]</code> type will result in generating the following Serializers chain <code>
 * ListJsonDeserializer.newInstance(ArrayJsonDeserializer.newInstance(BaseNumberJsonDeserializer.LongJsonDeserializer.getInstance(), (ArrayJsonDeserializer.ArrayCreator&lt;Long&gt;) Long[]::new))
 * </code>
 */
public class FieldSerializerChainBuilder implements MappersChainBuilder {

  private static final String GET_INSTANCE = "$T.getInstance()";
  private static final String NEW_INSTANCE = "$T.newInstance(";
  private boolean rootGenerated;

  private CodeBlock.Builder builder = CodeBlock.builder();
  private Deque<TypeName> serializers = new LinkedList<>();
  private final TypeMirror beanType;
  private Element property;
  private boolean propertyKeyCodecConsumed;

  /**
   * Constructor for FieldSerializerChainBuilder.
   *
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object.
   */
  public FieldSerializerChainBuilder(TypeMirror beanType) {
    this.beanType = beanType;
    this.rootGenerated = true;
  }

  /**
   * Constructor for FieldSerializerChainBuilder.
   *
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object.
   * @param rootGenerated boolean.
   */
  public FieldSerializerChainBuilder(TypeMirror beanType, boolean rootGenerated) {
    this.beanType = beanType;
    this.rootGenerated = rootGenerated;
  }

  /** {@inheritDoc} */
  @Override
  public CodeBlock getInstance(Element field) {
    return getInstance(field, elementType(field));
  }

  public CodeBlock getInstance(Element field, TypeMirror fieldType) {
    this.property = field;
    if (Type.getClassValueFromAnnotation(field, JsonSerialize.class, "keyUsing").isPresent()
        && !Type.isMap(fieldType)) {
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonSerialize(keyUsing = ...) can only be applied to a Map property",
          field);
    }
    Optional<TypeMirror> as = Type.getClassValueFromAnnotation(field, JsonSerialize.class, "as");
    if (as.isPresent()) {
      String asSerializer = getAsSerializer(Type.removeOuterWildCards(fieldType), as.get());
      if (asSerializer != null) {
        return builder.add(asSerializer, asClassesArray()).build();
      }
    }
    return builder.add(getFieldSerializer(fieldType), asClassesArray()).build();
  }

  /**
   * Resolves the serializer for {@code @JsonSerialize(as = ...)}.
   *
   * <p>As in Jackson, a bean value is written with the properties of the {@code as} type only, and
   * the type id, if that type has one, names the runtime class. This also holds when {@code as}
   * names the property type itself: a subtype value is not written in full. A type with a
   * registered custom serializer is written with it. Other types are not supported: the annotation
   * is ignored with a warning.
   *
   * @return the code template, or {@code null} to use the serializer of the property type
   */
  private String getAsSerializer(TypeMirror propertyType, TypeMirror asType) {
    TypeMirror propertyErasure = ObjectMapperProcessor.typeUtils.erasure(propertyType);
    TypeMirror asErasure = ObjectMapperProcessor.typeUtils.erasure(asType);
    if (!ObjectMapperProcessor.typeUtils.isAssignable(propertyErasure, asErasure)
        && !ObjectMapperProcessor.typeUtils.isAssignable(asErasure, propertyErasure)) {
      // Jackson fails at runtime here
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonSerialize(as = "
              + asType
              + ".class) must name a supertype or a subtype of the property type "
              + propertyType,
          property);
      return null;
    }
    if (isBeanType(asType) && !hasCustomSerializer(asType)) {
      serializers.addLast(TypeName.get(AsTypeJsonSerializer.class));
      return NEW_INSTANCE + getFieldSerializer(asType) + ")";
    }
    if (TypeRegistry.containsSerializer(Type.stringifyTypeWithPackage(asType))) {
      return getFieldSerializer(asType);
    }
    // The property often comes from a class file, where javac shows no position: name it in text
    ObjectMapperProcessor.messager.printMessage(
        Diagnostic.Kind.WARNING,
        beanType
            + "."
            + property.getSimpleName()
            + ": @JsonSerialize(as = "
            + asType
            + ".class) is ignored: only bean types and types with a registered serializer are"
            + " supported",
        property);
    return null;
  }

  /**
   * A serializer registered with {@code @CustomSerializer}, as opposed to the generated bean
   * serializer, which the registry also holds once generated.
   */
  private boolean hasCustomSerializer(TypeMirror typeMirror) {
    String typeName = Type.stringifyTypeWithPackage(typeMirror);
    return TypeRegistry.containsSerializer(typeName)
        && !TypeRegistry.getCustomSerializer(typeName)
            .equals(
                ClassName.bestGuess(Type.serializerName(getPackageName(typeMirror), typeMirror)));
  }

  private static boolean isBeanType(TypeMirror typeMirror) {
    return !Type.isBasicType(typeMirror)
        && !Type.isEnum(typeMirror)
        && !Type.isIterable(typeMirror)
        && !Type.isMap(typeMirror)
        && !Type.isArray(typeMirror)
        && !Type.isOptional(typeMirror)
        && !Type.isOptionalInt(typeMirror)
        && !Type.isOptionalLong(typeMirror)
        && !Type.isOptionalDouble(typeMirror);
  }

  private TypeMirror elementType(Element element) {
    return element instanceof ExecutableElement
        ? ((ExecutableElement) element).getReturnType()
        : element.asType();
  }

  /** {@inheritDoc} */
  @Override
  public CodeBlock getInstance(TypeMirror fieldType) {
    return builder.add(getFieldSerializer(fieldType), asClassesArray()).build();
  }

  private TypeName[] asClassesArray() {
    return serializers.toArray(new TypeName[serializers.size()]);
  }

  private String getFieldSerializer(TypeMirror typeMirror) {
    typeMirror = Type.removeOuterWildCards(typeMirror);

    if (TypeRegistry.containsSerializer(Type.stringifyTypeWithPackage(typeMirror))) {
      serializers.addLast(TypeRegistry.getCustomSerializer(typeMirror));
      return GET_INSTANCE;
    }
    if (Type.isOptional(typeMirror)) {
      serializers.addLast(TypeName.get(OptionalJsonSerializer.class));
      return NEW_INSTANCE + getFieldSerializer(Type.optionalTypeArgument(typeMirror)) + ")";
    }
    if (Type.isOptionalInt(typeMirror)) {
      serializers.addLast(
          ClassName.get(OptionalJsonSerializer.class).nestedClass("OptionalIntJsonSerializer"));
      return NEW_INSTANCE + getFieldSerializer(boxedType(Integer.class)) + ")";
    }
    if (Type.isOptionalLong(typeMirror)) {
      serializers.addLast(
          ClassName.get(OptionalJsonSerializer.class).nestedClass("OptionalLongJsonSerializer"));
      return NEW_INSTANCE + getFieldSerializer(boxedType(Long.class)) + ")";
    }
    if (Type.isOptionalDouble(typeMirror)) {
      serializers.addLast(
          ClassName.get(OptionalJsonSerializer.class).nestedClass("OptionalDoubleJsonSerializer"));
      return NEW_INSTANCE + getFieldSerializer(boxedType(Double.class)) + ")";
    }
    if (Type.isCollection(typeMirror)) return getCollectionSerializer(typeMirror);
    if (Type.isIterable(typeMirror)) return getIterableSerializer(typeMirror);
    if (Type.isMap(typeMirror)) return getMapSerializer(typeMirror);
    if (Type.isArray(typeMirror)) return getArraySerializer(typeMirror);
    if (Type.isEnum(typeMirror)) return getEnumSerializer();
    return getBasicOrCustomSerializer(typeMirror);
  }

  private TypeMirror boxedType(Class<?> type) {
    return ObjectMapperProcessor.elementUtils.getTypeElement(type.getCanonicalName()).asType();
  }

  private String getBasicOrCustomSerializer(TypeMirror typeMirror) {
    if (Type.isBasicType(typeMirror)) return getBasicSerializer(typeMirror);
    return getCustomSerializer(typeMirror);
  }

  private String getCustomSerializer(TypeMirror typeMirror) {
    if (Type.stringifyTypeWithPackage(typeMirror).equals(Type.stringifyTypeWithPackage(beanType))
        && rootGenerated) {
      serializers.addLast(
          ClassName.bestGuess(Type.serializerName(getPackageName(typeMirror), typeMirror)));
    } else {
      if (TypeRegistry.containsSerializer(Type.stringifyTypeWithPackage(typeMirror))) {
        serializers.addLast(TypeRegistry.getCustomSerializer(typeMirror));
      } else {
        TypeRegistry.registerSerializer(
            Type.stringifyTypeWithPackage(typeMirror),
            ClassName.bestGuess(generateCustomSerializer(typeMirror)));
        serializers.addLast(TypeRegistry.getCustomSerializer(typeMirror));
        this.rootGenerated = true;
      }
    }
    return "$T.getInstance()";
  }

  private String getPackageName(TypeMirror typeMirror) {
    return MoreElements.getPackage(MoreTypes.asTypeElement(typeMirror))
        .getQualifiedName()
        .toString();
  }

  private String generateCustomSerializer(TypeMirror typeMirror) {
    if (TypeRegistry.containsSerializer(typeMirror)
        || TypeRegistry.isInActiveGenSerializer(typeMirror)) {
      return Type.serializerName(getPackageName(typeMirror), typeMirror);
    }
    TypeRegistry.addInActiveGenSerializer(typeMirror);
    String serializerName = Type.generateSerializer(typeMirror);
    TypeRegistry.removeInActiveGenSerializer(typeMirror);
    return serializerName;
  }

  private String getEnumSerializer() {
    serializers.addLast(TypeName.get(EnumJsonSerializer.class));
    return GET_INSTANCE;
  }

  private String getBasicSerializer(TypeMirror typeMirror) {
    serializers.addLast(TypeRegistry.getSerializer(typeMirror));
    return GET_INSTANCE;
  }

  private String getMapSerializer(TypeMirror typeMirror) {
    serializers.addLast(TypeName.get(MapJsonSerializer.class));
    return NEW_INSTANCE
        + getKeySerializer(typeMirror, Type.keyType(typeMirror))
        + ", "
        + getFieldSerializer(Type.valueType(typeMirror))
        + ")";
  }

  private String getKeySerializer(TypeMirror mapType, TypeMirror typeMirror) {
    typeMirror = Type.removeOuterWildCards(typeMirror);
    TypeMirror customSerializer = getCustomKeySerializer(mapType);
    if (customSerializer != null) {
      serializers.addLast(TypeName.get(customSerializer));
      return "new $T()";
    }
    String keyTypeName =
        Type.isEnum(typeMirror)
            ? Enum.class.getName()
            : Type.stringifyTypeWithPackage(Type.removeOuterWildCards(typeMirror));
    if (!TypeRegistry.hasKeySerializer(keyTypeName)) {
      reportMissingKeySerializer(typeMirror);
      return "null";
    }
    serializers.addLast(TypeRegistry.getKeySerializer(keyTypeName));
    return GET_INSTANCE;
  }

  private void reportMissingKeySerializer(TypeMirror keyType) {
    ObjectMapperProcessor.messager.printMessage(
        Diagnostic.Kind.ERROR,
        "No Domino key serializer is registered for "
            + keyType
            + ". Add @JsonSerialize(keyUsing = YourKeySerializer.class) with a Domino KeySerializer.",
        property);
  }

  private TypeMirror getCustomKeySerializer(TypeMirror mapType) {
    if (property == null
        || propertyKeyCodecConsumed
        || property.getAnnotation(JsonSerialize.class) == null
        || !Type.isMap(mapType)) return null;
    propertyKeyCodecConsumed = true;
    Optional<TypeMirror> codecType =
        Type.getClassValueFromAnnotation(property, JsonSerialize.class, "keyUsing");
    if (!codecType.isPresent()) return null;

    TypeMirror serializerType = codecType.get();
    if (!Type.isAssignableFrom(serializerType, KeySerializer.class)) {
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonSerialize(keyUsing = ...) class must extend "
              + KeySerializer.class.getCanonicalName(),
          property);
      return null;
    }
    return serializerType;
  }

  private String getCollectionSerializer(TypeMirror typeMirror) {
    serializers.addLast(TypeName.get(CollectionJsonSerializer.class));
    return NEW_INSTANCE + getFieldSerializer(Type.elementType(typeMirror)) + ")";
  }

  private String getIterableSerializer(TypeMirror typeMirror) {
    serializers.addLast(TypeName.get(IterableJsonSerializer.class));
    return NEW_INSTANCE + getFieldSerializer(Type.elementType(typeMirror)) + ")";
  }

  private String getArraySerializer(TypeMirror typeMirror) {
    if (Type.isPrimitiveArray(typeMirror)) {
      return getBasicSerializer(typeMirror);
    } else if (Type.is2dArray(typeMirror)) {
      serializers.addLast(TypeName.get(Array2dJsonSerializer.class));
      return NEW_INSTANCE + getFieldSerializer(Type.deepArrayComponentType(typeMirror)) + ")";
    } else {
      serializers.addLast(TypeName.get(ArrayJsonSerializer.class));
      return NEW_INSTANCE + getFieldSerializer(Type.arrayComponentType(typeMirror)) + ")";
    }
  }
}
