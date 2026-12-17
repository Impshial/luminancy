uniform int LuminaHeldOn;
uniform sampler2D LuminaHeldPage;
uniform vec2 LuminaHeldStyle;

vec4 luminaHeldLight(sampler2D lightmap, ivec2 uv, vec3 position) {
    if (LuminaHeldOn == 0) return minecraft_sample_lightmap(lightmap, uv);
    vec3 cell = clamp(position + 2.0, vec3(0.5), vec3(19.5));
    float layer = cell.y - 0.5;
    vec2 coord = vec2(cell.x / 20.0, (floor(layer) * 20.0 + cell.z) / 400.0);
    vec4 source = mix(texture(LuminaHeldPage, coord),
                      texture(LuminaHeldPage, coord + vec2(0.0, 0.05)), fract(layer));
    float held = source.a * 255.0;
    float block = max(float(uv.x), held);
    vec4 color = minecraft_sample_lightmap(lightmap, ivec2(int(block + 0.5), uv.y));
    float weight = LuminaHeldStyle.x * held / 255.0 * block / max(1.0, block + float(uv.y) * LuminaHeldStyle.y);
    color.rgb *= mix(vec3(1.0), source.rgb / max(source.a, 0.0001), weight);
    return color;
}
