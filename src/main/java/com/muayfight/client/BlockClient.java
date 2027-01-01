package com.muayfight.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.muayfight.BlockGuard;
import com.muayfight.FightItem;
import com.muayfight.MuayFight;
import com.muayfight.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** ปุ่ม F (การ์ด) และแถบพลังการ์ด */
@Mod.EventBusSubscriber(modid = MuayFight.ID, value = Dist.CLIENT)
public class BlockClient {
    static final KeyMapping KEY = new KeyMapping("key.muayfight.block", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F, "key.categories.muayfight");

    private static boolean wasDown, blocking;
    private static float hp = BlockGuard.MAX;

    public static void receive(int entityId, boolean isBlocking, float value) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entityId) instanceof Player player)) return;
        FightAnimator.setBlocking(entityId, isBlocking);
        if (player == mc.player) {
            blocking = isBlocking;
            hp = value;
        }
    }

    static boolean blocking() {
        return blocking;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        boolean holding = mc.player != null && mc.player.getMainHandItem().getItem() instanceof FightItem;
        if (event.phase == TickEvent.Phase.START) {
            // ถือไอเทมของมอดอยู่: ปุ่ม F ใช้การ์ด ไม่สลับมือ
            if (holding && mc.options.keySwapOffhand.same(KEY)) {
                while (mc.options.keySwapOffhand.consumeClick()) {
                }
            }
            return;
        }
        if (mc.player == null) {
            wasDown = blocking = false;
            hp = BlockGuard.MAX;
            return;
        }
        boolean down = holding && mc.screen == null && KEY.isDown();
        if (down != wasDown) {
            wasDown = down;
            Network.sendBlockKey(down);
        }
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || (!blocking && hp >= BlockGuard.MAX)) return;
        GuiGraphics g = event.getGuiGraphics();
        int x = mc.getWindow().getGuiScaledWidth() / 2 - 40;
        int y = mc.getWindow().getGuiScaledHeight() / 2 + 32;
        g.fill(x - 1, y - 1, x + 81, y + 5, 0xAA000000);
        g.fill(x, y, x + (int) (80 * hp / BlockGuard.MAX), y + 4, hp > 15 ? 0xFF55CCFF : 0xFFFF5555);
        g.drawCenteredString(mc.font, (int) Math.ceil(hp) + "/" + (int) BlockGuard.MAX, x + 40, y + 7, 0xFFFFFF);
    }
}
