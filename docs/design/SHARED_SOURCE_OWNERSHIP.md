# Shared source ownership

**Status: normative.** The extractions left three surfaces represented in more than one repository.
This table records the one owner, consumer mechanism, and update procedure for each.

| Surface | Owner | Consumer mechanism | Update procedure |
| --- | --- | --- | --- |
| Slot preview runtime | `compose-preview-daemon` | This build consumes `ee.schimke.composeai:slot-preview-runtime` at `composeai-preview-daemon`; its Gradle metadata supplies both JVM and Wasm variants. | Change and test it in daemon, release daemon, then bump this build's daemon pin. Verify `:native-catalog-m3:compileKotlinWasmJs`, `:wasm-ui:wasmJsTest`, and the daemon runtime's JVM tests. Do not restore `:slot-preview-runtime` here. |
| Usage-source PSI parser | This repository (`:usage-source-psi`) | Owned directly here (no upstream copy remains in `compose-ai-tools`). Compiled into the isolated `lib-usage-psi` sidecar and loaded beside `lib-bta`; never on `:server`'s runtime classpath. | Edit directly under `usage-source-psi/`, then run `:usage-source-psi:check` and the server parser/cleaner tests. |
| Compose/Wasm preview viewer | This repository's `:wasm-ui` | Owned directly here (`compose-ai-tools:cli/serve-wasm` was removed once `serve` became a forwarding launcher). | Edit directly under `wasm-ui/`, then run `:wasm-ui:wasmJsTest` and `:wasm-ui:wasmFrontendDist`. |

## Parser isolation proof

`usage-source-psi` keeps `kotlin-compiler-embeddable` as `compileOnly`. `:server` resolves the parser
only through `composePreviewUsagePsi`, and passes those jars to tests and the distribution as the
`lib-usage-psi` sidecar. `checkServeModuleBoundary` and `checkServerJvmFloor` continue to inspect the
server runtime; parser tests must also assert that the reflective parser actually loaded so a
missing sidecar cannot turn into a silent text-parser fallback.
