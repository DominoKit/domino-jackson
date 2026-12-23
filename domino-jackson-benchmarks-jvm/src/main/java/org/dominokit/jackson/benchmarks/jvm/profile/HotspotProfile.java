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

package org.dominokit.jackson.benchmarks.jvm.profile;

import java.util.List;
import org.dominokit.jackson.benchmarks.jvm.profile.ProfileSample.Frame;

/** A summary of measured CPU and allocation samples for one JVM workload. */
public final class HotspotProfile {
  private final String operation;
  private final String scenario;
  private final int size;
  private final int sampleCount;
  private final int librarySampleCount;
  private final int allocationSampleCount;
  private final List<Method> methods;
  private final List<Allocation> allocations;

  HotspotProfile(
      String operation,
      String scenario,
      int size,
      int sampleCount,
      int librarySampleCount,
      int allocationSampleCount,
      List<Method> methods,
      List<Allocation> allocations) {
    this.operation = operation;
    this.scenario = scenario;
    this.size = size;
    this.sampleCount = sampleCount;
    this.librarySampleCount = librarySampleCount;
    this.allocationSampleCount = allocationSampleCount;
    this.methods = List.copyOf(methods);
    this.allocations = List.copyOf(allocations);
  }

  public String getRuntime() {
    return "JVM";
  }

  public String getOperation() {
    return operation;
  }

  public String getScenario() {
    return scenario;
  }

  public int getSize() {
    return size;
  }

  public int getSampleCount() {
    return sampleCount;
  }

  public int getLibrarySampleCount() {
    return librarySampleCount;
  }

  /** Number of weighted worker allocation events. Zero means no sampled allocation evidence. */
  public int getAllocationSampleCount() {
    return allocationSampleCount;
  }

  public boolean isAllocationAvailable() {
    return allocationSampleCount > 0;
  }

  public List<Method> getMethods() {
    return methods;
  }

  public List<Allocation> getAllocations() {
    return allocations;
  }

  /** One JVM method, with an example sampled location and leaf-first stack. */
  public static final class Method {
    private final Frame frame;
    private final int selfSamples;
    private final int inclusiveSamples;
    private final List<String> exampleStack;

    Method(Frame frame, int selfSamples, int inclusiveSamples, List<String> exampleStack) {
      this.frame = frame;
      this.selfSamples = selfSamples;
      this.inclusiveSamples = inclusiveSamples;
      this.exampleStack = List.copyOf(exampleStack);
    }

    public String getClassName() {
      return frame.className;
    }

    public String getMethodName() {
      return frame.methodName;
    }

    public String getMethodDescriptor() {
      return frame.methodDescriptor;
    }

    public String getSourcePath() {
      return frame.sourcePath();
    }

    public Integer getSourceLine() {
      return frame.sourceLine;
    }

    public int getSelfSamples() {
      return selfSamples;
    }

    public int getInclusiveSamples() {
      return inclusiveSamples;
    }

    public List<String> getExampleStack() {
      return exampleStack;
    }
  }

  /** Weighted allocation evidence assigned to the closest library frame on the stack. */
  public static final class Allocation {
    private final String allocatedType;
    private final Frame site;
    private final long estimatedBytes;
    private final int sampleCount;

    Allocation(String allocatedType, Frame site, long estimatedBytes, int sampleCount) {
      this.allocatedType = allocatedType;
      this.site = site;
      this.estimatedBytes = estimatedBytes;
      this.sampleCount = sampleCount;
    }

    public String getAllocatedType() {
      return allocatedType;
    }

    public String getClassName() {
      return site.className;
    }

    public String getMethodName() {
      return site.methodName;
    }

    public String getMethodDescriptor() {
      return site.methodDescriptor;
    }

    public String getSourcePath() {
      return site.sourcePath();
    }

    public Integer getSourceLine() {
      return site.sourceLine;
    }

    public long getEstimatedBytes() {
      return estimatedBytes;
    }

    public int getSampleCount() {
      return sampleCount;
    }
  }
}
