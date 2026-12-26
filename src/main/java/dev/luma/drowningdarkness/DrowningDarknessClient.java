package dev.luma.drowningdarkness;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

public final class DrowningDarknessClient implements ClientModInitializer {
    private static final int WARNING_AIR = 180;
    private static final int FULL_DARKNESS_AIR = 0;
    private static final Identifier CUSTOM_SURFACING_ID =
            Identifier.of("drowning_darkness", "surfacing_custom");
    private static SoundEvent customSurfacingSound;

    private static float darkness;
    private static boolean warningWasActive;
    private static boolean wasUnderwater;

    @Override
    public void onInitializeClient() {
        customSurfacingSound = Registry.register(
                Registries.SOUND_EVENT,
                CUSTOM_SURFACING_ID,
                SoundEvent.of(CUSTOM_SURFACING_ID)
        );
        ClientTickEvents.END_CLIENT_TICK.register(DrowningDarknessClient::tick);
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

        // Both cues are played once, and only after the warning has started during this dive.
        if (wasUnderwater && !underwater && warningWasActive) {
            player.playSound(SoundEvents.ENTITY_PLAYER_SPLASH, 0.8F, 0.78F);
            player.playSound(customSurfacingSound, 1.0F, 1.0F);
        }

        // Keep the warning latched for the remainder of this underwater dive.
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
