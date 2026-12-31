package com.example.killsaver;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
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

@Mod(modid = KillSaverMod.MODID, name = "KillSaver", version = "1.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
        acceptableRemoteVersions = "*")
public class KillSaverMod {

    public static final String MODID = "killsaver";

    private static final int COOLDOWN_TICKS = 100; // mindestens 5 s zwischen zwei /stuck

    private final KeyBinding toggleKey =
            new KeyBinding("KillSaver an/aus", Keyboard.KEY_L, "KillSaver");

    private Configuration config;
    private int threshold = 6;       // HP, 20 HP = 10 Herzen
    private boolean enabled = false;
    private boolean armed = true;    // erst wieder scharf, wenn die HP darüber waren
    private int cooldown = 0;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        threshold = config.get("killsaver", "hp", threshold).getInt();
        if (config.hasChanged()) config.save();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new KillSaverCommand());
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!toggleKey.isPressed()) return;

        enabled = !enabled;
        armed = true;
        cooldown = 0;
        message(enabled ? "\u00a7aAN\u00a7r bei " + threshold + " HP" : "\u00a7cAUS");
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (cooldown > 0) cooldown--;

        Minecraft mc = Minecraft.getMinecraft();
        if (!enabled || mc.thePlayer == null) return;

        float health = mc.thePlayer.getHealth();

        if (health > threshold) {
            armed = true;
        } else if (armed && cooldown == 0 && health > 0) {
            armed = false;
            cooldown = COOLDOWN_TICKS;
            mc.thePlayer.sendChatMessage("/stuck");
        }
    }

    private void message(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("[KillSaver] " + text));
        }
    }

    // /killsaver zeigt den Wert, /killsaver <HP> setzt ihn
    private class KillSaverCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "killsaver";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/killsaver <HP>";
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return true;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws CommandException {
            if (args.length == 1) {
                threshold = parseInt(args[0], 1);
                armed = true;
                config.get("killsaver", "hp", 6).set(threshold);
                config.save();
            } else if (args.length != 0) {
                message("/killsaver <HP>");
                return;
            }
            message("Grenze: " + threshold + " HP, " + (enabled ? "AN" : "AUS (Taste L)"));
        }
    }
}
