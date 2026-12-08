#version 150

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
flat in int transition;
flat in int worldText;

out vec4 fragColor;

int transitionHash(int seed) {
    seed += seed << 10;
    seed ^= seed >> 6;
    seed += seed << 3;
    seed ^= seed >> 11;
    seed += seed << 15;
    return seed;
}

void main() {
    if (transition == 1) {
        vec2 centered = gl_FragCoord.xy / ScreenSize - 0.5;
        centered.x *= ScreenSize.x / ScreenSize.y;
        float progress = cos(vertexColor.a * 1.57079632679);
        float alpha = (length(centered) + 0.1 - progress * 1.5) * (1.0 - progress) * 100.0;
        if (alpha <= 1.0 / 255.0) discard;
        fragColor = vec4(vertexColor.rgb, clamp(alpha, 0.0, 1.0));
        return;
    }
    if (transition == 5) {
        ivec2 tile = ivec2(gl_FragCoord.xy / 64.0) * 64;
        int noise = abs(transitionHash(tile.x ^ transitionHash(tile.y)) % 256);
        int threshold = int(vertexColor.a * (length(vec2(tile) / ScreenSize - 0.5) * 2.0 + 1.0) * 256.0);
        if (noise >= threshold) discard;
        fragColor = vec4(vertexColor.rgb, 1.0);
        return;
    }

    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    if (worldText == 1) {
        fragColor = color;
        return;
    }
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
