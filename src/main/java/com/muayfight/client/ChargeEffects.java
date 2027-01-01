package com.muayfight.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** เอฟเฟกต์ตอนกด R ค้าง: รูปทรง 3 มิติทั้งหมด (ท่อ ผลึก ลูกบาศก์ ทรงกลม) ไม่มีภาพแบน */
final class ChargeEffects {
    private final VertexConsumer vc;
    private final Matrix4f m;
    private final Matrix3f n;
    private final boolean glowing; // true = ชั้นแสง, false = ชั้นเนื้อสี

    ChargeEffects(VertexConsumer vc, Matrix4f m, Matrix3f n, boolean glowing) {
        this.vc = vc;
        this.m = m;
        this.n = n;
        this.glowing = glowing;
    }

    private static float rnd(int i, int salt) {
        double v = Math.sin(i * 91.7 + salt * 269.5) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** age = tick ที่กดค้างมาแล้ว, p = ความคืบหน้า 0..1 */
    void draw(Vec3 base, float age, float p, float size, float alpha) {
        Vec3 chest = base.add(0, 1.1 * size, 0);
        vortex(base, age, p, size, alpha);
        cracks(base, age, p, size, alpha);
        rocks(base, age, p, size, alpha);
        shards(chest, age, p, size, alpha);
        inflow(chest, age, p, size, alpha);
        bolts(base, age, p, size, alpha);
        crystals(base, age, p, size, alpha);
        if (glowing) {
            sphere(chest, (1.15 + 0.12 * Math.sin(age * 0.8)) * size * (0.4 + 0.6 * p), age * 0.07,
                    0.45F, 0.08F, 0.95F, 0.07F * alpha * p);
        } else {
            smoke(base, age, p, size, alpha);
        }
    }

    // ---------- เส้นพลังเกลียวพายุ (ท่อ 3 มิติ) ----------
    private void vortex(Vec3 base, float age, float p, float size, float alpha) {
        float grow = clamp(age / 16F);
        for (int i = 0; i < 12; i++) {
            double spin = age * (0.22 + rnd(i, 1) * 0.16) + i * Math.PI / 6;
            double rise = (age * (0.018 + rnd(i, 2) * 0.02) + rnd(i, 3)) % 1.0;
            Vec3 last = null;
            for (int s = 0; s <= 14; s++) {
                double u = s / 14.0;
                double a = spin + u * 4.2;
                double r = (0.7 + u * (0.9 + p * 1.1) + rnd(i, 4) * 0.5) * size;
                Vec3 at = base.add(Math.cos(a) * r, (rise * 1.6 + u * 1.5) * size, Math.sin(a) * r);
                if (last != null) {
                    double w = Math.sin(u * Math.PI) * 0.09 * size * (0.5 + p) * grow;
                    if (glowing) tube(last, at, w * 0.45, w * 0.45, 0.65F, 0.2F, 1F, 0.75F * alpha);
                    else tube(last, at, w, w, 0.16F, 0.01F, 0.4F, 0.85F * alpha);
                }
                last = at;
            }
        }
    }

    // ---------- พื้นแตกเป็นร่องแสง ----------
    private void cracks(Vec3 base, float age, float p, float size, float alpha) {
        for (int i = 0; i < 14; i++) {
            double angle = i * Math.PI * 2 / 14 + rnd(i, 5) * 0.4;
            Vec3 last = base.add(0, 0.04, 0);
            int parts = (int) (7 * clamp(p * 1.4F - rnd(i, 6) * 0.3F));
            for (int s = 1; s <= parts; s++) {
                double a = angle + (rnd(i * 13 + s, 7) - 0.5) * 0.7;
                Vec3 at = base.add(Math.cos(a) * s * 0.48 * size, 0.04, Math.sin(a) * s * 0.48 * size);
                double w = 0.085 * size * (1 - s / 9.0);
                if (glowing) tube(last, at, w * 0.6, w * 0.4, 0.75F, 0.25F, 1F, 0.9F * alpha);
                else tube(last, at, w * 1.5, w, 0.05F, 0F, 0.12F, 0.95F * alpha);
                last = at;
            }
        }
    }

    // ---------- ก้อนหินลอยขึ้น ----------
    private void rocks(Vec3 base, float age, float p, float size, float alpha) {
        if (glowing) return;
        for (int i = 0; i < 34; i++) {
            float start = rnd(i, 8) * 35F;
            float t = clamp((age - start) / 30F);
            if (t <= 0) continue;
            double angle = rnd(i, 9) * Math.PI * 2 + age * 0.015;
            double radius = (1.0 + rnd(i, 10) * 3.2) * size;
            double height = t * (0.3 + rnd(i, 11) * 2.4) * size + Math.sin(age * 0.18 + i) * 0.08;
            double s = (0.06 + rnd(i, 12) * 0.17) * size;
            Vec3 c = base.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
            cube(c, s, age * 0.09 + i, age * 0.06 + i * 2, 0.23F, 0.17F, 0.28F, alpha);
        }
    }

    // ---------- ผลึกโคจรรอบตัว ----------
    private void shards(Vec3 chest, float age, float p, float size, float alpha) {
        float grow = clamp((age - 8) / 18F);
        if (grow <= 0) return;
        for (int i = 0; i < 22; i++) {
            double a = age * (0.09 + rnd(i, 13) * 0.14 + p * 0.08) * (i % 2 == 0 ? 1 : -1) + rnd(i, 14) * 6.28;
            double r = (1.25 + rnd(i, 15) * 1.5) * size * (1.15 - 0.35 * p);
            double y = (rnd(i, 16) - 0.45) * 2.2 * size + Math.sin(age * 0.15 + i) * 0.15;
            Vec3 c = chest.add(Math.cos(a) * r, y, Math.sin(a) * r);
            double w = (0.07 + rnd(i, 17) * 0.09) * size * grow;
            if (glowing) octahedron(c, w * 1.5, w * 4.2, age * 0.2 + i, 0.6F, 0.18F, 1F, 0.35F * alpha);
            else octahedron(c, w, w * 3.2, age * 0.2 + i, 0.55F, 0.12F, 0.95F, 0.95F * alpha);
        }
    }

    // ---------- ลูกพลังพุ่งเข้าหาอก ----------
    private void inflow(Vec3 chest, float age, float p, float size, float alpha) {
        for (int i = 0; i < 30; i++) {
            float t = (age / (11F + rnd(i, 18) * 9F) + rnd(i, 19)) % 1F;
            double a = rnd(i, 20) * Math.PI * 2;
            double pitch = (rnd(i, 21) - 0.3) * 2.0;
            Vec3 dir = new Vec3(Math.cos(a) * Math.cos(pitch), Math.sin(pitch), Math.sin(a) * Math.cos(pitch));
            double dist = (1 - t) * (1 - t) * 4.8 * size + 0.35;
            Vec3 head = chest.add(dir.scale(dist));
            Vec3 tail = chest.add(dir.scale(dist + 0.8 * t * size + 0.1));
            float a1 = clamp(t * 2) * alpha * clamp(0.35F + p);
            double w = 0.045 * size;
            if (glowing) {
                tube(head, tail, w, 0, 0.8F, 0.4F, 1F, a1);
                octahedron(head, w * 1.6, w * 1.6, age * 0.4 + i, 0.9F, 0.65F, 1F, a1);
            }
        }
    }

    // ---------- สายฟ้าม่วง ----------
    private void bolts(Vec3 base, float age, float p, float size, float alpha) {
        int frame = (int) (age / 2);
        int count = (int) (2 + p * 9);
        for (int i = 0; i < count; i++) {
            int seed = i * 31 + frame * 7;
            double a = rnd(seed, 22) * Math.PI * 2;
            Vec3 from = base.add(Math.cos(a) * (1.6 + rnd(seed, 23) * 2) * size, 0.05, Math.sin(a) * (1.6 + rnd(seed, 23) * 2) * size);
            Vec3 to = base.add((rnd(seed, 24) - 0.5) * size, (0.5 + rnd(seed, 25) * 1.6) * size, (rnd(seed, 26) - 0.5) * size);
            Vec3 last = from;
            for (int s = 1; s <= 7; s++) {
                Vec3 at = from.lerp(to, s / 7.0);
                if (s < 7) {
                    at = at.add((rnd(seed + s, 27) - 0.5) * 0.65 * size, (rnd(seed + s, 28) - 0.2) * 0.65 * size,
                            (rnd(seed + s, 29) - 0.5) * 0.65 * size);
                }
                double w = 0.028 * size * (0.6 + p);
                if (glowing) {
                    tube(last, at, w, w, 0.9F, 0.7F, 1F, 0.95F * alpha);
                    tube(last, at, w * 2.8, w * 2.8, 0.5F, 0.08F, 1F, 0.22F * alpha);
                }
                last = at;
            }
        }
    }

    // ---------- เสาผลึกแทงขึ้นจากพื้น ----------
    private void crystals(Vec3 base, float age, float p, float size, float alpha) {
        for (int i = 0; i < 18; i++) {
            float grow = clamp((age - 14 - rnd(i, 30) * 32F) / 8F);
            if (grow <= 0) continue;
            double a = i * 2.39996;
            double r = (1.7 + rnd(i, 31) * 2.0) * size;
            Vec3 from = base.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            double h = (0.6 + rnd(i, 32) * 1.7) * size * grow;
            Vec3 tip = from.add(Math.cos(a) * h * 0.35, h, Math.sin(a) * h * 0.35); // เอียงออกนอก
            double w = (0.12 + rnd(i, 33) * 0.13) * size;
            if (glowing) tube(from, tip, w * 1.35, 0, 0.5F, 0.1F, 0.95F, 0.28F * alpha);
            else tube(from, tip, w, 0, 0.3F, 0.03F, 0.62F, 0.96F * alpha);
        }
    }

    // ---------- ควันเป็นก้อนทรงกลม 3 มิติ ----------
    private void smoke(Vec3 base, float age, float p, float size, float alpha) {
        for (int i = 0; i < 22; i++) {
            float t = (age / (22F + rnd(i, 34) * 14F) + rnd(i, 35)) % 1F;
            double a = rnd(i, 36) * Math.PI * 2 + age * 0.03;
            double r = (0.4 + t * 2.4) * size;
            Vec3 c = base.add(Math.cos(a) * r, (0.15 + t * (0.6 + rnd(i, 37) * 2.0)) * size, Math.sin(a) * r);
            float fade = (float) Math.sin(Math.PI * t) * alpha * (0.25F + 0.2F * p);
            boolean dark = i % 3 == 0;
            sphere(c, (0.14 + t * 0.4) * size, i + age * 0.02,
                    dark ? 0.12F : 0.4F, dark ? 0.01F : 0.07F, dark ? 0.28F : 0.8F, fade);
        }
    }

    // ---------- รูปทรงพื้นฐาน ----------
    private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float bl, float alpha) {
        if (alpha <= 0.01F) return;
        if (glowing) {
            Glow.quad(vc, m, r, g, bl, alpha, f(a), f(b), f(c), f(d));
            return;
        }
        // แรเงาตามทิศของผิว ให้เห็นเป็นก้อน 3 มิติ
        Vec3 normal = b.subtract(a).cross(d.subtract(a)).normalize();
        float light = 0.6F + 0.55F * (float) Math.abs(normal.x * 0.35 + normal.y * 0.85 + normal.z * 0.4);
        vertex(a, r * light, g * light, bl * light, alpha);
        vertex(b, r * light, g * light, bl * light, alpha);
        vertex(c, r * light, g * light, bl * light, alpha);
        vertex(d, r * light, g * light, bl * light, alpha);
    }

    private void vertex(Vec3 p, float r, float g, float b, float a) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color(Math.min(1, r), Math.min(1, g), Math.min(1, b), a).uv(0.5F, 0.5F)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .uv2(15728880).normal(n, 0, 1, 0).endVertex();
    }

    private static float[] f(Vec3 v) {
        return new float[]{(float) v.x, (float) v.y, (float) v.z};
    }

    /** ท่อหน้าตัดสี่เหลี่ยม */
    private void tube(Vec3 from, Vec3 to, double w0, double w1, float r, float g, float b, float alpha) {
        Vec3 dir = to.subtract(from).normalize();
        Vec3 side = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(dir).normalize();
        Vec3[] ring = {side, up, side.scale(-1), up.scale(-1)};
        for (int i = 0; i < 4; i++) {
            Vec3 a = ring[i], c = ring[(i + 1) % 4];
            face(from.add(a.scale(w0)), to.add(a.scale(w1)), to.add(c.scale(w1)), from.add(c.scale(w0)), r, g, b, alpha);
        }
    }

    private void octahedron(Vec3 c, double width, double height, double spin, float r, float g, float b, float alpha) {
        Vec3 top = c.add(0, height, 0), bottom = c.add(0, -height, 0);
        for (int i = 0; i < 4; i++) {
            double a0 = spin + i * Math.PI / 2, a1 = a0 + Math.PI / 2;
            Vec3 p0 = c.add(Math.cos(a0) * width, 0, Math.sin(a0) * width);
            Vec3 p1 = c.add(Math.cos(a1) * width, 0, Math.sin(a1) * width);
            face(top, p0, p1, top, r, g, b, alpha);
            face(bottom, p1, p0, bottom, r, g, b, alpha);
        }
    }

    private void cube(Vec3 c, double s, double yaw, double tilt, float r, float g, float b, float alpha) {
        Vec3 x = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3 z = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 y = new Vec3(0, Math.cos(tilt), 0).add(z.scale(Math.sin(tilt)));
        z = z.scale(Math.cos(tilt)).add(0, -Math.sin(tilt), 0);
        x = x.scale(s);
        y = y.scale(s);
        z = z.scale(s);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            v[i] = c.add(x.scale((i & 1) == 0 ? -1 : 1)).add(y.scale((i & 2) == 0 ? -1 : 1)).add(z.scale((i & 4) == 0 ? -1 : 1));
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] q : faces) face(v[q[0]], v[q[1]], v[q[2]], v[q[3]], r, g, b, alpha);
    }

    private void sphere(Vec3 c, double radius, double spin, float r, float g, float b, float alpha) {
        for (int lat = 0; lat < 6; lat++) {
            double t0 = -Math.PI / 2 + lat * Math.PI / 6, t1 = t0 + Math.PI / 6;
            for (int lon = 0; lon < 10; lon++) {
                double a0 = spin + lon * Math.PI / 5, a1 = a0 + Math.PI / 5;
                face(point(c, radius, t0, a0), point(c, radius, t1, a0), point(c, radius, t1, a1),
                        point(c, radius, t0, a1), r, g, b, alpha);
            }
        }
    }

    private static Vec3 point(Vec3 c, double radius, double lat, double lon) {
        return c.add(Math.cos(lat) * Math.cos(lon) * radius, Math.sin(lat) * radius, Math.cos(lat) * Math.sin(lon) * radius);
    }
}
