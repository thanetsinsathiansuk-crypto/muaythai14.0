package com.muayfight;

import net.minecraft.world.entity.player.Player;

/** คูลดาวน์แดชที่ตั้งด้วยคำสั่ง (เก็บเป็น tick, ค่าเริ่มต้น 1 วินาที) */
public class DashStats {
    public static final String KEY = "muayfight_dash_cooldown";

    public static int cooldown(Player player) {
        return player.getPersistentData().contains(KEY) ? player.getPersistentData().getInt(KEY) : 20;
    }

    public static void set(Player player, int ticks) {
        player.getPersistentData().putInt(KEY, ticks);
    }
}
