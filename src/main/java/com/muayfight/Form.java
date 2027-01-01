package com.muayfight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** ระบบแปลงร่าง (ฝั่งเซิร์ฟเวอร์) เวลาเป็น tick: 20 tick = 1 วินาที */
@Mod.EventBusSubscriber(modid = MuayFight.ID)
public class Form {
    public static final int CHARGE = 60;          // กดค้าง 3 วินาที
    public static final int BURST = 40;           // ช่วงระเบิดพลัง (ยังอมตะ)
    private static final int DURATION = 180 * 20; // 3 นาที
    private static final int COOLDOWN = 50 * 20;  // 50 วินาที
    private static final int CANCEL_LOCK = 40;    // ปล่อยกลางคัน ต้องรอ 2 วินาที
    public static final float POWER = 1.6F;       // ตีเร็วและแรงขึ้น 60%

    public static final int NONE = 0, CHARGING = 1, TRANSFORM = 2, ACTIVE = 3;

    private static final String UNTIL = "muayfight_form_until";
    private static final String COOLDOWN_UNTIL = "muayfight_form_cd";

    private static final UUID DAMAGE_ID = UUID.fromString("a1d7c0e2-52b4-4d0a-9a51-0c6f2f7b1a01");
    private static final UUID ATTACK_SPEED_ID = UUID.fromString("a1d7c0e2-52b4-4d0a-9a51-0c6f2f7b1a02");
    private static final UUID SPEED_ID = UUID.fromString("a1d7c0e2-52b4-4d0a-9a51-0c6f2f7b1a03");
    private static final UUID ARMOR_ID = UUID.fromString("a1d7c0e2-52b4-4d0a-9a51-0c6f2f7b1a04");

    private static final Map<UUID, Integer> CHARGES = new HashMap<>();
    private static final Map<UUID, Integer> BURSTS = new HashMap<>();

    public static boolean isActive(Player player) {
        return player.getPersistentData().getLong(UNTIL) > player.level().getGameTime();
    }

    public static boolean isTransforming(Player player) {
        return CHARGES.containsKey(player.getUUID()) || BURSTS.containsKey(player.getUUID());
    }

    static void key(ServerPlayer player, boolean down) {
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        if (down) {
            if (!player.isAlive() || player.isSpectator() || player.hasEffect(MuayFight.STUN.get())
                    || isTransforming(player) || isActive(player)
                    || player.getPersistentData().getLong(COOLDOWN_UNTIL) > now) return;
            ServerCombat.stop(player);
            CHARGES.put(id, 0);
            Network.sendForm(player, CHARGING, 0);
        } else if (CHARGES.containsKey(id)) {
            cancel(player);
        }
    }

    private static void cancel(ServerPlayer player) {
        CHARGES.remove(player.getUUID());
        player.getPersistentData().putLong(COOLDOWN_UNTIL, player.level().getGameTime() + CANCEL_LOCK);
        Network.sendForm(player, NONE, CANCEL_LOCK);
    }

    private static void activate(ServerPlayer player) {
        CHARGES.remove(player.getUUID());
        BURSTS.put(player.getUUID(), BURST);
        player.getPersistentData().putLong(UNTIL, player.level().getGameTime() + DURATION);
        buffs(player, true);
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, DURATION + 220, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, DURATION, 1, false, false, true));
        Network.sendForm(player, TRANSFORM, DURATION);
    }

    private static void finish(ServerPlayer player) {
        player.getPersistentData().remove(UNTIL);
        player.getPersistentData().putLong(COOLDOWN_UNTIL, player.level().getGameTime() + COOLDOWN);
        buffs(player, false);
        player.removeEffect(MobEffects.NIGHT_VISION);
        player.removeEffect(MobEffects.REGENERATION);
        Network.sendForm(player, NONE, COOLDOWN);
    }

    private static void buffs(ServerPlayer player, boolean on) {
        modifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID, POWER - 1, AttributeModifier.Operation.MULTIPLY_TOTAL, on);
        modifier(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, POWER - 1, AttributeModifier.Operation.MULTIPLY_TOTAL, on);
        modifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL, on);
        modifier(player, Attributes.ARMOR, ARMOR_ID, 20.0, AttributeModifier.Operation.ADDITION, on);
    }

    private static void modifier(ServerPlayer player, Attribute attribute, UUID id, double amount,
                                 AttributeModifier.Operation operation, boolean on) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        if (instance.getModifier(id) != null) instance.removeModifier(id);
        if (on) instance.addTransientModifier(new AttributeModifier(id, "muayfight_form", amount, operation));
    }

    private static void maintain(ServerPlayer player, MobEffect effect, int duration, int level) {
        if (!player.hasEffect(effect)) {
            player.addEffect(new MobEffectInstance(effect, duration, level, false, false, true));
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        Integer charge = CHARGES.get(id);
        if (charge != null) {
            if (!player.isAlive() || player.hasEffect(MuayFight.STUN.get())) cancel(player);
            else if (charge + 1 >= CHARGE) activate(player);
            else CHARGES.put(id, charge + 1);
        }
        Integer burst = BURSTS.get(id);
        if (burst != null) {
            if (burst <= 1) BURSTS.remove(id);
            else BURSTS.put(id, burst - 1);
        }
        long until = player.getPersistentData().getLong(UNTIL);
        if (until == 0 || !player.isAlive()) return;
        long left = until - player.level().getGameTime();
        if (left <= 0) {
            finish(player);
        } else if (player.tickCount % 20 == 0) {
            buffs(player, true);
            maintain(player, MobEffects.NIGHT_VISION, (int) left + 220, 0);
            maintain(player, MobEffects.REGENERATION, (int) left, 1);
        }
    }

    /** อมตะระหว่างแปลงร่าง */
    @SubscribeEvent
    public static void onAttacked(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isTransforming(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CHARGES.remove(player.getUUID());
        BURSTS.remove(player.getUUID());
        if (player.getPersistentData().getLong(UNTIL) != 0) finish(player);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        event.getEntity().getPersistentData().putLong(COOLDOWN_UNTIL,
                event.getOriginal().getPersistentData().getLong(COOLDOWN_UNTIL));
        long until = event.getOriginal().getPersistentData().getLong(UNTIL);
        if (!event.isWasDeath() && until != 0) event.getEntity().getPersistentData().putLong(UNTIL, until);
    }

    private static void resync(Player player) {
        if (!(player instanceof ServerPlayer server)) return;
        long now = server.level().getGameTime();
        if (isActive(server)) {
            buffs(server, true);
            Network.sendForm(server, ACTIVE, (int) (server.getPersistentData().getLong(UNTIL) - now));
        } else {
            Network.sendForm(server, NONE, (int) Math.max(0, server.getPersistentData().getLong(COOLDOWN_UNTIL) - now));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        resync(event.getEntity());
    }

    @SubscribeEvent
    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer watcher && event.getTarget() instanceof ServerPlayer target
                && isActive(target)) {
            Network.sendFormTo(watcher, target, ACTIVE,
                    (int) (target.getPersistentData().getLong(UNTIL) - target.level().getGameTime()));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CHARGES.remove(event.getEntity().getUUID());
        BURSTS.remove(event.getEntity().getUUID());
    }
}
