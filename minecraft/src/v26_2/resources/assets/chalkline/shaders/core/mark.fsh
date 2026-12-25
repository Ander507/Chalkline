#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:fog.glsl>

uniform sampler2D Sampler0;

in vec4 markColor;
in vec2 markUv;
flat in ivec2 markData;
in vec3 markLine;
in vec3 markLocal;
in vec3 markView;

out vec4 fragColor;

#moj_import <chalkline:mark_fragment.glsl>

void main() {
    vec4 color = ck_fragment(Sampler0, markColor, markUv, markData, markLine, markLocal, TextureMat[0]);
    float away = length(markView);
    color.a *= 1.0 - smoothstep(TextureMat[1].x, TextureMat[1].y, away);
    // Marks are painted on the world, so fog swallows them with it
    color.a *= 1.0 - total_fog_value(away, away, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    if (color.a < 0.004) discard;
    fragColor = color * ColorModulator;
}
