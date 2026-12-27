package dev.luma.drowningdarkness;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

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
            // Stronger curve: darkness becomes noticeable quickly and reaches full black at zero air.
            float targetDarkness = (float) Math.pow(clamp(progress), 0.62);
            darkness = Math.max(darkness, targetDarkness);
        } else if (!underwater || player.getAir() > WARNING_AIR) {
            darkness = Math.max(0.0F, darkness - 0.025F);
        }

        // Use a player-positioned sound instance through the client sound manager.
        // This avoids relying on the local player's entity sound packet handling.
        if (wasUnderwater && !underwater && warningWasActive) {
            client.getSoundManager().play(new PositionedSoundInstance(
                    SoundEvents.ENTITY_PLAYER_SPLASH,
                    SoundCategory.MASTER,
                    0.8F,
                    0.78F,
                    Random.create(),
                    player.getX(), player.getY(), player.getZ()
            ));
            client.getSoundManager().play(new PositionedSoundInstance(
                    customSurfacingSound,
                    SoundCategory.MASTER,
                    1.0F,
                    1.0F,
                    Random.create(),
                    player.getX(), player.getY(), player.getZ()
            ));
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

        // The texture has a transparent center and deep-black corners.
        // Full opacity at low air gives the corners a genuinely black finish.
        float strength = (float) Math.pow(darkness, 0.68);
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
