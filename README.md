# Tech Reborn Forge 1.20.1

**Forge-port maintainer:** Yaseen  
**Upstream project:** Tech Reborn and RebornCore — Team Reborn and the original contributors  
**Upstream version:** `5.8.15`  
**Forge-port version:** `5.8.15`  
**Minecraft:** `1.20.1`  
**Minecraft Forge:** `47.4.20`  
**Java:** `17`

Tech Reborn Forge 1.20.1 is an **unofficial Forge port** of Tech Reborn 5.8.15 and its RebornCore component. It is maintained independently by Yaseen. It is not an official Team Reborn release, and Team Reborn has not endorsed this port unless stated by the upstream team separately.

The original project remains the source of the original code, gameplay concepts, designs, textures, assets, and contributions. Yaseen's authorship applies to the Forge-porting work and Forge-specific modifications only. See [CREDITS.md](CREDITS.md) and [LICENSE.md](LICENSE.md) for attribution and licensing details.

---

## Project direction and maintainer decisions

This repository has a defined target and release scope. The maintainer is responsible for deciding what enters the Forge port and what is published as an official port release.

1. **Target platform:** Minecraft `1.20.1` on Minecraft Forge `47.4.20`.
2. **Upstream baseline:** Tech Reborn / RebornCore `5.8.15`.
3. **Version identity:** the upstream version is retained and followed by a Forge-specific suffix when the port itself needs a separate release. The current port version is `5.8.15`.
4. **Project scope:** this repository targets Forge. Fabric-specific requests belong in the upstream Fabric project; they are not automatically in scope here.
5. **Compatibility claims:** compatibility is claimed only to the extent that it has been tested. A successful single-player session does not establish compatibility with every mod, server configuration, or third-party capability provider.
6. **Release decisions:** the maintainer makes the final decisions on project direction, accepted changes, supported dependencies, version numbers, and releases. Community feedback is welcome, but a suggestion or pull request does not create a commitment to implement or merge it.

Unless the maintainer publishes a new target, this project remains focused on the Minecraft `1.20.1` Forge line. Backports, loader changes, and major architectural rewrites are not part of the current scope.

## Current status

The maintainer has built and tested this port in single-player across multiple test sessions. The mod loads normally and everything tested works as expected, with no crashes observed. Dedicated-server behavior and broad third-party mod interoperability have not been tested yet; please report any issues you find.

The reports in [`docs/`](docs/) are engineering records from specific audit passes. They describe the checks and limitations recorded at those times; they should not be read as a substitute for testing the exact source revision being built.

## License and redistribution

This source distribution retains the **MIT License** and the upstream copyright notice. The additional Yaseen copyright notice applies only to Forge-port-specific modifications. See [LICENSE.md](LICENSE.md).

When redistributing this project, retain the applicable copyright and permission notices. Third-party libraries, tools, and assets remain subject to their own licenses and terms; this repository's MIT notice does not replace those licenses.

## Original project credits

The names below are credited for their work on the original projects. They are not presented as authors of the Forge port.

### Tech Reborn

- **Team Reborn** — original project team
- **modmuss50** — Lead Developer
- **drcrazy** — Developer
- **Gigabit101** — Developer
- **Prospector** — Developer and Texture Artist
- **Yulife** — Lead Texture Artist
- **The Chisel Team** — Connected Textures support when Chisel is installed

Additional contributors listed in the upstream metadata: TheMattaBase, Mj11jM, Mazdallier, tntrololol, joflashstudios, lclc98, Lordmau5, mezz, Rushmead, Dragon2488, MrBretze, Ourten, Dimmerworld, coderbot, and estebes.

### RebornCore

The upstream metadata identifies Team Reborn, modmuss50, and drcrazy as authors. It lists Gigabit101, Prospector, Rushmead, Dragon2488, Ourten, coderbot, and estebes as contributors.

### Upstream repositories

- [Tech Reborn](https://github.com/TechReborn/TechReborn)
- [RebornCore](https://github.com/TechReborn/RebornCore)

## Build environment

The project uses the following toolchain:

- Minecraft `1.20.1` / Forge `47.4.20`
- Java `17` / Gradle Wrapper `8.8`
- Architectury Loom `1.7.435` (`loom.platform=forge`)
- Yarn `1.20.1+build.10` as a **build-time mappings artifact only**; it is not a Fabric Loader or Fabric API runtime dependency.

For build and DataGen instructions, dependency notes, and the current verification boundary, see [docs/BUILD_AND_DEPENDENCIES.md](docs/BUILD_AND_DEPENDENCIES.md).

## Source layout

- `src/main/java` — common/server Tech Reborn, RebornCore, Forge entry points, and compatibility code.
- `src/client/java` — client-only screens, rendering, and events.
- `src/datagen/groovy` — Forge and vanilla data providers.
- `src/gametest/groovy` — development GameTests; excluded from the distributable JAR.
- `src/main/resources` — assets, data, Forge metadata, and common Mixin configuration.
- `port-docs/` — archived upstream build and access-widener references; these are not active runtime dependencies.
- `docs/` — build instructions and source-audit records.

## Forge compatibility design

RebornCore retains its internal transaction-aware resource model for Tech Reborn machines, cables, and recipe logic. The Forge port bridges that model to native Forge APIs at block and item boundaries.

- **Energy:** bidirectional `IEnergyStorage` adapters for machine/block entities and item stacks.
- **Items:** bidirectional `IItemHandler` adapters. Tech Reborn machines expose sided Forge handlers; Storage Units expose their virtual bulk slot together with their visible input/output slots.
- **Fluids:** bidirectional `IFluidHandler` and `IFluidHandlerItem` adapters. Machine tanks and fluid containers preserve fluid NBT and convert the internal 81-droplet-per-mB scale at the Forge boundary.
- **Transport:** Tech Reborn cables and automatic input/output continue to use internal storage lookups. Those lookups can discover third-party Forge item, fluid, and energy capabilities, while third-party Forge pipes can query Tech Reborn machine capabilities.
- **Screens:** menus use Forge's menu registration and screen-opening paths; client GUI factories remain in the client source set. Server-side screen synchronization does not rely on a hard-coded synthetic player-listener class or field name.
- **Lifecycle and content:** registration, networking, loot, biome modifiers, client events, rendering, resource reload, and DataGen use Forge/vanilla equivalents.

The audited active source tree contained no Java imports from `net.fabricmc.*` or `team.reborn.energy.*`. Yarn is retained only to provide named Minecraft symbols during compilation/remapping. The `reborncore.forge.api.transfer.v1` package is project-owned compatibility/storage code; it is not Fabric Transfer API.

## Build

From the project root, with Java 17 available, run:

```bat
gradlew.bat runData --console=plain --warning-mode all --stacktrace
gradlew.bat build --console=plain --warning-mode all --stacktrace
```

The project includes generated resources. The `jar` task invokes `verifyGeneratedResources`, which runs DataGen and checks required generated blockstates, recipes, and world-generation features before packaging. After changing generators or registrations, run DataGen explicitly and review the generated-resource diff before accepting it. See [docs/BUILD_AND_DEPENDENCIES.md](docs/BUILD_AND_DEPENDENCIES.md).

## Reporting bugs

Use the [bug report template](.github/ISSUE_TEMPLATE/bug_report.md). Include the exact port version, Forge version, relevant logs, and reproducible steps. Confirm that the issue occurs on this Forge port before reporting it; upstream Fabric-only issues may have a different cause and should be reported to the upstream project.

Feature proposals are welcome, but they must fit the target platform and project scope. The maintainer will decide whether a proposal is accepted, deferred, or declined.

## Project identity

- **Project:** Tech Reborn Forge 1.20.1
- **Forge-port maintainer:** Yaseen
- **Current Forge-port version:** `5.8.15`
- **Upstream project:** Tech Reborn / RebornCore `5.8.15`
- **License:** MIT, with upstream and port-specific copyright notices retained
