package reborncore.forge;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.client.MinecraftClient;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import reborncore.client.RebornFluidRenderManager;
import reborncore.client.gui.config.elements.GuiSpriteAtlasHolder;
import reborncore.RebornCore;
import reborncore.RebornCoreClient;
import reborncore.client.StackToolTipHandler;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.block.entity.BlockEntity;
import reborncore.forge.api.blockentity.UnloadHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import reborncore.client.ItemStackRenderer;
import reborncore.client.BlockOutlineRenderer;

@Mod.EventBusSubscriber(modid = RebornCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RebornCoreClientForge {
    private RebornCoreClientForge() {
    }

    @SubscribeEvent
    public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
        RebornFluidRenderManager.registerReloadListener(event);

        // Register the RebornCore GUI atlas through Forge's supported client
        // reload-listener event. This event fires during Minecraft construction
        // before the initial resource reload, so the atlas is ready before any
        // RebornCore configuration screen can request its sprites.
        ensureGuiAtlasHolder();
        event.registerReloadListener(GuiSpriteAtlasHolder.INSTANCE);
    }

    private static void ensureGuiAtlasHolder() {
        if (GuiSpriteAtlasHolder.INSTANCE == null && MinecraftClient.getInstance() != null) {
            GuiSpriteAtlasHolder.INSTANCE = new GuiSpriteAtlasHolder(MinecraftClient.getInstance().getTextureManager());
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ensureGuiAtlasHolder();
            MinecraftForge.EVENT_BUS.addListener(RebornCoreClientForge::onItemTooltip);
            MinecraftForge.EVENT_BUS.addListener(RebornCoreClientForge::onClientChunkUnload);
            MinecraftForge.EVENT_BUS.addListener((RenderHighlightEvent.Block highlight) -> new BlockOutlineRenderer().onBlockOutline(highlight));
            MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post guiEvent) -> new ItemStackRenderer().onHudRender(guiEvent.getGuiGraphics(), guiEvent.getPartialTick()));
            new RebornCoreClient().onInitializeClient();
        });
    }


    private static void onItemTooltip(ItemTooltipEvent event) {
        new StackToolTipHandler().getTooltip(event.getItemStack(), event.getToolTip());
        new techreborn.client.events.StackToolTipHandler().getTooltip(event.getItemStack(), event.getToolTip());
    }

    private static void onClientChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientWorld && event.getChunk() instanceof WorldChunk chunk) {
            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (blockEntity instanceof UnloadHandler unloadHandler) {
                    unloadHandler.onUnload();
                }
            }
        }
    }
}
