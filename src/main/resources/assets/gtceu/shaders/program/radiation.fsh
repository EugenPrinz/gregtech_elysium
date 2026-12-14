#version 150

uniform sampler2D DiffuseSampler;

uniform vec2 OutSize;
// from 0 (no radiation) to 1 (the highest radiation)
uniform float Intensity;
uniform float Seconds;

in vec2 texCoord;

out vec4 fragColor;

// a random number from 0 to 1 that is always the same for the same position
float random(vec3 position) {
    position = fract(position * 0.1031);
    position += dot(position, position.zyx + 31.32);
    return fract((position.x + position.y) * position.z);
}

void main() {
    vec2 fromCenter = texCoord - 0.5;
    float strong = Intensity * Intensity;

    // the colors drift apart towards the edges
    vec2 drift = fromCenter * strong * 0.015;
    vec3 color = vec3(
            texture(DiffuseSampler, texCoord + drift).r,
            texture(DiffuseSampler, texCoord).g,
            texture(DiffuseSampler, texCoord - drift).b);

    // faded, slightly yellow-green colors
    float brightness = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(color, brightness * vec3(1.0, 1.05, 0.75), Intensity * 0.6);

    // noise that looks the same on every screen size
    float frame = floor(Seconds * 20.0);
    float pixelSize = max(1.0, floor(OutSize.y / 500.0));
    vec2 pixel = floor(texCoord * OutSize / pixelSize);
    color += (random(vec3(pixel, frame)) - 0.5) * Intensity * 0.3;

    // particles that hit the sensor: dots, and streaks if there are many
    vec2 dot_ = floor(pixel / 2.0);
    float dotChance = strong * 0.012;
    if (random(vec3(dot_ + 71.0, frame + 13.0)) < dotChance) {
        color = mix(color, vec3(1.0, 1.0, 0.9), 0.4 + 0.6 * random(vec3(dot_, frame + 29.0)));
    }
    vec2 streak = floor(pixel / vec2(22.0, 1.0));
    float streakChance = max(0.0, Intensity - 0.5) * 0.006;
    if (random(vec3(streak + 137.0, frame + 41.0)) < streakChance) {
        color = mix(color, vec3(1.0, 1.0, 0.9), 0.7);
    }

    // darker edges
    color *= 1.0 - Intensity * 0.7 * smoothstep(0.3, 0.8, length(fromCenter));

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
