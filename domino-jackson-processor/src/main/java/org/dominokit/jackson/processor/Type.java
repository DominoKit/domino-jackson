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
import static org.dominokit.jackson.processor.ObjectMapperProcessor.elementUtils;
import static org.dominokit.jackson.processor.ObjectMapperProcessor.typeUtils;

import com.fasterxml.jackson.annotation.*;
import com.google.auto.common.MoreTypes;
import com.squareup.javapoet.TypeName;
import java.lang.annotation.Annotation;
import java.util.*;
import java.util.stream.Collectors;
import javax.lang.model.element.*;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.SimpleTypeVisitor8;
import javax.tools.Diagnostic;
import org.dominokit.jackson.annotation.JSONMapper;

/** Type class. A utility class used for all type checks and type conversion. */
public class Type {

  private static final int FIRST_ARGUMENT = 0;
  private static final int SECOND_ARGUMENT = 1;

  /** Constant <code>BEAN_JSON_SERIALIZER_IMPL="BeanJsonSerializerImpl"</code> */
  public static final String BEAN_JSON_SERIALIZER_IMPL = "BeanJsonSerializerImpl";

  /** Constant <code>BEAN_JSON_DESERIALIZER_IMPL="BeanJsonDeserializerImpl"</code> */
  public static final String BEAN_JSON_DESERIALIZER_IMPL = "BeanJsonDeserializerImpl";

  /**
   * wrapperType. This method convert a {@link TypeMirror} to to a {@link TypeName} if the type is a
   * primitive it returns the TypeName for its wrapper type.
   *
   * @param type a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName wrapperType(TypeMirror type) {
    if (isPrimitive(type)) {
      if ("boolean".equals(type.toString())) {
        return TypeName.get(Boolean.class);
      } else if ("byte".equals(type.toString())) {
        return TypeName.get(Byte.class);
      } else if ("short".equals(type.toString())) {
        return TypeName.get(Short.class);
      } else if ("int".equals(type.toString())) {
        return TypeName.get(Integer.class);
      } else if ("long".equals(type.toString())) {
        return TypeName.get(Long.class);
      } else if ("char".equals(type.toString())) {
        return TypeName.get(Character.class);
      } else if ("float".equals(type.toString())) {
        return TypeName.get(Float.class);
      } else if ("double".equals(type.toString())) {
        return TypeName.get(Double.class);
      } else {
        return TypeName.get(Void.class);
      }
    } else {
      return TypeName.get(type);
    }
  }

  private static boolean isPrimitive(TypeMirror typeMirror) {
    return typeMirror.getKind().isPrimitive();
  }

  /**
   * isPrimitiveArray. this method checks if a {@link TypeMirror} is primitive array
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isPrimitiveArray(TypeMirror typeMirror) {
    return (isArray(typeMirror) && isPrimitive(arrayComponentType(typeMirror)))
        || isPrimitive2dArray(typeMirror);
  }

  private static boolean isPrimitive2dArray(TypeMirror typeMirror) {
    return is2dArray(typeMirror) && isPrimitiveArray(arrayComponentType(typeMirror));
  }

  /**
   * isArray. this method checks if a {@link TypeMirror} is an array.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isArray(TypeMirror typeMirror) {
    return TypeKind.ARRAY.compareTo(typeMirror.getKind()) == 0;
  }

  /**
   * is2dArray. this method checks if a {@link TypeMirror} is a tow dimensional array
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean is2dArray(TypeMirror typeMirror) {
    return isArray(typeMirror) && isArray(arrayComponentType(typeMirror));
  }

  /**
   * arrayComponentType. this method returns the component type of an array.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link javax.lang.model.type.TypeMirror} object.
   */
  public static TypeMirror arrayComponentType(TypeMirror typeMirror) {
    return ((ArrayType) typeMirror).getComponentType();
  }

  /**
   * deepArrayComponentType. This method returns the component type for a nested array.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link javax.lang.model.type.TypeMirror} object.
   */
  public static TypeMirror deepArrayComponentType(TypeMirror typeMirror) {
    TypeMirror type = ((ArrayType) typeMirror).getComponentType();
    return isArray(type) ? arrayComponentType(type) : type;
  }

  /**
   * isEnum. checks if a specific {@link TypeMirror} is an enum
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isEnum(TypeMirror typeMirror) {
    return !isNull(ObjectMapperProcessor.typeUtils.asElement(typeMirror))
        && !Type.isPrimitive(typeMirror)
        && !Type.isPrimitiveArray(typeMirror)
        && ElementKind.ENUM.compareTo(
                ObjectMapperProcessor.typeUtils.asElement(typeMirror).getKind())
            == 0;
  }

  /**
   * isCollection. checks if a specific {@link TypeMirror} is a {@link Collection}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isCollection(TypeMirror typeMirror) {
    return !Type.isPrimitive(typeMirror) && isAssignableFrom(typeMirror, Collection.class);
  }

  /**
   * isIterable. checks if a specific {@link TypeMirror} is an {@link Iterable}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isIterable(TypeMirror typeMirror) {
    return !Type.isPrimitive(typeMirror) && isAssignableFrom(typeMirror, Iterable.class);
  }

  /** Returns whether the type is {@link java.util.Optional}. */
  public static boolean isOptional(TypeMirror typeMirror) {
    return isType(typeMirror, "java.util.Optional");
  }

  /** Returns whether the type is {@link java.util.OptionalInt}. */
  public static boolean isOptionalInt(TypeMirror typeMirror) {
    return isType(typeMirror, "java.util.OptionalInt");
  }

  /** Returns whether the type is {@link java.util.OptionalLong}. */
  public static boolean isOptionalLong(TypeMirror typeMirror) {
    return isType(typeMirror, "java.util.OptionalLong");
  }

  /** Returns whether the type is {@link java.util.OptionalDouble}. */
  public static boolean isOptionalDouble(TypeMirror typeMirror) {
    return isType(typeMirror, "java.util.OptionalDouble");
  }

  /** Returns the contained type of an Optional, or Object for a raw Optional. */
  public static TypeMirror optionalTypeArgument(TypeMirror typeMirror) {
    if (typeMirror.getKind() == TypeKind.DECLARED) {
      List<? extends TypeMirror> arguments = ((DeclaredType) typeMirror).getTypeArguments();
      if (!arguments.isEmpty()) {
        return arguments.get(0);
      }
    }
    return objectType();
  }

  private static boolean isType(TypeMirror typeMirror, String typeName) {
    return erasureIs(typeMirror, typeName);
  }

  /**
   * isAssignableFrom. checks if a specific {@link TypeMirror} is assignable from a specific {@link
   * java.lang.Class}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @param targetClass a {@link java.lang.Class} object.
   * @return a boolean.
   */
  public static boolean isAssignableFrom(TypeMirror typeMirror, Class<?> targetClass) {
    return typeUtils.isAssignable(
        typeMirror,
        typeUtils.getDeclaredType(elementUtils.getTypeElement(targetClass.getCanonicalName())));
  }

  /**
   * isAssignableFrom. checks if a specific {@link Element} is assignable from a specific {@link
   * java.lang.Class}.
   *
   * @param element a {@link Element} object.
   * @param targetClass a {@link java.lang.Class} object.
   * @return a boolean.
   */
  public static boolean isAssignableFrom(Element element, Class<?> targetClass) {
    return typeUtils.isAssignable(
        element.asType(),
        typeUtils.getDeclaredType(elementUtils.getTypeElement(targetClass.getCanonicalName())));
  }

  /**
   * isMap. checks if a specific {@link TypeMirror} is an {@link Map}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isMap(TypeMirror typeMirror) {
    return !Type.isPrimitive(typeMirror) && isAssignableFrom(typeMirror, Map.class);
  }

  /**
   * firstTypeArgument. returns the first type argument from a generic {@link TypeMirror}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link javax.lang.model.type.TypeMirror} object.
   */
  public static TypeMirror firstTypeArgument(TypeMirror typeMirror) {
    return ((DeclaredType) typeMirror).getTypeArguments().get(FIRST_ARGUMENT);
  }

  /**
   * secondTypeArgument. returns the second type argument from a generic {@link TypeMirror}.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link javax.lang.model.type.TypeMirror} object.
   */
  public static TypeMirror secondTypeArgument(TypeMirror typeMirror) {
    return ((DeclaredType) typeMirror).getTypeArguments().get(SECOND_ARGUMENT);
  }

  /**
   * Element type of a {@link java.util.Collection} or {@link Iterable}. Resolved from the actual
   * {@code Collection} or {@code Iterable} parameterization, including superclasses, interfaces and
   * inherited type variables. {@code NameList extends ArrayList<String>} yields {@code String}.
   * {@code NestedLists<User>} where {@code NestedLists<T> extends ArrayList<List<T>>} yields {@code
   * List<User>}.
   */
  public static TypeMirror elementType(TypeMirror typeMirror) {
    List<TypeMirror> args = containerTypeArguments(typeMirror);
    return args.isEmpty() ? objectType() : args.get(0);
  }

  /**
   * Key type of a {@link java.util.Map}. {@code ByName<Integer>} where {@code ByName<V> extends
   * HashMap<String, V>} yields {@code String}.
   */
  public static TypeMirror keyType(TypeMirror typeMirror) {
    List<TypeMirror> args = mapTypeArguments(typeMirror);
    return args.isEmpty() ? objectType() : args.get(0);
  }

  /**
   * Value type of a {@link java.util.Map}. {@code ByName<Integer>} where {@code ByName<V> extends
   * HashMap<String, V>} yields {@code Integer}.
   */
  public static TypeMirror valueType(TypeMirror typeMirror) {
    List<TypeMirror> args = mapTypeArguments(typeMirror);
    return args.size() < 2 ? objectType() : args.get(1);
  }

  private static List<TypeMirror> containerTypeArguments(TypeMirror start) {
    if (isMap(start)) {
      return argumentsOf(start, "java.util.Map");
    }
    List<TypeMirror> collection = argumentsOf(start, "java.util.Collection");
    if (!collection.isEmpty()) {
      return collection;
    }
    return argumentsOf(start, "java.lang.Iterable");
  }

  private static List<TypeMirror> mapTypeArguments(TypeMirror start) {
    return argumentsOf(start, "java.util.Map");
  }

  /**
   * Type arguments of the first supertype whose erasure is {@code erasedName}, with type variables
   * of each subclass substituted. Interfaces are visited, not only the superclass.
   */
  private static List<TypeMirror> argumentsOf(TypeMirror start, String erasedName) {
    ArrayDeque<TypeMirror> pending = new ArrayDeque<>();
    Set<String> seen = new HashSet<>();
    pending.add(start);
    while (!pending.isEmpty()) {
      TypeMirror current = pending.removeFirst();
      if (current == null || current.getKind() != TypeKind.DECLARED) {
        continue;
      }
      if (!seen.add(current.toString())) {
        continue;
      }
      DeclaredType declared = (DeclaredType) current;
      if (erasureIs(current, erasedName)) {
        return declared.getTypeArguments().isEmpty()
            ? List.of()
            : new ArrayList<>(declared.getTypeArguments());
      }
      TypeElement element = (TypeElement) declared.asElement();
      Map<TypeParameterElement, TypeMirror> bindings = typeBindings(element, declared);
      TypeMirror superclass = element.getSuperclass();
      if (superclass.getKind() == TypeKind.DECLARED) {
        pending.add(substitute(superclass, bindings));
      }
      for (TypeMirror iface : element.getInterfaces()) {
        pending.add(substitute(iface, bindings));
      }
    }
    return List.of();
  }

  private static Map<TypeParameterElement, TypeMirror> typeBindings(
      TypeElement element, DeclaredType declared) {
    List<? extends TypeParameterElement> parameters = element.getTypeParameters();
    List<? extends TypeMirror> arguments = declared.getTypeArguments();
    Map<TypeParameterElement, TypeMirror> bindings = new HashMap<>();
    int count = Math.min(parameters.size(), arguments.size());
    for (int i = 0; i < count; i++) {
      bindings.put(parameters.get(i), arguments.get(i));
    }
    return bindings;
  }

  private static TypeMirror substitute(
      TypeMirror type, Map<TypeParameterElement, TypeMirror> bindings) {
    if (bindings.isEmpty()) {
      return type;
    }
    return getDeclaredType(type, bindings);
  }

  private static boolean erasureIs(TypeMirror type, String qualifiedName) {
    TypeElement element = elementUtils.getTypeElement(qualifiedName);
    if (element == null || type.getKind() != TypeKind.DECLARED) {
      return false;
    }
    return typeUtils.isSameType(typeUtils.erasure(type), typeUtils.erasure(element.asType()));
  }

  private static TypeMirror objectType() {
    return elementUtils.getTypeElement(Object.class.getCanonicalName()).asType();
  }

  /**
   * isBasicType. checks if a {@link TypeMirror} is one of the types that are registered as a
   * <b>Basic type</b> in the {@link TypeRegistry}
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean isBasicType(TypeMirror typeMirror) {
    return TypeRegistry.isBasicType(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * Returns package name of given TypeMirror as String. For primitive types, returns emtpy string
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link java.lang.String} object.
   */
  public static String getPackage(TypeMirror typeMirror) {
    return typeUtils.asElement(typeUtils.erasure(typeMirror)) != null
        ? elementUtils
            .getPackageOf(typeUtils.asElement(typeUtils.erasure(typeMirror)))
            .getQualifiedName()
            .toString()
        : "";
  }

  /**
   * simpleName. returns the simple name of a {@link TypeMirror}
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link javax.lang.model.element.Name} object.
   */
  public static Name simpleName(TypeMirror typeMirror) {
    return ObjectMapperProcessor.typeUtils.asElement(typeMirror).getSimpleName();
  }

  /**
   * Create serializer name for given packageName and beanType. Package name for corresponding
   * serializer is prepended to the result.
   *
   * @param packageName a {@link java.lang.String} object.
   * @param beanType {@link javax.lang.model.type.TypeMirror} object
   * @return fully-qualified serializer class name
   */
  public static String serializerName(String packageName, TypeMirror beanType) {
    return packageName + "." + stringifyType(beanType) + BEAN_JSON_SERIALIZER_IMPL;
  }

  /**
   * Returns deserializer name for given typeMirror. Package name for corresponding deserializer is
   * prepended to the result.
   *
   * @param packageName a {@link java.lang.String} object.
   * @param beanType a {@link javax.lang.model.type.TypeMirror} object
   * @return fully qualified deserializer name
   */
  public static String deserializerName(String packageName, TypeMirror beanType) {
    return packageName + "." + stringifyType(beanType) + BEAN_JSON_DESERIALIZER_IMPL;
  }

  /**
   * Stringify given TypeMirror including generic arguments and append package name
   *
   * @param type a {@link javax.lang.model.type.TypeMirror} object
   * @return a {@link java.lang.String} containing string representation of given TypeMirror
   */
  public static String stringifyTypeWithPackage(TypeMirror type) {
    return stringifyType(type, true);
  }

  /**
   * Stringify given TypeMirror including generic arguments. Package of the TypeMirror is not
   * prepended to the result.
   *
   * @param type a {@link javax.lang.model.type.TypeMirror} object
   * @return a {@link java.lang.String} containing string representation of given TypeMirror
   */
  public static String stringifyType(TypeMirror type) {
    return stringifyType(type, false);
  }

  private static String stringifyType(TypeMirror type, boolean appendPackage) {
    StringBuffer sb = new StringBuffer();
    if (appendPackage && !getPackage(type).isEmpty()) {
      sb.append(getPackage(type));
      sb.append(".");
    }
    if ((!type.getKind().isPrimitive()
        && !type.getKind().equals(TypeKind.ARRAY)
        && !MoreTypes.asTypeElement(type)
            .getEnclosingElement()
            .getKind()
            .equals(ElementKind.PACKAGE))) {
      sb.append(MoreTypes.asTypeElement(type).getEnclosingElement().getSimpleName());
      sb.append("_");
    }
    sb.append(
        type.accept(
            new SimpleTypeVisitor8<String, Void>() {
              @Override
              public String visitDeclared(DeclaredType t, Void p) {
                return t.asElement().getSimpleName()
                    + ((!t.getTypeArguments().isEmpty())
                        ? "_"
                            + t.getTypeArguments().stream()
                                .map(type -> visit(type, p))
                                .collect(Collectors.joining("_"))
                        : "");
              }

              @Override
              public String visitWildcard(WildcardType t, Void p) {
                return (t.getExtendsBound() != null)
                    ? "extends_" + visit(t.getExtendsBound(), p)
                    : (t.getSuperBound() != null) ? "super_" + visit(t.getSuperBound(), p) : "";
              }

              @Override
              public String visitArray(ArrayType t, Void p) {
                return visit(t.getComponentType(), p) + "[]";
              }

              @Override
              public String visitTypeVariable(TypeVariable t, Void p) {
                return t.toString();
              }

              @Override
              public String visitPrimitive(PrimitiveType t, Void p) {
                return t.toString();
              }
            },
            null));
    return sb.toString();
  }

  /**
   * Generate deserializer for given TypeMirror. Deserializer is situated in the specified package.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a fully qualified deserializer name
   */
  public static String generateDeserializer(TypeMirror typeMirror) {
    return new DeserializerGenerator().generate(typeMirror);
  }

  /**
   * Generate serializer for given TypeMirror. Serializer is situated in the specified package.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a fully qualified serializer name
   */
  public static String generateSerializer(TypeMirror typeMirror) {
    return new SerializerGenerator().generate(typeMirror);
  }

  /**
   * If given type is bounded wildcard, remove the wildcard and returns extends bound if exists. If
   * extends bounds is non existing - return the super bound.
   *
   * <p>If given type is not wildcard, returns type.
   *
   * @param type TypeMirror to be processed
   * @return extends or super bounds for given wildcard type
   */
  public static TypeMirror removeOuterWildCards(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<TypeMirror, Void>() {
          @Override
          public TypeMirror visitDeclared(DeclaredType t, Void p) {
            return t;
          }

          @Override
          public TypeMirror visitTypeVariable(TypeVariable t, Void p) {
            return t;
          }

          @Override
          public TypeMirror visitWildcard(WildcardType t, Void p) {
            return t.getExtendsBound() != null
                ? visit(t.getExtendsBound(), p)
                : t.getSuperBound() != null
                    ? visit(t.getSuperBound(), p)
                    : typeUtils.getDeclaredType(
                        elementUtils.getTypeElement(Object.class.getName()));
          }

          @Override
          public TypeMirror visitArray(ArrayType t, Void p) {
            return typeUtils.getArrayType(visit(t.getComponentType(), p));
          }

          @Override
          public TypeMirror visitPrimitive(PrimitiveType t, Void p) {
            return t;
          }
        },
        null);
  }

  /**
   * Check if given TypeMirror has wildcards
   *
   * @param type {@link javax.lang.model.type.TypeMirror} to be checked
   * @return true if given TypeMirror has wildcards
   */
  public static boolean hasWildcards(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<Boolean, Void>() {
          @Override
          public Boolean visitDeclared(DeclaredType t, Void p) {
            return t.getTypeArguments().stream()
                .map(typeArg -> visit(typeArg, p))
                .filter(b -> b)
                .findFirst()
                .orElse(false);
          }

          @Override
          public Boolean visitTypeVariable(TypeVariable t, Void p) {
            return false;
          }

          @Override
          public Boolean visitWildcard(WildcardType t, Void p) {
            return true;
          }

          @Override
          public Boolean visitArray(ArrayType t, Void p) {
            return visit(t.getComponentType(), p);
          }

          @Override
          public Boolean visitPrimitive(PrimitiveType t, Void p) {
            return false;
          }
        },
        null);
  }

  /**
   * Check if given TypeMirror is a generic Java type
   *
   * @param type {@link javax.lang.model.type.TypeMirror} to be checked
   * @return true if given TypeMirror is a generic type
   */
  public static boolean isGenericType(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<Boolean, Void>() {
          @Override
          public Boolean visitDeclared(DeclaredType t, Void p) {
            return !t.getTypeArguments().isEmpty();
          }

          @Override
          public Boolean visitTypeVariable(TypeVariable t, Void p) {
            return true;
          }

          @Override
          public Boolean visitWildcard(WildcardType t, Void p) {
            return true;
          }

          @Override
          public Boolean visitArray(ArrayType t, Void p) {
            return visit(t.getComponentType(), p);
          }

          @Override
          public Boolean visitPrimitive(PrimitiveType t, Void p) {
            return false;
          }
        },
        null);
  }

  /**
   * Check if given TypeMirror has type parameter(s).
   *
   * @param type {@link javax.lang.model.type.TypeMirror} object to be checked
   * @return true if given TypeMirror has type parameter(s)
   */
  public static boolean hasTypeParameter(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<Boolean, Void>() {
          @Override
          public Boolean visitDeclared(DeclaredType t, Void p) {
            return t.getTypeArguments().stream()
                .map(typeArg -> visit(typeArg, p))
                .filter(b -> b)
                .findFirst()
                .orElse(false);
          }

          @Override
          public Boolean visitTypeVariable(TypeVariable t, Void p) {
            return true;
          }

          @Override
          public Boolean visitWildcard(WildcardType t, Void p) {
            return t.getExtendsBound() != null
                ? visit(t.getExtendsBound(), p)
                : t.getSuperBound() != null ? visit(t.getSuperBound(), p) : false;
          }

          @Override
          public Boolean visitArray(ArrayType t, Void p) {
            return visit(t.getComponentType(), p);
          }

          @Override
          public Boolean visitPrimitive(PrimitiveType t, Void p) {
            return false;
          }
        },
        null);
  }

  /**
   * Returns all subtypes described with @JsonTypeInfo and @JsonSubTypes for given TypeMirror.
   *
   * <p>As Jackson does, the annotations are looked up on the type itself first and then on its
   * supertypes (interfaces before the superclass, recursively), so a class inherits the type
   * information declared on one of its ancestors. When @JsonSubTypes comes from a supertype, only
   * the listed subtypes assignable to the given type are kept.
   *
   * @param type {@link javax.lang.model.type.TypeMirror} to be inspected for subtypes
   * @return SubTypesInfo object containing information for subtypes
   */
  public static SubTypesInfo getSubTypes(TypeMirror type) {
    SubTypesInfo subTypeInfo = SubTypesInfo.emtpy();
    if (type.getKind() == TypeKind.DECLARED) {
      TypeElement beanElement = (TypeElement) ((DeclaredType) type).asElement();
      List<TypeElement> hierarchy = typeHierarchy(type);
      Optional<TypeElement> typeInfoElement = findAnnotated(hierarchy, JsonTypeInfo.class);
      Optional<TypeElement> subTypesElement = findAnnotated(hierarchy, JsonSubTypes.class);
      if (typeInfoElement.isPresent()) {
        JsonTypeInfo typeInfo = typeInfoElement.get().getAnnotation(JsonTypeInfo.class);
        if (typeInfo.use() == JsonTypeInfo.Id.CUSTOM) {
          reportUnsupportedCustomTypeId(typeInfoElement.get());
        }
        if (typeInfo.include() == JsonTypeInfo.As.EXTERNAL_PROPERTY) {
          ObjectMapperProcessor.messager.printMessage(
              Diagnostic.Kind.ERROR,
              "JsonTypeInfo.As.EXTERNAL_PROPERTY is supported only on singular bean properties",
              typeInfoElement.get());
        }
        // Id.CUSTOM remains unsupported: Jackson's TypeIdResolver depends on databind runtime
        // types absent from GWT. See the README polymorphism section for the requirements for
        // implementing it across JVM, GWT, and TeaVM.
        if (typeInfo.use() == JsonTypeInfo.Id.NAME
            || typeInfo.use() == JsonTypeInfo.Id.CLASS
            || typeInfo.use() == JsonTypeInfo.Id.MINIMAL_CLASS) {
          Map<String, TypeMirror> declaredSubTypes = new LinkedHashMap<>();
          if (subTypesElement.isPresent()) {
            declaredSubTypes.putAll(getSubtypeTypeMirrors(subTypesElement.get()));
          }
          if (subTypesElement.isPresent() && !subTypesElement.get().equals(beanElement)) {
            declaredSubTypes = assignableSubTypes(declaredSubTypes, type);
          }
          TypeMirror defaultImpl =
              getClassValueFromAnnotation(typeInfoElement.get(), JsonTypeInfo.class, "defaultImpl")
                  .filter(defaultType -> !isNoDefaultImpl(defaultType))
                  .orElse(null);
          Map<String, TypeMirror> subTypes = new LinkedHashMap<>();
          for (Map.Entry<String, TypeMirror> subtypeEntry : declaredSubTypes.entrySet()) {
            TypeMirror subtype = subtypeEntry.getValue();
            TypeElement subtypeElement = MoreTypes.asTypeElement(subtype);
            String typeId =
                typeInfo.use() == JsonTypeInfo.Id.NAME
                    ? subtypeEntry.getKey()
                    : getTypeId(typeInfo.use(), beanElement, subtypeElement);
            subTypes.put(typeId, subtype);
          }
          if (defaultImpl != null && !isNullDefaultImpl(defaultImpl)) {
            TypeElement defaultElement = MoreTypes.asTypeElement(defaultImpl);
            subTypes.putIfAbsent(
                getTypeId(typeInfo.use(), beanElement, defaultElement), defaultImpl);
          }
          subTypeInfo =
              new SubTypesInfo(
                  typeInfo.include(),
                  typeInfo.property().isEmpty()
                      ? typeInfo.use().getDefaultPropertyName()
                      : typeInfo.property(),
                  typeInfo.visible(),
                  defaultImpl,
                  subTypes);
        }
      }
    }
    return subTypeInfo;
  }

  /** Returns polymorphic metadata declared directly on a bean property. */
  public static SubTypesInfo getExternalPropertySubTypes(
      Element property, TypeMirror propertyType) {
    JsonTypeInfo typeInfo = property.getAnnotation(JsonTypeInfo.class);
    if (typeInfo == null) {
      return SubTypesInfo.emtpy();
    }
    if (typeInfo.use() == JsonTypeInfo.Id.CUSTOM) {
      reportUnsupportedCustomTypeId(property);
    }
    if (typeInfo.include() != JsonTypeInfo.As.EXTERNAL_PROPERTY) {
      return SubTypesInfo.emtpy();
    }
    String propertyName =
        typeInfo.property().isEmpty()
            ? typeInfo.use().getDefaultPropertyName()
            : typeInfo.property();
    if (propertyType.getKind() != TypeKind.DECLARED) {
      return new SubTypesInfo(
          typeInfo.include(), propertyName, typeInfo.visible(), null, new LinkedHashMap<>());
    }

    TypeElement baseType = MoreTypes.asTypeElement(propertyType);
    Optional<TypeElement> inheritedSubTypes =
        findAnnotated(typeHierarchy(propertyType), JsonSubTypes.class);
    Element subTypesElement =
        property.getAnnotation(JsonSubTypes.class) != null
            ? property
            : inheritedSubTypes.orElse(null);
    Map<String, TypeMirror> declaredSubTypes =
        subTypesElement == null ? new LinkedHashMap<>() : getSubtypeTypeMirrors(subTypesElement);
    if (subTypesElement != null) {
      declaredSubTypes = assignableSubTypes(declaredSubTypes, propertyType);
    }

    TypeMirror defaultImpl =
        getClassValueFromAnnotation(property, JsonTypeInfo.class, "defaultImpl")
            .filter(defaultType -> !isNoDefaultImpl(defaultType))
            .orElse(null);
    Map<String, TypeMirror> subTypes = new LinkedHashMap<>();
    for (Map.Entry<String, TypeMirror> subtypeEntry : declaredSubTypes.entrySet()) {
      TypeMirror subtype = subtypeEntry.getValue();
      TypeElement subtypeElement = MoreTypes.asTypeElement(subtype);
      String typeId =
          typeInfo.use() == JsonTypeInfo.Id.NAME
              ? (subtypeEntry.getKey().isEmpty()
                  ? getDefaultTypeName(subtype)
                  : subtypeEntry.getKey())
              : getTypeId(typeInfo.use(), baseType, subtypeElement);
      subTypes.put(typeId, subtype);
    }
    boolean defaultImplAlreadyListed =
        defaultImpl != null
            && declaredSubTypes.values().stream()
                .anyMatch(
                    subtype ->
                        typeUtils.isSameType(
                            typeUtils.erasure(subtype), typeUtils.erasure(defaultImpl)));
    if (defaultImpl != null && !isNullDefaultImpl(defaultImpl) && !defaultImplAlreadyListed) {
      TypeElement defaultElement = MoreTypes.asTypeElement(defaultImpl);
      subTypes.putIfAbsent(getTypeId(typeInfo.use(), baseType, defaultElement), defaultImpl);
    }

    return new SubTypesInfo(
        typeInfo.include(), propertyName, typeInfo.visible(), defaultImpl, subTypes);
  }

  private static void reportUnsupportedCustomTypeId(Element element) {
    // Jackson's TypeIdResolver API depends on databind runtime types that are not available to the
    // GWT compiler. Custom IDs need a separate cross-target resolver contract and a generated
    // allowlist before they can be supported safely.
    ObjectMapperProcessor.messager.printMessage(
        Diagnostic.Kind.ERROR,
        "JsonTypeInfo.Id.CUSTOM is not supported; use NAME, CLASS, or MINIMAL_CLASS",
        element);
  }

  private static boolean isNoDefaultImpl(TypeMirror typeMirror) {
    String typeName = typeMirror.toString();
    return typeName.equals(JsonTypeInfo.class.getCanonicalName())
        || typeName.equals(JsonTypeInfo.None.class.getCanonicalName());
  }

  private static boolean isNullDefaultImpl(TypeMirror typeMirror) {
    return typeMirror.toString().equals(Void.class.getCanonicalName());
  }

  private static String getDefaultTypeName(TypeMirror typeMirror) {
    TypeElement subtypeElement = MoreTypes.asTypeElement(typeMirror);
    JsonTypeName typeName = subtypeElement.getAnnotation(JsonTypeName.class);
    return typeName != null && !typeName.value().isEmpty()
        ? typeName.value()
        : subtypeElement.getSimpleName().toString();
  }

  private static String getTypeId(JsonTypeInfo.Id id, TypeElement baseType, TypeElement subtype) {
    if (id == JsonTypeInfo.Id.NAME) {
      return getDefaultTypeName(subtype.asType());
    }

    String binaryName = elementUtils.getBinaryName(subtype).toString();
    if (id == JsonTypeInfo.Id.CLASS) {
      return binaryName;
    }

    String basePackage = elementUtils.getPackageOf(baseType).getQualifiedName().toString();
    String subtypePackage = elementUtils.getPackageOf(subtype).getQualifiedName().toString();
    if (subtypePackage.equals(basePackage)) {
      return "." + binaryName.substring(basePackage.isEmpty() ? 0 : basePackage.length() + 1);
    }
    if (!basePackage.isEmpty() && subtypePackage.startsWith(basePackage + ".")) {
      return "." + binaryName.substring(basePackage.length() + 1);
    }
    return binaryName;
  }

  /**
   * Returns the given type followed by all its supertypes, in the order Jackson uses to resolve
   * class annotations: for each type its interfaces first and then its superclass, depth first,
   * without duplicates.
   */
  private static List<TypeElement> typeHierarchy(TypeMirror type) {
    Set<TypeElement> hierarchy = new LinkedHashSet<>();
    collectTypeHierarchy(type, hierarchy);
    return new ArrayList<>(hierarchy);
  }

  private static void collectTypeHierarchy(TypeMirror type, Set<TypeElement> hierarchy) {
    if (type.getKind() != TypeKind.DECLARED) {
      return;
    }
    TypeElement element = (TypeElement) ((DeclaredType) type).asElement();
    if (!hierarchy.add(element)) {
      return;
    }
    for (TypeMirror anInterface : element.getInterfaces()) {
      collectTypeHierarchy(anInterface, hierarchy);
    }
    collectTypeHierarchy(element.getSuperclass(), hierarchy);
  }

  private static Optional<TypeElement> findAnnotated(
      List<TypeElement> hierarchy, Class<? extends Annotation> annotation) {
    return hierarchy.stream()
        .filter(element -> nonNull(element.getAnnotation(annotation)))
        .findFirst();
  }

  private static Map<String, TypeMirror> assignableSubTypes(
      Map<String, TypeMirror> subTypes, TypeMirror type) {
    TypeMirror erasedType = typeUtils.erasure(type);
    Map<String, TypeMirror> assignable = new LinkedHashMap<>();
    subTypes.forEach(
        (name, subType) -> {
          if (typeUtils.isAssignable(typeUtils.erasure(subType), erasedType)) {
            assignable.put(name, subType);
          }
        });
    return assignable;
  }

  /**
   * Iterate over JsonSubTypes.Type annotations and converts them to a map
   *
   * @param element
   * @return map of JsonSubTypes.Type.name (as String) and JsonSubTypes.Type.value (as TypeMirror)
   */
  // Retrieving Class<?> from Annotation can be tricky in an annotation processor
  // See
  // https://area-51.blog/2009/02/13/getting-class-values-from-annotations-in-an-annotationprocessor/
  @SuppressWarnings("unchecked")
  private static Map<String, TypeMirror> getSubtypeTypeMirrors(Element element) {
    List<? extends AnnotationMirror> subTypes =
        element.getAnnotationMirrors().stream()
            .filter(
                am ->
                    am.getAnnotationType()
                        .asElement()
                        .getSimpleName()
                        .toString()
                        .equals("JsonSubTypes")) // Get JsonSubType annotation mirror
            .flatMap(
                am ->
                    am
                        .getElementValues()
                        .entrySet()
                        .stream()) // do a flat map for JsonSubType element values map entries
            .filter(
                entry ->
                    entry
                        .getKey()
                        .getSimpleName()
                        .toString()
                        .equals("value")) // find the "value" element of JsonSubType
            .flatMap(entry -> subtypeMirrors(entry.getValue()).stream())
            .collect(Collectors.toList());

    Map<String, TypeMirror> result = new LinkedHashMap<>();
    for (AnnotationMirror subType : subTypes) {
      Map<? extends ExecutableElement, ? extends AnnotationValue> values =
          elementUtils.getElementValuesWithDefaults(subType);
      TypeMirror typeMirror = null;
      String name = null;
      for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry :
          values.entrySet()) {
        String elementName = entry.getKey().getSimpleName().toString();
        if ("value".equals(elementName)) {
          typeMirror = (TypeMirror) entry.getValue().getValue();
        } else if ("name".equals(elementName)) {
          name = (String) entry.getValue().getValue();
        }
      }

      if (typeMirror != null) {
        if (name == null || name.isEmpty()) {
          TypeElement subtypeElement = MoreTypes.asTypeElement(typeMirror);
          JsonTypeName typeName = subtypeElement.getAnnotation(JsonTypeName.class);
          name =
              typeName != null && !typeName.value().isEmpty()
                  ? typeName.value()
                  : subtypeElement.getSimpleName().toString();
        }
        result.put(name, typeMirror);
      }
    }
    return result;
  }

  /**
   * {@code @JsonSubTypes.value()} is a list of annotation mirrors under javac. The language model
   * specifies a list of {@link javax.lang.model.element.AnnotationValue}, each wrapping a mirror.
   */
  private static List<AnnotationMirror> subtypeMirrors(AnnotationValue value) {
    List<?> raw = (List<?>) value.getValue();
    List<AnnotationMirror> mirrors = new ArrayList<>();
    for (Object item : raw) {
      if (item instanceof AnnotationMirror) {
        mirrors.add((AnnotationMirror) item);
      } else if (item instanceof AnnotationValue) {
        Object nested = ((AnnotationValue) item).getValue();
        if (nested instanceof AnnotationMirror) {
          mirrors.add((AnnotationMirror) nested);
        }
      }
    }
    return mirrors;
  }

  /**
   * Create TypeMirror for given generic type, with type parameters replaced by actual type
   * arguments, specified in parametersToArgumentsMap
   *
   * @param type TypeMirror to be processed
   * @param parametersToArgumentsMap mapping type parameter elements to types
   * @return TypeMirror having type parameters replaced by actual type arguments
   */
  public static TypeMirror getDeclaredType(
      TypeMirror type,
      Map<? extends TypeParameterElement, ? extends TypeMirror> parametersToArgumentsMap) {
    return type.accept(
        new SimpleTypeVisitor8<TypeMirror, Void>() {
          @Override
          public TypeMirror visitDeclared(DeclaredType t, Void p) {
            return typeUtils.getDeclaredType(
                (TypeElement) t.asElement(),
                t.getTypeArguments().stream().map(arg -> visit(arg, p)).toArray(TypeMirror[]::new));
          }

          @Override
          public TypeMirror visitTypeVariable(TypeVariable t, Void p) {
            return parametersToArgumentsMap.get(typeUtils.asElement(t));
          }

          @Override
          public TypeMirror visitPrimitive(PrimitiveType t, Void p) {
            return t;
          }

          @Override
          public TypeMirror visitArray(ArrayType t, Void p) {
            return typeUtils.getArrayType(visit(t.getComponentType(), p));
          }

          @Override
          public TypeMirror visitWildcard(WildcardType t, Void p) {
            return typeUtils.getWildcardType(
                (t.getExtendsBound() != null) ? visit(t.getExtendsBound(), p) : null,
                (t.getSuperBound() != null) ? visit(t.getSuperBound(), p) : null);
          }
        },
        null);
  }

  /**
   * Check if given type has type argument containing unbounded wildcard
   *
   * @param type{@link javax.lang.model.type.TypeMirror} to be checked
   * @return true if given type has type argument containing unbounded wildcard
   */
  public static boolean hasUnboundedWildcards(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<Boolean, Void>() {
          @Override
          public Boolean visitDeclared(DeclaredType t, Void p) {
            return t.getTypeArguments().stream()
                .map(typeArg -> visit(typeArg, p))
                .filter(b -> b)
                .findFirst()
                .orElse(false);
          }

          @Override
          public Boolean visitWildcard(WildcardType t, Void p) {
            return t.getExtendsBound() != null
                ? visit(t.getExtendsBound(), p)
                : t.getSuperBound() != null ? visit(t.getSuperBound(), p) : true;
          }

          @Override
          public Boolean visitPrimitive(PrimitiveType t, Void p) {
            return false;
          }

          @Override
          public Boolean visitTypeVariable(TypeVariable t, Void p) {
            return false;
          }

          @Override
          public Boolean visitArray(ArrayType t, Void p) {
            return visit(t.getComponentType(), p);
          }
        },
        null);
  }

  /**
   * Check if given type is generic class (and not being collection, iterable, enum or map) with
   * type argument containing bounded wildcard.
   *
   * <p>All type parameters of the type needs to be resolved to actual type arguments prior calling
   * this method. Note that presence of type parameter causes RuntimeException.
   *
   * @param type {@link javax.lang.model.type.TypeMirror} to be checked.
   * @return true of type is generic class with type argument containing bounded wildcards
   */
  public static boolean hasTypeArgumentWithBoundedWildcards(TypeMirror type) {
    return type.accept(
        new SimpleTypeVisitor8<Boolean, Boolean>() {
          @Override
          public Boolean visitDeclared(DeclaredType t, Boolean p) {
            final Boolean isCustomType =
                !Type.isCollection(t) && !Type.isIterable(t) && !Type.isMap(t) && !Type.isEnum(t);

            return t.getTypeArguments().stream()
                .map(typeArg -> visit(typeArg, p || isCustomType))
                .filter(b -> b)
                .findFirst()
                .orElse(false);
          }

          @Override
          public Boolean visitWildcard(WildcardType t, Boolean p) {
            return t.getExtendsBound() != null
                ? p || visit(t.getExtendsBound(), p)
                : t.getSuperBound() != null ? p || !visit(t.getSuperBound(), p) : false;
          }

          @Override
          public Boolean visitPrimitive(PrimitiveType t, Boolean p) {
            return false;
          }

          @Override
          public Boolean visitTypeVariable(TypeVariable t, Boolean p) {
            throw new RuntimeException("Unexpected type variable for:" + type);
          }

          @Override
          public Boolean visitArray(ArrayType t, Boolean p) {
            return visit(t.getComponentType(), p);
          }
        },
        false);
  }

  /**
   * Checks if a {@link TypeMirror} is annotated with {@link JSONMapper}
   *
   * @param typeMirror {@link javax.lang.model.type.TypeMirror} to be checked.
   * @return a boolean
   */
  public static boolean isJsonMapper(TypeMirror typeMirror) {
    return nonNull(typeUtils.asElement(typeMirror).getAnnotation(JSONMapper.class));
  }

  /**
   * Recursively finds an annotation on a specified {@link Element} and its super types.
   *
   * @param classElement the {@link Element} to be checked
   * @param annotation {@link Class} the represent the annotation
   * @param <A> the annotation type we are looking for.
   * @return The annotation if found or else a NULL.
   */
  public static <A extends Annotation> A findClassAnnotation(
      Element classElement, Class<A> annotation) {
    A result = classElement.getAnnotation(annotation);
    if (nonNull(result)) {
      return result;
    }
    TypeMirror superclass = ((TypeElement) classElement).getSuperclass();
    if (superclass.getKind().equals(TypeKind.NONE)) {
      return null;
    } else {
      return findClassAnnotation(typeUtils.asElement(superclass), annotation);
    }
  }

  /**
   * Recursively finds an annotation on a specified {@link Element} and its super types and return
   * the value from the specified parameter, where the parameter value is a {@link Class}
   *
   * @param classElement classElement the {@link Element} to be checked
   * @param annotation {@link Class} the represent the annotation
   * @param paramName The annotation member parameter that holds the value
   * @return the {@link Optional} of {@link TypeMirror} that represent the value.
   */
  public static Optional<TypeMirror> findClassValueFromClassAnnotation(
      Element classElement, Class<? extends Annotation> annotation, String paramName) {
    Optional<TypeMirror> result = getClassValueFromAnnotation(classElement, annotation, paramName);
    if (result.isPresent()) {
      return result;
    }
    TypeMirror superclass = ((TypeElement) classElement).getSuperclass();
    if (superclass.getKind().equals(TypeKind.NONE)) {
      return Optional.empty();
    } else {
      return findClassValueFromClassAnnotation(
          typeUtils.asElement(superclass), annotation, paramName);
    }
  }

  /**
   * gets an annotation on a specified {@link Element} and return the value from the specified
   * parameter, where the parameter value is a {@link Class}
   *
   * @param element classElement the {@link Element} to be checked
   * @param annotation {@link Class} the represent the annotation
   * @param paramName The annotation member parameter that holds the value
   * @return the {@link Optional} of {@link TypeMirror} that represent the value.
   */
  public static Optional<TypeMirror> getClassValueFromAnnotation(
      Element element, Class<? extends Annotation> annotation, String paramName) {
    for (AnnotationMirror am : element.getAnnotationMirrors()) {
      if (typeUtils.isSameType(
          am.getAnnotationType(),
          elementUtils.getTypeElement(annotation.getCanonicalName()).asType())) {
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry :
            am.getElementValues().entrySet()) {
          if (paramName.equals(entry.getKey().getSimpleName().toString())) {
            AnnotationValue annotationValue = entry.getValue();
            return Optional.of((DeclaredType) annotationValue.getValue());
          }
        }
      }
    }
    return Optional.empty();
  }

  /**
   * processIdentity
   *
   * <p>Reads the information provided in the {@link JsonIdentityInfo} and {@link
   * JsonIdentityReference} from the specified {@link TypeMirror} and return an {@link Optional} of
   * {@link BeanIdentityInfo}
   *
   * @param beanType a {@link TypeMirror} object.
   * @return {@link Optional} of {@link BeanIdentityInfo}
   */
  public static Optional<BeanIdentityInfo> processIdentity(TypeMirror beanType) {

    Element element = typeUtils.asElement(beanType);
    JsonIdentityInfo jsonIdentityInfoAnno = findClassAnnotation(element, JsonIdentityInfo.class);
    Optional<TypeMirror> generatorClass =
        findClassValueFromClassAnnotation(element, JsonIdentityInfo.class, "generator");

    if (nonNull(jsonIdentityInfoAnno)
        && !isAssignableFrom(generatorClass.get(), ObjectIdGenerators.None.class)) {

      JsonIdentityReference jsonIdentityReferenceAnno =
          findClassAnnotation(element, JsonIdentityReference.class);

      String propertyName = jsonIdentityInfoAnno.property();
      boolean alwaysAsId =
          nonNull(jsonIdentityReferenceAnno) && jsonIdentityReferenceAnno.alwaysAsId();
      TypeMirror generator =
          findClassValueFromClassAnnotation(element, JsonIdentityInfo.class, "generator").get();
      Optional<TypeMirror> scope =
          findClassValueFromClassAnnotation(element, JsonIdentityInfo.class, "scope");
      if (!scope.isPresent()) {
        scope = Optional.of(elementUtils.getTypeElement(Object.class.getCanonicalName()).asType());
      }

      BeanIdentityInfo beanIdentityInfo;
      if (isAssignableFrom(
          typeUtils.asElement(generator), ObjectIdGenerators.PropertyGenerator.class)) {
        beanIdentityInfo = new BeanIdentityInfo(propertyName, alwaysAsId, generator, scope);
      } else {

        Optional<TypeMirror> identityType = Optional.empty();
        if (typeUtils.isSameType(
            generator, toType(ObjectIdGenerators.IntSequenceGenerator.class))) {
          identityType = Optional.of(toType(Integer.class));
        } else if (typeUtils.isSameType(
            generator, toType(ObjectIdGenerators.UUIDGenerator.class))) {
          identityType = Optional.of(toType(UUID.class));
        } else {
          TypeMirror generatorType = generator;

          TypeMirror idGeneratorType = toTypeElement(generatorType).getSuperclass();
          TypeMirror objectIdGeneratorType =
              typeUtils.erasure(
                  elementUtils.getTypeElement(ObjectIdGenerator.class.getCanonicalName()).asType());
          while (!typeUtils.isSameType(typeUtils.erasure(idGeneratorType), objectIdGeneratorType)) {
            TypeMirror superclass = toTypeElement(idGeneratorType).getSuperclass();
            if (typeUtils.isSameType(typeUtils.erasure(superclass), objectIdGeneratorType)) {
              break;
            }
            idGeneratorType = superclass;
          }
          if (!((DeclaredType) idGeneratorType).getTypeArguments().isEmpty()) {
            identityType = Optional.of(((DeclaredType) idGeneratorType).getTypeArguments().get(0));
          }
        }

        beanIdentityInfo =
            new BeanIdentityInfo(propertyName, alwaysAsId, generator, scope, identityType);
      }
      return Optional.of(beanIdentityInfo);
    }
    return Optional.empty();
  }

  private static TypeMirror toType(Class<?> clazz) {
    return elementUtils.getTypeElement(clazz.getCanonicalName()).asType();
  }

  private static TypeElement toTypeElement(TypeMirror type) {
    return ((TypeElement) typeUtils.asElement(type));
  }

  /**
   * Returns the qualified name for a specific {@link TypeMirror}
   *
   * @param typeMirror the {@link TypeMirror} to ge its qualified name
   * @return {@link String} the qualified name.
   */
  public static String getTypeQualifiedName(TypeMirror typeMirror) {
    return ((TypeElement) typeUtils.asElement(typeMirror)).getQualifiedName().toString();
  }

  public static boolean isRecord(TypeMirror type) {
    boolean result = false;
    TypeElement recordElement = elementUtils.getTypeElement("java.lang.Record");
    if (recordElement != null) { // If running on Java 16+
      TypeMirror recordType = recordElement.asType();
      result = typeUtils.isSubtype(type, recordType);
    }
    return result;
  }
}
