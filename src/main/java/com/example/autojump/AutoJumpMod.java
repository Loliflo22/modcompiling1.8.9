package com.example.autojump;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = AutoJumpMod.MODID, name = "AutoJump", version = "1.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
        acceptableRemoteVersions = "*")
public class AutoJumpMod {

    public static final String MODID = "autojump";

    private static final int INTERVAL_TICKS = 2160; // 1,8 min = 108 s * 20 Ticks
    private static final int HOLD_TICKS = 2;        // so lange bleibt "Springen" gedrückt

    private final KeyBinding toggleKey =
            new KeyBinding("AutoJump an/aus", Keyboard.KEY_J, "AutoJump");

    private boolean enabled = false;
    private int timer = 0;
    private int holdTimer = 0;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!toggleKey.isPressed()) return;

        enabled = !enabled;
        timer = 0;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(
                    "[AutoJump] " + (enabled ? "\u00a7aAN" : "\u00a7cAUS")));
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;

        Minecraft mc = Minecraft.getMinecraft();

        // Sprungtaste nach dem Sprung wieder loslassen
        if (holdTimer > 0 && --holdTimer == 0) {
            boolean stillHeld = mc.currentScreen == null
                    && GameSettings.isKeyDown(mc.gameSettings.keyBindJump);
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), stillHeld);
        }

        if (!enabled) return;

        if (mc.thePlayer == null) {
            timer = 0;
            return;
        }
        if (mc.isGamePaused()) return;

        if (++timer >= INTERVAL_TICKS) {
            timer = 0;
            holdTimer = HOLD_TICKS;
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
        }
    }
}
