package dev.glassui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

final class Type {
	static final int MAIN = 0xFFF7F7F9;
	static final int SECOND = 0xDCF2F2F8;
	static final int QUIET = 0xBEEFEFF6;
	static final int BLUE = 0xFF7DDBFF;
	static final int GREEN = 0xFF4BE37A;
	static final int RED = 0xFFFF6B62;
	private static final FontDescription SEMI = new FontDescription.Resource(Identifier.fromNamespaceAndPath("glassui", "inter_semibold"));
	private static final FontDescription MEDIUM = new FontDescription.Resource(Identifier.fromNamespaceAndPath("glassui", "inter_medium"));

	private Type() {
	}

	static Component semi(String s) {
		return Component.literal(s).withStyle(st -> st.withFont(SEMI));
	}

	static Component medium(String s) {
		return Component.literal(s).withStyle(st -> st.withFont(MEDIUM));
	}

	static void left(GuiGraphics g, Font font, Component c, float x, float y, int color, float alpha) {
		int a = Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, alpha)));
		if (a < 5) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().pushMatrix();
		g.pose().translate(0.0F, 0.5F);
		g.drawString(font, c, 0, 0, Math.round(a * 0.42F) << 24, false);
		g.pose().popMatrix();
		g.drawString(font, c, 0, 0, a << 24 | color & 0xFFFFFF, false);
		g.pose().popMatrix();
	}

	static void right(GuiGraphics g, Font font, Component c, float x, float y, int color, float alpha) {
		left(g, font, c, x - font.width(c), y, color, alpha);
	}

	static int blend(int a, int b, float t) {
		float k = Math.max(0.0F, Math.min(1.0F, t));
		int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * k);
		int gr = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * k);
		int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
		return 0xFF000000 | r << 16 | gr << 8 | bl;
	}
}
