#version 150
#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
in vec2 local;
in vec2 flow;
in vec4 tint;
in float vertexDistance;
out vec4 fragColor;

// Stay inside a single tile in the Reservoir's vertical animation strip.
float spectra(float u, float v, float frame) {
    return texture(Sampler0, vec2(fract(u), (mod(frame, 64.0) + v) / 64.0)).r;
}

void main() {
    float side = local.x / max(length(local), 0.00001);
    float across = abs(side);
    float aa = clamp(fwidth(across) * 0.5, 0.01, 0.22);
    vec3 gold = mix(vec3(1.0, 0.76, 0.23), vec3(0.56, 0.24, 0.04), smoothstep(0.64, 1.0, across));
    float edge = smoothstep(0.54 - aa, 0.54 + aa, across);
    float u = flow.x + 0.085 * sin(flow.x * 6.283185 + side * 4.0);
    float v = clamp(0.5 + side * 0.68, 0.04, 0.96);
    float frame = floor(flow.y);
    float energy = mix(spectra(u, v, frame), spectra(u, v, frame + 1.0), fract(flow.y));
    vec3 silver = mix(vec3(0.44, 0.49, 0.74), vec3(1.0), smoothstep(0.13, 0.52, energy));
    vec3 center = tint.rgb * silver;
    vec4 ring = vec4(mix(center, gold, edge), 1.0);
    fragColor = linear_fog(ring * ColorModulator, vertexDistance, FogStart, FogEnd, FogColor);
}
