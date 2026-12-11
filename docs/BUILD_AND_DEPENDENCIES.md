# Build, Dependencies, and Data Generation

This document describes the build configuration currently recorded in the source tree. Keep dependency versions aligned with `gradle.properties` when changing the build.

## 1. Pinned toolchain

- Minecraft: `1.20.1`
- Forge: `47.4.20`
- Java: `17`
- Gradle Wrapper: `8.8`
- Architectury Loom: `1.7.435`
- Source mappings: Yarn `1.20.1+build.10`

Keep `loom.platform=forge` in `gradle.properties`. Yarn supplies named Minecraft source symbols during compilation/remapping; it is not a Fabric runtime dependency.

## 2. Build and data generation

From Windows Command Prompt in the project root, run:

```bat
gradlew.bat runData --console=plain --warning-mode all --stacktrace
gradlew.bat build --console=plain --warning-mode all --stacktrace
```

The source archive includes a `src/main/generated` tree. The `jar` task depends on `verifyGeneratedResources`, which runs `runData` and checks that required blockstates, recipes, and world-generation features are present. After changing generators or registrations, run DataGen explicitly, inspect the generated-resource diff, and verify that generated output has not overwritten hand-maintained resources unintentionally.

For full console diagnostics, use the included PowerShell helper:

```powershell
powershell -ExecutionPolicy Bypass -File .\build-full-log.ps1
```

The helper combines Gradle standard output and standard error and returns the Gradle process exit code.

## 3. Runtime and optional dependencies

### Required runtime

- Minecraft `1.20.1`
- Forge `47.4.20`
- Java `17`

### Optional REI integration

- `me.shedaniel:RoughlyEnoughItems-forge:${rei_version}` is a compile-only, client-side dependency. `rei_version` is pinned in `gradle.properties` to `12.1.785`. REI is not bundled as a mandatory runtime dependency; players must install it separately to use its recipe-viewer interface.
- `dev.architectury:architectury-forge:${architectury_version}` supports the optional REI integration.
- The build uses no local `libs/` JARs; all dependencies are resolved from Maven repositories.

### Forge resource and energy integration

RebornCore retains its local transaction-aware storage interfaces for internal machine and cable logic. The Forge port bridges those interfaces at capability boundaries:

- `IEnergyStorage` for energy on block entities and item stacks.
- `IItemHandler` for Forge machine inventory access, including sided access and Storage Unit virtual bulk storage.
- `IFluidHandler` for machine/tank access and `IFluidHandlerItem` for item containers.
- Incoming lookups allow Tech Reborn cables and machine I/O to discover third-party Forge capabilities. Outgoing block/item capabilities allow external Forge pipes and machines to discover Tech Reborn resources.

Forge item, fluid, and energy capability APIs are not transaction-aware. Incoming adapters simulate operations, stage them in a RebornCore transaction, and replay them at commit. If another mod mutates a handler between simulation and commit, the adapter logs a mismatch. Atomic rollback cannot be guaranteed across arbitrary third-party Forge handlers.

### Mapping-only artifact

`net.fabricmc:yarn` and the Fabric Maven repository are used only to supply named Minecraft mappings during compilation. The audited active source contains no imports from `net.fabricmc.*` or `team.reborn.energy.*`; there is no active Fabric Loader, Fabric API, Forgified Fabric API, Transfer API, Renderer/Indigo, or Team Reborn Energy runtime dependency. The `reborncore.forge.api.transfer.v1` package is project-owned code, not Fabric Transfer API.

## 4. Source sets and packaging

- `src/main/java` — common/server code.
- `src/client/java` — client-only screens, rendering, and events.
- `src/datagen/groovy` — Forge data-generation sources.
- `src/gametest/groovy` — development GameTests.
- `src/main/resources` and `src/client/resources` — assets, data, Forge metadata, and Mixin configuration.
- `port-docs/` — archived upstream build and mapping references; not runtime dependencies.

## 5. Mixin and DataGen separation

`reborncore.common.mixins.json` is the common Mixin configuration. `techreborn.datagen.mixins.json` is optional and guarded by `-Dtechreborn.datagen=true`. Do not enable the DataGen-only `TextureMap` mixin during ordinary client or dedicated-server launches.

## 6. Verification boundary

Static source and resource checks are useful, but they are not a substitute for a successful Gradle build or in-game testing. The historical audit reports in this repository record the exact checks and environmental limitations of their respective audit runs. In particular, one audit environment could not download Gradle 8.8 because DNS resolution for `services.gradle.org` failed (`UnknownHostException`). That historical network failure does not establish the build status of every later checkout.

For a release candidate, verify the exact source revision with `runData` and `build`, then test a client, an integrated server, and a dedicated server. Exercise machine GUIs, multiblock structures, pipes, item/fluid/energy transfer, world generation, and any third-party capability integrations you intend to support. Report only the tests actually performed.

See [COMPREHENSIVE_AUDIT.md](COMPREHENSIVE_AUDIT.md) and [PORT_STATUS_AND_AUDIT.md](PORT_STATUS_AND_AUDIT.md) for dated engineering records.
