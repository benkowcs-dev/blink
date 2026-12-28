package dev.blinkbypass;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.InputConstants;
import dev.glassui.GlassScreen;
import dev.glassui.GlassGhost;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BlinkCore {
	private static final Logger LOG = LoggerFactory.getLogger("blink");
	private static final int MIN_HOLD = 100;
	private static final int MAX_HOLD = 1100;
	private static final int REST_AFTER_SETBACK = 20;
	private static final int STILL = 3;
	private static final double WALK = 0.03;
	private static final double SHOWN = 0.25;

	private static boolean on;
	private static boolean bypass = true;
	private static int hold = 500;
	private static boolean keyWasDown;
	private static boolean menuWasDown;
	private static int still = STILL;
	private static Vec3 lastPos = Vec3.ZERO;
	private static int rest;
	private static double ahead;
	private static double farthest;
	private static int ticks;
	private static int pulses;
	private static int setbacks;

	private BlinkCore() {
	}

	public static void onTick(LocalPlayer p) {
		keys();
		ticks++;
		if (rest > 0) {
			rest--;
		}
		Vec3 step = p.position().subtract(lastPos);
		lastPos = p.position();
		still = step.horizontalDistanceSqr() > WALK * WALK ? 0 : still + 1;
		boolean active = on && rest == 0 && still < STILL && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping();
		if (!active) {
			PacketLine.stop();
		} else {
			PacketLine.hold(bypass);
			if (PacketLine.heldMillis() + 25L >= hold && PacketLine.release() > 0) {
				pulses++;
				GlassGhost.jump();
			}
		}
		Vec3 known = PacketLine.known();
		ahead = known == null ? 0.0 : known.distanceTo(p.position());
		farthest = Math.max(farthest, ahead);
		boolean visible = on && ahead > SHOWN && PacketLine.size() > 0;
		GlassGhost.show(known, PacketLine.knownYaw(), visible, !bypass, p.walkAnimation.position(), p.walkAnimation.speed());
		if (ticks % 20 == 0) {
			if (on) {
				LOG.info("bypass={} hold={} pulses={} farthest={} setbacks={}", bypass, hold, pulses, String.format(Locale.ROOT, "%.2f", farthest), setbacks);
			}
			pulses = 0;
			farthest = 0.0;
			setbacks = 0;
		}
	}

	private static void keys() {
		Minecraft mc = Minecraft.getInstance();
		Window window = mc.getWindow();
		boolean key = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_G);
		boolean menu = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
		if (mc.screen == null) {
			if (key && !keyWasDown) {
				toggle();
			}
			if (menu && !menuWasDown) {
				GlassScreen.open();
			}
		}
		keyWasDown = key;
		menuWasDown = menu;
	}

	public static void onSetback(LocalPlayer p) {
		setbacks++;
		rest = REST_AFTER_SETBACK;
		PacketLine.moved(p.position());
	}

	public static boolean isOn() {
		return on;
	}

	public static void toggle() {
		on = !on;
		if (!on) {
			PacketLine.stop();
		}
	}

	public static boolean isBypassOn() {
		return bypass;
	}

	public static void toggleBypass() {
		bypass = !bypass;
	}

	public static double getSlider() {
		return (hold - MIN_HOLD) / (double) (MAX_HOLD - MIN_HOLD);
	}

	public static void setSlider(double value) {
		hold = MIN_HOLD + (int) Math.round(value * (MAX_HOLD - MIN_HOLD) / 50.0) * 50;
	}

	public static String holdText() {
		return hold + " ms";
	}

	public static String aheadText() {
		return String.format(Locale.ROOT, "%.1f blocks", on ? ahead : 0.0);
	}

	public static double getAhead() {
		return ahead;
	}

	public static int getSetbacks() {
		return setbacks;
	}
}
