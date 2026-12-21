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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.tools.JavaCompiler;
import javax.tools.JavaCompiler.CompilationTask;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import org.dominokit.jackson.ObjectMapper;
import org.dominokit.jackson.annotation.JSONMapper;
import org.junit.Test;

public class PolymorphicTest {
  @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
  @JsonSubTypes(@JsonSubTypes.Type(value = VisibleTypeChild.class, name = "child"))
  interface VisibleTypeBase {}

  public static class VisibleTypeChild implements VisibleTypeBase {
    public String kind;
  }

  @JSONMapper
  interface VisibleTypeMapper extends ObjectMapper<VisibleTypeBase> {}

  @JsonTypeInfo(
      use = JsonTypeInfo.Id.NAME,
      include = JsonTypeInfo.As.PROPERTY,
      property = "kind",
      visible = true)
  @JsonSubTypes(@JsonSubTypes.Type(value = ExplicitlyVisibleTypeChild.class, name = "child"))
  interface ExplicitlyVisibleTypeBase {}

  public static class ExplicitlyVisibleTypeChild implements ExplicitlyVisibleTypeBase {
    public String kind;
  }

  @JSONMapper
  interface ExplicitlyVisibleTypeMapper extends ObjectMapper<ExplicitlyVisibleTypeBase> {}

  @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
  @JsonSubTypes({
    @JsonSubTypes.Type(value = DefaultNamedTypeChild.class),
    @JsonSubTypes.Type(value = JsonNamedTypeChild.class)
  })
  interface DefaultSubtypeNameBase {}

  public static class DefaultNamedTypeChild implements DefaultSubtypeNameBase {
    public String value;
  }

  @JsonTypeName("json-name")
  public static class JsonNamedTypeChild implements DefaultSubtypeNameBase {
    public String value;
  }

  @JSONMapper
  interface DefaultSubtypeNameMapper extends ObjectMapper<DefaultSubtypeNameBase> {}

  @JsonTypeInfo(
      use = JsonTypeInfo.Id.NAME,
      include = JsonTypeInfo.As.PROPERTY,
      property = "kind",
      defaultImpl = DefaultImplementationChild.class)
  interface DefaultImplementationBase {}

  public static class DefaultImplementationChild implements DefaultImplementationBase {
    public String value;
  }

  @JSONMapper
  interface DefaultImplementationMapper extends ObjectMapper<DefaultImplementationBase> {}

  @JsonTypeInfo(
      use = JsonTypeInfo.Id.NAME,
      include = JsonTypeInfo.As.PROPERTY,
      property = "kind",
      defaultImpl = Void.class)
  interface NullDefaultImplementationBase {}

  @JSONMapper
  interface NullDefaultImplementationMapper extends ObjectMapper<NullDefaultImplementationBase> {}

  @JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY)
  @JsonSubTypes(@JsonSubTypes.Type(value = ClassIdChild.class))
  interface ClassIdBase {}

  public static class ClassIdChild implements ClassIdBase {
    public String value;
  }

  @JSONMapper
  interface ClassIdMapper extends ObjectMapper<ClassIdBase> {}

  @JsonTypeInfo(use = JsonTypeInfo.Id.MINIMAL_CLASS, include = JsonTypeInfo.As.PROPERTY)
  @JsonSubTypes({
    @JsonSubTypes.Type(value = MinimalClassIdChild.class),
    @JsonSubTypes.Type(value = org.dominokit.external.ExternalMinimalClassIdChild.class)
  })
  public interface MinimalClassIdBase {}

  public static class MinimalClassIdChild implements MinimalClassIdBase {
    public String value;
  }

  @JSONMapper
  interface MinimalClassIdMapper extends ObjectMapper<MinimalClassIdBase> {}

  @JsonTypeInfo(
      use = JsonTypeInfo.Id.NAME,
      include = JsonTypeInfo.As.EXISTING_PROPERTY,
      property = "kind")
  @JsonSubTypes(@JsonSubTypes.Type(value = ExistingPropertyChild.class, name = "child"))
  interface ExistingPropertyBase {}

  public static class ExistingPropertyChild implements ExistingPropertyBase {
    public String kind;
    public String value;
  }

  @JSONMapper
  interface ExistingPropertyMapper extends ObjectMapper<ExistingPropertyBase> {}

  @JsonTypeInfo(
      use = JsonTypeInfo.Id.NAME,
      include = JsonTypeInfo.As.EXISTING_PROPERTY,
      property = "kind",
      visible = true)
  @JsonSubTypes(@JsonSubTypes.Type(value = VisibleExistingPropertyChild.class, name = "child"))
  interface VisibleExistingPropertyBase {}

  public static class VisibleExistingPropertyChild implements VisibleExistingPropertyBase {
    public String kind;
    public String value;
  }

  @JSONMapper
  interface VisibleExistingPropertyMapper extends ObjectMapper<VisibleExistingPropertyBase> {}

  public interface ExternalPropertyAnimal {}

  public static class ExternalPropertyDog implements ExternalPropertyAnimal {
    public String name;
    public boolean barks;
  }

  public static class ExternalPropertyZoo {
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.EXTERNAL_PROPERTY,
        property = "animalType",
        defaultImpl = ExternalPropertyDog.class)
    @JsonSubTypes(@JsonSubTypes.Type(value = ExternalPropertyDog.class, name = "dog"))
    public ExternalPropertyAnimal animal;

    public String location;
  }

  @JSONMapper
  interface ExternalPropertyZooMapper extends ObjectMapper<ExternalPropertyZoo> {}

  public static class VisibleExternalPropertyDog implements ExternalPropertyAnimal {
    public String animalType;
    public String name;
  }

  public static class VisibleExternalPropertyZoo {
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.EXTERNAL_PROPERTY,
        property = "animalType",
        visible = true)
    @JsonSubTypes(@JsonSubTypes.Type(value = VisibleExternalPropertyDog.class, name = "dog"))
    public ExternalPropertyAnimal animal;
  }

  @JSONMapper
  interface VisibleExternalPropertyZooMapper extends ObjectMapper<VisibleExternalPropertyZoo> {}

  private final VisibleTypeMapper VISIBLE_TYPE_MAPPER = new PolymorphicTest_VisibleTypeMapperImpl();
  private final ExplicitlyVisibleTypeMapper EXPLICITLY_VISIBLE_TYPE_MAPPER =
      new PolymorphicTest_ExplicitlyVisibleTypeMapperImpl();
  private final DefaultSubtypeNameMapper DEFAULT_SUBTYPE_NAME_MAPPER =
      new PolymorphicTest_DefaultSubtypeNameMapperImpl();
  private final DefaultImplementationMapper DEFAULT_IMPLEMENTATION_MAPPER =
      new PolymorphicTest_DefaultImplementationMapperImpl();
  private final NullDefaultImplementationMapper NULL_DEFAULT_IMPLEMENTATION_MAPPER =
      new PolymorphicTest_NullDefaultImplementationMapperImpl();
  private final ClassIdMapper CLASS_ID_MAPPER = new PolymorphicTest_ClassIdMapperImpl();
  private final MinimalClassIdMapper MINIMAL_CLASS_ID_MAPPER =
      new PolymorphicTest_MinimalClassIdMapperImpl();
  private final ExistingPropertyMapper EXISTING_PROPERTY_MAPPER =
      new PolymorphicTest_ExistingPropertyMapperImpl();
  private final VisibleExistingPropertyMapper VISIBLE_EXISTING_PROPERTY_MAPPER =
      new PolymorphicTest_VisibleExistingPropertyMapperImpl();
  private final ExternalPropertyZooMapper EXTERNAL_PROPERTY_ZOO_MAPPER =
      new PolymorphicTest_ExternalPropertyZooMapperImpl();
  private final VisibleExternalPropertyZooMapper VISIBLE_EXTERNAL_PROPERTY_ZOO_MAPPER =
      new PolymorphicTest_VisibleExternalPropertyZooMapperImpl();

  @JSONMapper
  interface PolymorphicBaseMapper extends ObjectMapper<PolymorphicBaseInterface> {}

  private PolymorphicBaseMapper BASEMAPPERINSTANCE =
      new PolymorphicTest_PolymorphicBaseMapperImpl();

  @JSONMapper
  interface ListPolymorphicParamMapper extends ObjectMapper<List<PolymorphicBaseInterface>> {}

  private ListPolymorphicParamMapper LISTMAPPER =
      new PolymorphicTest_ListPolymorphicParamMapperImpl();

  @JSONMapper
  interface PolymorphicGenericClassParamMapper
      extends ObjectMapper<PolymorphicGenericClass<PolymorphicBaseInterface>> {}

  private PolymorphicGenericClassParamMapper POLYMORPHICMAPPER =
      new PolymorphicTest_PolymorphicGenericClassParamMapperImpl();

  @Test
  public void typeIdIsNotVisibleToBeanByDefault() {
    VisibleTypeBase result = VISIBLE_TYPE_MAPPER.read("{\"kind\":\"child\"}");

    assertEquals(VisibleTypeChild.class, result.getClass());
    assertNull(((VisibleTypeChild) result).kind);
  }

  @Test
  public void typeIdIsVisibleToBeanWhenConfigured() {
    ExplicitlyVisibleTypeBase result = EXPLICITLY_VISIBLE_TYPE_MAPPER.read("{\"kind\":\"child\"}");

    assertEquals(ExplicitlyVisibleTypeChild.class, result.getClass());
    assertEquals("child", ((ExplicitlyVisibleTypeChild) result).kind);
  }

  @Test
  public void subtypeNamesDefaultToClassNameOrJsonTypeName() {
    DefaultSubtypeNameBase classNameResult =
        DEFAULT_SUBTYPE_NAME_MAPPER.read("{\"kind\":\"DefaultNamedTypeChild\"}");
    DefaultSubtypeNameBase jsonTypeNameResult =
        DEFAULT_SUBTYPE_NAME_MAPPER.read("{\"kind\":\"json-name\"}");

    assertEquals(DefaultNamedTypeChild.class, classNameResult.getClass());
    assertEquals(JsonNamedTypeChild.class, jsonTypeNameResult.getClass());
  }

  @Test
  public void defaultImplementationHandlesMissingAndUnknownTypeIds() {
    DefaultImplementationBase missingType =
        DEFAULT_IMPLEMENTATION_MAPPER.read("{\"value\":\"missing\"}");
    DefaultImplementationBase unknownType =
        DEFAULT_IMPLEMENTATION_MAPPER.read("{\"kind\":\"unknown\",\"value\":\"unknown\"}");

    assertEquals(DefaultImplementationChild.class, missingType.getClass());
    assertEquals("missing", ((DefaultImplementationChild) missingType).value);
    assertEquals(DefaultImplementationChild.class, unknownType.getClass());
    assertEquals("unknown", ((DefaultImplementationChild) unknownType).value);
  }

  @Test
  public void voidDefaultImplementationMapsMissingAndUnknownTypeIdsToNull() {
    assertNull(NULL_DEFAULT_IMPLEMENTATION_MAPPER.read("{\"value\":\"missing\"}"));
    assertNull(
        NULL_DEFAULT_IMPLEMENTATION_MAPPER.read("{\"kind\":\"unknown\",\"value\":\"unknown\"}"));
  }

  @Test
  public void classTypeIdsUseFullyQualifiedBinaryClassNames() {
    ClassIdChild child = new ClassIdChild();
    child.value = "class";

    String json = CLASS_ID_MAPPER.write(child);

    assertEquals(
        "{\"@class\":\"org.dominokit.jackson.processor.PolymorphicTest$ClassIdChild\",\"value\":\"class\"}",
        json);
    ClassIdBase result = CLASS_ID_MAPPER.read(json);
    assertEquals(ClassIdChild.class, result.getClass());
    assertEquals("class", ((ClassIdChild) result).value);
  }

  @Test
  public void minimalClassTypeIdsUseNamesRelativeToTheBasePackage() {
    MinimalClassIdChild child = new MinimalClassIdChild();
    child.value = "minimal";

    String json = MINIMAL_CLASS_ID_MAPPER.write(child);

    assertEquals("{\"@c\":\".PolymorphicTest$MinimalClassIdChild\",\"value\":\"minimal\"}", json);
    MinimalClassIdBase result = MINIMAL_CLASS_ID_MAPPER.read(json);
    assertEquals(MinimalClassIdChild.class, result.getClass());
    assertEquals("minimal", ((MinimalClassIdChild) result).value);
  }

  @Test
  public void minimalClassTypeIdsUseFullNamesForUnrelatedPackages() {
    org.dominokit.external.ExternalMinimalClassIdChild child =
        new org.dominokit.external.ExternalMinimalClassIdChild();
    child.value = "external";

    String json = MINIMAL_CLASS_ID_MAPPER.write(child);

    assertEquals(
        "{\"@c\":\"org.dominokit.external.ExternalMinimalClassIdChild\",\"value\":\"external\"}",
        json);
    MinimalClassIdBase result = MINIMAL_CLASS_ID_MAPPER.read(json);
    assertEquals(child.getClass(), result.getClass());
    assertEquals("external", ((org.dominokit.external.ExternalMinimalClassIdChild) result).value);
  }

  @Test
  public void existingPropertyIsSerializedOnceAndHiddenByDefaultWhenDeserializing() {
    ExistingPropertyChild child = new ExistingPropertyChild();
    child.kind = "child";
    child.value = "existing";

    String json = EXISTING_PROPERTY_MAPPER.write(child);

    assertEquals("{\"kind\":\"child\",\"value\":\"existing\"}", json);
    ExistingPropertyChild result = (ExistingPropertyChild) EXISTING_PROPERTY_MAPPER.read(json);
    assertNull(result.kind);
    assertEquals("existing", result.value);
  }

  @Test
  public void existingPropertyIsPassedToBeanWhenVisible() {
    VisibleExistingPropertyChild child = new VisibleExistingPropertyChild();
    child.kind = "child";
    child.value = "visible";

    String json = VISIBLE_EXISTING_PROPERTY_MAPPER.write(child);

    assertEquals("{\"kind\":\"child\",\"value\":\"visible\"}", json);
    VisibleExistingPropertyChild result =
        (VisibleExistingPropertyChild) VISIBLE_EXISTING_PROPERTY_MAPPER.read(json);
    assertEquals("child", result.kind);
    assertEquals("visible", result.value);
  }

  @Test
  public void externalPropertyWritesTypeIdBesideBeanAndDeserializesEitherFieldOrder() {
    ExternalPropertyZoo zoo = new ExternalPropertyZoo();
    zoo.location = "Amman";
    ExternalPropertyDog dog = new ExternalPropertyDog();
    dog.name = "Milo";
    dog.barks = true;
    zoo.animal = dog;

    String json = EXTERNAL_PROPERTY_ZOO_MAPPER.write(zoo);

    assertEquals(
        "{\"animal\":{\"name\":\"Milo\",\"barks\":true},\"animalType\":\"dog\",\"location\":\"Amman\"}",
        json);
    ExternalPropertyZoo objectFirst =
        EXTERNAL_PROPERTY_ZOO_MAPPER.read(
            "{\"animal\":{\"name\":\"Milo\",\"barks\":true},\"animalType\":\"dog\",\"location\":\"Amman\"}");
    ExternalPropertyZoo typeFirst =
        EXTERNAL_PROPERTY_ZOO_MAPPER.read(
            "{\"animalType\":\"dog\",\"animal\":{\"name\":\"Milo\",\"barks\":true},\"location\":\"Amman\"}");

    assertEquals(ExternalPropertyDog.class, objectFirst.animal.getClass());
    assertEquals("Milo", ((ExternalPropertyDog) objectFirst.animal).name);
    assertEquals(ExternalPropertyDog.class, typeFirst.animal.getClass());
    assertEquals("Milo", ((ExternalPropertyDog) typeFirst.animal).name);
  }

  @Test
  public void externalPropertyDefaultImplementationHandlesMissingAndUnknownIds() {
    ExternalPropertyZoo missingId =
        EXTERNAL_PROPERTY_ZOO_MAPPER.read("{\"animal\":{\"name\":\"Milo\"}}");
    ExternalPropertyZoo unknownId =
        EXTERNAL_PROPERTY_ZOO_MAPPER.read(
            "{\"animalType\":\"new-dog\",\"animal\":{\"name\":\"Milo\"}}");

    assertEquals(ExternalPropertyDog.class, missingId.animal.getClass());
    assertEquals("Milo", ((ExternalPropertyDog) missingId.animal).name);
    assertEquals(ExternalPropertyDog.class, unknownId.animal.getClass());
    assertEquals("Milo", ((ExternalPropertyDog) unknownId.animal).name);
  }

  @Test
  public void externalPropertyVisibleTypeIdIsPassedToSubtype() {
    VisibleExternalPropertyZoo zoo =
        VISIBLE_EXTERNAL_PROPERTY_ZOO_MAPPER.read(
            "{\"animal\":{\"name\":\"Milo\"},\"animalType\":\"dog\"}");

    assertEquals(VisibleExternalPropertyDog.class, zoo.animal.getClass());
    assertEquals("dog", ((VisibleExternalPropertyDog) zoo.animal).animalType);
  }

  @Test
  public void testSubtypes() {
    PolymorphicChildClass pcc = new PolymorphicChildClass();
    pcc.i = 102;
    pcc.str = "test string";
    String json = BASEMAPPERINSTANCE.write(pcc);
    PolymorphicBaseInterface pcc_processed = BASEMAPPERINSTANCE.read(json);
    assertEquals(pcc_processed.getClass(), PolymorphicChildClass.class);
    assertEquals(pcc.str, ((PolymorphicChildClass) pcc_processed).str);

    PolymorphicChildClass2 pcc2 = new PolymorphicChildClass2();
    pcc2.i = 222;
    pcc2.ii = 2233;
    json = BASEMAPPERINSTANCE.write(pcc2);
    pcc_processed = BASEMAPPERINSTANCE.read(json);
    assertEquals(pcc_processed.getClass(), PolymorphicChildClass2.class);
    assertEquals(pcc2.ii, ((PolymorphicChildClass2) pcc_processed).ii);
  }

  @Test
  public void testSubtypesWithList() {
    List<PolymorphicBaseInterface> list = new ArrayList<>();

    PolymorphicChildClass pcc = new PolymorphicChildClass();
    pcc.i = 102;
    pcc.str = "test string";

    list.add(pcc);

    PolymorphicChildClass2 pcc2 = new PolymorphicChildClass2();
    pcc2.i = 222;
    pcc2.ii = 2233;

    list.add(pcc2);

    String json = LISTMAPPER.write(list);
    List<PolymorphicBaseInterface> list_processed = LISTMAPPER.read(json);
    assertEquals(list_processed.get(0).getClass(), PolymorphicChildClass.class);
    assertEquals(pcc.str, ((PolymorphicChildClass) list_processed.get(0)).str);

    assertEquals(list_processed.get(1).getClass(), PolymorphicChildClass2.class);
    assertEquals(pcc2.ii, ((PolymorphicChildClass2) list_processed.get(1)).ii);
  }

  @Test
  public void testSubtypeWithWildcards() {
    PolymorphicGenericClass<PolymorphicBaseInterface> pgc = new PolymorphicGenericClass<>();
    pgc.data = new PolymorphicChildClass();
    ((PolymorphicChildClass) pgc.data).str = "hello";

    PolymorphicBaseInterface dataListItem1 = new PolymorphicChildClass();
    ((PolymorphicChildClass) dataListItem1).str = "hello class";
    ((PolymorphicChildClass) dataListItem1).i = 101;

    PolymorphicBaseInterface dataListItem2 = new PolymorphicChildClass2();
    ((PolymorphicChildClass2) dataListItem2).ii = 1022;
    ((PolymorphicChildClass2) dataListItem2).i = 101;

    pgc.dataList = Arrays.asList(dataListItem1, dataListItem2);

    SecondPolymorphicBaseClass dataListSecondItem = new SecondPolymorphicChildClass();
    ((SecondPolymorphicChildClass) dataListSecondItem).str = "hello second class";
    pgc.dataListSecond = Arrays.asList(dataListSecondItem);

    Map<Integer, PolymorphicBaseInterface> map = new HashMap<Integer, PolymorphicBaseInterface>();
    PolymorphicBaseInterface dataMapItem1 = new PolymorphicChildClass();
    ((PolymorphicChildClass) dataMapItem1).str = "hello object";
    ((PolymorphicChildClass) dataMapItem1).i = 1010;

    PolymorphicBaseInterface dataMapItem2 = new PolymorphicChildClass2();
    ((PolymorphicChildClass2) dataMapItem2).ii = 10223;
    ((PolymorphicChildClass2) dataMapItem2).i = 1012;
    map.put(101, dataMapItem1);
    map.put(102, dataMapItem2);
    pgc.dataMap = map;

    String jsonStr = POLYMORPHICMAPPER.write(pgc);
    System.out.println(jsonStr);

    PolymorphicGenericClass<PolymorphicBaseInterface> pgc_processed =
        POLYMORPHICMAPPER.read(jsonStr);
    assertEquals(PolymorphicChildClass.class, pgc_processed.data.getClass());
    assertEquals(
        ((PolymorphicChildClass) pgc.data).str, ((PolymorphicChildClass) pgc_processed.data).str);

    assertEquals(2, pgc_processed.dataList.size());
    assertEquals(PolymorphicChildClass.class, pgc_processed.dataList.get(0).getClass());
    assertEquals(
        ((PolymorphicChildClass) pgc.dataList.get(0)).str,
        ((PolymorphicChildClass) pgc_processed.dataList.get(0)).str);
    assertEquals(
        ((PolymorphicChildClass) pgc.dataList.get(0)).i,
        ((PolymorphicChildClass) pgc_processed.dataList.get(0)).i);
    assertEquals(
        ((PolymorphicChildClass2) pgc.dataList.get(1)).ii,
        ((PolymorphicChildClass2) pgc_processed.dataList.get(1)).ii);
    assertEquals(
        ((PolymorphicChildClass2) pgc.dataList.get(1)).i,
        ((PolymorphicChildClass2) pgc_processed.dataList.get(1)).i);

    assertEquals(1, pgc_processed.dataListSecond.size());
    assertEquals(SecondPolymorphicChildClass.class, pgc_processed.dataListSecond.get(0).getClass());
    assertEquals(
        ((SecondPolymorphicChildClass) pgc.dataListSecond.get(0)).str,
        ((SecondPolymorphicChildClass) pgc_processed.dataListSecond.get(0)).str);

    assertEquals(pgc.dataMap.size(), pgc_processed.dataMap.size());
    assertEquals(pgc.dataMap.get(101).getClass(), pgc_processed.dataMap.get(101).getClass());
    assertEquals(
        ((PolymorphicChildClass) pgc.dataMap.get(101)).str,
        ((PolymorphicChildClass) pgc_processed.dataMap.get(101)).str);
    assertEquals(pgc.dataMap.get(102).getClass(), pgc_processed.dataMap.get(102).getClass());
    assertEquals(
        ((PolymorphicChildClass2) pgc.dataMap.get(102)).ii,
        ((PolymorphicChildClass2) pgc_processed.dataMap.get(102)).ii);
  }

  //  Use code bellow only when debugging the annotation processor
  //	@Test
  public void run() throws Exception {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null);
    Path tempFolder = Files.createTempDirectory("gwt-jackson-apt-tmp", new FileAttribute[0]);
    fileManager.setLocation(StandardLocation.CLASS_OUTPUT, Arrays.asList(tempFolder.toFile()));
    fileManager.setLocation(StandardLocation.SOURCE_OUTPUT, Arrays.asList(tempFolder.toFile()));
    CompilationTask task =
        compiler.getTask(
            new PrintWriter(System.out),
            fileManager,
            null,
            null,
            null,
            fileManager.getJavaFileObjects(
                new File("src/test/java/org/dominokit/jacksonapt/processor/PolymorphicTest.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/PolymorphicBaseInterface.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/PolymorphicBaseClass.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/PolymorphicChildClass.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/PolymorphicChildClass2.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/SecondPolymorphicBaseClass.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/SecondPolymorphicChildClass.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/SimpleGenericBeanObject.java"),
                new File(
                    "src/test/java/org/dominokit/jacksonapt/processor/PolymorphicGenericClass.java")));

    task.setProcessors(Arrays.asList(new ObjectMapperProcessor()));
    task.call();
  }
}
