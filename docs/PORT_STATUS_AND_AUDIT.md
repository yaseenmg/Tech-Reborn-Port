> **Historical engineering record:** This document preserves findings from the dated audit pass described below. It is not a live status dashboard and does not replace testing the exact source revision you are building. For project scope and current release policy, see the repository [README](../README.md).

# Port Status, Crash Analysis, and Compatibility Audit

## 1. Status and validation boundary

This is a Forge 1.20.1 source port of Tech Reborn 5.8.15 and RebornCore. Upstream source is authoritative for content and behavior. The port is **not release-verified**: static scans can identify structural mistakes, but they cannot prove machine behavior, resource loading, registration order or client/server correctness.

The latest user test loaded the mod JAR and progressed past the earlier client Mixin injection failure. It then failed during the Forge registry dispatch at the fluid initialization path described below. The source corrections listed here are based on that stack trace and the Forge 1.20.1 API signatures; they still require a fresh user build and launch.

## 2. Latest crash — root cause and source changes

### Log evidence (2026-11-25)

The fatal cause was:

```text
IllegalArgumentException: No delegate exists for value techreborn.init.ModFluids$1
  at net.minecraftforge.registries.ForgeRegistry.getDelegateOrThrow
  at net.minecraft.world.level.block.LiquidBlock.<init>
  at reborncore.common.fluid.RebornFluidBlock.<init>
  at techreborn.init.ModFluids.<init>
  at techreborn.events.ModRegistry.registerFluids
```

`ModFluids` constructs its `RebornFluidBlock` while the upstream initializer is running from a Forge `RegisterEvent`. Forge 1.20.1 dispatches the Block and Item registries before the Fluid registry. The old `FluidBlock(FlowableFluid, Properties)` constructor eagerly asks for the fluid's registry delegate, so it fails while the fluid is still pending registration. This is an initialization-order bug in the port, not a missing fluid texture or missing runtime dependency.

### Corrections applied to this source tree

1. `RebornFluidBlock` now calls `super(() -> fluid, properties)`, using Forge's `FluidBlock(Supplier<? extends FlowableFluid>, Properties)` constructor. The fluid is resolved lazily after registry setup rather than eagerly during block construction.
2. `RebornBucketItem` now calls `super(() -> fluid, settings)`, using Forge's supplier-based `BucketItem` constructor.
3. `MixinBucketItem` no longer shadows the legacy backing `Fluid` field. It calls `BucketItem.getFluid()`, which handles the supplier-backed bucket constructor. This avoids fixing fluid registration but leaving buckets with a stale/null legacy field.
4. The potted rubber sapling now uses Forge's supplier-based `FlowerPotBlock` constructor and supplies the vanilla empty flower pot and the sapling lazily.

The source scan found no other direct `new FluidBlock`/`new LiquidBlock`/`new BucketItem` calls beyond the two RebornCore wrappers, and those wrappers now use supplier constructors. No direct legacy `FlowerPotBlock(Block, ...)` call remains.

## 3. Other log messages — do not confuse them with the fatal cause

| Log entry | Assessment |
|---|---|
| `field_to_method.js function flowing_fluid_block` / `Field f_54689_ is not private and an instance field` | This is emitted by Forge's bundled coremod transformer, not by a Tech Reborn class. Similar reports occur in unrelated Forge 1.20.1 logs and across Forge 1.18/1.20 builds. In this run the process continued through client construction and mod loading afterwards; it is not the exception that caused this rollback. Do not edit or delete Forge's bundled coremod files to hide it. If it persists after the fluid fix, test a clean Forge profile and compare Forge 47.4.20 with a later 47.4.x build. |
| Minecraft authentication `Status: 401` | Authentication failed, but the log continues to client creation and mod initialization. It is separate from the fluid registry crash. |
| Forge library jars missing `mods.toml` | The messages refer to Forge's own language/core library jars and are not the fatal registry error. |
| `Detected errors during registry event dispatch` | This is the rollback after the `ModFluids` initializer threw; it is a consequence, not a separate root cause. |

External examples of the same Forge coremod message: [Forge 1.20.1 report](https://forums.minecraftforge.net/topic/157375-minecraft-forge-1201-crashing-when-pressing-play/) and [Forge 1.18.2 report](https://forums.minecraftforge.net/topic/144042-got-this-error-someone-could-help-me/). Forge's registry guidance recommends `DeferredRegister`/`RegistryObject` and supplier-based references where registry order matters: [Forge registry documentation](https://docs.minecraftforge.net/en/1.20.1/concepts/registries/). The Forge 1.20.1 API exposes supplier constructors for [`LiquidBlock`](https://lexxie.dev/forge/1.20.1/net/minecraft/world/level/block/LiquidBlock.html), [`BucketItem`](https://mcstreetguy.github.io/ForgeJavaDocs/1.20.1-latest/net/minecraft/world/item/BucketItem.html) and [`FlowerPotBlock`](https://mcstreetguy.github.io/ForgeJavaDocs/1.20.1-latest/net/minecraft/world/level/block/FlowerPotBlock.html).

## 4. Previous startup fix retained

The earlier fixed4 crash was a Mixin injection into the `Minecraft` constructor at an `INVOKE` site that targeted construction of `PaintingManager`. In fixed5, `MixinMinecraftClient` was removed and its GUI atlas setup was moved to `RegisterClientReloadListenersEvent`; shutdown cleanup uses Forge's `GameShuttingDownEvent`. The latest user log reaches `ModRegistry.registerFluids`, which shows that the previous Mixin constructor error is no longer the current blocking exception in that tested JAR. The latest source still needs a fresh launch after the new fluid/bucket changes.

## 5. Static port audit

### API migration matrix

| Upstream Fabric area | Forge/local replacement | Runtime status |
|---|---|---|
| Transfer API: variants, storage, transactions, slots | RebornCore-local transaction model plus Forge item/fluid capability adapters | Not fully tested; confirm simulation, commit, rollback and third-party handlers |
| Team Reborn Energy | RebornCore-local energy API plus Forge `IEnergyStorage` bridge | Not fully tested; confirm FE units, capacity and sided transfer |
| Indigo / Fabric baked models | Forge fluid-container model loader, Forge fluid client extensions and vanilla blockstate variants | Not fully tested; verify UVs, transparency, tint and casing states |
| Fabric model loading | Forge model loader and vanilla blockstates | Not fully tested; verify bake/reload |
| Fabric DataGen | Forge `GatherDataEvent`, vanilla and Forge providers | DataGen output still needs generation and comparison |
| Fabric biome API | Forge biome modifier serializer and JSON | New-world behavior not tested |
| Fabric loot API | Forge Global Loot Modifier | Loot weight/order parity still needs review |
| Fabric networking | Forge `SimpleChannel` | Packet payload/order and dedicated server not tested |
| Screen handlers | Forge `IForgeMenuType` and `NetworkHooks.openScreen` | All machine screens not tested |
| Client key/tick/tooltip/login/HUD/render events | Forge event buses and vanilla client hooks | Event order and dedicated-server classloading not tested |
| Entity and block-entity renderer registration | Forge `EntityRenderersEvent` | Not tested in game |
| Fabric registries/object builders | Forge registration bridge, `DeferredRegister` where used, vanilla builders | Ordering needs runtime validation; the fluid-constructor crash was found and addressed in this pass |
| Item groups | Forge creative tab events | Ordering/visibility not tested |
| Villagers and POIs | Forge POI registry bridge, vanilla trade/profession maps and lifecycle events | Registration/trades/village pools not tested |
| Multiblock lifecycle | Forge chunk/world events forwarded to the local multiblock registry | Chunk reload and cross-chunk reconstruction not tested |
| Resource reload | `RegisterClientReloadListenersEvent` and `SynchronousResourceReloader` | Reload behavior not tested |
| Loader lifecycle | Forge `@Mod`, `mods.toml` and Forge lifecycle events | Client reached registry dispatch; dedicated server remains untested |

### Fabric dependency scan

The active source is intended to contain no `net.fabricmc.*` or `team.reborn.energy.*` imports, no Fabric runtime metadata, no `fabric:` resource conditions and no Forgified Fabric API runtime dependency. The Yarn artifact and Fabric Maven repository are retained only to supply mappings for the Yarn-named Minecraft symbols in the source; they are not Fabric Loader/API runtime dependencies and are not player-side mods.

### Source/resource preservation notes

The earlier normalized inventory comparison recorded 511 upstream Java source paths and 555 Forge-tree Java source paths. Five renderer/model-loader source files were intentionally replaced by Forge implementations: `BaseDynamicFluidBakedModel`, `DynamicBucketBakedModel`, `DynamicCellBakedModel`, `MachineCasingModel` and `ModelHelper`. Their behavior is represented by the Forge fluid-container model loader, Forge fluid client extensions and vanilla blockstate variants. The resource comparison recorded 3,289 upstream resource-relative paths and 3,377 Forge resource paths; Fabric metadata and two access wideners were intentionally replaced/merged, plus two obsolete nested Forge-marker blockstates were dropped while normal 1.20.1 blockstates remained.

The previous static audit also recorded 2,258 active JSON resources parsing after BOM normalization, 35 fluid identifiers matching `ModFluids`, and 70 corresponding still/flowing texture files. Re-run these checks after future large resource changes; none of these static checks proves that Minecraft can load every model or texture.

## 6. Other source-level crash patterns checked in this pass

- The direct FluidBlock and BucketItem constructors were replaced with supplier constructors.
- The one direct FlowerPotBlock constructor was replaced with its Forge supplier constructor.
- The BucketItem Mixin's old direct field shadow was replaced with the Forge accessor.
- `TechRebornFluidTypes` declares all 35 FluidType registry objects before registry dispatch and supplies those objects to RebornFluid; it does not call `RegistryObject.get()` during declaration.
- `ForgeCompatRegistries` queues entries for registries whose events have not yet fired and rejects registrations scheduled after a registry was flushed. That bridge still needs an actual full run because registry event order is a runtime property.
- No other direct `FluidBlock`/`LiquidBlock`/`BucketItem` or legacy FlowerPotBlock construction pattern was found in active source by the targeted scan.

This was a targeted static risk scan, not proof that the whole mod is crash-free. Future logs may expose another independent issue after registration advances further.

## 7. Remaining runtime verification

1. **Startup/registry:** launch client and dedicated server; confirm all 35 fluids, blocks, buckets, items, menus, entity types, recipe types and block-entity types register without missing delegates or duplicates.
2. **Fluids:** place and collect each fluid; test flow, still/flowing states, bucket use, dispenser use, dynamic cells, tanks, fluid generators, partial transfers, NBT persistence and external `IFluidHandler`/`IFluidHandlerItem` compatibility.
3. **Energy:** test all cable tiers, generators, storage units, batteries, batpacks, tools and armor; verify FE conversion, side restrictions, input/output, capacity and third-party FE providers.
4. **Items/inventories:** test machine slots, player inventory lookup, filters, storage units, sided insertion/extraction and third-party `IItemHandler` interoperability.
5. **Machines/recipes:** test every machine type, recipe serializer/type, crafting recipe, progress, upgrades, power/fluid consumption, output routing, GUI, save/load and client/server sync.
6. **Cables/topology:** test cable shapes, covers, connection refresh, chunk borders, transfer rates/loss and machine connection behavior.
7. **Rendering:** test fluid sprites in-world and in containers, dynamic cell/bucket layers, cables/covers, all 16 casing variants, render layers, item tints, model predicates, multiblock renderers, nuke renderer, HUD and resource reload.
8. **Worldgen/villagers:** create fresh worlds and test ores, rubber trees, features, biome modifiers, structures, POIs, professions, workstation detection and trade tables.
9. **Networking/lifecycle:** test each packet target/order, login/play hooks, tracking updates, commands, tick callbacks, chunk unload/reload and dedicated-server classloading.
10. **Mixins/optional REI/DataGen:** check common mixins on client/server and client mixins only on client; verify refmaps in the remapped JAR; test with REI both installed and absent; run DataGen and diff models, blockstates, loot, tags, recipes, advancements and dynamic data against upstream.
11. **GameTests:** existing Forge-native coverage includes grinder, iron furnace, alloy furnace and recipe sync. It remains limited and has not been executed; extend it to fluids, energy, cables, inventories and worldgen.

## 8. Build/test policy

Do not mark any feature as runtime-verified from source inspection alone. The user runs the agreed build and game tests locally; only actual logs/screenshots/gameplay evidence can close the remaining items. The current supplier-constructor changes have not yet been compiled or tested after editing.

## 9. Documentation consolidation

The supplied fixed5 archive contained 15 Markdown files. This source tree now contains 8:

- `PORT_FIX_NOTES_AR.md`, `PORT_PROGRESS.md`, `PORT_API_MATRIX.md` and `PORT_AUDIT.md` were consolidated into this audit.
- `BUILDING.md` and `DEPENDENCIES.md` were consolidated into `docs/BUILD_AND_DEPENDENCIES.md`.
- `README-UPSTREAM.md` and `README-PORT.md` were consolidated into the root `README.md`.
- `LICENSE-TechReborn.md` was removed because its contents were byte-for-byte identical to `LICENSE.md`.
- GitHub contribution and issue-template documents were retained because they serve separate repository workflows.

No source code or runtime resources were removed as part of this documentation cleanup.


## 10. Fixed7 source archive audit and fixes (2026-11-25)

The `TechReborn-1.20.1.zip` original source and the `TechReborn-Forge-1.20.1-port-fixed7-source` Forge port were unpacked and compared directly. The port contains 555 Java files versus 511 in the original. After normalizing common source-set paths, 488 Java paths are common (314 byte-identical and 174 changed), 23 upstream paths are absent because of the Forge migration/replacements, and 67 Forge-side paths were added. The absent paths were reviewed: client rendering/model-loader code was replaced by Forge implementations, and the RebornCore API classes were moved into the Forge API namespace rather than simply discarded.

The resource comparison found 3,374 port resource paths versus 3,290 upstream paths (3,276 common, 3,118 byte-identical, 158 changed, 14 upstream-only and 98 Forge-side additions). Active source resources contain 2,254 JSON files including client resources; all parse successfully with duplicate-key detection. The focused main-resource model graph contains 596 model files, of which 588 are reachable from blockstates/item models. It has zero missing blockstate model references, zero missing custom parents and zero missing custom textures. All 953 PNG files decoded successfully. The 15 ore placed-feature identifiers in the Forge biome-modifier JSON match all 15 ores with worldgen distributions in `TRContent.Ores`.

### Fixes applied in this audit

1. **Worldgen registry references:** `TechRebornBiomeModifier` previously wrapped each `RegistryKey`'s `Identifier` in `RegistryEntry.of(...)` and cast it to `RegistryEntry<PlacedFeature>`. An identifier is not a placed-feature registry entry. The modifier now decodes real named references with `PlacedFeature.REGISTRY_CODEC` (`ore_features`, `rubber_tree_patch`, and `oil_lake`) and passes those references to the generation settings. The Forge biome-modifier JSON now names all 15 ore features plus the rubber patch and oil lake.
2. **Per-ore generation toggles:** `WorldGenerator.ORE_FEATURES` now describes every ore with a non-null distribution, so DataGen always creates all referenced placed-feature definitions. The modifier checks each ore's `isGenerating()` setting at runtime, preserving the individual config switches while preventing the JSON from referencing features omitted because a toggle happened to be disabled during DataGen.
3. **Network thread safety:** server-bound packet handlers are scheduled with Forge `NetworkEvent.Context.enqueueWork` before they mutate worlds, inventories or block entities. Client-bound handlers are also enqueued on the appropriate game thread.
4. **External item-handler simulation safety:** `ForgeItemHandlerStorage` no longer reports a successful insertion into a slot that appears empty only because an extraction is staged while the actual third-party handler still contains the old item. Since `isItemValid` alone may not represent all of a custom handler's insertion rules, the bridge now rejects that same-transaction replacement attempt conservatively; retry after the extraction commits. This avoids accepting items that the external handler may then reject at commit.
5. **Dead resource cleanup:** removed four unreachable/invalid legacy assets from the port: the obsolete nested Lapotronic CTM blockstate and its orphan CTM model, an unused cable-core model whose custom parent is missing, and an unused legacy distributor model with outdated parent/texture references. The active Lapotronic state/model remain in their current Forge paths.

### Validation boundary

The static checks above passed, and a source scan found no `net.fabricmc.*` or `team.reborn.energy.*` imports in active Java sources. This is not a successful compile or a game test. A build attempt could not start because the Gradle wrapper needed to download Gradle 8.8 from `services.gradle.org`, but DNS/network access to that host was unavailable in the audit environment. Consequently, the edited Java code still requires a local `runData` followed by `build` on the user's machine, then client and dedicated-server testing.

The source archive does not currently contain `src/main/generated`. The required order is now documented in `docs/BUILD_AND_DEPENDENCIES.md`: run `gradlew.bat runData` first, inspect the generated-resource diff, then run `gradlew.bat build`. A build run before DataGen can produce an incomplete JAR even if Java compilation succeeds.

## World-creation crash: generated data in the wrong place (fixed)

Symptom (client crash when creating a world): `Unbound values in registry worldgen/placed_feature: [techreborn:bauxite_ore, ... techreborn:oil_lake, techreborn:rubber_tree_patch]`, plus thousands of `missing model for variant` warnings for ore blockstates.

Cause: `TechRebornDataGen` used `generator.createVanillaSubPack(...)`, which writes to `<output>/data/minecraft/datapacks/<name>/...`. Minecraft does not read that location from a mod jar, so the worldgen JSON, ore models and every other generated file were packaged but never loaded.

Fix:
- `TechRebornDataGen` now uses `generator.createVanillaPack(...)` for both server and client providers, so output goes to `src/main/generated/data/...` and `src/main/generated/assets/...`.
- The 4,608 already generated files were moved from the nested folders to those locations (no path overlapped with `src/main/resources`), and the stale `.cache` was removed.
- `verifyGeneratedResources` now checks `data/techreborn/worldgen/{configured,placed}_feature`; `.cache` is excluded from the jar.
- Note: `jar` depends on `verifyGeneratedResources`, which depends on `runData`, so a normal `build` re-runs data generation.

## `runData` on a fresh checkout: client Mixin config not found (fixed)

Symptom: `runData` ends with `MixinInitialisationError ... reborncore.client.mixins.json was invalid or could not be read`.
Cause: the data run passes `-mixin.config reborncore.client.mixins.json`, which is in `src/client/resources`; `runData` only depended on `datagenClasses`, so the client source set was not built and `build/resources/client` did not exist.
Fix: `runData` now also depends on `clientClasses`. Workaround on older copies: `gradlew clientClasses runData`.

## `runData` log: coremod error `field_to_method.js function flowing_fluid_block` (fixed)

Log: `Field fluid is not private and an instance field`. Forge's coremod rewrites reads of `FluidBlock.fluid` into `getFluid()` (the field is `null` when the block is built with the Supplier constructor, which `RebornFluidBlock` uses). The access widener line `accessible field FluidBlock fluid` converted to an Access Transformer that made the field public, so Forge's redirect refused to apply.
Fix: the only reader (`FluidUtils.fluidFromBlock`) now calls `fluidBlock.getFluid()` (confirmed to exist on `FluidBlock` in the Yarn-named Forge jar) and the access widener line was removed from both copies.

## 8. Latest follow-up — machine GUI crash and Forge capability audit (2026-11-25)

The next user-provided crash is separate from the earlier fluid registration issue. It occurs when opening a placed machine and fails in `ServerPlayerEntityScreenHandlerHelper` while looking up the hard-coded synthetic listener field `ServerPlayer$2.field_29183`. The source helper now scans the runtime listener class hierarchy by captured field type and caches the resulting `VarHandle` by listener class; it no longer depends on the anonymous class ordinal or Yarn field name.

This follow-up also fixes the nullable crafting-event list and GUI sync-cache retention in `BuiltScreenHandler`, plus NBT preservation/clearing/hash behavior in `FluidInstance`. The Forge boundary was extended so machine inventories and tanks expose `IItemHandler` and `IFluidHandler` to external Forge pipes. Storage Units expose their virtual high-capacity storage as well as their visible slots. Existing incoming Forge adapters remain for external item, fluid and energy handlers; energy block/item export was already present.

A current static pass parsed 558 Java files (431 main, 127 client) with zero syntax errors; parsed 6,862 JSON resources with no errors or duplicate keys; verified 953 PNG files; confirmed 51 server GUI definitions match 51 client registrations; confirmed all 35 fluid IDs match; and found no active Fabric API imports. This is syntax/static evidence only. The Gradle wrapper could not download Gradle 8.8 because `services.gradle.org` was not resolvable, so compilation, DataGen and runtime verification remain outstanding. See `docs/COMPREHENSIVE_AUDIT.md` for the complete list and test plan.
