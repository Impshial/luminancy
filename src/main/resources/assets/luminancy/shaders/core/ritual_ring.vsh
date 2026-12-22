#version 150
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
out vec2 flow;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform int FogShape;
out vec4 tint;
out vec2 local;
out float vertexDistance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    local = UV0;
    flow = vec2(UV1) / vec2(1024.0, 256.0);
    tint = Color;
    vertexDistance = fog_distance(ModelViewMat, IViewRotMat * Position, FogShape);
}
