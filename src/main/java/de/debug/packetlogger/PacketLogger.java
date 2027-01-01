```java
package de.debug.packetlogger;

import io.netty.channel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.input.Keyboard;

import java.io.*;
import java.lang.reflect.*;

/** Rein passiv: liest Pakete und Zustaende, veraendert und sendet nichts. */
@Mod(modid = "packetlogger", version = "1.0", clientSideOnly = true)
public class PacketLogger {
    private final KeyBinding key = new KeyBinding("Packet-Log an/aus", Keyboard.KEY_K, "PacketLogger");
    private volatile boolean allowed;
    private volatile PrintWriter out;
    private volatile long tick;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        ClientRegistry.registerKeyBinding(key);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent e) {
        stop();
        allowed = true;
        e.manager.channel().pipeline().addBefore("packet_handler", "packetlogger", new ChannelDuplexHandler() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                log("IN", msg);
                super.channelRead(ctx, msg);
            }
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise p) throws Exception {
                log("OUT", msg);
                super.write(ctx, msg, p);
            }
        });
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        allowed = false;
        stop();
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) {
        if (!key.isPressed()) return;
        if (out != null) { stop(); chat("Log gestoppt"); return; }
        try {
            File dir = new File(Minecraft.getMinecraft().mcDataDir, "packetlogs");
            dir.mkdirs();
            File f = new File(dir, "log-" + System.currentTimeMillis() + ".tsv");
            out = new PrintWriter(f, "UTF-8");
            chat("Log: " + f.getName());
        } catch (IOException ex) {
            chat("Fehler: " + ex.getMessage());
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        tick++;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.thePlayer;
        if (out == null || p == null || mc.playerController == null) return;
        line("STATE", "player", "pos=" + p.posX + "," + p.posY + "," + p.posZ
                + " motion=" + p.motionX + "," + p.motionY + "," + p.motionZ
                + " onGround=" + p.onGround
                + " allowFlying=" + p.capabilities.allowFlying
                + " isFlying=" + p.capabilities.isFlying
                + " flySpeed=" + p.capabilities.getFlySpeed()
                + " sprint=" + p.isSprinting() + " sneak=" + p.isSneaking()
                + " gamemode=" + mc.playerController.getCurrentGameType());
    }

    private void log(String dir, Object msg) {
        if (out == null) return;
        String name = msg.getClass().getSimpleName();
        if (name.startsWith("S21") || name.startsWith("S26")) { line(dir, name, "(Chunkdaten)"); return; }
        StringBuilder sb = new StringBuilder();
        for (Class<?> c = msg.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    sb.append(f.getName()).append('=').append(f.get(msg)).append(' ');
                } catch (Exception ex) {
                    sb.append(f.getName()).append("=? ");
                }
            }
        }
        line(dir, name, sb.toString());
    }

    private synchronized void line(String type, String name, String data) {
        if (out == null) return;
        out.println(tick + "\t" + System.currentTimeMillis() + "\t" + type + "\t" + name + "\t"
                + data.replace('\n', ' ').replace('\t', ' '));
    }

    private synchronized void stop() {
        if (out != null) out.close();
        out = null;
    }

    private static void chat(String s) {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p != null) p.addChatMessage(new ChatComponentText("[PacketLogger] " + s));
    }
}

```
