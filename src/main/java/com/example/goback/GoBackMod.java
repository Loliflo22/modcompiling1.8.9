package com.example.goback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = GoBackMod.MODID, name = "Go Back", version = "1.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
        acceptableRemoteVersions = "*")
public class GoBackMod {

    public static final String MODID = "goback";

    // Ziel-Block (Höhe egal), änderbar mit /goback <x> <z>
    private int targetX = 60;
    private int targetZ = 63;
    private Configuration config;

    private static final double STOP_DISTANCE = 0.3;  // hier stehen bleiben
    private static final double START_DISTANCE = 0.6; // ab hier wieder loslaufen

    private final KeyBinding toggleKey =
            new KeyBinding("Go Back an/aus", Keyboard.KEY_K, "Go Back");

    private boolean enabled = false;
    private boolean walking = false;
    private boolean swimming = false;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        targetX = config.get("ziel", "x", targetX).getInt();
        targetZ = config.get("ziel", "z", targetZ).getInt();
        if (config.hasChanged()) config.save();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new GoBackCommand());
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

        double dx = targetX + 0.5 - mc.thePlayer.posX;
        double dz = targetZ + 0.5 - mc.thePlayer.posZ;
        double distance = Math.sqrt(dx * dx + dz * dz);

        if (distance <= STOP_DISTANCE || (!walking && distance < START_DISTANCE)) {
            stop();
            return;
        }
        walking = true;

        // Kamera bleibt unverändert: Winkel zum Ziel relativ zur Blickrichtung
        float targetYaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float angle = MathHelper.wrapAngleTo180_float(targetYaw - mc.thePlayer.rotationYaw);

        // Passende WASD-Kombination drücken (positiver Winkel = rechts)
        press(mc.gameSettings.keyBindForward, Math.abs(angle) < 67.5F);
        press(mc.gameSettings.keyBindBack, Math.abs(angle) > 112.5F);
        press(mc.gameSettings.keyBindRight, angle > 22.5F && angle < 157.5F);
        press(mc.gameSettings.keyBindLeft, angle < -22.5F && angle > -157.5F);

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

    // /goback zeigt das Ziel, /goback <x> <z> setzt es
    private class GoBackCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "goback";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/goback <x> <z>";
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return true;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws CommandException {
            if (args.length == 2) {
                int x = parseInt(args[0]);
                int z = parseInt(args[1]);
                targetX = x;
                targetZ = z;
                config.get("ziel", "x", 60).set(x);
                config.get("ziel", "z", 63).set(z);
                config.save();
            } else if (args.length != 0) {
                sender.addChatMessage(new ChatComponentText("[Go Back] /goback <x> <z>"));
                return;
            }
            sender.addChatMessage(new ChatComponentText(
                    "[Go Back] Ziel: X=" + targetX + " Z=" + targetZ));
        }
    }

    private void stop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (walking) {
            walking = false;
            restore(mc.gameSettings.keyBindForward);
            restore(mc.gameSettings.keyBindBack);
            restore(mc.gameSettings.keyBindLeft);
            restore(mc.gameSettings.keyBindRight);
        }
        if (swimming) {
            swimming = false;
            restore(mc.gameSettings.keyBindJump);
        }
    }

    private void press(KeyBinding key, boolean down) {
        KeyBinding.setKeyBindState(key.getKeyCode(), down);
    }

    // Taste wieder auf den echten Zustand der Tastatur setzen
    private void restore(KeyBinding key) {
        boolean held = Minecraft.getMinecraft().currentScreen == null
                && GameSettings.isKeyDown(key);
        KeyBinding.setKeyBindState(key.getKeyCode(), held);
    }
}
