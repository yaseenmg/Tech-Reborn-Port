> **Historical engineering record:** This document preserves findings from the dated audit pass described below. It is not a live status dashboard and does not replace testing the exact source revision you are building. For project scope and current release policy, see the repository [README](../README.md).

# Tech Reborn Forge 1.20.1 — Comprehensive Source Audit

**Audit date:** 2026-11-25  
**Audited project:** `Tech-Reborn-Forge-1.20.1`  
**Target:** Minecraft 1.20.1 / Forge 47.4.20 / Java 17  
**Result:** source-level fixes applied; build and runtime verification remain blocked by Gradle distribution network access.

## 1. Executive result

This pass was expanded beyond the user's machine-GUI crash to inspect the active Java source sets, Forge entry points, capability adapters, machine storage, tanks, screen synchronization, GUI registration, resource metadata and static assets.

The source now addresses the known crash and several additional correctness/integration issues. In particular, Tech Reborn machine inventories and tanks now expose native Forge `IItemHandler` and `IFluidHandler` capabilities as well as receiving third-party Forge capabilities through the existing lookup bridges. Energy already had a block/item `IEnergyStorage` bridge. Storage Units expose the internal high-capacity virtual slot and their visible inventory slots to Forge pipes.

**This is not a declaration that every feature is proven to work.** A real Gradle type-check/build, DataGen, client launch, dedicated-server launch and in-game machine/pipe tests could not be run in this environment. The exact blocker is documented below.

## 2. Inventory and static checks

| Check | Result |
|---|---:|
| Main Java source files | 431 |
| Client Java source files | 127 |
| Total Java source files | 558 |
| Java syntax parse errors | 0 / 558 |
| Groovy source files | 43 (not compiled) |
| JSON resources under active `src` roots (including generated) | 6,862 |
| JSON parse errors | 0 |
| Duplicate JSON object keys | 0 |
| PNG resources | 953 |
| PNG decode/verification errors | 0 |
| Main/client resource-path collisions | 0 |
| Tech Reborn GUI types | 51 |
| Client GUI registrations | 51 |
| Missing/unknown client GUI registrations | 0 / 0 |
| Fluid enum entries | 35 |
| Forge fluid-type ID entries | 35 |
| Fluid ID set mismatch | 0 |
| Mixin JSON class references | 8 across 3 configuration files |
| Mixin class references missing from source | 0 |
| Active Java imports from `net.fabricmc.*` | 0 |
| Active Java imports from `team.reborn.energy.*` | 0 |
| Main-source files using Yarn-named `TooltipContext` | 12 (not a Fabric API import; see residual checks) |
| `fabric.mod.json` in active main resources | absent |
| Forge `META-INF/mods.toml` | present |

The Java check used the JDK 17 compiler parser (`JavacTask.parse`) with annotation processing disabled. **It validates syntax only**; without dependency resolution it does not resolve Forge/Minecraft symbols or compile bytecode. Twelve common-source files refer to the Yarn-named tooltip parameter class `net.minecraft.client.item.TooltipContext`; this is expected to be remapped to the vanilla/Forge tooltip type, but the exact mapping and dedicated-server classloading must be confirmed by a real Forge compile and server launch.

The 6,862 JSON files consist of 4,608 under `src/main/generated`, 2,251 under `src/main/resources` and 3 under `src/client/resources`. The JSON check included duplicate-key detection, not just ordinary parsing. The image check opened and verified each PNG. GUI and fluid checks compared identifiers across their separate registration sources. The resource collision check compared the relative file paths in main and client resource roots.

## 3. Crash from the supplied log — machine GUI opening

### Confirmed root cause

The supplied stack trace fails while opening a machine's screen:

```text
java.lang.ExceptionInInitializerError
  at reborncore.common.screen.ServerPlayerEntityScreenHandlerHelper.<clinit>(...)
Caused by: java.lang.NoSuchFieldException:
  net.minecraft.server.level.ServerPlayer$2.field_29183
Caused by: java.lang.NoSuchFieldError: field_29183
```

`ServerPlayerEntityScreenHandlerHelper` attempted to resolve an implementation detail of Minecraft's synthetic `ScreenHandlerListener` class using a hard-coded synthetic class suffix and Yarn field name. Those names are not stable across Java compiler output and Forge's runtime remapping. The world and machine block could load; the crash happened only when the GUI synchronization path first initialized the helper.

### Correction applied

The helper now scans the actual runtime listener class and its superclasses for a field whose declared type is assignable to `ServerPlayerEntity`, resolves that field with `MethodHandles.privateLookupIn`, and caches the `VarHandle` per listener class using `ClassValue`. It no longer hard-codes `$2`, `field_29183` or any other mapping-sensitive name.

This is a source-level correction based on the exact field type implicated in the crash. It still needs a successful Forge build and a real machine-GUI open/close test to establish runtime behavior.

## 4. Additional screen and synchronization fixes

Two adjacent defects were identified in `BuiltScreenHandler`:

1. `craftEvents` was left `null` when a screen did not register crafting callbacks, while `onContentChanged` called `craftEvents.isEmpty()`. It now defaults to `List.of()`, and `addCraftEvents` makes a null-safe immutable copy.
2. `syncPairCache.replaceAll` returned `null` for a value that had not changed. That discarded the last synchronized value from the cache and could cause later updates to be resent unnecessarily. It now returns the cached value when unchanged.

The Forge screen path is registered with `IForgeMenuType` and opened through `NetworkHooks.openScreen`. Static registration comparison found 51 server GUI definitions and 51 client GUI factories, with no missing or unknown identifiers. This is not a visual test of every machine GUI.

## 5. Forge capability and transport audit

### Capability direction matrix

| Resource/API | Third-party Forge → Tech Reborn | Tech Reborn → third-party Forge | Current source path |
|---|---|---|---|
| Energy | Yes | Yes | Forge `IEnergyStorage` adapter for blocks and item stacks |
| Items | Yes | Yes after this pass | Forge `IItemHandler` fallback lookup plus machine BlockEntity capability |
| Fluids in blocks/tanks | Yes | Yes after this pass | Forge `IFluidHandler` fallback lookup plus machine BlockEntity capability |
| Fluids in item containers | Yes | Yes | Forge `IFluidHandlerItem` fallback and attached item capability |

### New outgoing block capabilities

`ForgeBlockEntityCapabilityCompat` now attaches Forge capabilities to `MachineBaseBlockEntity` instances:

- `ForgeCapabilities.ITEM_HANDLER`: normal machine inventories use Forge `SidedInvWrapper` when a side is requested and `InvWrapper` for an unsided query.
- `ForgeCapabilities.ITEM_HANDLER` on Storage Units: uses `StorageUnitBaseBlockEntity.getExposedStorage(side)`, preserving the large virtual bulk-storage slot as well as the normal input/output slots. It does not incorrectly expose only the two visible inventory slots.
- `ForgeCapabilities.FLUID_HANDLER`: machine tanks use `ForgeMachineFluidHandler`, with a Forge-facing single-tank view.
- Each side is lazily cached, and the associated `LazyOptional` values are invalidated when the attach-capability provider is invalidated.

The item adapter performs insert/extract through RebornCore transactions. `isItemValid` now tests the actual slot insertion rules in a transaction that is discarded, so sided/filter restrictions are respected instead of merely checking free capacity.

The fluid adapter preserves fluid variant NBT, applies fill/extract through RebornCore transactions, and converts the internal unit scale (81 droplets per mB) to Forge millibuckets. It avoids committing fractional internal droplets that Forge's integer-mB API cannot represent. `isFluidValid` checks that an empty tank can accept a fluid or that an occupied tank contains the same fluid variant, including NBT.

### Incoming Forge capabilities

The port already had incoming adapters, which remain active:

- `ItemStorage.SIDED` queries `ForgeCapabilities.ITEM_HANDLER` when no RebornCore-native storage lookup is registered; plain vanilla `Inventory` objects are also wrapped.
- `FluidStorage.SIDED` queries `ForgeCapabilities.FLUID_HANDLER` when no native storage/fallback is found.
- `EnergyStorage.SIDED` and `EnergyStorage.ITEM` can adapt third-party `IEnergyStorage` providers.
- `FluidStorage.ITEM` can adapt third-party `IFluidHandlerItem` capabilities.

Tech Reborn's own cables and machine IO continue using the internal storage lookup APIs. The lookup adapters make those paths capable of discovering third-party Forge handlers; the newly added outgoing capabilities let external Forge pipes query Tech Reborn machines.

### Transaction limitation at third-party boundaries

Forge `IItemHandler`, `IFluidHandler` and `IEnergyStorage` do not expose RebornCore-style transactions. The adapters simulate and stage operations, then replay them when the internal transaction commits. If another mod changes its handler between simulation and replay, the real operation can accept a different amount; adapters log such mismatches. No adapter can promise atomic rollback across an arbitrary third-party Forge capability that has no transaction API.

## 6. Fluid NBT and snapshots

`Tank.createSnapshot()` relies on `FluidInstance.copy()`. The old `copy()` copied only the fluid and amount, so transaction rollback could lose NBT for a tagged fluid. The copy now deep-copies the tag; `equals` includes the tag, and `hashCode` follows the same equality fields. Serialization writes a copied tag, and `read()` clears stale metadata when the incoming NBT has no `Tag` key.

Static checks confirmed that the 35 `ModFluids` enum identifiers and 35 Forge `TechRebornFluidTypes` IDs match exactly, case-normalized. This does not prove every registered fluid's visual, bucket, recipe or world interaction in game.

## 7. Forge-only status and mappings

The active source scan found no `net.fabricmc.*` imports and no `team.reborn.energy.*` imports. The active main resource root has Forge `META-INF/mods.toml` and no `fabric.mod.json`. No active source resource references to `fabric:` tags or Fabric API were found.

The project still uses `net.fabricmc:yarn` as a **build-time Minecraft mappings artifact** because the 558 Java sources use Yarn-named Minecraft symbols. The source also contains a local `reborncore.forge.api.transfer.v1` transaction/storage implementation. That package is project-owned code; it is not Fabric Transfer API and does not load Fabric at runtime. Replacing the mappings with Mojang official names would require a separate large-scale source remap and is not necessary to remove Fabric runtime dependencies.

## 8. Build metadata consistency

The active build previously declared REI `12.1.785` directly in `build.gradle` while `gradle.properties` and `libs/README.txt` described `12.0.645` as the active version. This pass made `rei_version=12.1.785` the single Gradle property used by the active `modCompileOnly` dependency. The old local `12.0.645` JAR was later removed from the repository because the build does not use it. MixinExtras is not an active dependency; the previous docs claiming it was required have been corrected.

## 9. Outstanding risks / runtime test plan

These are the tests still required before this source should be called release-ready:

1. **Build and DataGen:** resolve Gradle and Java 17; run `runData`, inspect generated resource diffs, then run `build` and inspect the resulting JAR.
2. **Client startup:** start a clean Forge 1.20.1 profile with only Forge and the built mod; confirm every registry completes.
3. **Dedicated server:** start a dedicated server to detect accidental client-only classloading, especially common/client boundaries and tooltip/render references.
4. **GUI:** open, interact with and close at least one screen for every GUI family; verify property updates, inventory sync and no server disconnect.
5. **Items/pipes:** connect a Forge item pipe to ordinary machine inventories and all Storage Unit tiers; test input/output sides, filters, full slots, extraction, NBT-bearing items and unsided capability queries.
6. **Fluids/pipes:** connect Forge fluid pipes to every tank-bearing machine and Tank Unit; test insert/drain, partial amounts, multiple fluids, tagged fluids, empty/full tanks, bucket/cell conversion and save/reload.
7. **Energy/cables:** test all cable tiers, generators, storage units, batteries, tools and armor against both RebornCore and third-party Forge energy providers; verify sides, capacity and rates.
8. **Other integrations:** test recipes, worldgen, biome modifiers, loot modifiers, multiblocks, resource reload, render/model baking and REI both installed and absent.

Static parser success is not a substitute for any of these runtime checks.

## 10. Why the Gradle build could not be completed here

The Gradle Wrapper is pinned to Gradle 8.8. A real build was attempted, but the wrapper could not resolve `services.gradle.org` and failed with `UnknownHostException`. The environment therefore could not download the Gradle distribution or resolve the full Forge/Loom dependency graph. As a result:

- no dependency-aware Java type-check or bytecode compilation is claimed;
- no Groovy compilation is claimed;
- no DataGen run or generated resource comparison is claimed;
- no distributable mod JAR was produced or runtime-tested in this pass.

On a network-enabled Java 17 machine, use:

```bat
gradlew.bat runData --console=plain --warning-mode all --stacktrace
gradlew.bat build --console=plain --warning-mode all --stacktrace
```

Only after those pass should the resulting JAR be tested in client and dedicated-server profiles.
