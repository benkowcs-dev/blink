package dev.glassui;

public final class Spring {
	public float value;
	public float target;
	public float velocity;
	private float stiffness;
	private float damping;

	public Spring(float start, float stiffness, float ratio) {
		value = start;
		target = start;
		tune(stiffness, ratio);
	}

	public void tune(float stiffness, float ratio) {
		this.stiffness = stiffness;
		this.damping = (float) (2.0 * ratio * Math.sqrt(stiffness));
	}

	public float update(float dt) {
		float left = Math.min(dt, 0.1F);
		while (left > 0.0F) {
			float h = Math.min(1.0F / 240.0F, left);
			velocity += (-stiffness * (value - target) - damping * velocity) * h;
			value += velocity * h;
			left -= h;
		}
		return value;
	}

	public void snap(float to) {
		value = to;
		target = to;
		velocity = 0.0F;
	}
}
