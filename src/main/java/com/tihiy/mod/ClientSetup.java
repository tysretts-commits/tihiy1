package com.tihiy.mod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TihiyMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    /** Физическая клавиша Z, на русской раскладке «Я». */
    public static final net.minecraft.client.KeyMapping PHONE_KEY = new net.minecraft.client.KeyMapping(
            "key.tihiy.phone", 90, "key.categories.misc");

    @SubscribeEvent
    public static void keys(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(PHONE_KEY);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TihiyMod.TIHIY.get(), Renderer::new);
    }

    @SubscribeEvent
    public static void overlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("goal_map", (gui, graphics, partialTick, width, height) ->
                ClientHud.render(graphics, width, height));
    }

    static class Renderer extends HumanoidMobRenderer<TihiyEntity, PlayerModel<TihiyEntity>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(TihiyMod.ID, "textures/entity/tihiy.png");

        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new TihiyModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
            addLayer(new Eyes(this));
        }

        static class Eyes extends net.minecraft.client.renderer.entity.layers.EyesLayer<TihiyEntity, PlayerModel<TihiyEntity>> {
            private static final net.minecraft.client.renderer.RenderType TYPE = net.minecraft.client.renderer.RenderType
                    .eyes(new ResourceLocation(TihiyMod.ID, "textures/entity/tihiy_eyes.png"));

            Eyes(net.minecraft.client.renderer.entity.RenderLayerParent<TihiyEntity, PlayerModel<TihiyEntity>> parent) {
                super(parent);
            }

            @Override
            public net.minecraft.client.renderer.RenderType renderType() {
                return TYPE;
            }
        }

        @Override
        public ResourceLocation getTextureLocation(TihiyEntity entity) {
            return TEXTURE;
        }
    }
}
