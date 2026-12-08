#version 150

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
flat out int transition;
flat out int worldText;

const vec2 corners[4] = vec2[4](vec2(0, 0), vec2(0, 1), vec2(1, 1), vec2(1, 0));

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    // The reference pack draws normal world labels with their authored RGB in dark arenas.
    worldText = ProjMat[2][3] == 0.0 ? 0 : 1;
    vertexColor = worldText == 1 ? Color : Color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    transition = 0;

    if (worldText == 0) {
        // Sample inside the corner of the one-pixel atlas glyph.
        vec2 corner = corners[gl_VertexID % 4];
        ivec2 size = textureSize(Sampler0, 0);
        ivec2 pixel = ivec2(floor(UV0 * vec2(size) + (0.5 - corner) * 0.5));
        ivec4 marker = ivec4(round(texelFetch(Sampler0, clamp(pixel, ivec2(0), size - 1), 0) * 255.0));
        if (marker.r == 0 && marker.g == 0 && marker.a == 253 && (marker.b == 1 || marker.b == 5)) {
            transition = marker.b;
            vertexColor = Color;
            gl_Position.xy = (corner * 2.0 - 1.0) * vec2(1.0, -1.0) * gl_Position.w;
        }
    }
}
