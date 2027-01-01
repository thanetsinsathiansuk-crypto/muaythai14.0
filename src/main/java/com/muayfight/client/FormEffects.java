package com.muayfight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.muayfight.Form;
import com.muayfight.Height;
import com.muayfight.MuayFight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;

/** เอฟเฟกต์แปลงร่าง 3 มิติ: ควันม่วง เส้นพลังหมุนวน คลื่นพื้น เศษหิน หนามแสง */
@Mod.EventBusSubscriber(modid = MuayFight.ID, value = Dist.CLIENT)
public class FormEffects {
    private static final ResourceLocation WHITE = new ResourceLocation(MuayFight.ID, "textures/entity/white.png");
    private static final ResourceLocation SMOKE = new ResourceLocation(MuayFight.ID, "textures/entity/smoke.png");
    private static final int FADE = 30; // เอฟเฟกต์ระเบิดจางหมดใน 2 วินาทีหลังแปลงเสร็จ

    /** เลขสุ่มคงที่ 0..1 จากลำดับ (เอฟเฟกต์ไม่กระพริบมั่ว) */
    private static float rnd(int i, int salt) {
        double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || FormClient.FORMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        for (Map.Entry<Integer, FormClient.Data> entry : FormClient.FORMS.entrySet()) {
            if (!(mc.level.getEntity(entry.getKey()) instanceof Player player) || player.isInvisible()) continue;
            FormClient.Data d = entry.getValue();
            Vec3 base = player.getPosition(partial);
            float age = d.age + partial;
            float size = Math.max(1F, Height.yScale(player));
            boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();

            // ---- ชั้นทึบกึ่งโปร่ง ----
            RenderType solid = RenderType.entityTranslucentEmissive(WHITE);
            VertexConsumer vc = buffer.getBuffer(solid);
            if (d.state == Form.CHARGING) {
                new ChargeEffects(vc, m, n, false).draw(base, age, clamp(age / Form.CHARGE), size, firstPerson ? 0.3F : 1F);
                rings(vc, m, n, base, age, size * 1.2F, 0.5F);
            } else if (d.state == Form.TRANSFORM && age < Form.BURST + FADE) {
                float fade = 1 - clamp((age - Form.BURST) / FADE);
                ribbons(vc, m, n, base, age + Form.CHARGE, size * 1.25F, fade, false);
                spikes(vc, m, n, base, age, size, fade, false);
                strands(vc, m, n, base, age, size, fade);
                rings(vc, m, n, base, age * 2F, size * 1.8F, 0.6F * fade);
                debris(vc, m, n, base, age + Form.CHARGE, size * 1.5F, fade);
            }
            buffer.endBatch(solid);

            // ---- ควันม่วง (หันหากล้อง) ----
            RenderType smokeType = RenderType.entityTranslucentEmissive(SMOKE);
            vc = buffer.getBuffer(smokeType);
            Vec3 look = new Vec3(event.getCamera().getLookVector());
            Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = side.cross(look).normalize();
            if (d.state == Form.TRANSFORM && age < Form.BURST + FADE) {
                smoke(vc, m, n, base, side, up, age + 8, size * 1.5F,
                        (firstPerson ? 0.1F : 0.65F) * (1 - clamp((age - Form.BURST) / FADE)));
            }
            buffer.endBatch(smokeType);

            // ---- ชั้นเรืองแสง ----
            vc = buffer.getBuffer(RenderType.lightning());
            if (d.state == Form.CHARGING) {
                new ChargeEffects(vc, m, n, true).draw(base, age, clamp(age / Form.CHARGE), size, firstPerson ? 0.3F : 1F);
                core(vc, m, base, age, size * 1.2F, clamp(age / Form.CHARGE));
            } else if (d.state == Form.TRANSFORM && age < Form.BURST + FADE) {
                float fade = 1 - clamp((age - Form.BURST) / FADE);
                spikes(vc, m, n, base, age, size, fade, true);
                ribbons(vc, m, n, base, age + Form.CHARGE, size * 1.25F, fade, true);
                core(vc, m, base, age, size * 1.6F, fade);
            }
            buffer.endBatch(RenderType.lightning());
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             float r, float g, float bl, float alpha) {
        if (alpha <= 0.01F) return;
        vertex(vc, m, n, a, 0, 0, r, g, bl, alpha);
        vertex(vc, m, n, b, 1, 0, r, g, bl, alpha);
        vertex(vc, m, n, c, 1, 1, r, g, bl, alpha);
        vertex(vc, m, n, d, 0, 1, r, g, bl, alpha);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p, float u, float v,
                               float r, float g, float b, float a) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(n, 0, 1, 0).endVertex();
    }

    private static void glow(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             float r, float g, float bl, float alpha) {
        if (alpha <= 0.01F) return;
        Glow.quad(vc, m, r, g, bl, alpha, f(a), f(b), f(c), f(d));
    }

    private static float[] f(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }

    private static Vec3 polar(Vec3 base, double angle, double radius, double y) {
        return base.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    /** เส้นพลังโค้งหมุนรอบตัว เรียวหัวเรียวท้าย */
    private static void ribbons(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, float age, float size,
                                float strength, boolean glowing) {
        if (strength <= 0) return;
        for (int i = 0; i < 14; i++) {
            double spin = age * (0.18 + rnd(i, 1) * 0.14) + rnd(i, 2) * Math.PI * 2;
            double radius = (0.9 + rnd(i, 3) * 1.5) * size;
            double height = (0.1 + rnd(i, 4) * 1.8) * size;
            double tilt = (rnd(i, 5) - 0.5) * 1.8 * size;
            int parts = 18;
            for (int s = 0; s < parts; s++) {
                double u0 = (double) s / parts, u1 = (double) (s + 1) / parts;
                double a0 = spin + u0 * 3.4, a1 = spin + u1 * 3.4;
                double y0 = height + Math.sin(u0 * Math.PI + i) * tilt * 0.5 + u0 * tilt * 0.6;
                double y1 = height + Math.sin(u1 * Math.PI + i) * tilt * 0.5 + u1 * tilt * 0.6;
                double w0 = Math.sin(u0 * Math.PI) * 0.17 * size, w1 = Math.sin(u1 * Math.PI) * 0.17 * size;
                if (glowing) {
                    glow(vc, m, polar(base, a0, radius, y0 + w0 * 0.25), polar(base, a1, radius, y1 + w1 * 0.25),
                            polar(base, a1, radius, y1 - w1 * 0.1), polar(base, a0, radius, y0 - w0 * 0.1),
                            0.55F, 0.12F, 1F, 0.5F * strength);
                } else {
                    quad(vc, m, n, polar(base, a0, radius, y0 + w0), polar(base, a1, radius, y1 + w1),
                            polar(base, a1, radius, y1 - w1), polar(base, a0, radius, y0 - w0),
                            0.17F, 0.02F, 0.42F, 0.82F * strength);
                }
            }
        }
    }

    /** คลื่นฝุ่นที่พื้น ขยายออกเป็นระลอก */
    private static void rings(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, float age, float size, float strength) {
        for (int ring = 0; ring < 3; ring++) {
            float t = (age / 16F + ring / 3F) % 1F;
            double r = (0.5 + t * 3.2) * size;
            float alpha = (1 - t) * strength;
            for (int i = 0; i < 36; i++) {
                double a0 = i * Math.PI * 2 / 36, a1 = (i + 1) * Math.PI * 2 / 36;
                quad(vc, m, n, polar(base, a0, r, 0.05), polar(base, a1, r, 0.05),
                        polar(base, a1, r * 0.72, 0.3 * (1 - t) + 0.06), polar(base, a0, r * 0.72, 0.3 * (1 - t) + 0.06),
                        0.62F, 0.57F, 0.7F, alpha);
            }
        }
    }

    /** เศษหินลอยขึ้นจากพื้น */
    private static void debris(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, float age, float size, float strength) {
        for (int i = 0; i < 40; i++) {
            float t = (age / (22F + rnd(i, 6) * 20F) + rnd(i, 7)) % 1F;
            double angle = rnd(i, 8) * Math.PI * 2 + t;
            double radius = (0.6 + rnd(i, 9) * 2.2) * size;
            Vec3 p = polar(base, angle, radius, t * (1.2 + rnd(i, 10) * 1.8) * size);
            double s = (0.03 + rnd(i, 11) * 0.08) * size * (1 - t * 0.5);
            double spin = age * 0.3 + i;
            Vec3 a = new Vec3(Math.cos(spin) * s, Math.sin(spin) * s, 0);
            Vec3 b = new Vec3(0, Math.cos(spin) * s, Math.sin(spin) * s);
            float alpha = clamp(strength * (1 - t) * 1.6F);
            quad(vc, m, n, p.add(a), p.add(b), p.subtract(a), p.subtract(b), 0.08F, 0.05F, 0.11F, alpha);
        }
    }

    /** หนามแสงแหลมพุ่งกระจายจากใต้เท้า */
    private static void spikes(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, float age, float size,
                               float fade, boolean glowing) {
        for (int i = 0; i < 46; i++) {
            float grow = clamp((age - rnd(i, 12) * 6F) / 5F);
            if (grow <= 0) continue;
            double angle = i * 2.39996 + rnd(i, 13) * 0.4;
            double pitch = 0.12 + rnd(i, 14) * 1.15;
            double flicker = 0.85 + 0.15 * Math.sin(age * 1.7 + i);
            double length = (2.2 + rnd(i, 15) * 4.0) * size * grow * flicker * (0.5 + 0.5 * fade);
            double width = (0.12 + rnd(i, 16) * 0.3) * size * (glowing ? 0.45 : 1);
            Vec3 dir = new Vec3(Math.cos(angle) * Math.cos(pitch), Math.sin(pitch), Math.sin(angle) * Math.cos(pitch));
            Vec3 from = base.add(dir.scale(0.25 * size)).add(0, 0.15, 0);
            Vec3 mid = from.add(dir.scale(length * 0.35));
            Vec3 tip = from.add(dir.scale(length));
            Vec3 w = dir.cross(new Vec3(0, 1, 0)).normalize().scale(width);
            if (w.lengthSqr() < 1.0E-6) w = new Vec3(width, 0, 0);
            Vec3 h = dir.cross(w).normalize().scale(width);
            if (glowing) {
                glow(vc, m, from, mid.add(w), tip, mid.subtract(w), 0.78F, 0.3F, 1F, 0.75F * fade);
                glow(vc, m, from, mid.add(h), tip, mid.subtract(h), 0.45F, 0.12F, 1F, 0.6F * fade);
            } else {
                quad(vc, m, n, from, mid.add(w), tip, mid.subtract(w), 0.5F, 0.07F, 0.92F, 0.8F * fade);
                quad(vc, m, n, from, mid.add(h), tip, mid.subtract(h), 0.3F, 0.03F, 0.72F, 0.65F * fade);
            }
        }
    }

    /** เส้นสีเข้มพุ่งขึ้นฟ้าโค้ง ๆ */
    private static void strands(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, float age, float size, float fade) {
        float grow = clamp(age / 10F);
        for (int i = 0; i < 16; i++) {
            double angle = rnd(i, 17) * Math.PI * 2;
            double reach = (1.0 + rnd(i, 18) * 2.6) * size;
            double top = (3.0 + rnd(i, 19) * 5.0) * size * grow;
            Vec3 across = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            for (int s = 0; s < 12; s++) {
                double u0 = s / 12.0, u1 = (s + 1) / 12.0;
                Vec3 p0 = polar(base, angle + Math.sin(u0 * 4 + age * 0.25) * 0.25, reach * Math.sin(u0 * 1.9), top * u0);
                Vec3 p1 = polar(base, angle + Math.sin(u1 * 4 + age * 0.25) * 0.25, reach * Math.sin(u1 * 1.9), top * u1);
                Vec3 w0 = across.scale(0.09 * size * (1 - u0)), w1 = across.scale(0.09 * size * (1 - u1));
                quad(vc, m, n, p0.add(w0), p1.add(w1), p1.subtract(w1), p0.subtract(w0), 0.12F, 0.01F, 0.32F, 0.9F * fade);
            }
        }
    }

    private static void smoke(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 base, Vec3 side, Vec3 up,
                              float age, float size, float strength) {
        if (age <= 0 || strength <= 0) return;
        for (int i = 0; i < 26; i++) {
            float t = (age / (20F + rnd(i, 20) * 16F) + rnd(i, 21) * 0.4F) % 1F;
            double angle = rnd(i, 22) * Math.PI * 2;
            double radius = (0.2 + t * (0.8 + rnd(i, 23) * 1.4)) * size;
            Vec3 c = polar(base, angle, radius, (0.3 + t * (1.4 + rnd(i, 24) * 1.8)) * size);
            double s = (0.35 + t * 0.9) * size;
            float alpha = (float) Math.sin(Math.PI * t) * strength;
            boolean dark = i % 3 == 0;
            quad(vc, m, n, c.add(side.scale(-s)).add(up.scale(s)), c.add(side.scale(s)).add(up.scale(s)),
                    c.add(side.scale(s)).add(up.scale(-s)), c.add(side.scale(-s)).add(up.scale(-s)),
                    dark ? 0.2F : 0.5F, dark ? 0.02F : 0.08F, dark ? 0.45F : 0.92F, alpha);
        }
    }

    /** เสาแสงกลางตัว */
    private static void core(VertexConsumer vc, Matrix4f m, Vec3 base, float age, float size, float strength) {
        for (int i = 0; i < 16; i++) {
            double a0 = i * Math.PI / 8 + age * 0.08, a1 = (i + 1) * Math.PI / 8 + age * 0.08;
            double low = (0.75 + 0.08 * Math.sin(age + i)) * size;
            glow(vc, m, polar(base, a0, low, 0.02), polar(base, a1, low, 0.02),
                    polar(base, a1, low * 0.3, 2.6 * size), polar(base, a0, low * 0.3, 2.6 * size),
                    0.35F, 0.06F, 0.8F, 0.16F * strength);
        }
    }

    /** กล้องสั่นสำหรับคนที่อยู่ใกล้ */
    @SubscribeEvent
    public static void onShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        float shake = 0;
        for (Map.Entry<Integer, FormClient.Data> e : FormClient.FORMS.entrySet()) {
            if (!(mc.level.getEntity(e.getKey()) instanceof Player p) || p.distanceTo(mc.player) > 24) continue;
            FormClient.Data d = e.getValue();
            if (d.state == Form.CHARGING) shake = Math.max(shake, 0.6F * clamp((float) d.age / Form.CHARGE));
            if (d.state == Form.TRANSFORM && d.age < 24) shake = Math.max(shake, 2.5F * (1 - d.age / 24F));
        }
        if (shake <= 0) return;
        float t = mc.player.tickCount + (float) event.getPartialTick();
        event.setPitch(event.getPitch() + (float) Math.sin(t * 2.9F) * shake);
        event.setYaw(event.getYaw() + (float) Math.sin(t * 3.7F) * shake);
        event.setRoll(event.getRoll() + (float) Math.sin(t * 2.3F) * shake);
    }

    /** จอดำวาบตอนแปลงเสร็จ + แถบชาร์จ / เวลาร่าง / คูลดาวน์ */
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GuiGraphics g = event.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        FormClient.Data d = FormClient.FORMS.get(mc.player.getId());
        if (d != null && d.state == Form.TRANSFORM && d.age < 9) {
            int alpha = d.age < 5 ? 235 : 235 - (d.age - 4) * 45;
            g.fill(0, 0, w, h, Math.max(0, alpha) << 24);
        }
        if (mc.options.hideGui) return;
        String text = null;
        if (d != null && d.state == Form.CHARGING) {
            int filled = (int) (100 * clamp((float) d.age / Form.CHARGE));
            g.fill(w / 2 - 51, h / 2 + 19, w / 2 + 51, h / 2 + 26, 0xAA000000);
            g.fill(w / 2 - 50, h / 2 + 20, w / 2 - 50 + filled, h / 2 + 25, 0xFFA040FF);
        } else if (d != null) {
            int sec = d.left / 20;
            text = String.format("%d:%02d", sec / 60, sec % 60);
        } else if (FormClient.cooldown > 0) {
            text = "CD " + (FormClient.cooldown / 20 + 1) + "s";
        }
        if (text != null) g.drawString(mc.font, text, 6, h - 14, d != null ? 0xC070FF : 0xAAAAAA);
    }
}
