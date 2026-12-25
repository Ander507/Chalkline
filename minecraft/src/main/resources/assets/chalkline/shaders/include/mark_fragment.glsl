// Chalkline marks, fragment stage. Shared by every Minecraft version; core/mark.fsh declares the inputs and outputs.
// Every edge is smoothed over one pixel here, so marks stay clean without multisampling.

float ck_hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float ck_wave(float x, float seed) {
    float i = floor(x), f = fract(x);
    return mix(ck_hash(vec3(i, seed, 7.0)), ck_hash(vec3(i + 1.0, seed, 7.0)), f * f * (3.0 - 2.0 * f));
}

/** How much of the pixel the symbol covers. Far away, where texels are smaller than pixels, it averages the whole pixel. */
float ck_cover(sampler2D atlas, vec2 texel, vec2 width, vec2 dx, vec2 dy) {
    if (max(width.x, width.y) > 1.0) {
        float sum = 0.0;
        for (int i = 0; i < 16; i++) {
            vec2 o = (vec2(float(i & 3), float(i >> 2)) - 1.5) * 0.25;
            sum += texelFetch(atlas, ivec2(floor(texel + dx * o.x + dy * o.y)), 0).a;
        }
        return sum / 16.0;
    }
    vec2 p = texel - 0.5;
    vec2 i = floor(p);
    vec2 f = clamp((p - i - 0.5) / min(width, vec2(1.0)) + 0.5, 0.0, 1.0);
    ivec2 c = ivec2(i);
    return mix(mix(texelFetch(atlas, c, 0).a, texelFetch(atlas, c + ivec2(1, 0), 0).a, f.x),
               mix(texelFetch(atlas, c + ivec2(0, 1), 0).a, texelFetch(atlas, c + ivec2(1, 1), 0).a, f.x), f.y);
}

float ck_ink(float d, float width) {
    return clamp(0.5 - d / width, 0.0, 1.0);
}

float ck_shape(int id, vec2 p) {
    vec2 a = abs(p);
    if (id == 0) return length(p) - 0.62;                                   // Dot
    if (id == 1) return abs(length(p) - 0.72) - 0.15;                       // Ring
    if (id == 2) return max(abs(a.x - a.y) * 0.7071 - 0.16, max(a.x, a.y) - 0.72);           // Cross
    if (id == 3) return max(min(a.x, a.y) - 0.15, max(a.x, a.y) - 0.86);    // Plus
    if (id == 4) return abs((a.x + a.y - 0.84) * 0.7071) - 0.14;            // Diamond
    if (id == 6) return max(max(a.x, a.y) - 0.92, (a.x + a.y - 1.66) * 0.7071);             // Filled badge
    return min(length(p) - 0.30, abs(length(p) - 0.76) - 0.11);             // Waypoint
}

/** Returns colour with straight alpha. line and uv as the vertex stage wrote them, local: position within the cell. */
vec4 ck_fragment(sampler2D atlas, vec4 color, vec2 uv, ivec2 data, vec3 line, vec3 local, vec4 params) {
    int kind = data.y & 7;
    if (kind == 0) return color;
    float ink = 0.0, edge = 0.0;
    vec2 uv_width = max(fwidth(uv), vec2(1e-6));
    vec2 dx = dFdx(uv), dy = dFdy(uv);
    if (kind == 1 || kind == 5) {
        int pattern = int(uv.y / 64.0 + 0.001);
        float d = abs(line.x), half_px = line.y, along = uv.x, grain = 1.0;
        if (pattern == 3) {
            // Pressure drifts slowly along the stroke and its rim crumbles a little. All of it depends on the place along the
            // block edge only, so it stays put, and it fades to a plain line before it could shimmer
            float seed = float(data.y >> 6 & 63) + (line.x < 0.0 ? 37.0 : 0.0);
            float seen = clamp(1.4 - 34.0 * uv_width.x, 0.0, 1.0);
            half_px *= mix(1.0, 0.86 + 0.14 * ck_wave(along * 4.0, seed) + 0.10 * ck_wave(along * 30.0, seed + 3.0), seen);
            float across = clamp(d / max(half_px, 0.01), 0.0, 1.0);
            float dust = 0.6 * ck_wave(along * 34.0 + across * 2.0, seed + 11.0) + 0.4 * ck_wave(along * 71.0 - across * 3.0, seed + 19.0);
            grain = 1.0 - seen * smoothstep(0.40, 0.72, dust) * (0.26 + 0.5 * across * across);
        }
        float cut = 1.0;
        if (pattern == 1 || pattern == 2 || pattern == 4) {
            // Dashes sit on the block corners, so corners are always closed
            float rate = pattern == 1 ? 3.0 : pattern == 2 ? 4.0 : 1.0;
            float share = pattern == 1 ? 0.54 : pattern == 2 ? 0.28 : 0.80;
            float w = uv_width.x * rate;
            float x = abs(fract(along * rate + 0.5) - 0.5);
            cut = mix(ck_ink(x - share * 0.5, w), share, smoothstep(0.18, 0.4, w));
        }
        ink = clamp(half_px + 0.5 - d, 0.0, 1.0) * cut * grain;
        edge = clamp(half_px + 1.6 - d, 0.0, 1.0) * cut * 0.9;
        color.a *= line.z;
        edge *= line.z;
    } else if (kind == 2) {
        float width = sqrt(uv_width.x * uv_width.y);
        ink = ck_cover(atlas, uv, uv_width, dx, dy);
        edge = max(ck_cover(atlas, uv - vec2(0.0, 1.0), uv_width, dx, dy), 0.55 * ck_cover(atlas, uv - vec2(1.0, 0.0), uv_width, dx, dy));
        float readable = 1.0 - smoothstep(2.4, 4.5, width / params.w);
        ink *= readable;
        edge *= readable;
    } else if (kind == 3) {
        float w = max(uv_width.x, uv_width.y);
        float d = ck_shape(data.x, uv);
        ink = ck_ink(d, w);
        edge = ck_ink(d - max(0.12, w), w);
    } else if (kind == 4) {
        int pattern = data.x & 3;
        float ratio = float(data.x >> 2) / 256.0;
        float moved = uv.x - ((data.y & 8) != 0 ? params.z : 0.0);
        vec2 p = vec2((fract(moved) - 0.5) * ratio, uv.y);
        float w = max(uv_width.x * ratio, uv_width.y);
        float d;
        if (pattern == 0) d = max(abs(p.x + abs(p.y) * 0.72 - 0.30) * 0.811 - 0.17, abs(p.y) - 0.80);
        else if (pattern == 1) d = max((p.x + abs(p.y) * 0.95 - 0.62) * 0.725, -0.55 - p.x);
        else d = length(p) - 0.55;
        float far = smoothstep(0.35, 0.8, w);
        ink = mix(ck_ink(d, w), 0.22, far) * (1.0 - smoothstep(0.92, 1.0, abs(uv.y)));
        edge = ck_ink(d - max(0.14, w), w) * (1.0 - far);
    }
    float front = ink * color.a;
    float light = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    vec3 behind = light < 0.22 ? vec3(0.95) : vec3(0.04, 0.045, 0.06);
    float back = edge * color.a * params.y * (light < 0.22 ? 0.5 : 0.5) * (1.0 - front);
    float alpha = front + back;
    if (alpha < 0.004) return vec4(0.0);
    return vec4((color.rgb * front + behind * back) / alpha, alpha);
}
