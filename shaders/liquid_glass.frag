#include <flutter/runtime_effect.glsl>

// 液体玻璃的「真折射」：作为 ImageFilter.shader 使用时，
//   · 第一个 uniform（vec2）由引擎填成输入纹理尺寸；
//   · 第一个 sampler 由引擎填成被模糊过的背景；
// 我们只负责按圆角矩形的距离场，把采样点沿法线向内挤一点，
// 做出边缘「厚玻璃透镜」的变形，再叠一圈高光和轻微色散。

uniform vec2 u_size;
uniform float u_radius;
uniform float u_bend;
uniform sampler2D u_texture;

out vec4 frag_color;

// 圆角矩形有符号距离场：内部为负，边界为 0。
float rounded_box(vec2 p, vec2 half_size, float radius) {
    vec2 q = abs(p) - half_size + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    vec2 p = FlutterFragCoord().xy;
    vec2 uv = p / u_size;
#ifdef IMPELLER_TARGET_OPENGLES
    uv.y = 1.0 - uv.y;
#endif

    vec2 half_size = u_size * 0.5;
    float dist = rounded_box(p - half_size, half_size, u_radius);

    // 0 = 内部，1 = 贴边；平方让变形集中在最外圈。
    float edge = clamp(1.0 - (-dist) / max(u_bend, 0.001), 0.0, 1.0);
    edge *= edge;

    // 朝中心方向挤压采样点：边缘被「折」进去，中心保持原样。
    vec2 dir = normalize(half_size - p + vec2(0.0001));
    vec2 shift = dir * edge * u_bend;

    // 三通道用略微不同的位移，模拟玻璃的色散。
    vec3 color;
    color.r = texture(u_texture, clamp((p + shift * 1.08) / u_size, vec2(0.0), vec2(1.0))).r;
    color.g = texture(u_texture, clamp((p + shift) / u_size, vec2(0.0), vec2(1.0))).g;
    color.b = texture(u_texture, clamp((p + shift * 0.92) / u_size, vec2(0.0), vec2(1.0))).b;

    // 边缘高光：光从玻璃侧面透进来的那一圈。
    color += vec3(0.085) * edge;

    frag_color = vec4(color, 1.0);
}
