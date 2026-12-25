#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:fog.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 markColor;
layout(location = 1) in vec2 markUv;
layout(location = 2) flat in ivec2 markData;
layout(location = 3) in vec3 markLine;
layout(location = 4) in vec3 markLocal;
layout(location = 5) in vec3 markView;

layout(location = 0) out vec4 fragColor;

#include <chalkline:mark_fragment.glsl>

void main() {
    vec4 color = ck_fragment(Sampler0, markColor, markUv, markData, markLine, markLocal, TextureMat[0]);
    float away = length(markView);
    color.a *= 1.0 - smoothstep(TextureMat[1].x, TextureMat[1].y, away);
    // Marks are painted on the world, so fog swallows them with it
    color.a *= 1.0 - total_fog_value(away, away, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    if (color.a < 0.004) discard;
    fragColor = color * ColorModulator;
}
