package dev.glassui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

public final class GlassScreen extends Screen {
	private static final float W = 214.0F;
	private static final float PAD = 17.0F;
	private static final float ROW = 34.0F;
	private static final float TRACK_W = 38.0F;
	private static final float TRACK_H = 19.0F;
	private static final float KNOB = 7.6F;
	private static final float THUMB = 6.4F;
	private static float movedX;
	private static float movedY;

	private final GlassMenu menu;
	private final int rows;
	private final float high;
	private final Spring wide = new Spring(46.0F, 250.0F, 0.80F);
	private final Spring tall = new Spring(20.0F, 185.0F, 0.80F);
	private final Spring show = new Spring(0.0F, 420.0F, 1.0F);
	private final Spring text = new Spring(0.0F, 200.0F, 1.0F);
	private final Spring placeX = new Spring(movedX, 247.0F, 0.80F);
	private final Spring placeY = new Spring(movedY, 247.0F, 0.80F);
	private final Spring hover = new Spring(0.0F, 340.0F, 1.0F);
	private final Spring hoverRow = new Spring(0.0F, 420.0F, 0.86F);
	private final Spring[] head;
	private final Spring[] tail;
	private final Spring[] press;
	private long last;
	private int held = -1;
	private boolean carrying;
	private boolean pulled;
	private double grabbedAt;
	private double wantX;
	private double wantY;
	private double finger;
	private boolean closing;

	private GlassScreen(GlassMenu menu) {
		super(Component.empty());
		this.menu = menu;
		rows = menu.toggles.size() + menu.sliders.size();
		high = 12.0F + rows * ROW + 42.0F;
		wide.target = W;
		tall.target = high;
		show.target = 1.0F;
		head = new Spring[rows];
		tail = new Spring[rows];
		press = new Spring[rows];
		for (int i = 0; i < rows; i++) {
			head[i] = new Spring(state(i), 440.0F, 0.82F);
			tail[i] = new Spring(state(i), 260.0F, 1.0F);
			press[i] = new Spring(0.0F, 480.0F, 0.80F);
		}
	}

	public static void open() {
		if (GlassMenu.current() != null) {
			Minecraft.getInstance().setScreen(new GlassScreen(GlassMenu.current()));
		}
	}

	private boolean isToggle(int i) {
		return i < menu.toggles.size();
	}

	private GlassMenu.Slider slider(int i) {
		return menu.sliders.get(i - menu.toggles.size());
	}

	private float state(int i) {
		return isToggle(i) ? menu.toggles.get(i).on().getAsBoolean() ? 1.0F : 0.0F : (float) slider(i).value().getAsDouble();
	}

	private float left() {
		return (width - W) / 2.0F + placeX.value;
	}

	private float top() {
		return (height - high) / 2.0F + placeY.value;
	}

	private float rowTop(int i) {
		return top() + 10.0F + i * ROW;
	}

	private int rowAt(double x, double y) {
		if (x < left() + 7.0F || x > left() + W - 7.0F) {
			return -1;
		}
		int i = (int) Math.floor((y - rowTop(0)) / ROW);
		return i >= 0 && i < rows ? i : -1;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		long now = Util.getNanos();
		float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		advance(dt, mouseX, mouseY);
		if (closing && show.value < 0.03F) {
			minecraft.setScreen(null);
			return;
		}
		float pullX = Math.min(16.0F, Math.abs(placeX.velocity) * 0.012F);
		float pullY = Math.min(16.0F, Math.abs(placeY.velocity) * 0.012F);
		float w = wide.value + pullX - pullY * 0.6F;
		float h = tall.value + pullY - pullX * 0.6F;
		float midX = left() + W / 2.0F;
		float midY = top() + high / 2.0F;
		float a = text.value;
		Panel panel = new Panel(midX - w / 2.0F, midY - h / 2.0F, w, h, Math.min(27.0F, h / 2.0F), 16.0F, Math.min(1.0F, show.value), a);
		panel.hover(left() + 7.0F, top() + 10.0F + hoverRow.value * ROW, W - 14.0F, ROW, hover.value);
		for (int i = 0; i < rows; i++) {
			if (isToggle(i)) {
				toggle(g, panel, i, a);
			} else {
				slide(g, panel, i, a);
			}
		}
		Liquid.add(panel);
		float foot = top() + high;
		Type.left(g, font, Type.semi("Anticheat"), left() + PAD, foot - 35.0F, Type.SECOND, a);
		Type.right(g, font, Type.semi(menu.anticheat), left() + W - PAD, foot - 35.0F, Type.BLUE, a);
		Type.left(g, font, Type.medium("@benkow-cs"), left() + PAD, foot - 19.0F, Type.QUIET, a);
		Type.right(g, font, Type.medium("Right Shift to close"), left() + W - PAD, foot - 19.0F, Type.QUIET, a);
	}

	private void advance(float dt, int mouseX, int mouseY) {
		text.target = !closing && tall.value > high * 0.86F ? 1.0F : closing ? 0.0F : text.target;
		if (closing) {
			boolean gone = text.value < 0.35F;
			wide.target = gone ? 46.0F : W;
			tall.target = gone ? 20.0F : high;
			show.target = gone && tall.value < high * 0.45F ? 0.0F : 1.0F;
		}
		int over = held >= 0 ? held : carrying ? -1 : rowAt(mouseX, mouseY);
		hover.target = over >= 0 ? 1.0F : 0.0F;
		if (over >= 0) {
			if (hover.value < 0.05F) {
				hoverRow.snap(over);
			}
			hoverRow.target = over;
		}
		for (int i = 0; i < rows; i++) {
			boolean direct = held == i && (pulled || !isToggle(i));
			head[i].tune(direct ? 2600.0F : 440.0F, direct ? 1.0F : 0.82F);
			head[i].target = direct ? (float) finger : state(i);
			press[i].target = held == i ? 1.0F : 0.0F;
			head[i].update(dt);
			tail[i].target = head[i].value;
			tail[i].update(dt);
			press[i].update(dt);
		}
		if (carrying) {
			follow(placeX, soft(wantX, (width - W) / 2.0 - 8.0), dt);
			follow(placeY, soft(wantY, (height - high) / 2.0 - 8.0), dt);
		} else {
			placeX.update(dt);
			placeY.update(dt);
		}
		for (Spring s : new Spring[] {wide, tall, show, text, hover, hoverRow}) {
			s.update(dt);
		}
	}

	private static void follow(Spring s, double to, float dt) {
		float before = s.value;
		s.value = (float) to;
		s.target = s.value;
		if (dt > 0.0F) {
			float mix = 1.0F - (float) Math.exp(-dt * 28.0F);
			s.velocity += ((s.value - before) / dt - s.velocity) * mix;
		}
	}

	private static double soft(double at, double limit) {
		double edge = Math.max(limit, 0.0);
		double over = Math.abs(at) - edge;
		return over <= 0.0 ? at : Math.signum(at) * (edge + over * 120.0 * 0.55 / (120.0 + 0.55 * over));
	}

	private static float land(Spring s, double limit) {
		double edge = Math.max(limit, 0.0);
		return (float) Math.max(-edge, Math.min(edge, s.value + s.velocity * 0.099F));
	}

	private float stretch(int i, float reach) {
		return Math.max(-reach, Math.min(reach, tail[i].value - head[i].value));
	}

	private float runway(int i) {
		return isToggle(i) ? TRACK_W - TRACK_H - KNOB * 0.68F : W - PAD * 2.0F - THUMB * 2.4F;
	}

	private void toggle(GuiGraphics g, Panel panel, int i, float a) {
		GlassMenu.Toggle t = menu.toggles.get(i);
		float y = rowTop(i);
		Type.left(g, font, Type.semi(t.title()), left() + PAD, y + 7.5F, Type.MAIN, a);
		Type.left(g, font, Type.medium(t.note()), left() + PAD, y + 19.0F, Type.SECOND, a);
		float x = left() + W - PAD - TRACK_W;
		float run = TRACK_W - TRACK_H - KNOB * 0.68F;
		float from = x + TRACK_H / 2.0F + KNOB * 0.34F;
		panel.control(x, y + (ROW - TRACK_H) / 2.0F, TRACK_W, TRACK_H, from + run * head[i].value, from + run * (head[i].value + stretch(i, 0.8F)), Math.max(0.0F, press[i].value), -KNOB);
	}

	private void slide(GuiGraphics g, Panel panel, int i, float a) {
		GlassMenu.Slider s = slider(i);
		float y = rowTop(i);
		Type.left(g, font, Type.semi(s.title()), left() + PAD, y + 5.5F, Type.MAIN, a);
		Type.right(g, font, Type.semi(s.text().get()), left() + W - PAD, y + 5.5F, Type.SECOND, a);
		panel.control(left() + PAD, y + 21.5F, W - PAD * 2.0F, 5.0F, thumb(head[i].value), thumb(head[i].value + stretch(i, 0.11F)), Math.max(0.0F, press[i].value), THUMB);
	}

	private float thumb(float value) {
		float edge = THUMB * 1.2F;
		return left() + PAD + edge + (W - PAD * 2.0F - edge * 2.0F) * value;
	}

	private void slideTo(int i) {
		slider(i).set().accept(finger);
	}

	private double limit(double value) {
		return Math.max(0.0, Math.min(1.0, value));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		if (closing || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, twice);
		}
		double x = event.x();
		double y = event.y();
		held = rowAt(x, y);
		pulled = false;
		if (held >= 0) {
			finger = head[held].value;
			if (!isToggle(held)) {
				if (Math.abs(x - thumb(head[held].value)) > THUMB * 1.6F) {
					finger = limit((x - left() - PAD - THUMB * 1.2F) / runway(held));
				}
				slideTo(held);
			}
			grabbedAt = x - finger * runway(held);
		}
		carrying = held < 0 && x >= left() && x <= left() + W && y >= top() && y <= top() + high;
		if (carrying) {
			wantX = placeX.value;
			wantY = placeY.value;
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (held >= 0) {
			double value = limit((event.x() - grabbedAt) / runway(held));
			if (!isToggle(held)) {
				finger = value;
				slideTo(held);
			} else if (pulled || Math.abs(value - finger) * runway(held) > 3.0) {
				pulled = true;
				finger = value;
			}
			return true;
		}
		if (carrying) {
			wantX += dx;
			wantY += dy;
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int row = held;
		held = -1;
		if (carrying) {
			carrying = false;
			movedX = land(placeX, (width - W) / 2.0 - 8.0);
			movedY = land(placeY, (height - high) / 2.0 - 8.0);
			placeX.target = movedX;
			placeY.target = movedY;
		}
		if (row >= 0 && isToggle(row)) {
			boolean on = state(row) > 0.5F;
			boolean flip = pulled ? head[row].value + head[row].velocity * 0.099F > 0.5F != on : rowAt(event.x(), event.y()) == row;
			if (flip) {
				menu.toggles.get(row).flip().run();
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
			if (closing) {
				reopen();
			} else {
				onClose();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	private void reopen() {
		closing = false;
		wide.target = W;
		tall.target = high;
		show.target = 1.0F;
	}

	@Override
	public void onClose() {
		closing = true;
		held = -1;
		carrying = false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
