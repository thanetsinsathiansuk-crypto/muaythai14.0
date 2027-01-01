package com.muayfight;

import com.muayfight.client.BlockClient;
import com.muayfight.client.FightAnimator;
import com.muayfight.client.FormClient;
import com.muayfight.client.HealthHud;
import com.muayfight.client.SparkEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class Network {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MuayFight.ID, "main"), () -> "9", "9"::equals, "9"::equals);

    public record Attack() {}

    public record Play(int entityId, int anim, int length) {}

    public record Bars(int bars) {}

    public record Size(int entityId, float height, int knuckle, int dashCooldown) {}

    public record Dash(int direction) {}

    public record FormKey(boolean down) {}

    public record BlockKey(boolean down) {}

    public record BlockState(int entityId, boolean blocking, float hp) {}

    public record FormState(int entityId, int state, int ticks) {}

    public record Sparks(double x, double y, double z, int knuckle) {}

    static void register() {
        registerSize();
        registerBars();
        registerExtra();
        registerForm();
        registerBlock();
        CHANNEL.registerMessage(0, Attack.class,
                (msg, buf) -> {},
                buf -> new Attack(),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) ServerCombat.request(player);
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Play.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId());
                    buf.writeVarInt(msg.anim());
                    buf.writeVarInt(msg.length());
                },
                buf -> new Play(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> FightAnimator.play(msg.entityId(), Anim.values()[msg.anim()], msg.length())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void registerSize() {
        CHANNEL.registerMessage(2, Size.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId());
                    buf.writeFloat(msg.height());
                    buf.writeVarInt(msg.knuckle());
                    buf.writeVarInt(msg.dashCooldown());
                },
                buf -> new Size(buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> FightAnimator.setLook(msg.entityId(), msg.height(), msg.knuckle(), msg.dashCooldown())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendHeight(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new Size(player.getId(), Height.get(player), Knuckle.get(player), DashStats.cooldown(player)));
    }

    public static void sendHeightTo(ServerPlayer watcher, ServerPlayer target) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> watcher),
                new Size(target.getId(), Height.get(target), Knuckle.get(target),
                        DashStats.cooldown(target)));
    }

    private static void registerBars() {
        CHANNEL.registerMessage(3, Bars.class,
                (msg, buf) -> buf.writeVarInt(msg.bars()),
                buf -> new Bars(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> HealthHud.set(msg.bars())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendBars(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Bars(Stats.bars(player)));
    }

    private static void registerExtra() {
        CHANNEL.registerMessage(4, Dash.class,
                (msg, buf) -> buf.writeVarInt(msg.direction()),
                buf -> new Dash(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) ServerCombat.dash(player, msg.direction());
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, Sparks.class,
                (msg, buf) -> {
                    buf.writeDouble(msg.x());
                    buf.writeDouble(msg.y());
                    buf.writeDouble(msg.z());
                    buf.writeVarInt(msg.knuckle());
                },
                buf -> new Sparks(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> SparkEffects.spawn(msg.x(), msg.y(), msg.z(), msg.knuckle())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendDash(int direction) {
        CHANNEL.sendToServer(new Dash(direction));
    }

    /** ส่งให้คนอื่นเห็น (เจ้าตัวเล่นท่าเองแล้ว) */
    public static void sendDashAnim(ServerPlayer player, Anim anim) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player),
                new Play(player.getId(), anim.ordinal(), anim.baseLength));
    }

    public static void sendSparks(LivingEntity target, double y, int knuckle) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target),
                new Sparks(target.getX(), y, target.getZ(), knuckle));
    }

    private static void registerForm() {
        CHANNEL.registerMessage(6, FormKey.class,
                (msg, buf) -> buf.writeBoolean(msg.down()),
                buf -> new FormKey(buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) Form.key(player, msg.down());
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(7, FormState.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId());
                    buf.writeVarInt(msg.state());
                    buf.writeVarInt(msg.ticks());
                },
                buf -> new FormState(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> FormClient.receive(msg.entityId(), msg.state(), msg.ticks())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendFormKey(boolean down) {
        CHANNEL.sendToServer(new FormKey(down));
    }

    public static void sendForm(ServerPlayer player, int state, int ticks) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new FormState(player.getId(), state, ticks));
    }

    public static void sendFormTo(ServerPlayer watcher, ServerPlayer target, int state, int ticks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> watcher), new FormState(target.getId(), state, ticks));
    }

    private static void registerBlock() {
        CHANNEL.registerMessage(8, BlockKey.class,
                (msg, buf) -> buf.writeBoolean(msg.down()),
                buf -> new BlockKey(buf.readBoolean()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null) BlockGuard.key(player, msg.down());
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(9, BlockState.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.entityId());
                    buf.writeBoolean(msg.blocking());
                    buf.writeFloat(msg.hp());
                },
                buf -> new BlockState(buf.readVarInt(), buf.readBoolean(), buf.readFloat()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> BlockClient.receive(msg.entityId(), msg.blocking(), msg.hp())));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendBlockKey(boolean down) {
        CHANNEL.sendToServer(new BlockKey(down));
    }

    public static void sendBlock(ServerPlayer player, boolean blocking, float hp) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new BlockState(player.getId(), blocking, hp));
    }

    public static void sendAttack() {
        CHANNEL.sendToServer(new Attack());
    }

    public static void sendAnim(ServerPlayer player, Anim anim, int length) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new Play(player.getId(), anim.ordinal(), length));
    }
}
