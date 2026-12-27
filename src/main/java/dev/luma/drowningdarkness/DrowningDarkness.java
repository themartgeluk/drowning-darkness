package dev.luma.drowningdarkness;

import net.fabricmc.api.ModInitializer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class DrowningDarkness implements ModInitializer {
    public static final Identifier CUSTOM_SURFACING_ID =
            Identifier.of("drowning_darkness", "surfacing_custom");
    public static final SoundEvent CUSTOM_SURFACING_SOUND =
            SoundEvent.of(CUSTOM_SURFACING_ID);

    @Override
    public void onInitialize() {
        Registry.register(Registries.SOUND_EVENT, CUSTOM_SURFACING_ID, CUSTOM_SURFACING_SOUND);
    }
}
