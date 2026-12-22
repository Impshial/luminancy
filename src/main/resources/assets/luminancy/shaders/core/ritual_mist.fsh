#version 150
#moj_import <fog.glsl>

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
in vec4 tint;
in vec2 local;
in float vertexDistance;
out vec4 fragColor;

void main() {
    // Fold soft eddies into each rotating puff. Opacity falls to zero before its boundary.
    float r2 = dot(local, local);
    if (r2 >= 1.0) discard;
    vec2 p = local + 0.16 * sin(local.yx * vec2(5.7, 4.3) + r2 * 6.0);
    float folds = sin(11.0 * p.x + 3.0 * sin(5.0 * p.y)) * sin(8.0 * p.y - 3.0 * p.x);
    float cloud = (1.0 - r2) * (1.0 - r2) * (0.68 + 0.32 * folds);
    vec3 light = mix(tint.rgb, vec3(1.0), 0.28 * cloud * cloud);
    fragColor = vec4(light, tint.a * cloud * linear_fog_fade(vertexDistance, FogStart, FogEnd)) * ColorModulator;
}
