package dev.luma.drowningdarkness;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;

public final class DrowningDarknessClient implements ClientModInitializer {
    private static final int WARNING_AIR = 180;
    private static final int FULL_DARKNESS_AIR = 0;

    private static float darkness;
    private static boolean warningWasActive;
    private static boolean wasUnderwater;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client));
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> renderVignette(drawContext));
    }

    private static void tick(MinecraftClient client) {
        PlayerEntity player = client.player;
        if (player == null || client.world == null) {
            darkness = 0.0F;
            warningWasActive = false;
            wasUnderwater = false;
            return;
        }

        boolean underwater = player.isSubmergedInWater();
        boolean warningActive = underwater && player.getAir() <= WARNING_AIR;

        if (warningActive) {
            float progress = 1.0F - (Math.max(FULL_DARKNESS_AIR, player.getAir())
                    / (float) WARNING_AIR);
            darkness = Math.max(darkness, clamp(progress));
        } else if (!underwater || player.getAir() > WARNING_AIR) {
            darkness = Math.max(0.0F, darkness - 0.035F);
        }

        // Play a short vanilla splash cue when surfacing after the warning began.
        if (wasUnderwater && !underwater && warningWasActive) {
            player.playSound(SoundEvents.ENTITY_PLAYER_SPLASH, 0.8F, 0.78F);
        }

        warningWasActive = warningActive || (warningWasActive && underwater);
        wasUnderwater = underwater;
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static void renderVignette(DrawContext context) {
        if (darkness <= 0.001F) return;

        MinecraftClient client = MinecraftClient.getInstance();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        // Build a soft, layered edge vignette from translucent black bands.
        int bands = 12;
        float strength = 0.90F * darkness;
        int bandWidth = Math.max(1, width / 7);
        int bandHeight = Math.max(1, height / 7);

        for (int i = 0; i < bands; i++) {
            float distance = (i + 1.0F) / bands;
            int alpha = Math.min(230, Math.round(255.0F * strength * (1.0F - distance) * 0.34F));
            if (alpha <= 0) continue;
            int color = (alpha << 24);
            int insetX = i * bandWidth / bands;
            int insetY = i * bandHeight / bands;
            int thicknessX = Math.max(1, bandWidth / bands);
            int thicknessY = Math.max(1, bandHeight / bands);

            context.fill(insetX, 0, insetX + thicknessX, height, color);
            context.fill(width - insetX - thicknessX, 0, width - insetX, height, color);
            context.fill(0, insetY, width, insetY + thicknessY, color);
            context.fill(0, height - insetY - thicknessY, width, height - insetY, color);
        }
    }
}
