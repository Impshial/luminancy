#version 150
#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec4 spectra = texture(Sampler0, texCoord0);
    if (spectra.a < 0.1) discard;
    vec3 energy = mix(vec3(0.47), vec3(1.07), pow(spectra.rgb, vec3(0.8)));
    fragColor = vec4(energy, spectra.a) * vertexColor * ColorModulator;
    fragColor.a *= linear_fog_fade(vertexDistance, FogStart, FogEnd);
}
