#version 330

layout(std140) uniform BodyData {
    mat4 ViewProj;
    mat4 InvViewProj;
    vec4 Sun;
    vec4 Sky;
    vec4 Neon;
    vec4 Params;
    vec4 Bounds;
    vec4 EyeAt;
    vec4 EyeSize;
    vec4 Box[24];
};

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

in vec2 uv;
out vec4 fragColor;

vec3 unproject(vec2 at, float z) {
    vec4 p = InvViewProj * vec4(vec3(at, z) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec2 toScreen(vec3 p) {
    vec4 c = ViewProj * vec4(p, 1.0);
    return clamp(c.xy / max(c.w, 0.001) * 0.5 + 0.5, vec2(0.002), vec2(0.998));
}

float part(vec3 p, int i) {
    vec3 d = p - Box[i * 4 + 3].xyz;
    vec3 q = abs(vec3(dot(d, Box[i * 4].xyz), dot(d, Box[i * 4 + 1].xyz), dot(d, Box[i * 4 + 2].xyz)));
    float r = Box[i * 4 + 3].w;
    q -= vec3(Box[i * 4].w, Box[i * 4 + 1].w, Box[i * 4 + 2].w) - r;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - r;
}

float blend(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

float body(vec3 p) {
    float d = part(p, 1);
    d = blend(d, part(p, 0), 0.095);
    d = blend(d, part(p, 2), 0.085);
    d = blend(d, part(p, 3), 0.085);
    d = blend(d, part(p, 4), 0.085);
    d = blend(d, part(p, 5), 0.085);
    if (Params.y > 0.001) {
        vec3 q = p - Bounds.xyz;
        d += Params.y * 0.012 * sin(q.y * 17.0 - Params.x * 21.0) * sin(q.x * 9.0 + q.z * 11.0 + Params.x * 5.0);
    }
    return d;
}

vec3 normalAt(vec3 p) {
    vec2 e = vec2(0.006, -0.006);
    return normalize(e.xyy * body(p + e.xyy) + e.yyx * body(p + e.yyx) + e.yxy * body(p + e.yxy) + e.xxx * body(p + e.xxx));
}

float eyes(vec3 p) {
    vec3 d = p - Box[3].xyz;
    vec3 q = vec3(dot(d, Box[0].xyz), dot(d, Box[1].xyz), dot(d, Box[2].xyz));
    q = abs(vec3(abs(q.x) - EyeAt.x, q.y - EyeAt.y, q.z - EyeAt.z)) - EyeSize.xyz + 0.007;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - 0.007;
}

vec3 eyeCenter(float side) {
    return Box[3].xyz + Box[0].xyz * EyeAt.x * side + Box[1].xyz * EyeAt.y + Box[2].xyz * EyeAt.z;
}

vec3 behind(vec3 from, vec3 dir, float gap, float t, float blur, vec3 ro) {
    vec2 at = toScreen(from + dir * gap);
    if (length(unproject(at, texture(SceneDepth, at).r) - ro) + 0.05 < t) {
        at = uv;
    }
    vec2 px = blur / vec2(textureSize(SceneColor, 0));
    vec3 c = texture(SceneColor, at).rgb * 2.0;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 2.39996;
        c += texture(SceneColor, at + vec2(cos(a), sin(a)) * px * sqrt((float(i) + 0.5) / 8.0)).rgb;
    }
    return c / 10.0;
}

vec3 around(vec3 m, vec3 p) {
    vec3 low = texture(SceneColor, toScreen(p + vec3(m.x, -0.9, m.z) * 0.8)).rgb * 0.8;
    vec3 high = mix(mix(Sky.rgb, vec3(1.0), 0.55), Sky.rgb, smoothstep(0.0, 0.7, m.y)) * Sky.a;
    vec3 c = mix(low, high, smoothstep(-0.08, 0.12, m.y));
    float panel = smoothstep(0.72, 0.80, m.y) * (1.0 - smoothstep(0.93, 0.97, m.y));
    return c + vec3(1.0, 0.985, 0.96) * panel * 1.0 * Sky.a;
}

float halo(vec3 ro, vec3 rd, float scene) {
    float sum = 0.0;
    for (int i = 0; i < 2; i++) {
        vec3 c = eyeCenter(float(i) * 2.0 - 1.0);
        float along = dot(c - ro, rd);
        float near = length(ro + rd * along - c);
        sum += exp(-pow(near / 0.050, 1.15)) * smoothstep(-0.25, 0.02, scene - along);
    }
    return sum;
}

void main() {
    vec3 ro = unproject(uv, 0.0);
    vec3 rd = normalize(unproject(uv, 0.9) - ro);
    float depth = texture(SceneDepth, uv).r;
    float scene = length(unproject(uv, depth) - ro);
    vec3 bare = texture(SceneColor, uv).rgb;
    vec3 oc = Bounds.xyz - ro;
    float mid = dot(oc, rd);
    float off = dot(oc, oc) - mid * mid;
    float wide = Bounds.w * Bounds.w;
    if (mid < 0.0 || off > wide) {
        discard;
    }
    float span = sqrt(wide - off);
    float t = max(mid - span, 0.0);
    float stop = min(mid + span, scene);
    bool hit = false;
    for (int i = 0; i < 64 && t < stop; i++) {
        float d = body(ro + rd * t);
        if (d < 0.0006 * max(t, 1.0)) {
            hit = true;
            break;
        }
        t += d * 0.92;
    }
    float bloom = 0.0;
    if (!hit) {
        if (bloom < 0.004) {
            discard;
        }
        fragColor = vec4(1.0 - (1.0 - bare) * exp(-Neon.rgb * bloom * 0.55), 1.0);
        gl_FragDepth = depth;
        return;
    }

    vec3 p = ro + rd * t;
    vec3 n = normalAt(p);
    float raw = dot(n, -rd);
    float cover = clamp(raw / max(fwidth(raw) * 0.8, 0.02), 0.0, 1.0);
    float facing = clamp(raw, 0.0, 1.0);
    vec3 inner = refract(rd, n, 1.0 / 1.38);
    float run = 0.012;
    float glow = 10.0;
    for (int i = 0; i < 40; i++) {
        vec3 q = p + inner * run;
        float d = -body(q);
        float e = eyes(q);
        glow = min(glow, e);
        if (d < 0.0008 || run > 1.4) {
            break;
        }
        run += max(min(d, max(e, 0.012)), 0.004);
    }
    vec3 leave = p + inner * run;
    vec3 back = -normalAt(leave);
    vec3 r = refract(inner, back, 1.35);
    vec3 g = refract(inner, back, 1.38);
    vec3 b = refract(inner, back, 1.41);
    vec3 bounce = reflect(inner, back);
    float trapped = dot(g, g) < 0.01 ? 1.0 : 0.0;
    r = dot(r, r) < 0.01 ? bounce : normalize(mix(rd, r, 0.75));
    g = dot(g, g) < 0.01 ? bounce : normalize(mix(rd, g, 0.75));
    b = dot(b, b) < 0.01 ? bounce : normalize(mix(rd, b, 0.75));
    float gap = clamp(scene - t, 0.3, 3.0);
    float blur = 1.0 + 7.0 * smoothstep(0.02, 0.5, run) * float(textureSize(SceneColor, 0).y) / 1080.0 * 4.0 / max(t, 1.5);
    vec3 through = vec3(behind(leave, r, gap, t, blur, ro).r, behind(leave, g, gap, t, blur, ro).g, behind(leave, b, gap, t, blur, ro).b);
    through = mix(through, around(bounce, leave), trapped * 0.55);
    float luma = dot(through, vec3(0.30, 0.59, 0.11));
    through = max(mix(vec3(luma), through, 1.20), 0.0);
    vec3 color = through * pow(vec3(0.60, 0.82, 0.88), vec3(run * 1.15));

    float rim = 1.0 - facing;
    vec3 m = reflect(rd, n);
    float fresnel = 0.05 + 0.95 * pow(rim, 4.0);
    float panel = smoothstep(0.72, 0.80, m.y) * (1.0 - smoothstep(0.93, 0.97, m.y));
    color = mix(color, around(m, p), clamp(fresnel + panel * 0.16, 0.0, 0.9));
    float glint = max(dot(m, Sun.xyz), 0.0);
    color += vec3(1.0, 0.95, 0.86) * Sun.w * (pow(glint, 700.0) * 2.0 + pow(glint, 60.0) * 0.18);
    color = mix(color, color * vec3(1.0, 0.45, 0.42) + vec3(0.20, 0.0, 0.0), Params.z * 0.7);

    color = mix(color, color * mix(vec3(1.0), Neon.rgb, 0.45) + Neon.rgb * 0.10, 0.55);
    color += Neon.rgb * pow(rim, 2.2) * (0.55 + Params.y * 0.9);

    fragColor = vec4(mix(bare, color, cover * Params.w), 1.0);
    vec4 clip = ViewProj * vec4(p, 1.0);
    gl_FragDepth = min(clip.z / clip.w * 0.5 + 0.5, depth);
}
