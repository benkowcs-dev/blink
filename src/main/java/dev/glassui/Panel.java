package dev.glassui;

import java.util.ArrayList;
import java.util.List;

public final class Panel {
	record Control(float x, float y, float w, float h, float head, float tail, float press, float radius) {
	}

	final float x;
	final float y;
	final float w;
	final float h;
	final float corner;
	final float bezel;
	final float alpha;
	final float content;
	final List<Control> controls = new ArrayList<>();
	float hoverX;
	float hoverY;
	float hoverW;
	float hoverH;
	float hover;

	public Panel(float x, float y, float w, float h, float corner, float bezel, float alpha, float content) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.corner = corner;
		this.bezel = bezel;
		this.alpha = alpha;
		this.content = content;
	}

	public void hover(float x, float y, float w, float h, float amount) {
		hoverX = x;
		hoverY = y;
		hoverW = w;
		hoverH = h;
		hover = amount;
	}

	public void control(float x, float y, float w, float h, float head, float tail, float press, float radius) {
		if (controls.size() < Liquid.MAX) {
			controls.add(new Control(x, y, w, h, head, tail, press, radius));
		}
	}
}
