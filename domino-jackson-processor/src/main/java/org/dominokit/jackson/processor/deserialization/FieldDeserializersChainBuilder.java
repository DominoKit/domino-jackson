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
package org.dominokit.jackson.processor.deserialization;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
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
import org.dominokit.jackson.deser.EnumJsonDeserializer;
import org.dominokit.jackson.deser.OptionalJsonDeserializer;
import org.dominokit.jackson.deser.array.ArrayJsonDeserializer;
import org.dominokit.jackson.deser.array.dd.Array2dJsonDeserializer;
import org.dominokit.jackson.deser.map.key.KeyDeserializer;
import org.dominokit.jackson.processor.MappersChainBuilder;
import org.dominokit.jackson.processor.ObjectMapperProcessor;
import org.dominokit.jackson.processor.Type;
import org.dominokit.jackson.processor.TypeRegistry;

/**
 * Generate recursively a chain of Deserializers for a specific field. for example for the <code>
 * List&lt;Long&gt;[]</code> type will result in generating the following Deserializers chain <code>
 * CollectionJsonSerializer.newInstance(ArrayJsonSerializer.newInstance(BaseNumberJsonSerializer.LongJsonSerializer.getInstance()))
 * </code>
 */
public class FieldDeserializersChainBuilder implements MappersChainBuilder {
  private static final String GET_INSTANCE = "$T.getInstance()";
  private static final String NEW_INSTANCE = "$T.newInstance(";
  private boolean rootGenerated;

  private CodeBlock.Builder builder = CodeBlock.builder();
  private Deque<TypeName> deserializers = new LinkedList<>();
  private final TypeMirror beanType;
  private Element property;
  private boolean propertyKeyCodecConsumed;
  private boolean propertyContentCodecConsumed;

  /**
   * Constructor for FieldDeserializersChainBuilder.
   *
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object.
   */
  public FieldDeserializersChainBuilder(TypeMirror beanType) {
    this.beanType = beanType;
    this.rootGenerated = true;
  }

  /**
   * Constructor for FieldDeserializersChainBuilder.
   *
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object.
   * @param rootGenerated boolean
   */
  public FieldDeserializersChainBuilder(TypeMirror beanType, boolean rootGenerated) {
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
    if (Type.getClassValueFromAnnotation(field, JsonDeserialize.class, "keyUsing").isPresent()
        && !Type.isMap(fieldType)) {
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonDeserialize(keyUsing = ...) can only be applied to a Map property",
          field);
    }
    Optional<TypeMirror> contentUsing =
        Type.getClassValueFromAnnotation(field, JsonDeserialize.class, "contentUsing");
    if (contentUsing.isPresent() && !isContainer(Type.removeOuterWildCards(fieldType))) {
      // Jackson silently ignores it there: most likely `using` was meant
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonDeserialize(contentUsing = ...) can only be applied to a collection, array or Map"
              + " property; did you mean using = ...?",
          field);
    }
    Optional<TypeMirror> using =
        Type.getClassValueFromAnnotation(field, JsonDeserialize.class, "using");
    if (using.isPresent()) {
      String usingDeserializer = getUsingDeserializer(using.get(), "using");
      if (usingDeserializer != null) {
        return builder.add(usingDeserializer, asClassesArray()).build();
      }
    }
    return builder.add(getFieldDeserializer(fieldType), asClassesArray()).build();
  }

  private static boolean isContainer(TypeMirror typeMirror) {
    return Type.isIterable(typeMirror)
        || Type.isMap(typeMirror)
        || (Type.isArray(typeMirror) && !Type.isPrimitiveArray(typeMirror));
  }

  /**
   * Resolves the deserializer named by {@code @JsonDeserialize(using | contentUsing = ...)}.
   *
   * <p>The named class is a Jackson databind deserializer (the model is shared with a server that
   * uses Jackson), so it cannot run here. The Domino deserializer used instead is the one
   * registered for that class with {@code @CustomDeserializer(ServerDeserializer.class)}. When none
   * is registered, the annotation is ignored with a warning and the default deserializer of the
   * property type is used.
   *
   * @return the code template, or {@code null} to fall back to the default deserializer
   */
  private String getUsingDeserializer(TypeMirror deserializerType, String attribute) {
    if (TypeRegistry.containsDeserializer(Type.stringifyTypeWithPackage(deserializerType))) {
      deserializers.addLast(TypeRegistry.getCustomDeserializer(deserializerType));
      return GET_INSTANCE;
    }
    // The property often comes from a class file, where javac shows no position: name it in text
    ObjectMapperProcessor.messager.printMessage(
        Diagnostic.Kind.WARNING,
        beanType
            + "."
            + property.getSimpleName()
            + ": @JsonDeserialize("
            + attribute
            + " = "
            + deserializerType
            + ") is ignored: no Domino deserializer is registered with @CustomDeserializer("
            + deserializerType
            + ".class)",
        property);
    return null;
  }

  /** Element deserializer of a container property, honoring {@code contentUsing} once. */
  private String getContentDeserializer(TypeMirror elementType) {
    if (property != null && !propertyContentCodecConsumed) {
      propertyContentCodecConsumed = true;
      Optional<TypeMirror> contentUsing =
          Type.getClassValueFromAnnotation(property, JsonDeserialize.class, "contentUsing");
      if (contentUsing.isPresent()) {
        String contentDeserializer = getUsingDeserializer(contentUsing.get(), "contentUsing");
        if (contentDeserializer != null) {
          return contentDeserializer;
        }
      }
    }
    return getFieldDeserializer(elementType);
  }

  private TypeMirror elementType(Element element) {
    return element instanceof ExecutableElement
        ? ((ExecutableElement) element).getReturnType()
        : element.asType();
  }

  /** {@inheritDoc} */
  @Override
  public CodeBlock getInstance(TypeMirror type) {
    return builder.add(getFieldDeserializer(type), asClassesArray()).build();
  }

  private TypeName[] asClassesArray() {
    return deserializers.toArray(new TypeName[deserializers.size()]);
  }

  private String getFieldDeserializer(TypeMirror typeMirror) {
    typeMirror = Type.removeOuterWildCards(typeMirror);

    if (TypeRegistry.containsDeserializer(Type.stringifyTypeWithPackage(typeMirror))) {
      deserializers.addLast(TypeRegistry.getCustomDeserializer(typeMirror));
      return GET_INSTANCE;
    }
    if (Type.isOptional(typeMirror)) {
      deserializers.addLast(TypeName.get(OptionalJsonDeserializer.class));
      return NEW_INSTANCE + getFieldDeserializer(Type.optionalTypeArgument(typeMirror)) + ")";
    }
    if (Type.isOptionalInt(typeMirror)) {
      deserializers.addLast(
          ClassName.get(OptionalJsonDeserializer.class).nestedClass("OptionalIntJsonDeserializer"));
      return NEW_INSTANCE + getFieldDeserializer(boxedType(Integer.class)) + ")";
    }
    if (Type.isOptionalLong(typeMirror)) {
      deserializers.addLast(
          ClassName.get(OptionalJsonDeserializer.class)
              .nestedClass("OptionalLongJsonDeserializer"));
      return NEW_INSTANCE + getFieldDeserializer(boxedType(Long.class)) + ")";
    }
    if (Type.isOptionalDouble(typeMirror)) {
      deserializers.addLast(
          ClassName.get(OptionalJsonDeserializer.class)
              .nestedClass("OptionalDoubleJsonDeserializer"));
      return NEW_INSTANCE + getFieldDeserializer(boxedType(Double.class)) + ")";
    }
    if (Type.isIterable(typeMirror)) return getIterableDeserializer(typeMirror);
    if (Type.isMap(typeMirror)) return getMapDeserializer(typeMirror);
    if (Type.isArray(typeMirror)) return getArrayDeserializer(typeMirror);
    if (Type.isEnum(typeMirror)) return getEnumDeserializer(typeMirror);
    return getBasicOrCustomDeserializer(typeMirror);
  }

  private TypeMirror boxedType(Class<?> type) {
    return ObjectMapperProcessor.elementUtils.getTypeElement(type.getCanonicalName()).asType();
  }

  private String getBasicOrCustomDeserializer(TypeMirror typeMirror) {
    if (Type.isBasicType(typeMirror)) return getBasicDeserializer(typeMirror);
    return getCustomDeserializer(typeMirror);
  }

  private String getCustomDeserializer(TypeMirror typeMirror) {
    if (Type.stringifyTypeWithPackage(typeMirror).equals(Type.stringifyTypeWithPackage(beanType))
        && rootGenerated) {
      deserializers.addLast(
          ClassName.bestGuess(Type.deserializerName(getPackageName(typeMirror), typeMirror)));
    } else {
      if (TypeRegistry.containsDeserializer(Type.stringifyTypeWithPackage(typeMirror))) {
        deserializers.addLast(TypeRegistry.getCustomDeserializer(typeMirror));
      } else {
        TypeRegistry.registerDeserializer(
            Type.stringifyTypeWithPackage(typeMirror),
            ClassName.bestGuess(generateCustomDeserializer(typeMirror)));
        deserializers.addLast(TypeRegistry.getCustomDeserializer(typeMirror));
        rootGenerated = true;
      }
    }
    return "$T.getInstance()";
  }

  private String getPackageName(TypeMirror typeMirror) {
    return MoreElements.getPackage(MoreTypes.asTypeElement(typeMirror))
        .getQualifiedName()
        .toString();
  }

  private String generateCustomDeserializer(TypeMirror typeMirror) {
    if (TypeRegistry.containsDeserializer(typeMirror)
        || TypeRegistry.isInActiveGenDeserializer(typeMirror)) {
      return Type.deserializerName(getPackageName(typeMirror), typeMirror);
    }
    TypeRegistry.addInActiveGenDeserializer(typeMirror);
    String deserializerName = Type.generateDeserializer(typeMirror);
    TypeRegistry.removeInActiveGenDeserializer(typeMirror);
    return deserializerName;
  }

  private String getEnumDeserializer(TypeMirror typeMirror) {
    deserializers.addLast(TypeName.get(EnumJsonDeserializer.class));
    deserializers.addLast(TypeName.get(typeMirror));
    deserializers.addLast(TypeName.get(typeMirror));
    return NEW_INSTANCE + "$T.class,$T.values())";
  }

  private String getBasicDeserializer(TypeMirror typeMirror) {
    deserializers.addLast(TypeRegistry.getDeserializer(typeMirror));
    return GET_INSTANCE;
  }

  private String getMapDeserializer(TypeMirror typeMirror) {
    if (TypeRegistry.hasMapDeserializer(typeMirror)) {
      deserializers.addLast(TypeRegistry.getMapDeserializer(typeMirror));
    } else {
      deserializers.addLast(MapDeserializerGenerator.generate(typeMirror));
    }
    return NEW_INSTANCE
        + getKeyDeserializer(typeMirror, Type.keyType(typeMirror))
        + ", "
        + getContentDeserializer(Type.valueType(typeMirror))
        + ")";
  }

  private String getKeyDeserializer(TypeMirror mapType, TypeMirror typeMirror) {
    typeMirror = Type.removeOuterWildCards(typeMirror);
    TypeMirror customDeserializer = getCustomKeyDeserializer(mapType);
    if (customDeserializer != null) {
      deserializers.addLast(TypeName.get(customDeserializer));
      return "new $T()";
    }
    if (Type.isEnum(typeMirror)) return getEnumKeyDeserializer(typeMirror);
    return getBasicKeyDeserializer(typeMirror);
  }

  private TypeMirror getCustomKeyDeserializer(TypeMirror mapType) {
    if (property == null
        || propertyKeyCodecConsumed
        || property.getAnnotation(JsonDeserialize.class) == null
        || !Type.isMap(mapType)) return null;
    propertyKeyCodecConsumed = true;
    Optional<TypeMirror> codecType =
        Type.getClassValueFromAnnotation(property, JsonDeserialize.class, "keyUsing");
    if (!codecType.isPresent()) return null;

    TypeMirror deserializerType = codecType.get();
    if (!Type.isAssignableFrom(deserializerType, KeyDeserializer.class)) {
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "@JsonDeserialize(keyUsing = ...) class must extend "
              + KeyDeserializer.class.getCanonicalName(),
          property);
      return null;
    }
    return deserializerType;
  }

  private String getBasicKeyDeserializer(TypeMirror typeMirror) {
    String keyTypeName = Type.stringifyTypeWithPackage(Type.removeOuterWildCards(typeMirror));
    if (!TypeRegistry.hasKeyDeserializer(keyTypeName)) {
      ObjectMapperProcessor.messager.printMessage(
          Diagnostic.Kind.ERROR,
          "No Domino key deserializer is registered for "
              + typeMirror
              + ". Add @JsonDeserialize(keyUsing = YourKeyDeserializer.class) with a Domino KeyDeserializer.",
          property);
      return "null";
    }
    deserializers.addLast(TypeRegistry.getKeyDeserializer(keyTypeName));
    return GET_INSTANCE;
  }

  private String getEnumKeyDeserializer(TypeMirror typeMirror) {
    deserializers.addLast(TypeRegistry.getKeyDeserializer(Enum.class.getName()));
    deserializers.addLast(TypeName.get(Type.removeOuterWildCards(typeMirror)));
    deserializers.addLast(TypeName.get(Type.removeOuterWildCards(typeMirror)));
    return NEW_INSTANCE + "$T.class,$T.values())";
  }

  private String getIterableDeserializer(TypeMirror typeMirror) {
    if (TypeRegistry.hasCollectionDeserializer(typeMirror)) {
      deserializers.addLast(TypeRegistry.getCollectionDeserializer(typeMirror));
    } else {
      deserializers.addLast(CollectionDeserializerGenerator.generate(typeMirror));
    }
    return NEW_INSTANCE + getContentDeserializer(Type.elementType(typeMirror)) + ")";
  }

  private String getArrayDeserializer(TypeMirror typeMirror) {
    if (Type.isPrimitiveArray(typeMirror)) {
      return getBasicDeserializer(typeMirror);
    } else if (Type.is2dArray(typeMirror)) {
      deserializers.addLast(TypeName.get(Array2dJsonDeserializer.class));
      return NEW_INSTANCE
          + getContentDeserializer(Type.deepArrayComponentType(typeMirror))
          + ", "
          + getArray2dCreatorFormat(typeMirror)
          + ")";
    } else {
      deserializers.addLast(TypeName.get(ArrayJsonDeserializer.class));
      return NEW_INSTANCE
          + getContentDeserializer(Type.arrayComponentType(typeMirror))
          + ", "
          + getArrayCreatorFormat(typeMirror)
          + ")";
    }
  }

  private String getArrayCreatorFormat(TypeMirror typeMirror) {
    deserializers.addLast(TypeName.get(ArrayJsonDeserializer.ArrayCreator.class));
    deserializers.addLast(TypeName.get(Type.arrayComponentType(typeMirror)));
    deserializers.addLast(
        TypeName.get(ObjectMapperProcessor.typeUtils.erasure(Type.arrayComponentType(typeMirror))));
    return "($T<$T>) $T[]::new";
  }

  private String getArray2dCreatorFormat(TypeMirror typeMirror) {
    deserializers.addLast(TypeName.get(Array2dJsonDeserializer.Array2dCreator.class));
    deserializers.addLast(TypeName.get(Type.deepArrayComponentType(typeMirror)));
    deserializers.addLast(
        TypeName.get(
            ObjectMapperProcessor.typeUtils.erasure(Type.deepArrayComponentType(typeMirror))));
    return "($T<$T>) (first, second) -> new $T[first][second]";
  }
}
