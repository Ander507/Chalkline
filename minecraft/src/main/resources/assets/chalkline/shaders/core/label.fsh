#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;

layout(location = 0) in vec4 labelColor;
layout(location = 1) in vec2 labelUv;

layout(location = 0) out vec4 fragColor;

// No fog: a waypoint is a note of the player's, not part of the scenery. Terrain still hides it through the depth test
void main() {
    vec4 color = texture(Sampler0, labelUv) * labelColor;
    if (color.a < 0.02) discard;
    fragColor = color;
}
