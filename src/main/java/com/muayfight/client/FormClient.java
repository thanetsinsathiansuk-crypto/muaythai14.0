package com.muayfight.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.muayfight.Anim;
import com.muayfight.Form;
import com.muayfight.MuayFight;
import com.muayfight.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/** สถานะการแปลงร่างฝั่ง client และปุ่ม R */
@Mod.EventBusSubscriber(modid = MuayFight.ID, value = Dist.CLIENT)
public class FormClient {
    static final KeyMapping KEY = new KeyMapping("key.muayfight.transform", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R, "key.categories.muayfight");

    static final class Data {
        int state;
        int age;    // tick ตั้งแต่เข้าสถานะนี้
        int left;   // เวลาร่างที่เหลือ
    }

    static final Map<Integer, Data> FORMS = new HashMap<>();
    static int cooldown;
    private static boolean wasDown;

    public static void receive(int entityId, int state, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entityId) instanceof Player player)) return;
        boolean self = player == mc.player;
        if (state == Form.NONE) {
            Data old = FORMS.remove(entityId);
            if (old != null && old.state == Form.CHARGING) FightAnimator.stop(entityId);
            if (self) cooldown = ticks;
            return;
        }
        Data d = new Data();
        d.state = state;
        d.left = state == Form.CHARGING ? 0 : ticks;
        FORMS.put(entityId, d);
        if (self) cooldown = 0;
        if (state == Form.CHARGING) {
            FightAnimator.play(entityId, Anim.CHARGE, Anim.CHARGE.baseLength);
            sound(player, SoundEvents.WARDEN_SONIC_CHARGE, 1.4F, 0.6F);
            sound(player, SoundEvents.BEACON_ACTIVATE, 1.2F, 0.5F);
        } else if (state == Form.TRANSFORM) {
            FightAnimator.play(entityId, Anim.BURST, Anim.BURST.baseLength);
            sound(player, SoundEvents.GENERIC_EXPLODE, 1.6F, 0.7F);
            sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F, 1.2F);
            sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.8F, 1.3F);
        }
    }

    private static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), sound,
                SoundSource.PLAYERS, volume, pitch, false);
    }

    /** เจ้าตัวกำลังแปลงร่าง: ขยับและโจมตีไม่ได้ */
    static boolean locked() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        Data d = FORMS.get(mc.player.getId());
        return d != null && (d.state == Form.CHARGING || (d.state == Form.TRANSFORM && d.age < Form.BURST));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            FORMS.clear();
            cooldown = 0;
            wasDown = false;
            return;
        }
        boolean down = mc.screen == null && KEY.isDown();
        if (down != wasDown) {
            wasDown = down;
            Network.sendFormKey(down);
        }
        if (mc.isPaused()) return;
        if (cooldown > 0) cooldown--;
        FORMS.entrySet().removeIf(entry -> {
            Entity e = mc.level.getEntity(entry.getKey());
            return e == null || !e.isAlive();
        });
        for (Data d : FORMS.values()) {
            d.age++;
            if (d.left > 0) d.left--;
        }
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (!locked()) return;
        Input in = event.getInput();
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!locked()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }
}
