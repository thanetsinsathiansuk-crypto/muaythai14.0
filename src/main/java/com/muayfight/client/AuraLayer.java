package com.muayfight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.muayfight.Form;
import com.muayfight.MuayFight;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** ตัวสีม่วง + เส้นเลือดม่วงเข้มเมื่อแปลงร่าง */
public class AuraLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation VEINS = new ResourceLocation(MuayFight.ID, "textures/entity/veins.png");

    public AuraLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        FormClient.Data d = FormClient.FORMS.get(player.getId());
        if (d == null || d.state == Form.CHARGING || player.isInvisible()) return;
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        float pulse = 0.5F + 0.5F * (float) Math.sin(ageInTicks * 0.2F);

        // ย้อมม่วงด้วยสกินของตัวเอง จึงไม่ล้นส่วนโปร่งใส
        model.renderToBuffer(pose, buffer.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())),
                light, OverlayTexture.NO_OVERLAY, 0.55F, 0.18F, 0.95F, 0.6F);

        ModelPart[] outer = {model.hat, model.jacket, model.leftSleeve, model.rightSleeve, model.leftPants, model.rightPants};
        boolean[] visible = new boolean[outer.length];
        for (int i = 0; i < outer.length; i++) {
            visible[i] = outer[i].visible;
            outer[i].visible = false;
        }
        model.renderToBuffer(pose, buffer.getBuffer(RenderType.entityTranslucentEmissive(VEINS)),
                light, OverlayTexture.NO_OVERLAY, 0.8F + 0.2F * pulse, 0.6F + 0.4F * pulse, 1F, 0.95F);
        for (int i = 0; i < outer.length; i++) outer[i].visible = visible[i];
    }
}
