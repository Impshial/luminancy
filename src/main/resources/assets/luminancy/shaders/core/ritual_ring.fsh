#version 150
#moj_import <fog.glsl>

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
in vec2 local;
in vec4 tint;
in float vertexDistance;
out vec4 fragColor;

void main() {
    float across = abs(local.x) / max(length(local), 0.00001);
    float aa = clamp(fwidth(across) * 0.5, 0.01, 0.22);
    vec3 gold = mix(vec3(1.0, 0.76, 0.23), vec3(0.56, 0.24, 0.04), smoothstep(0.64, 1.0, across));
    float edge = smoothstep(0.54 - aa, 0.54 + aa, across);
    vec4 ring = vec4(mix(tint.rgb, gold, edge), 1.0);
    fragColor = linear_fog(ring * ColorModulator, vertexDistance, FogStart, FogEnd, FogColor);
}
