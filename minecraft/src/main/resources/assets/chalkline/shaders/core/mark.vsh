#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <chalkline:mark_vertex.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

layout(location = 0) out vec4 markColor;
layout(location = 1) out vec2 markUv;
layout(location = 2) flat out ivec2 markData;
layout(location = 3) out vec3 markLine;
layout(location = 4) out vec3 markLocal;
layout(location = 5) out vec3 markView;

void main() {
    // TextureMat is free here and carries Chalkline's settings
    vec3 q = ck_vertex(ModelViewMat, Position, UV2, UV0, abs(ProjMat[1][1]) * ScreenSize.y * 0.5, clamp(ScreenSize.y / 1080.0, 0.7, 4.0), TextureMat[0], markLine);
    gl_Position = ProjMat * vec4(q, 1.0);
    markColor = Color;
    markUv = UV0;
    markData = UV2;
    markLocal = Position;
    markView = q;
}
