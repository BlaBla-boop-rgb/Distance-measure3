package de.streckenmesser;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/**
 * Streckenmesser – Taste M (oder /strecke) öffnet das Menü.
 */
public class Streckenmesser implements ClientModInitializer {

    public static final String MOD_ID = "streckenmesser";

    private static final KeyMapping.Category KATEGORIE = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath(MOD_ID, "streckenmesser"));

    private static KeyMapping menueTaste;

    /** Menü erst im nächsten Tick öffnen (sonst schließt der Chat es sofort wieder) */
    private static boolean menueOeffnen = false;

    @Override
    public void onInitializeClient() {
        menueTaste = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.streckenmesser.menu",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_M,
            KATEGORIE));

        Markierung.init();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(literal("strecke").executes(ctx -> {
                menueOeffnen = true;
                return 1;
            }))
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menueTaste.consumeClick()) {
                if (client.player != null) menueOeffnen = true;
            }
            if (menueOeffnen) {
                menueOeffnen = false;
                client.gui.setScreen(new MessScreen());
            }
        });
    }
}
