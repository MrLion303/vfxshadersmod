#version 150

uniform sampler2D Sampler0; // Copia de la profundidad, sin color del mundo.
uniform mat4 ClipToWorld;
uniform vec4 CenterRadius;
uniform vec4 Phase; // Reloj, edad del pulso (-1 si no hay), carga y cúpula.
uniform float Flash;
uniform vec3 Control; // Modo, opacidad y tiempo transcurrido.
in vec2 texCoord;
out vec4 fragColor;

const vec3 ICE = vec3(0.42, 0.77, 1.0);
const vec3 LILAC = vec3(0.73, 0.61, 1.0);
const vec3 ROSE = vec3(1.0, 0.50, 0.88);

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.11369, 0.13787));
    p += dot(p, p.yzx + 19.19);
    return fract((p.x + p.y) * p.z);
}

float line(float x, float width) {
    float d = x / width;
    return 1.0 / (1.0 + d * d);
}

// Haces de filamentos que salen del núcleo y regresan a él en órbitas distintas.
float loops(float angle, float r, float time, float pixel) {
    float glow = 0.0;
    for (int i = 0; i < 4; i++) {
        float k = float(i);
        float a = angle + 1.61 * k + time * 0.3 + 0.46 * sin(time * 0.8 + k * 2.1);
        float lobe = max(0.0, cos(a + 0.16 * sin(r * 0.84 + k + time)));
        float tip = 3.9 + 0.9 * sin(time * 0.7 + 4.0 * k);
        float arc = 0.36 + tip * lobe * lobe * lobe;
        float offset = (r - arc) / (1.0 + 0.55 * abs(sin(a * 2.0)));
        float width = 0.17 + 0.12 * lobe;
        float strand = sin(30.0 * offset + 2.0 * a + time * 1.6);
        float fine = line(strand, 0.2);
        fine = mix(fine, 0.21, smoothstep(0.016, 0.12, pixel));
        glow += (0.13 + fine) * line(offset, width) * (1.0 - smoothstep(width, width * 2.2, abs(offset)));
        glow += 0.42 * line(offset - 0.1, max(0.025, pixel * 0.36));
    }
    return glow;
}

// Corona con un centro blanco, plasma azul violeta y un borde de Fresnel.
vec3 core(float r, float a, float time, float charge, float pixel) {
    float z = sqrt(max(0.0, 1.0 - r * r));
    float vein = sin(a * 6.0 + z * 9.0 + time * 1.8 + 2.0 * sin(a * 4.0 - z * 7.0 - time));
    float crack = line(vein + 0.34 * sin(a * 13.0 + z * 17.0), 0.115);
    vec3 plasma = mix(vec3(0.15, 0.08, 0.59), ICE, 0.29 + 0.24 * vein);
    plasma += ROSE * crack * 0.61 + vec3(1.0, 0.96, 1.0) * (1.3 * exp(-r * r * 6.2) + charge);
    vec3 c = plasma * (1.0 - smoothstep(1.0 - pixel, 1.0 + pixel, r));
    c += vec3(0.83, 0.96, 1.0) * (line(r - 1.0, 0.065 + pixel * 0.42) + 0.28 * line(r - 1.0, 0.23));
    c += ICE * loops(a, r, time, pixel) * smoothstep(0.8, 1.1, r) * (1.0 - charge * 0.72);
    return c;
}

vec3 beams(float r, float angle, float t, float power) {
    float a = angle + 0.14 * sin(5.0 * angle + t * 0.6) + 0.05 * sin(9.0 * angle - t);
    float narrow = line(sin(8.0 * a + t * 0.5), 0.17);
    float broad = line(sin(5.0 * angle - t * 0.4), 0.46);
    float fade = 1.0 - smoothstep(0.0, 1.0, r);
    return (ICE * (0.24 + 0.92 * narrow) + LILAC * broad * 0.55) * fade * fade * power;
}

// Intersección rayo-esfera. Dentro de la onda se ve la cara lejana como una cortina.
vec3 shell(vec3 ray, vec3 center, float along, float miss2, float depth,
           float radius, float time, float frozen) {
    float h2 = radius * radius - miss2;
    if (h2 <= 0.0) return vec3(0);
    float halfChord = sqrt(h2);
    float travel = along - halfChord;
    bool inside = travel < 0.0;
    if (inside) travel = along + halfChord;
    if (travel <= 0.0 || travel > depth) return vec3(0);

    vec3 n = (ray * travel - center) / radius;
    float a = atan(n.z, n.x + 0.000001);
    float y = n.y;
    float rim = 1.0 - halfChord / radius;
    float wave1 = y - 0.105 * sin(6.0 * a + time) - 0.045 * sin(11.0 * a - 0.8 * time);
    float wave2 = y - 0.13 * sin(4.0 * a - time * 0.7) + 0.07 * sin(9.0 * a + time);
    float ribbons = line(wave1, 0.009) + 0.68 * line(wave2, 0.012);
    float u = a + 0.035 * sin(a * 7.0 + time * 0.3 + y * 3.0);
    float threads = line(sin(121.0 * u + sin(41.0 * u - time)), 0.20);
    float curtains = (0.10 + threads * 0.34) * (1.0 - smoothstep(0.02, 0.76, abs(y)));
    vec3 color = mix(ROSE, ICE, frozen);
    vec3 surface = color * (0.065 + 0.27 * rim * rim + 0.68 * pow(max(rim, 0.0), 14.0));
    surface += mix(ROSE, LILAC, frozen) * (curtains + 0.20 * line(wave1, 0.08) + ribbons * 0.65);
    if (inside) surface *= 0.68 * (1.0 - smoothstep(0.16, 0.57, abs(y)));
    return surface;
}

void main() {
    vec3 center = CenterRadius.xyz;
    float radius = CenterRadius.w;
    float distanceToCenter = length(center);
    float reach = max(320.0, radius * 6.0);
    float visibility = 1.0 - smoothstep(reach * 0.80, reach, distanceToCenter);
    float time = Phase.x;
    float age = Phase.y;
    float charge = Phase.z;
    float frozen = Phase.w;
    float flash = Flash * (1.0 - smoothstep(reach * 0.55, reach * 0.88, distanceToCenter));

    float depth = texture(Sampler0, texCoord).r;
    vec4 p = ClipToWorld * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 ray = normalize(p.xyz);
    float travel = depth >= 1.0 ? 100000.0 : length(p.xyz) / max(p.w, 0.000001);
    float along = dot(center, ray);
    vec3 offset = along * ray - center;
    float miss2 = dot(offset, offset);
    float miss = sqrt(miss2);
    float size = clamp(radius * 0.052, 1.25, 4.0);
    float burst = age < 0.0 ? 0.0 : 1.0 - smoothstep(0.0, 0.64, age);
    vec3 light = vec3(0);
    float alpha = 0.0;

    // El centro y los rayos quedan ocultos por las superficies más próximas.
    float extent = mix(size * (6.4 + charge * 5.4 + burst * 2.0), radius, frozen);
    float front = along - sqrt(max(0.0, size * size - miss2));
    if (Control.x < 0.5 && along > 0.0 && miss < extent && travel > front && distanceToCenter > size * 0.8) {
        vec3 axis = center / distanceToCenter;
        vec3 up = abs(axis.y) < 0.99 ? vec3(0, 1, 0) : vec3(1, 0, 0);
        vec3 right = normalize(cross(axis, up));
        float angle = atan(dot(offset, cross(right, axis)), dot(offset, right) + 0.000001);
        float r = miss / size;
        float pixel = clamp(distanceToCenter / (size * float(textureSize(Sampler0, 0).y)), 0.003, 0.6);
        float power = 1.0 + 1.7 * charge + burst + 0.85 * frozen;
        float proximity = smoothstep(size, max(extent * 1.2, size * 5.0), distanceToCenter);
        float halo = (1.0 - smoothstep(0.55, 1.0, miss / extent)) * smoothstep(0.6, 1.2, r);
        float clock = mix(time, 14.0, frozen);
        light += beams(miss / extent, angle, clock, power) * smoothstep(0.85, 1.35, r) * proximity;
        light += mix(ICE, LILAC, frozen) * (0.27 + charge + frozen * 0.68)
                 * line(r, 1.3 + power) * halo * proximity;
        if (r < 6.0) {
            light += core(r, angle, clock, (charge + frozen) * proximity, pixel);
            alpha = 1.0 - smoothstep(1.0 - pixel, 1.0 + pixel, r);
        }
    }

    float waveRadius = min(max(0.0, age) * max(160.0, 2.6 * radius), reach * 0.79);
    if (waveRadius > 0.0) {
        light += shell(ray, center, along, miss2, travel, waveRadius, time, 0.0)
                 * (1.0 - smoothstep(1.4, 5.0, age));
    }
    if (frozen > 0.0) {
        light += shell(ray, center, along, miss2, travel, radius, 14.0, 1.0) * frozen;
    }

    // Coordenadas del bloque visible relativas al origen. El mosaico no se pega a la pantalla.
    if (depth < 1.0) {
        vec3 surface = ray * travel - center;
        float d = length(surface);
        float falloff = d / (size * (5.0 + 10.0 * charge));
        if (Control.x < 0.5) light += ICE * (0.26 + charge * 0.8 + burst * 0.46 + 0.19 * frozen) / (1.0 + falloff * falloff);
        float behind = waveRadius - d;
        if (age >= 0.0 && behind > -8.0 && behind < 74.0) {
            float mask = smoothstep(-8.0, 0.0, behind) * (1.0 - smoothstep(8.0, 74.0, behind))
                       * (1.0 - smoothstep(1.5, 3.4, age));
            vec3 cell = floor(surface * 2.0 + 0.01);
            float noise = hash(cell + floor(age * 12.0));
            vec3 tiles = mix(vec3(0.85, 0.025, 0.61), vec3(0.22, 0.91, 1.0), step(0.74, noise));
            tiles *= 0.18 + 0.82 * step(0.32, noise);
            float cover = mask * (0.52 + 0.41 * noise);
            light = mix(light, tiles, cover) + ROSE * mask * line(behind, 4.2) * 1.32;
            alpha = max(alpha, cover);
        }
    }

    // RGB premultiplicado para el mosaico y el destello, aditivo para la luz.
    fragColor = vec4(mix(light, vec3(1.0), flash), mix(alpha, 1.0, flash)) * visibility * Control.y;
}
