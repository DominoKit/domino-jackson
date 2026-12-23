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

/** A sampled worker stack ordered from the sampled leaf to its callers. */
public final class ProfileSample {
  final String threadName;
  final List<Frame> frames;

  public ProfileSample(String threadName, List<Frame> frames) {
    this.threadName = threadName;
    this.frames = List.copyOf(frames);
  }

  /** A sampled allocation with its JFR weight, in bytes. */
  public static final class AllocationSample {
    final ProfileSample sample;
    final String allocatedType;
    final long weight;

    public AllocationSample(
        String threadName, List<Frame> frames, String allocatedType, long weight) {
      this.sample = new ProfileSample(threadName, frames);
      this.allocatedType = allocatedType;
      this.weight = weight;
    }
  }

  /** The class, method, and sampled source line for one frame. */
  public static final class Frame {
    final String className;
    final String methodName;
    final String methodDescriptor;
    final Integer sourceLine;

    public Frame(String className, String methodName, int sourceLine) {
      this(className, methodName, "", sourceLine);
    }

    Frame(String className, String methodName, String methodDescriptor, int sourceLine) {
      this.className = className;
      this.methodName = methodName;
      this.methodDescriptor = methodDescriptor;
      this.sourceLine = sourceLine > 0 ? sourceLine : null;
    }

    boolean isLibrary() {
      return className.startsWith("org.dominokit.jackson.")
          && !className.startsWith("org.dominokit.jackson.benchmarks.");
    }

    String sourcePath() {
      int nestedClass = className.indexOf('$');
      String topLevelClass = nestedClass < 0 ? className : className.substring(0, nestedClass);
      return "domino-jackson/src/main/java/" + topLevelClass.replace('.', '/') + ".java";
    }

    String methodId() {
      return className + "#" + methodName + methodDescriptor;
    }

    String displayName() {
      return className + "." + methodName + (sourceLine == null ? "" : ":" + sourceLine);
    }
  }
}
