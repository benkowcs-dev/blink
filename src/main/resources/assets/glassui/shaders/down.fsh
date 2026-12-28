#version 330

uniform sampler2D Source;

in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 h = 0.8 / vec2(textureSize(Source, 0));
    vec3 c = texture(Source, uv).rgb * 4.0;
    c += texture(Source, uv + h).rgb;
    c += texture(Source, uv - h).rgb;
    c += texture(Source, uv + vec2(h.x, -h.y)).rgb;
    c += texture(Source, uv - vec2(h.x, -h.y)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
