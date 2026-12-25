#version 150

uniform mat4 ProjMat;
uniform mat4 ModelViewMat;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out vec4 labelColor;
out vec2 labelUv;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    labelColor = Color;
    labelUv = UV0;
}
