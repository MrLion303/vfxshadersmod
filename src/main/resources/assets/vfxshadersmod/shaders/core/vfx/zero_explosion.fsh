#version 150
uniform sampler2D Sampler0;
uniform mat4 ClipToWorld;
uniform vec4 CenterRadius;
uniform vec3 Control;
in vec2 texCoord;
out vec4 fragColor;

float band(float x, float w) { return w / (w + abs(x)); }
float gate(float a, float b, float t) { return smoothstep(a, b, t); }
// Ruido periódico para unir los extremos de atan sin una costura radial.
float ringNoise(float angle, float cells, float offset) {
    float x=(angle/6.28318530718+.5)*cells+offset;
    vec2 cell=mod(floor(x)+vec2(0.,1.),cells);
    vec2 values=fract(sin(cell*47.1)*3456.7);
    return mix(values.x,values.y,smoothstep(0.,1.,fract(x)));
}

float noise(float n) {
    float x = floor(n);
    float f = smoothstep(0., 1., fract(n));
    return mix(fract(sin(x * 47.1) * 3456.7), fract(sin((x+1.) * 47.1) * 3456.7), f);
}

// Roturas de plasma con desviaciones a distintas escalas y ramas laterales.
vec3 fracture(vec2 q, float t, float radius) {
    float r = length(q);
    if (r > radius) return vec3(0.);
    float a = atan(q.y, q.x + 1.e-6);
    float lane = a * 2.22817 + .22 * sin(a * 5.) + .3;
    float seed = mod(floor(lane),14.) * 141.;
    float x = r * 17.;
    float wander = (noise(x + seed) - .5) * .29 + (noise(4.*x + seed) - .5) * .10
                 + (noise(17.*x + seed + t * 3.) - .5) * .042;
    float side = (fract(lane) - .5 + wander) * r;
    float body = band(side, .0028) + .3 * band(side, .023);
    float branch = band(side - .17 * max(0., r - .18), .001) * gate(.18, .24, r);
    return (vec3(.28,.62,1.) * body + vec3(.78,.42,1.) * branch)
            * (1. - gate(radius * (.24 + .42 * noise(seed)),radius,r));
}

void main() {
    float t = Control.z;
    bool blackout = Control.x < 4.5;
    float depth = texture(Sampler0, texCoord).r;
    vec4 p = ClipToWorld * vec4(texCoord*2.-1.,depth*2.-1.,1.);
    vec3 ray = normalize(p.xyz);
    float hit = depth >= 1. ? 1.e6 : length(p.xyz) / max(p.w,1.e-6);
    vec3 center = CenterRadius.xyz;
    float dist = max(length(center),.01);
    float along = dot(ray,center);
    float miss = length(ray*along-center);
    vec3 axis = dist > .02 ? center/dist : vec3(0.,1.,0.);
    vec3 side = normalize(cross(axis, abs(axis.y)>.99 ? vec3(1,0,0) : vec3(0,1,0)));
    // Proyección estereográfica continua incluso a 90 grados del epicentro.
    // El antiguo descarte con along <= 0 cortaba el cielo con una diagonal.
    float facing = dot(ray,axis);
    vec2 q = vec2(dot(ray,side),dot(ray,cross(side,axis))) * (dist / 80.)
             * (2. / max(.08,1.+facing));
    vec3 blue = vec3(.18,.68,1.);
    vec3 pink = vec3(.96,.31,.81);
    float r = length(q);
    float a = atan(q.y,q.x+1.e-6);
    float fog = gate(0.,1.,t) * (1.-gate(14.,17.,t));
    float sky = step(1.,depth);
    vec3 c = vec3(.012,.055,.16) * (1.4 - .65 * ray.y) * sky;
    float alpha = sky * .9;
    float impact = t - 3.;
    float radius = max(0., impact * 105.);
    float fade = 1.-gate(6.,10.,t);

    // Una grieta en el cenit proyecta una columna al epicentro.
    float zenith = length(ray.xz);
    float above = gate(-.12,.24,ray.y);
    if (sky > 0. && above > 0.) {
        float spread = .14 + .72 * gate(6.,8.5,t);
        float angle = atan(ray.z, ray.x+1.e-6);
        c += above * (fracture(ray.xz,t,spread) + blue * band(zenith,.07)) * (1.+gate(6.,9.,t));
        c += above * blue * band(zenith - spread*.77,.035) * ringNoise(angle,346.,0.) * gate(5.,7.,t);
        c += vec3(1.,.28,.03) * (1.-gate(.013,.031,zenith)) * 1.75 * gate(7.,8.,t);
    }
    float beam = gate(1.,2.,t) * (1.-gate(3.,3.25,t));
    float plane = dot(center.xz,ray.xz) / max(dot(ray.xz,ray.xz),.0001);
    vec3 column = plane*ray-center;
    if (plane>0. && plane<hit && column.y>0.) {
        float endFade = gate(0.,1.5,plane)*gate(0.,1.5,hit-plane)
                      * gate(0.,1.,column.y)*gate(.005,.045,zenith);
        c += vec3(1.,.09,.035)*beam*endFade*(2.*band(length(column.xz),.95) + .33*band(length(column.xz),9.));
    }
    float halo = gate(-.68,.42,facing) * gate(-3.,.5,hit-along);
    if (halo > 0.) {
        vec3 light = blue * band(r,.061) * (1.4 + 1.3 * beam);
        light += fracture(q,t,.09+1.8*gate(2.9,3.9,t)) * fade * 1.2;
        float streak = ringNoise(a,276.,0.) * ringNoise(a,50.,-r*1.3+t*.3);
        light += mix(blue,pink,.3+.25*sin(6.*a)) * streak * 1.95 * gate(3.,3.35,t)
                 * (1.-gate(.01,1.6,r)) * fade;
        c += light * halo;
    }
    float chord = radius*radius - miss*miss;
    if (chord > 0.) {
        float root = sqrt(chord);
        float travel = along-root > 0. ? along-root : along+root;
        if (travel > 0. && travel < hit) {
            float rim = pow(1. - clamp(root/radius,0.,1.),3.);
            float edge = gate(0.,max(.15,radius*.024),radius-miss);
            c += (blue*(.21+2.5*rim)+pink*.1)*(1.-gate(4.,6.,t))*edge*gate(0.,1.,hit-travel);
        }
    }
    c += blue * 1.3 * band(length(ray*hit-center)-radius,4.) * gate(3.,3.15,t) * fade;
    float flash = gate(2.85,3.15,t)*(1.-gate(3.24,3.82,t))
                + gate(8.9,9.45,t)*(1.-gate(9.8,10.7,t));
    c = mix(c,vec3(1.),flash);
    alpha = mix(alpha,1.,flash);

    // El túnel se cierra en una línea azul y se descubre de nuevo el cielo anterior.
    vec2 uv = texCoord-.5;
    uv.x *= float(textureSize(Sampler0,0).x)/float(textureSize(Sampler0,0).y);
    float angle = atan(uv.y,uv.x+1.e-7);
    float radial = length(uv);
    float warp = ringNoise(angle,723.,0.)*.7 + ringNoise(angle,232.,0.) + .38*noise(10.*radial + t*4.);
    float width = mix(.24,.001,gate(10.4,13.5,t));
    vec3 tunnel = mix(blue,vec3(1.,.29,.19),smoothstep(.91,1.,abs(sin(angle+.2))))
                * (warp + .2) * (1. - gate(10.3,12.6,t)) / (1.+radial*.87);
    tunnel += vec3(.7,.94,1.) * band(uv.y,width) * band(uv.x,.22) * (1.-gate(12.,14.1,t));
    float closing = gate(9.85,10.6,t);
    c = mix(c,tunnel,closing);
    // El túnel sin apagón suma luz al mundo. Al cerrarse queda transparencia total.
    alpha = mix(alpha,blackout ? 1. : 0.,closing);
    if (!blackout) fog *= 1.-gate(12.6,14.1,t);
    fragColor = vec4(c,alpha)*fog*Control.y;
}
