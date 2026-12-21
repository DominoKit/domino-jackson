# TeaVM sample

This small browser sample installs the TeaVM Jackson context, serializes a generated mapper model, and reads the JSON back.

Use JDK 17 or newer for the TeaVM compiler.

Build the repository artifacts first from the repository root:

```sh
mvn -pl domino-jackson-teavm -am install -DskipTests
```

Then compile the sample to JavaScript (default) or WebAssembly GC. Each build writes a ready-to-serve `index.html` beside its compiled files:

```sh
cd examples/teavm-sample
mvn package
mvn package -Dteavm.targetType=WEBASSEMBLY_GC
```

The output is written to `target/JAVASCRIPT/` or `target/WEBASSEMBLY_GC/`. Serve the selected directory over HTTP, then open the local URL:

```sh
python3 -m http.server 8000 --directory target/JAVASCRIPT
# or, after the Wasm GC build:
python3 -m http.server 8000 --directory target/WEBASSEMBLY_GC
```

Open <http://localhost:8000> for JavaScript, or <http://localhost:8000/?target=wasm> for Wasm GC. The page displays the active TeaVM context, serialized JSON, and deserialized values. The example uses the repository's `HEAD-SNAPSHOT` version; change the parent version in the POM when using a published release.
