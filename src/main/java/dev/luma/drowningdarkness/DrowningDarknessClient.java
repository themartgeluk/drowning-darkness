package dev.luma.drowningdarkness;

import com.mojang.blaze3d.pipeline.RenderPipelines;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

public final class DrowningDarknessClient implements ClientModInitializer {
    private static final int WARNING_AIR = 240;
    private static final Identifier CUSTOM_SURFACING_ID =
            Identifier.of("drowning_darkness", "surfacing_custom");
    private static final Identifier VIGNETTE_TEXTURE =
            Identifier.of("drowning_darkness", "textures/gui/drowning_vignette.png");
    private static final int TEXTURE_SIZE = 128;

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
            float progress = 1.0F - (Math.max(0, player.getAir()) / (float) WARNING_AIR);
            // The effect ramps up faster, becoming severe well before the final seconds.
            float targetDarkness = (float) Math.pow(clamp(progress), 0.72);
            darkness = Math.max(darkness, targetDarkness);
        } else if (!underwater || player.getAir() > WARNING_AIR) {
            // Fade away smoothly after surfacing instead of disappearing abruptly.
            darkness = Math.max(0.0F, darkness - 0.025F);
        }

        // Play directly through the client sound manager. Entity.playSound excludes
        // the local player as the sound source, which can make a client-only cue inaudible.
        if (wasUnderwater && !underwater && warningWasActive) {
            client.getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_SPLASH, 0.78F, 0.8F)
            );
            client.getSoundManager().play(
                    PositionedSoundInstance.master(customSurfacingSound, 1.0F, 1.0F)
            );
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

        // A smooth black radial texture replaces the old rectangular edge bands.
        // At maximum intensity the corners reach fully opaque black.
        float strength = (float) Math.pow(darkness, 0.78);
        int alpha = Math.min(255, Math.round(255.0F * strength));
        int tint = (alpha << 24) | 0x00FFFFFF;

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                VIGNETTE_TEXTURE,
                0, 0,
                0.0F, 0.0F,
                width, height,
                TEXTURE_SIZE, TEXTURE_SIZE,
                tint
        );
    }
}
