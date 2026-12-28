#version 330

uniform sampler2D Source;

in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 h = 0.75 / vec2(textureSize(Source, 0));
    vec3 c = texture(Source, uv + vec2(-h.x * 2.0, 0.0)).rgb;
    c += texture(Source, uv + vec2(-h.x, h.y)).rgb * 2.0;
    c += texture(Source, uv + vec2(0.0, h.y * 2.0)).rgb;
    c += texture(Source, uv + h).rgb * 2.0;
    c += texture(Source, uv + vec2(h.x * 2.0, 0.0)).rgb;
    c += texture(Source, uv + vec2(h.x, -h.y)).rgb * 2.0;
    c += texture(Source, uv + vec2(0.0, -h.y * 2.0)).rgb;
    c += texture(Source, uv - h).rgb * 2.0;
    fragColor = vec4(c / 12.0, 1.0);
}
