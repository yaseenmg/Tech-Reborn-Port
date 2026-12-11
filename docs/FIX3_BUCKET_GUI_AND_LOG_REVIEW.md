# Fix 3: Fluid-Bucket Transforms and GUI Shutdown Guard

**Record type:** Historical change note  
**Port version recorded:** `5.8.15-forge.0.2.0`

This note records the scope of the Fix 3 source change. It is not a statement that the full project was built or runtime-tested as part of that change.

- Forge `forge:fluid_container` fluid-bucket models now inherit from `forge:item/bucket`, using Forge's standard bucket item transforms rather than an untransformed loader model.
- The client GUI atlas holder is initialized during both client setup and reload-listener registration.
- `GuiBase.getSprite` checks for a missing holder/client and falls back to the vanilla block atlas during shutdown rendering.
- The port version was set to `5.8.15-forge.0.2.0` so the build can be identified in the game log.

Static JSON validation was performed for this patch. The patch record does not claim that a Gradle build or runtime test was completed in that environment.
