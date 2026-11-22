package org.dominokit.jackson.benchmarks.browser;

import java.util.ArrayList;
import java.util.List;
import org.dominokit.jackson.benchmarks.model.*;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_ContainerMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_LargeMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NestedMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_NumericMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TemporalMapperImpl;
import org.dominokit.jackson.benchmarks.model.BenchmarkMappers_TextEnumMapperImpl;
import com.google.gwt.core.client.EntryPoint;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.RootPanel;

/** Production compiled GWT benchmark. Input preparation happens outside timed sections. */
public class BrowserBenchmarkEntryPoint implements EntryPoint {
  private final List<String> rows = new ArrayList<>();
  private StringBuilder table;
  private int size, warmups, iterations;

  public void onModuleLoad() {
    size = parameter("size", 1000); warmups = parameter("warmups", 2); iterations = parameter("iterations", 5);
    table = new StringBuilder("<h2>Domino Jackson browser benchmark</h2><p>size="+size+", warmups="+warmups+", iterations="+iterations+"</p><table><tr><th>Scenario</th><th>Write ms/list</th><th>Read ms/list</th><th>JSON chars</th><th>Write objects/sec</th><th>Read objects/sec</th></tr>");
    run("numeric", BenchmarkDataFactory.numericBeans(size,1), BenchmarkMappers_NumericMapperImpl.INSTANCE);
    run("text-enum", BenchmarkDataFactory.textEnumBeans(size,2), BenchmarkMappers_TextEnumMapperImpl.INSTANCE);
    run("temporal", BenchmarkDataFactory.temporalBeans(size,3), BenchmarkMappers_TemporalMapperImpl.INSTANCE);
    run("containers", BenchmarkDataFactory.containerBeans(size,4), BenchmarkMappers_ContainerMapperImpl.INSTANCE);
    run("nested", BenchmarkDataFactory.nestedBeans(size,5), BenchmarkMappers_NestedMapperImpl.INSTANCE);
    run("mixed", BenchmarkDataFactory.mixedBeans(size,6), BenchmarkMappers_LargeMapperImpl.INSTANCE);
    table.append("</table><button onclick=\"downloadBenchmarkReport()\">Download JSON report</button>");
    RootPanel.get("report").getElement().setInnerHTML(table.toString());
    installReport("["+join(rows)+"]");
  }
  private int parameter(String name,int fallback){try{return Integer.parseInt(Window.Location.getParameter(name));}catch(Exception e){return fallback;}}
  private <T> void run(String name,List<T> data, org.dominokit.jackson.ObjectMapper<List<T>> mapper) {
    String json=mapper.write(data);
    for(int i=0;i<warmups;i++){mapper.write(data);mapper.read(json);}
    double write=0,read=0;
    for(int i=0;i<iterations;i++){double a=now();String output=mapper.write(data);double b=now();List<T> decoded=mapper.read(json);double c=now();write+=b-a;read+=c-b;if(decoded.size()!=data.size()||output.length()!=json.length())throw new IllegalStateException("Benchmark output changed unexpectedly");}
    write/=iterations;read/=iterations; double writeObjectsPerSecond=(size*1000.0)/write; double readObjectsPerSecond=(size*1000.0)/read;
    table.append("<tr><td>").append(name).append("</td><td>").append(write).append("</td><td>").append(read).append("</td><td>").append(json.length()).append("</td><td>").append(writeObjectsPerSecond).append("</td><td>").append(readObjectsPerSecond).append("</td></tr>");
    rows.add("{\"scenario\":\""+name+"\",\"size\":"+size+",\"warmups\":"+warmups+",\"iterations\":"+iterations+",\"writeMsPerList\":"+write+",\"readMsPerList\":"+read+",\"jsonChars\":"+json.length()+",\"writeObjectsPerSecond\":"+writeObjectsPerSecond+",\"readObjectsPerSecond\":"+readObjectsPerSecond+"}");
  }
  private static String join(List<String> values){StringBuilder b=new StringBuilder();for(int i=0;i<values.size();i++){if(i>0)b.append(',');b.append(values.get(i));}return b.toString();}
  private static native double now() /*-{ return $wnd.performance.now(); }-*/;
  private static native void installReport(String json) /*-{ $wnd.downloadBenchmarkReport=function(){ var blob=new Blob([json],{type:'application/json'});var a=$wnd.document.createElement('a');a.href=URL.createObjectURL(blob);a.download='domino-jackson-browser-benchmark.json';a.click();URL.revokeObjectURL(a.href);}; }-*/;
}
