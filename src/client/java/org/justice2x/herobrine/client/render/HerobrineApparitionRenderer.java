package org.justice2x.herobrine.client.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.client.render.state.HerobrineApparitionRenderState;
import org.justice2x.herobrine.entity.HerobrineApparitionEntity;

@Environment(EnvType.CLIENT)
public class HerobrineApparitionRenderer extends BipedEntityRenderer<HerobrineApparitionEntity, HerobrineApparitionRenderState, BipedEntityModel<HerobrineApparitionRenderState>> {

    private static final Identifier TEXTURE = Identifier.of(Herobrine.MOD_ID, "textures/entity/herobrine.png");

    public HerobrineApparitionRenderer(EntityRendererFactory.Context context) {
        super(context, new BipedEntityModel<>(context.getPart(EntityModelLayers.PLAYER)), 0.0f);
    }

    @Override
    public HerobrineApparitionRenderState createRenderState() {
        return new HerobrineApparitionRenderState();
    }

    @Override
    public void updateRenderState(HerobrineApparitionEntity entity, HerobrineApparitionRenderState state, float tickDelta) {
        super.updateRenderState(entity, state, tickDelta);
        state.apparitionAlpha = entity.getOpacity(tickDelta);
    }

    @Override
    protected RenderLayer getRenderLayer(HerobrineApparitionRenderState state, boolean showBody, boolean translucent, boolean showOutline) {
        return RenderLayer.getEntityTranslucent(getTexture(state));
    }

    @Override
    protected int getMixColor(HerobrineApparitionRenderState state) {
        int alpha = Math.max(8, (int) (state.apparitionAlpha * 255.0f)) & 0xFF;
        return (alpha << 24) | 0x00FFFFFF;
    }

    @Override
    public Identifier getTexture(HerobrineApparitionRenderState state) {
        return TEXTURE;
    }
}
