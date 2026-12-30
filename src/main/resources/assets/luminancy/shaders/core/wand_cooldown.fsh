#version 150

uniform sampler2D Sampler0;
in vec2 uv;
in vec4 tint;
in float distanceToEdge;
out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, uv) * tint;
    if (color.a < 0.1) discard;
    if (distanceToEdge > 0.0) {
        color.rgb = vec3(dot(color.rgb, vec3(0.2126, 0.7152, 0.0722)));
    }
    fragColor = color;
}
