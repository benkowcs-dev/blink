#version 330

layout(std140) uniform LiquidData {
    vec4 Screen;
    vec4 Panel;
    vec4 Shape;
    vec4 Info;
    vec4 Hover;
    vec4 Track[8];
    vec4 Thumb[8];
};

uniform sampler2D Frost;

in vec2 uv;
out vec4 fragColor;

const vec3 FILL = vec3(0.20, 0.80, 0.36);
const vec2 LIGHT = vec2(-0.514, -0.857);

float slab(vec2 p, vec2 half_, float r) {
    r = min(r, min(half_.x, half_.y));
    vec2 q = abs(p) - half_ + r;
    vec2 m = max(q, 0.0);
    float corner = pow(pow(m.x, 2.5) + pow(m.y, 2.5), 1.0 / 2.5);
    return min(max(q.x, q.y), 0.0) + corner - r;
}

float pill(vec2 p, vec2 half_) {
    float r = min(half_.x, half_.y);
    vec2 q = abs(p) - half_ + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float panelAt(vec2 p) {
    return slab(p - Panel.xy - Panel.zw * 0.5, Panel.zw * 0.5, Shape.x);
}

float cover(float d) {
    return clamp(0.5 - d, 0.0, 1.0);
}

vec2 toUv(vec2 p) {
    return clamp(vec2(p.x, Screen.y - p.y) / Screen.xy, vec2(0.001), vec2(0.999));
}

vec3 behind(vec2 p) {
    return texture(Frost, toUv(p)).rgb;
}

vec3 glass(vec2 p) {
    float s = Screen.z;
    float d = panelAt(p);
    vec2 n = vec2(panelAt(p + vec2(1.0, 0.0)) - panelAt(p - vec2(1.0, 0.0)), panelAt(p + vec2(0.0, 1.0)) - panelAt(p - vec2(0.0, 1.0)));
    n /= max(length(n), 0.001);
    float t = clamp(-d / Shape.y, 0.0, 1.0);
    float curve = pow(1.0 - t, 2.4);
    vec2 push = -n * curve * Shape.y * 2.3;
    vec3 c = vec3(behind(p + push * 0.94).r, behind(p + push).g, behind(p + push * 1.06).b);
    float luma = dot(c, vec3(0.30, 0.59, 0.11));
    c = max(mix(vec3(luma), c, 1.60), 0.0);
    float keep = mix(0.80, 0.56, smoothstep(0.10, 0.90, luma));
    vec3 tone = mix(vec3(1.0), vec3(0.88, 0.97, 1.14), smoothstep(0.25, 0.9, luma));
    c *= keep * tone;
    float tallness = clamp((p.y - Panel.y) / max(Panel.w, 1.0), 0.0, 1.0);
    c += 0.045 - 0.055 * tallness;
    float lit = dot(n, LIGHT);
    c += curve * max(lit, 0.0) * 0.16;
    c *= 1.0 - curve * max(-lit, 0.0) * 0.28;
    float line = 1.0 - smoothstep(0.25 * s, 1.0 * s, abs(d + 0.6 * s));
    float power = 0.10 + 0.80 * pow(max(lit, 0.0), 1.6) + 0.42 * pow(max(-lit, 0.0), 2.2);
    c = mix(c, vec3(1.0), line * power);
    return c;
}

vec3 surface(vec2 p) {
    float s = Screen.z;
    vec3 c = glass(p);
    float glow = cover(slab(p - Hover.xy - vec2(Info.w, Hover.w) * 0.5, vec2(Info.w, Hover.w) * 0.5, 9.0 * s)) * Hover.z;
    c += glow * 0.065;
    int count = int(Info.x + 0.5);
    for (int i = 0; i < count; i++) {
        vec4 r = Track[i];
        vec2 h = r.zw * 0.5;
        vec2 q = p - r.xy - h;
        float d = pill(q, h);
        if (d > 2.0) {
            continue;
        }
        float depth = clamp(-d / (h.y * 0.9), 0.0, 1.0);
        vec3 well = c * 0.62 + 0.085;
        well *= 1.0 - (1.0 - depth) * 0.40 * clamp(-q.y / h.y * 0.8 + 0.4, 0.0, 1.0);
        float edge = Thumb[i].x;
        float full = 1.0 - smoothstep(-1.0, 1.0, p.x - edge);
        full *= smoothstep(0.0, 3.0 * s, Thumb[i].x - r.x - h.y);
        if (Thumb[i].w < 0.0) {
            float side = -Thumb[i].w * 1.34;
            float rim_ = h.y + Thumb[i].w;
            full = smoothstep(0.0, 1.0, (Thumb[i].x - r.x - rim_ - side) / max(r.z - 2.0 * (rim_ + side), 1.0));
        }
        vec3 fill = FILL * (1.05 - 0.20 * (q.y / h.y)) + 0.10 * pow(1.0 - depth, 2.0);
        fill *= 1.0 - (1.0 - depth) * 0.20 * smoothstep(0.3, -0.7, q.y / h.y);
        well = mix(well, fill, full * 0.95);
        float lip = (1.0 - smoothstep(0.0, 0.9 * s, abs(d + 0.4 * s))) * clamp(q.y / h.y, 0.0, 1.0);
        well += lip * 0.16;
        c = mix(c, well, cover(d) * Info.y);
    }
    return c;
}

float dropAt(vec2 p, int i, out float lift) {
    vec4 b = Thumb[i];
    float size = abs(b.w);
    float mid = Track[i].y + Track[i].w * 0.5;
    float grow = 1.0 + 0.30 * b.z;
    float gap = b.x - b.y;
    float thin = sqrt(size * 2.6 / (size * 2.6 + abs(gap)));
    float side = size * 0.34 * (1.0 + 0.5 * b.z);
    float lead = size * grow * mix(1.0, thin, 0.45);
    float rear = size * grow * mix(1.0, thin, 0.95);
    float from = min(b.x, b.y) - side;
    float to = max(b.x, b.y) + side;
    float along = clamp(p.x, from, to);
    float k = smoothstep(0.0, 1.0, (along - from) / max(to - from, 0.001));
    float r = gap >= 0.0 ? mix(rear, lead, k) : mix(lead, rear, k);
    lift = lead;
    return length(p - vec2(along, mid)) - r;
}

void main() {
    vec2 p = vec2(uv.x, 1.0 - uv.y) * Screen.xy;
    float s = Screen.z;
    float d = panelAt(p);
    float body = cover(d);
    float cast = panelAt(p - vec2(0.0, 5.0 * s));
    float contact = panelAt(p - vec2(0.0, 1.0 * s));
    float weight = mix(0.55, 1.0, smoothstep(80.0, 170.0, Panel.w / s));
    float shade = 0.34 * weight * exp(-pow(max(cast, 0.0) / (11.0 * s), 1.35)) + 0.16 * exp(-pow(max(contact, 0.0) / (2.5 * s), 1.2));
    if (body <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, shade * Shape.z);
        return;
    }
    vec3 c = surface(p);
    int count = int(Info.x + 0.5);
    for (int i = 0; i < count; i++) {
        float r;
        float b = dropAt(p, i, r);
        if (b > 7.0 * s) {
            continue;
        }
        float unused;
        float under = dropAt(p - vec2(0.0, 1.6 * s), i, unused);
        c *= 1.0 - 0.34 * exp(-pow(max(under, 0.0) / (2.6 * s), 1.3)) * Info.y;
        if (b > 1.0) {
            continue;
        }
        vec2 g = vec2(dropAt(p + vec2(1.0, 0.0), i, unused) - dropAt(p - vec2(1.0, 0.0), i, unused), dropAt(p + vec2(0.0, 1.0), i, unused) - dropAt(p - vec2(0.0, 1.0), i, unused));
        g /= max(length(g), 0.001);
        float t = clamp(-b / r, 0.0, 1.0);
        float bulge = pow(1.0 - t, 2.0);
        float clear = Thumb[i].z;
        vec3 lens = surface(p - g * bulge * r * 1.25) * 1.12 + 0.05;
        float lit = dot(g, LIGHT);
        float down = smoothstep(-0.2, 1.0, -lit);
        vec3 milk = vec3(0.99) - vec3(0.15, 0.14, 0.115) * bulge * down;
        vec3 drop = mix(milk, lens, clamp(clear, 0.0, 1.0) * 0.86);
        float line = 1.0 - smoothstep(0.2 * s, 0.9 * s, abs(b + 0.5 * s));
        drop = mix(drop, vec3(1.0), line * (0.25 + 0.7 * max(lit, 0.0) + 0.35 * max(-lit, 0.0)) * mix(0.5, 1.0, clear));
        c = mix(c, drop, cover(b) * Info.y);
    }
    float whole = body + shade * (1.0 - body);
    fragColor = vec4(c * body / whole, whole * Shape.z);
}
