uniform int LuminaHeldOn;
uniform sampler2D LuminaHeldPage;
uniform vec2 LuminaHeldStyle;

vec4 luminaLightTile(vec2 coord, float blend) {
    return mix(texture(LuminaHeldPage, coord),
               texture(LuminaHeldPage, coord + vec2(0.0, 0.025)), blend);
}

vec4 luminaHeldLight(sampler2D lightmap, ivec2 uv, vec3 position) {
    if (LuminaHeldOn == 0) return minecraft_sample_lightmap(lightmap, uv);
    vec3 cell = clamp(position + 2.0, vec3(0.5), vec3(19.5));
    float layer = cell.y - 0.5;
    vec2 coord = vec2(cell.x / 20.0, (floor(layer) * 20.0 + cell.z) / 800.0);
    vec4 local = luminaLightTile(coord, fract(layer));
    float block = max(float(uv.x), local.a * 255.0);
    vec4 color = minecraft_sample_lightmap(lightmap, ivec2(int(block + 0.5), uv.y));
    float ambient = block / max(1.0, block + float(uv.y) * LuminaHeldStyle.y);
    color.rgb *= 1.0 - local.rgb * LuminaHeldStyle.x * ambient;
    if (LuminaHeldOn == 2) {
        vec4 beam = luminaLightTile(coord + vec2(0.0, 0.5), fract(layer));
        color.rgb *= 1.0 - beam.rgb * min(1.0, LuminaHeldStyle.x * (ambient + 1.45 * beam.a));
    }
    return color;
}
