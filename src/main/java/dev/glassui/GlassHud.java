package dev.glassui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class GlassHud {
	private static final float X = 7.0F;
	private static final float Y = 7.0F;
	private static final float LINE = 13.0F;
	private static final Spring width = new Spring(96.0F, 260.0F, 0.75F);
	private static Spring[] states = new Spring[0];
	private static long last;

	private GlassHud() {
	}

	public static void render(GuiGraphics g) {
		GlassMenu menu = GlassMenu.current();
		if (menu == null) {
			return;
		}
		long now = Util.getNanos();
		float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		if (states.length != menu.toggles.size()) {
			states = new Spring[menu.toggles.size()];
			for (int i = 0; i < states.length; i++) {
				states[i] = new Spring(menu.toggles.get(i).on().getAsBoolean() ? 1.0F : 0.0F, 240.0F, 1.0F);
			}
		}
		Font font = Minecraft.getInstance().font;
		int lines = (int) menu.toggles.stream().filter(GlassMenu.Toggle::hud).count() + menu.sliders.size() + menu.stats.size() + 1;
		float need = 96.0F;
		for (GlassMenu.Slider s : menu.sliders) {
			need = Math.max(need, wide(font, s.title(), s.text().get()));
		}
		for (GlassMenu.Stat s : menu.stats) {
			need = Math.max(need, wide(font, s.title(), s.text().get()));
		}
		width.target = need;
		float w = width.update(dt);
		Liquid.add(new Panel(X, Y, w, lines * LINE + 27.0F, 13.0F, 9.0F, 1.0F, 1.0F));
		float y = Y + 9.0F;
		for (int i = 0; i < states.length; i++) {
			GlassMenu.Toggle t = menu.toggles.get(i);
			if (!t.hud()) {
				continue;
			}
			boolean on = t.on().getAsBoolean();
			states[i].target = on ? 1.0F : 0.0F;
			line(g, font, y, w, t.title(), on ? "On" : "Off", Type.blend(Type.RED, Type.GREEN, states[i].update(dt)));
			y += LINE;
		}
		for (GlassMenu.Slider s : menu.sliders) {
			line(g, font, y, w, s.title(), s.text().get(), Type.MAIN);
			y += LINE;
		}
		for (GlassMenu.Stat s : menu.stats) {
			line(g, font, y, w, s.title(), s.text().get(), Type.MAIN);
			y += LINE;
		}
		line(g, font, y, w, "Anticheat", menu.anticheat, Type.BLUE);
		Type.left(g, font, Type.medium("@benkow-cs"), X + 11.0F, y + LINE + 1.5F, Type.QUIET, 1.0F);
	}

	private static float wide(Font font, String title, String text) {
		return font.width(Type.medium(title)) + font.width(Type.semi(text)) + 34.0F;
	}

	private static void line(GuiGraphics g, Font font, float y, float w, String title, String text, int color) {
		Component value = Type.semi(text);
		Type.left(g, font, Type.medium(title), X + 11.0F, y, Type.SECOND, 1.0F);
		Type.right(g, font, value, X + w - 11.0F, y, color, 1.0F);
	}
}
