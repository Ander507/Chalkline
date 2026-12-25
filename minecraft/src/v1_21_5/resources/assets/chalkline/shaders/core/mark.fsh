#version 150

#moj_import <minecraft:fog.glsl>

uniform sampler2D Sampler0;
uniform mat4 MarkView;
uniform mat4 MarkSettings;
uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;

in vec4 markColor;
in vec2 markUv;
flat in ivec2 markData;
in vec3 markLine;
in vec3 markLocal;
in vec3 markView;

out vec4 fragColor;

#moj_import <chalkline:mark_fragment.glsl>

void main() {
    vec4 color = ck_fragment(Sampler0, markColor, markUv, markData, markLine, markLocal, MarkSettings[0]);
    float away = length(markView);
    color.a *= 1.0 - smoothstep(MarkSettings[1].x, MarkSettings[1].y, away);
    // Marks are painted on the world, so fog swallows them with it
    color.a *= linear_fog_fade(fog_distance(transpose(mat3(MarkView)) * markView, FogShape), FogStart, FogEnd);
    if (color.a < 0.004) discard;
    fragColor = color;
}
