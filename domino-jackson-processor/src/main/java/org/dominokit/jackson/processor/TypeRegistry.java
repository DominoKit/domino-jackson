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

import com.squareup.javapoet.TypeName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.*;
import javax.lang.model.type.TypeMirror;
import org.dominokit.jackson.JsonDeserializer;
import org.dominokit.jackson.JsonSerializer;
import org.dominokit.jackson.RegistryWrapper;
import org.dominokit.jackson.deser.*;
import org.dominokit.jackson.deser.BaseDateJsonDeserializer.DateJsonDeserializer;
import org.dominokit.jackson.deser.BaseDateJsonDeserializer.SqlDateJsonDeserializer;
import org.dominokit.jackson.deser.BaseDateJsonDeserializer.SqlTimeJsonDeserializer;
import org.dominokit.jackson.deser.BaseDateJsonDeserializer.SqlTimestampJsonDeserializer;
import org.dominokit.jackson.deser.BaseNumberJsonDeserializer.*;
import org.dominokit.jackson.deser.array.*;
import org.dominokit.jackson.deser.array.dd.*;
import org.dominokit.jackson.deser.collection.*;
import org.dominokit.jackson.deser.map.*;
import org.dominokit.jackson.deser.map.key.*;
import org.dominokit.jackson.ser.*;
import org.dominokit.jackson.ser.BaseDateJsonSerializer.DateJsonSerializer;
import org.dominokit.jackson.ser.BaseDateJsonSerializer.SqlDateJsonSerializer;
import org.dominokit.jackson.ser.BaseDateJsonSerializer.SqlTimeJsonSerializer;
import org.dominokit.jackson.ser.BaseDateJsonSerializer.SqlTimestampJsonSerializer;
import org.dominokit.jackson.ser.BaseNumberJsonSerializer.*;
import org.dominokit.jackson.ser.array.*;
import org.dominokit.jackson.ser.array.dd.*;
import org.dominokit.jackson.ser.map.MapJsonSerializer;
import org.dominokit.jackson.ser.map.key.*;

/**
 * TypeRegistry class. This class will initially contains a registry of all predefined json
 * serializers/deserializer for a set of predefined types. and during annotation processing of a a
 * bean type it will also dynamically register new generated serializers/deserializer for any custom
 * type.
 */
public final class TypeRegistry implements RegistryWrapper {

  public static final TypeRegistry INSTANCE = new TypeRegistry();

  private static Map<String, ClassMapper> simpleTypes = new HashMap<>();
  private static Map<String, ClassMapper> keysMappers = new HashMap<>();
  private static Map<String, TypeName> collectionsDeserializers = new HashMap<>();
  private static Map<String, TypeName> mapDeserializers = new HashMap<>();
  private static Set<String> generatedCollectionDeserializers = new HashSet<>();
  private static Set<String> generatedMapDeserializers = new HashSet<>();
  private static Map<String, ClassMapper> customMappers = new HashMap<>();
  private static Set<String> inActiveGenSerializers = new HashSet<>();
  private static Set<String> inActiveGenDeserializers = new HashSet<>();

  static final ClassMapperFactory MAPPER = new ClassMapperFactory();

  // base types mappers
  static {
    MAPPER
        .forType(boolean.class)
        .serializer(BooleanJsonSerializer.class)
        .deserializer(BooleanJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(char.class)
        .serializer(CharacterJsonSerializer.class)
        .deserializer(CharacterJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(byte.class)
        .serializer(ByteJsonSerializer.class)
        .deserializer(ByteJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(double.class)
        .serializer(DoubleJsonSerializer.class)
        .deserializer(DoubleJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(float.class)
        .serializer(FloatJsonSerializer.class)
        .deserializer(FloatJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(int.class)
        .serializer(IntegerJsonSerializer.class)
        .deserializer(IntegerJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(long.class)
        .serializer(LongJsonSerializer.class)
        .deserializer(LongJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(short.class)
        .serializer(ShortJsonSerializer.class)
        .deserializer(ShortJsonDeserializer.class)
        .register(simpleTypes);

    // Common mappers
    MAPPER
        .forType(String.class)
        .serializer(StringJsonSerializer.class)
        .deserializer(StringJsonDeserializer.class)
        .register(simpleTypes);
    MAPPER
        .forType(Boolean.class)
        .serializer(BooleanJsonSerializer.class)
        .deserializer(BooleanJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Character.class)
        .serializer(CharacterJsonSerializer.class)
        .deserializer(CharacterJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(UUID.class)
        .serializer(UUIDJsonSerializer.class)
        .deserializer(UUIDJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Void.class)
        .serializer(VoidJsonSerializer.class)
        .deserializer(VoidJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Enum.class)
        .serializer(EnumJsonSerializer.class)
        .deserializer(EnumJsonDeserializer.class)
        .register(simpleTypes);

    // Number mappers
    MAPPER
        .forType(BigDecimal.class)
        .serializer(BigDecimalJsonSerializer.class)
        .deserializer(BigDecimalJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(BigInteger.class)
        .serializer(BigIntegerJsonSerializer.class)
        .deserializer(BigIntegerJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Byte.class)
        .serializer(ByteJsonSerializer.class)
        .deserializer(ByteJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Double.class)
        .serializer(DoubleJsonSerializer.class)
        .deserializer(DoubleJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Float.class)
        .serializer(FloatJsonSerializer.class)
        .deserializer(FloatJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Integer.class)
        .serializer(IntegerJsonSerializer.class)
        .deserializer(IntegerJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Long.class)
        .serializer(LongJsonSerializer.class)
        .deserializer(LongJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Short.class)
        .serializer(ShortJsonSerializer.class)
        .deserializer(ShortJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Number.class)
        .serializer(NumberJsonSerializer.class)
        .deserializer(NumberJsonDeserializer.class)
        .register(simpleTypes);

    // Date mappers
    MAPPER
        .forType(Date.class)
        .serializer(DateJsonSerializer.class)
        .deserializer(DateJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(java.sql.Date.class)
        .serializer(SqlDateJsonSerializer.class)
        .deserializer(SqlDateJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Time.class)
        .serializer(SqlTimeJsonSerializer.class)
        .deserializer(SqlTimeJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Timestamp.class)
        .serializer(SqlTimestampJsonSerializer.class)
        .deserializer(SqlTimestampJsonDeserializer.class)
        .register(simpleTypes);

    // Iterable mappers
    MAPPER
        .forType(Iterable.class)
        .serializer(IterableJsonSerializer.class)
        .deserializer(IterableJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Collection.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(CollectionJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(AbstractCollection.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(AbstractCollectionJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(AbstractList.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(AbstractListJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(AbstractQueue.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(AbstractQueueJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(AbstractSequentialList.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(AbstractSequentialListJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(AbstractSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(AbstractSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(ArrayList.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(ArrayListJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(EnumSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(EnumSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(HashSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(HashSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(LinkedHashSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(LinkedHashSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(LinkedList.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(LinkedListJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(List.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(ListJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(PriorityQueue.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(PriorityQueueJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Queue.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(QueueJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Set.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(SetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(SortedSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(SortedSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Stack.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(StackJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(TreeSet.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(TreeSetJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(Vector.class)
        .serializer(CollectionJsonSerializer.class)
        .deserializer(VectorJsonDeserializer.class)
        .register(simpleTypes);

    // Map mappers
    MAPPER
        .forType(Map.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(MapJsonDeserializer.class)
        .register(simpleTypes);
    MAPPER
        .forType(AbstractMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(AbstractMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(EnumMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(EnumMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(HashMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(HashMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(IdentityHashMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(IdentityHashMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(LinkedHashMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(LinkedHashMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(SortedMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(SortedMapJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(TreeMap.class)
        .serializer(MapJsonSerializer.class)
        .deserializer(TreeMapJsonDeserializer.class)
        .register(simpleTypes);

    // Primitive array mappers
    MAPPER
        .forType(boolean[].class)
        .serializer(PrimitiveBooleanArrayJsonSerializer.class)
        .deserializer(PrimitiveBooleanArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(byte[].class)
        .serializer(PrimitiveByteArrayJsonSerializer.class)
        .deserializer(PrimitiveByteArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(char[].class)
        .serializer(PrimitiveCharacterArrayJsonSerializer.class)
        .deserializer(PrimitiveCharacterArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(double[].class)
        .serializer(PrimitiveDoubleArrayJsonSerializer.class)
        .deserializer(PrimitiveDoubleArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(float[].class)
        .serializer(PrimitiveFloatArrayJsonSerializer.class)
        .deserializer(PrimitiveFloatArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(int[].class)
        .serializer(PrimitiveIntegerArrayJsonSerializer.class)
        .deserializer(PrimitiveIntegerArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(long[].class)
        .serializer(PrimitiveLongArrayJsonSerializer.class)
        .deserializer(PrimitiveLongArrayJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(short[].class)
        .serializer(PrimitiveShortArrayJsonSerializer.class)
        .deserializer(PrimitiveShortArrayJsonDeserializer.class)
        .register(simpleTypes);

    // Primitive 2D Array mappers
    MAPPER
        .forType(boolean[][].class)
        .serializer(PrimitiveBooleanArray2dJsonSerializer.class)
        .deserializer(PrimitiveBooleanArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(byte[][].class)
        .serializer(PrimitiveByteArray2dJsonSerializer.class)
        .deserializer(PrimitiveByteArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(char[][].class)
        .serializer(PrimitiveCharacterArray2dJsonSerializer.class)
        .deserializer(PrimitiveCharacterArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(double[][].class)
        .serializer(PrimitiveDoubleArray2dJsonSerializer.class)
        .deserializer(PrimitiveDoubleArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(float[][].class)
        .serializer(PrimitiveFloatArray2dJsonSerializer.class)
        .deserializer(PrimitiveFloatArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(int[][].class)
        .serializer(PrimitiveIntegerArray2dJsonSerializer.class)
        .deserializer(PrimitiveIntegerArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(long[][].class)
        .serializer(PrimitiveLongArray2dJsonSerializer.class)
        .deserializer(PrimitiveLongArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(short[][].class)
        .serializer(PrimitiveShortArray2dJsonSerializer.class)
        .deserializer(PrimitiveShortArray2dJsonDeserializer.class)
        .register(simpleTypes);

    MAPPER
        .forType(String[].class)
        .serializer(ArrayJsonSerializer.class)
        .deserializer(PrimitiveShortArray2dJsonDeserializer.class)
        .register(simpleTypes);
    MAPPER
        .forType(String[][].class)
        .serializer(Array2dJsonSerializer.class)
        .deserializer(Array2dJsonDeserializer.class)
        .register(simpleTypes);
  }

  // Map's key mappers
  static {
    MAPPER
        .forType(Object.class)
        .serializer(ObjectKeySerializer.class)
        .deserializer(StringKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Serializable.class)
        .serializer(ObjectKeySerializer.class)
        .deserializer(StringKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(BigDecimal.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.BigDecimalKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(BigInteger.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.BigIntegerKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Boolean.class)
        .serializer(BooleanKeySerializer.class)
        .deserializer(BooleanKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Byte.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.ByteKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Character.class)
        .serializer(ToStringKeySerializer.class)
        .deserializer(CharacterKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Date.class)
        .serializer(DateKeySerializer.class)
        .deserializer(BaseDateKeyDeserializer.DateKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Double.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.DoubleKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Enum.class)
        .serializer(EnumKeySerializer.class)
        .deserializer(EnumKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Float.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.FloatKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Integer.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.IntegerKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Long.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.LongKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Short.class)
        .serializer(NumberKeySerializer.class)
        .deserializer(BaseNumberKeyDeserializer.ShortKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(java.sql.Date.class)
        .serializer(DateKeySerializer.class)
        .deserializer(BaseDateKeyDeserializer.SqlDateKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Time.class)
        .serializer(DateKeySerializer.class)
        .deserializer(BaseDateKeyDeserializer.SqlTimeKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(Timestamp.class)
        .serializer(DateKeySerializer.class)
        .deserializer(BaseDateKeyDeserializer.SqlTimestampKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(String.class)
        .serializer(ToStringKeySerializer.class)
        .deserializer(StringKeyDeserializer.class)
        .register(keysMappers);

    MAPPER
        .forType(UUID.class)
        .serializer(UUIDKeySerializer.class)
        .deserializer(UUIDKeyDeserializer.class)
        .register(keysMappers);
  }

  // Collections deserializers
  static {
    collectionDeserializer(AbstractCollection.class, AbstractCollectionJsonDeserializer.class);
    collectionDeserializer(AbstractList.class, AbstractListJsonDeserializer.class);
    collectionDeserializer(AbstractQueue.class, AbstractQueueJsonDeserializer.class);
    collectionDeserializer(
        AbstractSequentialList.class, AbstractSequentialListJsonDeserializer.class);
    collectionDeserializer(AbstractSet.class, AbstractSetJsonDeserializer.class);
    collectionDeserializer(ArrayList.class, ArrayListJsonDeserializer.class);
    collectionDeserializer(Collection.class, CollectionJsonDeserializer.class);
    collectionDeserializer(EnumSet.class, EnumSetJsonDeserializer.class);
    collectionDeserializer(HashSet.class, HashSetJsonDeserializer.class);
    collectionDeserializer(Iterable.class, IterableJsonDeserializer.class);
    collectionDeserializer(LinkedHashSet.class, LinkedHashSetJsonDeserializer.class);
    collectionDeserializer(LinkedList.class, LinkedListJsonDeserializer.class);
    collectionDeserializer(List.class, ListJsonDeserializer.class);
    collectionDeserializer(PriorityQueue.class, PriorityQueueJsonDeserializer.class);
    collectionDeserializer(Queue.class, QueueJsonDeserializer.class);
    collectionDeserializer(Set.class, SetJsonDeserializer.class);
    collectionDeserializer(SortedSet.class, SortedSetJsonDeserializer.class);
    collectionDeserializer(Stack.class, StackJsonDeserializer.class);
    collectionDeserializer(TreeSet.class, TreeSetJsonDeserializer.class);
    collectionDeserializer(Vector.class, VectorJsonDeserializer.class);
  }

  // Maps deserializers
  static {
    mapDeserializer(Map.class, MapJsonDeserializer.class);
    mapDeserializer(AbstractMap.class, AbstractMapJsonDeserializer.class);
    mapDeserializer(EnumMap.class, EnumMapJsonDeserializer.class);
    mapDeserializer(HashMap.class, HashMapJsonDeserializer.class);
    mapDeserializer(IdentityHashMap.class, IdentityHashMapJsonDeserializer.class);
    mapDeserializer(LinkedHashMap.class, LinkedHashMapJsonDeserializer.class);
    mapDeserializer(SortedMap.class, SortedMapJsonDeserializer.class);
    mapDeserializer(TreeMap.class, TreeMapJsonDeserializer.class);
  }

  private static void collectionDeserializer(Class<?> collectionType, Class<?> deserializer) {
    collectionsDeserializers.put(collectionType.getCanonicalName(), TypeName.get(deserializer));
  }

  private static void mapDeserializer(Class<?> mapType, Class<?> deserializer) {
    mapDeserializers.put(mapType.getName(), TypeName.get(deserializer));
  }

  /**
   * resetTypeRegistry Helper method to clean (reset) state of TypeRegistry. This action should be
   * performed on every APT run, since in some environments (such as Eclipse), the processor is
   * instantiated once and used multiple times. Without some cleanup we may end up with some
   * serializer/deserializers not generated due to TypeRegistry internal state saying that they
   * already exists.
   */
  public static void resetTypeRegistry() {
    customMappers.clear();
    generatedCollectionDeserializers.forEach(collectionsDeserializers::remove);
    generatedCollectionDeserializers.clear();
    generatedMapDeserializers.forEach(mapDeserializers::remove);
    generatedMapDeserializers.clear();
  }

  /**
   * register.
   *
   * @param mapper a {@link org.dominokit.jackson.processor.TypeRegistry.ClassMapper} object.
   */
  public static void register(ClassMapper mapper) {
    mapper.register(simpleTypes);
  }

  /**
   * isBasicType.
   *
   * @param type a {@link java.lang.String} object.
   * @return a boolean.
   */
  public static boolean isBasicType(String type) {
    return simpleTypes.containsKey(type);
  }

  /**
   * registerSerializer.
   *
   * @param type a {@link java.lang.String} object.
   * @param serializer a {@link com.squareup.javapoet.TypeName} object.
   */
  public static void registerSerializer(String type, TypeName serializer) {
    if (customMappers.containsKey(type)) {
      customMappers.get(type).serializer = serializer;
    } else {
      ClassMapper classMapper = new ClassMapper(type);
      classMapper.serializer = serializer;
      customMappers.put(type, classMapper);
    }
  }

  @Override
  public void registerSerializer(String type, Class<? extends JsonSerializer<?>> serializer) {
    registerSerializer(type, TypeName.get(serializer));
  }

  @Override
  public void registerDeserializer(String type, Class<? extends JsonDeserializer<?>> deserializer) {
    registerDeserializer(type, TypeName.get(deserializer));
  }

  /**
   * registerDeserializer.
   *
   * @param type a {@link java.lang.String} object.
   * @param deserializer a {@link com.squareup.javapoet.TypeName} object.
   */
  public static void registerDeserializer(String type, TypeName deserializer) {
    if (customMappers.containsKey(type)) {
      customMappers.get(type).deserializer = deserializer;
    } else {
      ClassMapper classMapper = new ClassMapper(type);
      classMapper.deserializer = deserializer;
      customMappers.put(type, classMapper);
    }
  }

  /**
   * getCustomSerializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getCustomSerializer(TypeMirror typeMirror) {
    return getCustomSerializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * getCustomSerializer.
   *
   * @param type a {@link java.lang.String} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getCustomSerializer(String type) {
    if (containsSerializer(type)) return customMappers.get(type).serializer;
    throw new TypeSerializerNotFoundException(type);
  }

  /**
   * getCustomDeserializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getCustomDeserializer(TypeMirror typeMirror) {
    return getCustomDeserializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * getCustomDeserializer.
   *
   * @param type a {@link java.lang.String} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getCustomDeserializer(String type) {
    if (containsDeserializer(type)) return customMappers.get(type).deserializer;
    throw new TypeDeserializerNotFoundException(type);
  }

  /**
   * get.
   *
   * @param typeName a {@link java.lang.String} object.
   * @return a {@link org.dominokit.jackson.processor.TypeRegistry.ClassMapper} object.
   */
  public static ClassMapper get(String typeName) {
    return simpleTypes.get(typeName);
  }

  /**
   * getSerializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getSerializer(TypeMirror typeMirror) {
    return getSerializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  private static TypeName getSerializer(String typeName) {
    if (simpleTypes.containsKey(typeName)) return get(typeName).serializer;
    throw new TypeSerializerNotFoundException(typeName);
  }

  /**
   * getKeySerializer.
   *
   * @param typeName a {@link java.lang.String} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getKeySerializer(String typeName) {
    if (keysMappers.containsKey(typeName)) return keysMappers.get(typeName).serializer;
    throw new TypeSerializerNotFoundException(typeName);
  }

  /**
   * getKeyDeserializer.
   *
   * @param typeName a {@link java.lang.String} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getKeyDeserializer(String typeName) {
    if (keysMappers.containsKey(typeName)) return keysMappers.get(typeName).deserializer;
    throw new TypeDeserializerNotFoundException(typeName);
  }

  public static boolean hasKeySerializer(String typeName) {
    return keysMappers.containsKey(typeName);
  }

  public static boolean hasKeyDeserializer(String typeName) {
    return keysMappers.containsKey(typeName);
  }

  /**
   * getDeserializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getDeserializer(TypeMirror typeMirror) {
    return getDeserializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  private static TypeName getDeserializer(String typeName) {
    if (simpleTypes.containsKey(typeName)) return simpleTypes.get(typeName).deserializer;
    throw new TypeDeserializerNotFoundException(typeName);
  }

  public static boolean hasCollectionDeserializer(TypeMirror typeMirror) {
    return collectionsDeserializers.containsKey(asNoneGeneric(typeMirror));
  }

  /**
   * getCollectionDeserializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getCollectionDeserializer(TypeMirror typeMirror) {
    return getCollectionDeserializer(asNoneGeneric(typeMirror));
  }

  /**
   * Registers a generated collection deserializer. {@link #resetTypeRegistry()} removes it; the JDK
   * entries stay.
   */
  public static void registerCollectionDeserializer(TypeMirror typeMirror, TypeName deserializer) {
    String key = asNoneGeneric(typeMirror);
    collectionsDeserializers.put(key, deserializer);
    generatedCollectionDeserializers.add(key);
  }

  private static String asNoneGeneric(TypeMirror type) {
    return typeUtils.asElement(type).toString().replace("<E>", "");
  }

  private static TypeName getCollectionDeserializer(String collectionType) {
    if (collectionsDeserializers.containsKey(collectionType))
      return collectionsDeserializers.get(collectionType);
    throw new TypeDeserializerNotFoundException(collectionType);
  }

  public static boolean hasMapDeserializer(TypeMirror typeMirror) {
    return mapDeserializers.containsKey(asNoneGeneric(typeMirror));
  }

  /**
   * getMapDeserializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a {@link com.squareup.javapoet.TypeName} object.
   */
  public static TypeName getMapDeserializer(TypeMirror typeMirror) {
    return getMapDeserializer(asNoneGeneric(typeMirror));
  }

  /**
   * Registers a generated map deserializer. {@link #resetTypeRegistry()} removes it; the JDK
   * entries stay.
   */
  public static void registerMapDeserializer(TypeMirror typeMirror, TypeName deserializer) {
    String key = asNoneGeneric(typeMirror);
    mapDeserializers.put(key, deserializer);
    generatedMapDeserializers.add(key);
  }

  private static TypeName getMapDeserializer(String mapType) {
    if (mapDeserializers.containsKey(mapType)) return mapDeserializers.get(mapType);
    throw new TypeDeserializerNotFoundException(mapType);
  }

  /**
   * containsDeserializer.
   *
   * @param typeName a {@link java.lang.String} object.
   * @return a boolean.
   */
  public static boolean containsDeserializer(String typeName) {
    return nonNull(customMappers.get(typeName))
        && nonNull(customMappers.get(typeName).deserializer);
  }

  /**
   * containsSerializer.
   *
   * @param typeName a {@link java.lang.String} object.
   * @return a boolean.
   */
  public static boolean containsSerializer(String typeName) {
    return nonNull(customMappers.get(typeName)) && nonNull(customMappers.get(typeName).serializer);
  }

  /**
   * containsSerializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean containsSerializer(TypeMirror typeMirror) {
    return containsSerializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * containsDeserializer.
   *
   * @param typeMirror a {@link javax.lang.model.type.TypeMirror} object.
   * @return a boolean.
   */
  public static boolean containsDeserializer(TypeMirror typeMirror) {
    return containsDeserializer(Type.stringifyTypeWithPackage(typeMirror));
  }

  public static class ClassMapperFactory {
    ClassMapper forType(Class<?> clazz) {
      return new ClassMapper(clazz);
    }
  }

  /** Hold information about a specific type serializer/deserializer */
  public static class ClassMapper {

    private final String clazz;

    private TypeName serializer;

    private TypeName deserializer;

    private ClassMapper(Class clazz) {
      this.clazz = clazz.getCanonicalName();
    }

    private ClassMapper(String type) {
      this.clazz = type;
    }

    private ClassMapper serializer(Class serializer) {
      this.serializer = TypeName.get(serializer);
      return this;
    }

    private ClassMapper deserializer(Class deserializer) {
      this.deserializer = TypeName.get(deserializer);
      return this;
    }

    private ClassMapper serializer(TypeName serializer) {
      this.serializer = serializer;
      return this;
    }

    private ClassMapper deserializer(TypeName deserializer) {
      this.deserializer = deserializer;
      return this;
    }

    private ClassMapper register(Map<String, ClassMapper> registry) {
      registry.put(this.clazz, this);
      return this;
    }
  }

  /**
   * @param typeMirror {@link TypeMirror}
   */
  public static void addInActiveGenSerializer(TypeMirror typeMirror) {
    inActiveGenSerializers.add(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * @param typeMirror {@link TypeMirror}
   */
  public static void addInActiveGenDeserializer(TypeMirror typeMirror) {
    inActiveGenDeserializers.add(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * @param typeMirror {@link TypeMirror}
   */
  public static void removeInActiveGenSerializer(TypeMirror typeMirror) {
    inActiveGenSerializers.remove(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * @param typeMirror {@link TypeMirror}
   */
  public static void removeInActiveGenDeserializer(TypeMirror typeMirror) {
    inActiveGenDeserializers.remove(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * @param typeMirror {@link TypeMirror}
   * @return boolean
   */
  public static boolean isInActiveGenSerializer(TypeMirror typeMirror) {
    return inActiveGenSerializers.contains(Type.stringifyTypeWithPackage(typeMirror));
  }

  /**
   * @param typeMirror {@link TypeMirror}
   * @return boolean
   */
  public static boolean isInActiveGenDeserializer(TypeMirror typeMirror) {
    return inActiveGenDeserializers.contains(Type.stringifyTypeWithPackage(typeMirror));
  }

  private static class TypeSerializerNotFoundException extends RuntimeException {
    TypeSerializerNotFoundException(String typeName) {
      super(typeName);
    }
  }

  private static class TypeDeserializerNotFoundException extends RuntimeException {
    TypeDeserializerNotFoundException(String typeName) {
      super(typeName);
    }
  }
}
