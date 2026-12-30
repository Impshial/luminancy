#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 Sweep;
out vec2 uv;
out vec4 tint;
out float distanceToEdge;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    tint = Color;
    distanceToEdge = dot(Position.xy, Sweep.xy) - Sweep.z;
}
