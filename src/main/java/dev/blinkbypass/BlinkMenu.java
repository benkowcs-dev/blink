package dev.blinkbypass;

import dev.glassui.GlassMenu;
import net.fabricmc.api.ClientModInitializer;

public final class BlinkMenu implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		GlassMenu.against("Grim")
			.toggle("Blink", "Toggle with G", BlinkCore::isOn, BlinkCore::toggle)
			.toggle("Bypass", "Hold every packet", BlinkCore::isBypassOn, BlinkCore::toggleBypass)
			.slider("Hold time", BlinkCore::getSlider, BlinkCore::setSlider, BlinkCore::holdText)
			.stat("Ahead", BlinkCore::aheadText)
			.use();
	}
}
