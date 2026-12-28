package dev.glassui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

public final class GlassMenu {
	record Toggle(String title, String note, BooleanSupplier on, Runnable flip, boolean hud) {
	}

	record Slider(String title, DoubleSupplier value, DoubleConsumer set, Supplier<String> text) {
	}

	record Stat(String title, Supplier<String> text) {
	}

	private static GlassMenu current;

	final String anticheat;
	final List<Toggle> toggles = new ArrayList<>();
	final List<Slider> sliders = new ArrayList<>();
	final List<Stat> stats = new ArrayList<>();

	private GlassMenu(String anticheat) {
		this.anticheat = anticheat;
	}

	public static GlassMenu against(String anticheat) {
		return new GlassMenu(anticheat);
	}

	public GlassMenu toggle(String title, String note, BooleanSupplier on, Runnable flip) {
		toggles.add(new Toggle(title, note, on, flip, true));
		return this;
	}

	public GlassMenu look(String title, String note, BooleanSupplier on, Runnable flip) {
		toggles.add(new Toggle(title, note, on, flip, false));
		return this;
	}

	public GlassMenu slider(String title, DoubleSupplier value, DoubleConsumer set, Supplier<String> text) {
		sliders.add(new Slider(title, value, set, text));
		return this;
	}

	public GlassMenu stat(String title, Supplier<String> text) {
		stats.add(new Stat(title, text));
		return this;
	}

	public void use() {
		current = this;
	}

	static GlassMenu current() {
		return current;
	}
}
