package com.example.goback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = GoBackMod.MODID, name = "Go Back", version = "1.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
        acceptableRemoteVersions = "*")
public class GoBackMod {

    public static final String MODID = "goback";

    // Ziel: Mitte des Blocks X=60, Z=63 (Höhe egal)
    private static final double TARGET_X = 60.5;
    private static final double TARGET_Z = 63.5;

    private static final double STOP_DISTANCE = 0.3;  // hier stehen bleiben
    private static final double START_DISTANCE = 0.6; // ab hier wieder loslaufen

    private final KeyBinding toggleKey =
            new KeyBinding("Go Back an/aus", Keyboard.KEY_K, "Go Back");

    private boolean enabled = false;
    private boolean walking = false;
    private boolean swimming = false;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!toggleKey.isPressed()) return;

        enabled = !enabled;
        if (!enabled) stop();

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(
                    "[Go Back] " + (enabled ? "\u00a7aAN" : "\u00a7cAUS")));
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !enabled) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            // Welt verlassen: ausschalten
            enabled = false;
            stop();
            return;
        }
        if (mc.isGamePaused()) return;

        double dx = TARGET_X - mc.thePlayer.posX;
        double dz = TARGET_Z - mc.thePlayer.posZ;
        double distance = Math.sqrt(dx * dx + dz * dz);

        if (distance <= STOP_DISTANCE || (!walking && distance < START_DISTANCE)) {
            stop();
            return;
        }
        walking = true;

        // In Richtung Ziel drehen
        float targetYaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        mc.thePlayer.rotationYaw += MathHelper.wrapAngleTo180_float(
                targetYaw - mc.thePlayer.rotationYaw);

        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);

        // Im Wasser oder in Lava oben bleiben
        if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) {
            swimming = true;
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
        } else {
            if (swimming) {
                swimming = false;
                restore(mc.gameSettings.keyBindJump);
            }
            // Über Hindernisse springen
            if (mc.thePlayer.onGround && mc.thePlayer.isCollidedHorizontally) {
                mc.thePlayer.jump();
            }
        }
    }

    private void stop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (walking) {
            walking = false;
            restore(mc.gameSettings.keyBindForward);
        }
        if (swimming) {
            swimming = false;
            restore(mc.gameSettings.keyBindJump);
        }
    }

    // Taste wieder auf den echten Zustand der Tastatur setzen
    private void restore(KeyBinding key) {
        boolean held = Minecraft.getMinecraft().currentScreen == null
                && GameSettings.isKeyDown(key);
        KeyBinding.setKeyBindState(key.getKeyCode(), held);
    }
}
