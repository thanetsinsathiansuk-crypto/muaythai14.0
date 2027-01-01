package com.muayfight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** กด F ค้าง = ยกการ์ด กันได้รอบตัว, พลังการ์ด 50, ปล่อยแล้วฟื้นวินาทีละ 10 */
@Mod.EventBusSubscriber(modid = MuayFight.ID)
public class BlockGuard {
    public static final float MAX = 50F;
    private static final float REGEN_PER_TICK = 10F / 20F;

    private static final class State {
        boolean blocking;
        float hp = MAX;
        float absorb; // ส่วนที่การ์ดรับไว้ตอนการ์ดแตก
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static boolean isBlocking(Player player) {
        State s = STATES.get(player.getUUID());
        return s != null && s.blocking;
    }

    private static boolean canBlock(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.hasEffect(MuayFight.STUN.get())
                && !Form.isTransforming(player) && player.getMainHandItem().getItem() instanceof FightItem;
    }

    static void key(ServerPlayer player, boolean down) {
        State s = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        boolean blocking = down && canBlock(player);
        if (blocking == s.blocking) return;
        if (blocking) ServerCombat.stop(player);
        s.blocking = blocking;
        Network.sendBlock(player, blocking, s.hp);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s == null) return;
        if (s.blocking) {
            if (!canBlock(player)) {
                s.blocking = false;
                Network.sendBlock(player, false, s.hp);
            }
        } else if (s.hp < MAX) {
            s.hp = Math.min(MAX, s.hp + REGEN_PER_TICK);
            Network.sendBlock(player, false, s.hp);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s == null) return;
        s.absorb = 0;
        float amount = event.getAmount();
        // /kill และตกโลกกันไม่ได้
        if (!s.blocking || s.hp <= 0 || amount <= 0 || player.getAbilities().invulnerable
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (player.invulnerableTime > 10) { // เพิ่งกันไป ไม่หักซ้ำ
            event.setCanceled(true);
            return;
        }
        if (amount < s.hp) {
            s.hp -= amount;
            player.invulnerableTime = 20;
            event.setCanceled(true);
        } else if (amount == s.hp) {
            s.hp = 0;
            player.invulnerableTime = 20;
            event.setCanceled(true);
        } else { // การ์ดแตก ส่วนเกินทะลุเข้าตัว
            s.absorb = s.hp;
            s.hp = 0;
        }
        player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS, 0.8F, s.hp <= 0 ? 0.6F : 1.1F);
        player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), MuayFight.PUNCH.get(),
                SoundSource.PLAYERS, 0.8F, 1.25F);
        Network.sendBlock(player, true, s.hp);
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State s = STATES.get(player.getUUID());
        if (s == null || s.absorb <= 0) return;
        event.setAmount(Math.max(0, event.getAmount() - s.absorb));
        s.absorb = 0;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sendBlock(player, false, MAX);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        STATES.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) Network.sendBlock(player, false, MAX);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }
}
