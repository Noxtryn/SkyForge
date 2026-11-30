package dev.skyforge.mixin;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Selbsttest: Zeichen-Quelle der Schrift lesen, um fehlende Zeichen zu finden. Nur lesen. */
@Mixin(Font.class)
public interface FontAccessor {
	@Accessor("provider")
	Font.Provider skyforge$provider();
}
