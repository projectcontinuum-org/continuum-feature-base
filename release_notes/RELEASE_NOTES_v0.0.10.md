# continuum-feature-base v0.0.10

Built against `continuumPlatformVersion=0.0.23`.

Moves the repository to Java 25, Gradle 9.9.4 and Kotlin 2.4.21 on platform 0.0.23, and rewrites how the Kotlin Script node runs scripts.

## Highlights

- CONTNM-203: **The Kotlin Script node now compiles the script once and reuses it for every row.** The previous engine compiled and kept a class for every row, which ran large tables (tens of thousands of rows) out of memory. A 20 000-row table now runs in the default 512 MB test heap, and each row sees only its own values.
- CONTNM-203: **`row` is typed as `ScriptRow`**, a read-only `Map<String, Any>`; `flow` is typed as `ScriptFlowVariables`. Scripts written against `row[...]` and `flow.get/set/all` keep working.
- CONTNM-203: **Compile errors are reported at the first row** as `Script execution error at row 0: ...`; a table with no rows compiles nothing. A script that ends without a value (for example with a declaration, or `flow.set(...)`) now writes an empty `script_result` cell (an empty string) instead of failing the run.
- CONTNM-203: **Breaking: scripts can no longer use `bindings` or other JSR-223 features directly.** The JSR-223 engine (`kotlin-scripting-jsr223`) is replaced by the Kotlin scripting host (`kotlin-scripting-jvm`, `kotlin-scripting-jvm-host`).
- CONTNM-216: **The worker now runs on protobuf-java 4.36.2** (was 3.25.8) through the platform 0.0.23 Gradle plugin; guava 33.x arrives transitively. No node code or build file changed.

## Build and runtime

- CONTNM-203: Gradle wrapper 9.9.4, Java toolchain 25, Kotlin 2.4.21 (Kotlin scripting dependencies at 2.4.21).
- CONTNM-203: The worker image is built from `eclipse-temurin:25-jre`.
- CONTNM-203: The CI workflow sets up JDK 25.
- **Build cleanup:** all 13 Kotlin compiler warnings were eliminated. Redundant safe-calls and non-null assertions were removed where the compiler had already smart-cast the receiver. The two unchecked casts in the Column Splitter and Column Join nodes — which read the `outputs` and `inputs` properties from untyped node data — were refactored to a validated safe-cast that throws a structured `NodeRuntimeException` naming the mismatch instead of letting a bad value surface as a raw `ClassCastException`.
- **Column Splitter error behaviour change:** when the `outputs` property is not a `List<Map<String, String>>` (wrong type or wrong element type), the node now throws a non-retriable `NodeRuntimeException` with a descriptive message. Previously it threw an unstructured `ClassCastException`. Likewise, a null properties map now throws a structured `NodeRuntimeException` instead of a `NullPointerException`.
- **Test-JVM flags:** the root build now passes `--enable-native-access=ALL-UNNAMED`, `-XX:+EnableDynamicAgentLoading` and `-Xshare:off` to every module's test JVM, silencing the JDK 25 CDS and Mockito/ByteBuddy notices that came from third-party libraries. The kotlin-compiler-embeddable `Unsafe::invokeCleaner` notice (from the Kotlin Script node tests) remains — it is third-party and cannot be fixed here.

## Upgrade notes

- Build and run with JDK 25; Gradle 9.9.4 finds an installed JDK 25 toolchain locally.
- Review Kotlin Script nodes that use `bindings` or JSR-223 features; use `row` and `flow` instead.
- protobuf-java: the repository has no own pin; the platform plugin supplies 4.36.2. Do not add a `protobuf-java.version` override, and rebuild the worker image with platform 0.0.23.
