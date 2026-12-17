#version 150
#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float absorption;
out vec4 fragColor;

void main() {
    vec4 spectra = texture(Sampler0, texCoord0);
    if (spectra.a < 0.1) discard;
    // At an absorbing surface the dim swirls disappear before the bright veins.
    float threshold = mix(0.18, 0.82, spectra.r);
    float opacity = spectra.a * (1.0 - smoothstep(threshold - 0.18, threshold + 0.18, absorption));
    if (opacity < 0.004) discard;
    vec3 energy = mix(vec3(0.48), vec3(1.0), smoothstep(vec3(0.05), vec3(0.85), spectra.rgb));
    fragColor = vec4(energy, opacity) * vertexColor * ColorModulator;
    fragColor.a *= linear_fog_fade(vertexDistance, FogStart, FogEnd);
}
