package com.muayfight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.muayfight.Knuckle;
import com.muayfight.MuayFight;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** สนับมือ 3 มิติที่นิ้วทั้งสองข้าง */
public class KnuckleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation GOLD = new ResourceLocation(MuayFight.ID, "textures/entity/knuckle_gold.png");
    private static final ResourceLocation SILVER = new ResourceLocation(MuayFight.ID, "textures/entity/knuckle_silver.png");

    private final ModelPart model = create();

    public KnuckleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** แผ่นสี่เหลี่ยมแบนนูนครอบนิ้ว (ปลายหมัด y = 6, หน้า z = -2) */
    private static ModelPart create() {
        CubeListBuilder c = CubeListBuilder.create();
        box(c, -2.15F, 4.9F, -2.5F, 4.3F, 1.1F, 0.5F);
        box(c, -2.15F, 6.0F, -2.5F, 4.3F, 0.55F, 2.2F);
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("knuckle", c, PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot();
    }

    private static void box(CubeListBuilder c, float x, float y, float z, float w, float h, float d) {
        c.texOffs(0, 0).addBox(x, y, z, w, h, d);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        int type = Knuckle.get(player);
        if (type == Knuckle.NONE || player.isInvisible()) return;
        boolean slim = "slim".equals(player.getModelName());
        draw(pose, buffer, light, getParentModel().rightArm, slim ? -0.5F : -1F, slim, type, ageInTicks);
        draw(pose, buffer, light, getParentModel().leftArm, slim ? 0.5F : 1F, slim, type, ageInTicks + 11.3F);
    }

    /** ประกายวิบวับเล็ก ๆ บนหน้าสนับมือ แต่ละจุดกระพริบคนละจังหวะ */
    private static void sparkle(PoseStack pose, VertexConsumer vc, int type, float age) {
        float r = type == Knuckle.GOLDEN ? 1F : 0.85F;
        float g = type == Knuckle.GOLDEN ? 0.9F : 0.93F;
        float b = type == Knuckle.GOLDEN ? 0.45F : 1F;
        for (int i = 0; i < 4; i++) {
            float cycle = age * 0.11F + i * 0.27F;
            float phase = cycle % 1F;
            if (phase > 0.45F) continue;
            float glint = (float) Math.sin(Math.PI * phase / 0.45F);
            int round = (int) cycle;
            float x = (-1.7F + ((round * 7 + i * 3) % 10) * 0.37F) / 16F;
            boolean front = (round + i) % 2 == 0;
            float y = (front ? 5.0F + ((round + i * 5) % 4) * 0.3F : 6.62F) / 16F;
            float z = (front ? -2.56F : -2.2F + ((round + i) % 4) * 0.5F) / 16F;
            float size = 0.75F * glint / 16F;
            float thin = size * 0.16F;
            Matrix4f m = pose.last().pose();
            // ดาว 4 แฉก บนระนาบของผิวที่มันติดอยู่
            float[] c = {x, y, z};
            float[] u = {1, 0, 0};
            float[] v = front ? new float[]{0, 1, 0} : new float[]{0, 0, 1};
            Glow.quad(vc, m, r, g, b, glint, at(c, u, size, v, 0), at(c, u, 0, v, thin), at(c, u, -size, v, 0), at(c, u, 0, v, -thin));
            Glow.quad(vc, m, r, g, b, glint, at(c, u, 0, v, size), at(c, u, thin, v, 0), at(c, u, 0, v, -size), at(c, u, -thin, v, 0));
        }
    }

    private static float[] at(float[] c, float[] u, float a, float[] v, float b) {
        return new float[]{c[0] + u[0] * a + v[0] * b, c[1] + u[1] * a + v[1] * b, c[2] + u[2] * a + v[2] * b};
    }

    private void draw(PoseStack pose, MultiBufferSource buffer, int light, ModelPart arm, float center, boolean slim,
                      int type, float age) {
        ModelPart lower = arm.getChild(FightPlayerModel.LOWER);
        pose.pushPose();
        arm.translateAndRotate(pose);
        lower.translateAndRotate(pose);
        // ไม่ให้สนับมือยืดตามแขน แต่เลื่อนไปอยู่ปลายหมัด
        float stretch = lower.yScale;
        pose.scale(1F, 1F / stretch, 1F);
        pose.translate(center / 16F, 6F * (stretch - 1F) / 16F, 0F);
        if (slim) pose.scale(0.8F, 1F, 1F);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(type == Knuckle.GOLDEN ? GOLD : SILVER));
        model.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        sparkle(pose, buffer.getBuffer(RenderType.lightning()), type, age);
        pose.popPose();
    }
}
