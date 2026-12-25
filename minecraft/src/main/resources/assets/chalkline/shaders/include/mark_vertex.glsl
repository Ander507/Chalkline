// Chalkline marks, vertex stage. Shared by every Minecraft version; core/mark.vsh declares the inputs and outputs.
// One format, five kinds of quad. geom/Mesh.java writes them and documents the bits.

const vec3 CK_AXES[6] = vec3[6](vec3(0, -1, 0), vec3(0, 1, 0), vec3(0, 0, -1), vec3(0, 0, 1), vec3(-1, 0, 0), vec3(1, 0, 0));
const float CK_MARGIN = 2.0;      // Pixels around the line for smoothing and the contrast edge
const float CK_WIDEST = 0.16;     // Blocks. Far away lines shrink with the world instead of covering it
const float CK_CHALK = 0.0115;     // Blocks. Half the width of a chalk stroke

vec3 ck_octahedral(int code) {
    vec2 e = vec2(float(code & 255), float((code >> 8) & 255)) / 127.0 - 1.0;
    vec3 v = vec3(e, 1.0 - abs(e.x) - abs(e.y));
    if (v.z < 0.0) v.xy = (1.0 - abs(v.yx)) * vec2(v.x >= 0.0 ? 1.0 : -1.0, v.y >= 0.0 ? 1.0 : -1.0);
    return normalize(v);
}

// Blocks per pixel along u, measured across a line with direction t through q. All in view space. Exact at any angle:
// the plane through the eye and the line is the same for the whole line, so the result is linear along it.
float ck_blocks_per_pixel(vec3 q, vec3 t, vec3 u, float focal) {
    vec3 m = cross(q, t);
    float len = length(m);
    if (len < 1e-6) return 0.0;
    m /= len;
    return -q.z * length(m.xy) / (focal * max(abs(dot(u, m)), 1e-4));
}

/**
 * view: model-view matrix, focal: pixels per unit at distance one, params: thickness, contrast, time, symbol range.
 * Returns the view-space position. line: pixels from the centre, half width in pixels, opacity.
 */
vec3 ck_vertex(mat4 view, vec3 position, ivec2 data, vec2 uv, float focal, float resolution, vec4 params, out vec3 line) {
    vec3 q = (view * vec4(position, 1.0)).xyz;
    int kind = data.y & 7;
    float lift = kind == 0 ? 0.0010 : 0.0022;
    line = vec3(0.0, 0.0, 1.0);
    if (kind == 1 || kind == 5) {
        mat3 turn = mat3(view);
        vec3 t = turn * ck_octahedral(data.x);
        vec3 u;
        float side = (data.y & 16) != 0 ? 1.0 : -1.0;
        bool away = false;
        if (kind == 5) { // Free in the air: faces the camera
            u = normalize(cross(q, t)) * side;
        } else {
            // Lies in the face it borders. When that face looks away, it continues the plane of the other one instead.
            vec3 n = turn * CK_AXES[(data.y >> 6) & 7];
            if (dot(n, q) < 0.0) {
                u = cross(n, t) * side;
            } else {
                away = true;
                u = cross(turn * CK_AXES[(data.y >> 9) & 7], t) * ((data.y & 32) != 0 ? 1.0 : -1.0);
            }
        }
        int pattern = int(uv.y / 64.0);
        float half_px = max(0.5, (uv.y - float(pattern) * 64.0) * 0.5 * params.x * resolution);
        float unit = ck_blocks_per_pixel(q, t, u, focal);
        // A little more weight within arm's reach, so that lines keep up with the blocks around them
        half_px *= 1.0 + 0.5 * (1.0 - smoothstep(3.0, 15.0, length(q)));
        if (pattern == 3) half_px = max(half_px, CK_CHALK * params.x / max(abs(unit), 1e-6));
        float total = half_px + CK_MARGIN;
        float reach = total * unit;
        float squeeze = reach > CK_WIDEST ? CK_WIDEST / reach : 1.0;
        reach *= squeeze;
        half_px *= squeeze;
        total *= squeeze;
        line.y = max(half_px, 0.5);
        line.z = min(1.0, half_px / 0.5);
        bool outer = (data.y & 8) != 0;
        if ((data.y & 16384) != 0) { // Wholly inside its face: the line runs from the edge inwards
            float inset = half_px * unit;
            q += u * (outer ? reach + inset : inset - reach);
            line.x = outer ? total : -total;
        } else if (outer) {
            q += u * reach;
            line.x = total * ((data.y & 16) != 0 ? 1.0 : -1.0);
        }
        if ((data.y & 8192) != 0 && (away || (data.y & 32768) == 0)) { // Reach around the corner so that two lines join in a clean square
            float over = min(half_px * abs(ck_blocks_per_pixel(q, u, t, focal)), CK_WIDEST) * (pattern == 3 ? 0.45 : 1.0);
            q += t * ((data.y & 4096) != 0 ? over : -over);
        }
    }
    // Towards the eye, so the mark moves nowhere on screen and still wins against the surface it lies on
    q *= 1.0 - lift;
    return q - normalize(q) * 0.0006;
}
