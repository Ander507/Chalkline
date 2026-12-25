#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <chalkline:mark_vertex.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out vec4 markColor;
out vec2 markUv;
flat out ivec2 markData;
out vec3 markLine;
out vec3 markLocal;
out vec3 markView;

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
