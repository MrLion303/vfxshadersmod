#version 150
uniform mat4 ClipToWorld;
uniform vec4 Shows; // Horizonte, audio, osciloscopio, espiral.
uniform vec4 Sky;   // Campo, estelas, vórtice, galaxia.
uniform vec2 Params; // Tiempo y pase de iluminación.
// Cámara relativa al centro de la base y altura del escenario, en unidades de radio.
uniform vec4 StageBars;
uniform vec4 StageSync;
uniform vec4 StageScope;
uniform vec4 StageMilk;
uniform vec4 StageField;
uniform vec4 TrailColor; // RGB de las estelas y opacidad del cielo arcoíris.
uniform vec4 Bass;
uniform vec4 Mids;
uniform vec4 Highs;
in vec2 texCoord;
out vec4 fragColor;
const float TAU = 6.28318530718;
const vec3 MINT = vec3(.16,1.,.69);
const vec3 CYAN = vec3(.32,.89,1.);
const vec3 PINK = vec3(1.,.24,.79);
float t;
float sq(float x) { return x*x; }
float glow(float x, float w) { return 1./(1.+sq(x/w)); }
float hash(vec2 p) {
    vec3 v=fract(p.xyx*vec3(.1031,.11369,.13787));
    v+=dot(v,v.yzx+19.19);
    return fract((v.x+v.y)*v.z);
}
float noise(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float fbm(vec2 p) {
    float f=0., gain=.53;
    for (int i=0;i<5;i++) {
        f+=noise(p)*gain;
        p=mat2(1.68,1.26,-1.26,1.68)*p+7.2;
        gain*=.5;
    }
    return f;
}
mat2 rot(float a) { return mat2(cos(a),sin(a),-sin(a),cos(a)); }
float sound(int i) {
    i=i%12;
    if (i<4) return Bass[i];
    if (i<8) return Mids[i-4];
    return Highs[i-8];
}

float level(float index, bool synced) {
    float a=index*TAU/96.;
    if (!synced) {
        float beat=.5+.5*sin(3.*a+t*2.2+sin(5.*a-t));
        return .22+.57*beat+.13*sin(11.*a-t*3.4)+.06*sin(19.*a+t*6.1);
    }
    float f=mod(index*.375,12.);
    float v=mix(sound(int(f)),sound(int(f)+1),smoothstep(0.,1.,fract(f)));
    return .045+v*(.85+.1*cos(5.*a))+.16*sound(int(mod(index,12.)));
}

// El anillo superior y el horizonte se alimentan de las mismas columnas y la misma paleta.
vec4 spectrum(vec3 d, float a, bool synced) {
    float x=fract(a/TAU+.5)*96.;
    float slot=abs(fract(x)-.5);
    float h=clamp(level(floor(x),synced),.035,1.);
    float rho=max(.001,length(d.xz));
    float y=d.y/rho;
    float cap=.07+h*1.78;
    float axis=1.-smoothstep(.36,.41,slot);
    float body=smoothstep(-.02,.005,y)*(1.-smoothstep(cap-.005,cap,y));
    float tip=glow(y-cap-.024,.008);
    vec3 col=mix(vec3(.28,.64,.94),vec3(.42,.95,.92),smoothstep(0.,.32,y));
    col=mix(col,vec3(.94,1.,.41),smoothstep(.31,.67,y));
    col=mix(col,PINK,smoothstep(.67,1.,y));
    float halo=glow(y-cap,.12)*.09;
    vec3 c=axis*(col*(body+halo)+vec3(1.)*tip);
    float opacity=axis*max(body,tip);
    if (d.y>.45) {
        float r=rho/d.y;
        float ring=glow(r-.115,.004);
        float u=(r-.132)/.27;
        float bar=axis*smoothstep(0.,.016,u)*(1.-smoothstep(h-.012,h,u));
        vec3 radial=mix(CYAN,vec3(.97,1.,.34),smoothstep(.04,.46,u));
        radial=mix(radial,PINK,smoothstep(.46,.8,u));
        c+=radial*bar+ring*vec3(.94,1.,.56);
        opacity=max(opacity,max(bar,ring));
    }
    return vec4(c,opacity);
}

vec3 oscilloscope(vec3 d, float a, float el) {
    vec3 c=vec3(0);
    for (int i=0;i<4;i++) {
        float k=float(i);
        float h=.12+k*.17+.091*sin(a*6.+t*1.8+k*1.9)
                +.041*cos(13.*a-2.6*t+k*1.6)+.019*sin(28.*a+t*4.+k);
        float dx=el-h*1.28;
        vec3 col=i==0?vec3(.9,1.,.97):i==1?MINT:i==2?vec3(.03,.95,.95):vec3(.64,.9,1.);
        c+=col*(glow(dx,.006)+.28*glow(dx,.026));
    }
    if (d.y>.53) {
        vec2 q=rot(t*.23)*d.xz/d.y;
        // Curva de Lissajous punteada. Resolver la fase desde X evita recorrer cientos de puntos.
        float ax=q.x/.66;
        if (abs(ax)<1.035) {
            float u=asin(clamp(ax,-1.,1.));
            for (int k=0;k<2;k++) {
                float phi=k==0?u:3.14159-u;
                float discrete=floor(phi*32.+.5)/32.;
                vec2 pos=vec2(.66*sin(discrete),.36*sin(2.*discrete+.9*sin(t*.97)));
                float e=length(q-pos);
                c+=mix(MINT,vec3(1.),.5+.5*sin(t))*(glow(e,.006)*1.6+glow(e,.018)*.28);
            }
        }
    }
    return c+MINT*.16*glow(el,.16);
}

vec3 milkdrop(float a, float zen) {
    float u=log(max(.001,tan(zen*.5)));
    float twist=1.38*zen+.28*sin(4.*zen-1.5*t)+t*.94+1.38*u;
    float phase=8.*a+twist;
    float strand=glow(sin(phase),.37+.17*sin(1.6*t));
    float rings=glow(sin(5.6*u-t*2.7+.19*sin(phase*2.)),.15)*(1.-smoothstep(.47,1.3,zen));
    vec3 col=mix(vec3(.38,.09,.88),PINK,.5+.5*sin(3.*a+t*1.5+zen*3.));
    col=mix(col,vec3(1.,.44,.21),.68*pow(.5+.5*cos(4.*a-t*1.6),4.));
    return col*(.6*strand+1.3*rings)+vec3(.99,.31,.15)*glow(zen-1.57,.12)*(.23+.17*sin(t*2.2));
}

// El eje Z une el norte y el sur. El ángulo crece desde +X (este) hacia +Y y -X (oeste).
vec3 trails(vec3 d) {
    float lat=acos(clamp(d.z,-1.,1.));
    float a=atan(d.y,d.x+1.e-7);
    float sum=0.;
    for (int i=0;i<3;i++) {
        float k=float(i);
        float row=lat*(87.+k*17.)+k*.19;
        float id=floor(row);
        float seed=hash(vec2(id,k+9.));
        float offset=fract(row)-.14-.72*hash(vec2(id,19.+k));
        float phase=fract((t*.41-a)/TAU+seed);
        float tail=.032+.16*hash(vec2(id,3.+k));
        float v=(1.-smoothstep(0.,tail,phase))*smoothstep(0.,.003,phase);
        float w=.038+.093*seed*seed;
        sum+=v*(glow(offset,w)+.25*glow(offset,w*3.6))*(.21+seed*seed);
    }
    return sum*TrailColor.rgb*vec3(.91,.9,1.);
}

vec3 starfield(float a,float zen) {
    float light=0.;
    for (int i=0;i<3;i++) {
        float k=float(i);
        float slot=(a/TAU+.5)*(236.+k*72.);
        float row=log(max(.001,zen))*7.5-t*(2.1+k*.54);
        vec2 id=floor(vec2(slot,row));
        float seed=hash(id+k*14.);
        float x=(fract(slot)-.16-.68*seed)*max(.15,sin(zen));
        float y=fract(row)-.18-.65*hash(id+11.);
        light+=glow(x,.062)*glow(y,.018+.041*seed)*(.44+seed);
    }
    // Evitar un halo blanco continuo cuando las capas se suman a un cielo claro.
    float visible=smoothstep(.052,.32,zen)*(1.-smoothstep(1.40,1.57,zen));
    return vec3(.79,.85,1.)*(1.-exp(-1.24*light))*visible;
}

// Nubes retorcidas alrededor de un eje celeste fijo, con una onda que viaja hacia el borde.
vec4 vortex(vec3 d) {
    vec3 axis=normalize(vec3(0.,.53,-1.));
    float facing=dot(d,axis);
    if(facing<.74) return vec4(0);
    vec2 p=vec2(d.x,dot(d,cross(vec3(1.,0.,0.),axis))*1.24)/facing/.43;
    float r=length(p);
    if (r>1.68) return vec4(0);
    float cycle=mod(t,5.8);
    float pulse=glow(r-cycle*1.28,.15)*(1.-smoothstep(.5,1.18,cycle));
    vec2 swirl=rot(.43*t+4.6*r-1.3*r*r)*p;
    float distort=fbm(swirl*2.6 + vec2(.08*t,0.));
    float f=fbm(swirl*6.+distort*2.7);
    float filaments=fbm(swirl*vec2(5.,14.)+f*2.5-t*.05);
    float shape=r+.45*(distort-.52)+.16*(f-.5);
    float m=1.-smoothstep(.74,1.42,shape);
    float heat=clamp(1.03-shape*.92+.78*(f-.5)+.45*(filaments-.45)+pulse*.22,0.,1.);
    vec3 col=mix(vec3(.23,.018,.024),vec3(.98,.16,.055),smoothstep(.0,.56,heat));
    col=mix(col,vec3(1.,.68,.28),pow(heat,3.));
    col+=vec3(1.,.34,.08)*(.36*glow(shape-.88,.063)+.22*pulse+.42*glow(r,.21));
    return vec4(col*m,m);
}

vec3 galaxy(vec3 d) {
    vec3 axis=normalize(vec3(.74,.6,.3));
    float dist=dot(d,axis);
    vec2 p=vec2(dot(d,normalize(cross(axis,vec3(0,1,0)))),dist);
    float f=fbm(p*4.+fbm(p*8.));
    float band=glow(dist+.13*(f-.5),.105);
    float dust=smoothstep(.16,.82,fbm(p*19.+vec2(9.,f*2.)));
    vec3 c=vec3(.009,.014,.063)+vec3(.052,.031,.135)*f;
    c+=mix(vec3(.09,.24,.52),vec3(.67,.25,.65),f)*band*(.34+1.62*dust);
    c+=vec3(.92,.76,.59)*band*pow(dust,4.)*.85;
    vec2 uv=vec2(atan(d.z,d.x+1.e-6),asin(clamp(d.y,-1.,1.)));
    for (int i=0;i<3;i++) {
        vec2 q=uv*(60.+float(i)*112.);
        vec2 id=floor(q);
        float s=hash(id);
        float r=length(fract(q)-.17-.66*vec2(hash(id+9.),hash(id+21.)));
        c+=mix(CYAN,vec3(1.,.9,.72),s)*glow(r,.035+.055*s)
           *step(.84-.26*band,s)*(.74+.21*sin(1.7*t+s*121.));
    }
    return c;
}

// Intersección con la pared y el techo de un cilindro fijo, abierto por abajo.
// La dirección resultante depende del punto del escenario, no de dónde se mire.
vec4 stagePoint(vec4 stage, vec3 ray) {
    vec3 eye=stage.xyz;
    float height=max(stage.w,.001);
    float nearest=1.e8;
    float aa=dot(ray.xz,ray.xz);
    float b=dot(eye.xz,ray.xz);
    // Esta forma evita restar dos términos grandes en vistas lejanas.
    float lateral=eye.x*ray.z-eye.z*ray.x;
    float disc=aa-lateral*lateral;
    if (aa>1.e-10 && disc>=0.) {
        vec2 ts=(-b+vec2(-1.,1.)*sqrt(disc))/aa;
        vec2 ys=eye.y+ts*ray.y;
        if (ts.y>0. && ys.y>=0. && ys.y<=height) nearest=ts.y;
        if (ts.x>0. && ys.x>=0. && ys.x<=height) nearest=ts.x;
    }
    if (abs(ray.y)>1.e-6) {
        float top=(height-eye.y)/ray.y;
        vec2 onRoof=eye.xz+top*ray.xz;
        if (top>0. && top<nearest && dot(onRoof,onRoof)<=1.00001) nearest=top;
    }
    if (nearest>=1.e8) return vec4(0.,1.,0.,0.);
    vec3 p=eye+nearest*ray;
    p.y*=2./height;
    return vec4(normalize(p),smoothstep(0.,.028,p.y));
}

float azimuth(vec3 p) { return atan(p.z,p.x+1.e-7); }

vec4 stageBars(vec4 stage, vec3 ray, bool synced) {
    vec4 hit=stagePoint(stage,ray);
    if (hit.w<=0.) return vec4(0.);
    return spectrum(hit.xyz,azimuth(hit.xyz),synced)*hit.w;
}

// Limitar la suma de los máximos sin oscurecer el fondo entre las luces.
vec4 lightLayer(vec3 energy) {
    float peak=max(energy.r,max(energy.g,energy.b));
    float brightness=1.-exp(-1.45*peak);
    return vec4(energy*(brightness/max(peak,.0001)),.8*brightness);
}

void main() {
    t=Params.x;
    float bars=max(Shows.x,Shows.y);
    if (Params.y>.5) {
        float amp=max(max(bars,Shows.z),max(Shows.w,Sky.x));
        vec3 tint=bars*vec3(.19,.044,.108)+Shows.z*vec3(.026,.16,.092)
                 +Shows.w*mix(vec3(.14,.028,.14),vec3(.22,.085,.027),.5+.5*sin(t*2.))
                 +Sky.x*vec3(.015,.067,.128);
        fragColor=vec4(tint*(.81+.1*cos(t*3.)+.17*Bass.x),.33*amp);
        return;
    }
    vec3 d=normalize((ClipToWorld*vec4(texCoord*2.-1.,1.,1.)).xyz);
    vec4 c=vec4(0.);
    if (Sky.w>0.) c=vec4(galaxy(d),1.)*Sky.w;
    if (TrailColor.w>0.) {
        vec3 hue=.5+.5*cos(t*.84+vec3(0.,4.18879,2.09439));
        c=mix(c,vec4(hue,1.),TrailColor.w);
    }
    if (Sky.z>0.) {
        vec4 v=vortex(d)*Sky.z;
        c=v+c*(1.-v.a);
    }
    if (Sky.y>0.) {
        float el=asin(clamp(d.y,-1.,1.));
        c.rgb+=trails(d)*Sky.y*smoothstep(-.12,.018,el);
    }
    vec3 energy=vec3(0.);
    if (Sky.x>0.) {
        vec4 hit=stagePoint(StageField,d);
        if (hit.w>0.) energy+=starfield(azimuth(hit.xyz),acos(clamp(hit.y,0.,1.)))*Sky.x*hit.w;
    }
    if (Shows.z>0.) {
        vec4 hit=stagePoint(StageScope,d);
        if (hit.w>0.) energy+=oscilloscope(hit.xyz,azimuth(hit.xyz),asin(clamp(hit.y,0.,1.)))*Shows.z*hit.w;
    }
    if (Shows.w>0.) {
        vec4 hit=stagePoint(StageMilk,d);
        if (hit.w>0.) energy+=milkdrop(azimuth(hit.xyz),acos(clamp(hit.y,0.,1.)))*Shows.w*hit.w;
    }
    vec4 lights=lightLayer(energy);
    c=lights+(1.-lights.a)*c;
    if (bars>0.) {
        vec4 b=vec4(0.);
        if (Shows.x>0.) b=stageBars(StageBars,d,false)*Shows.x;
        if (Shows.y>0.) b=max(b,stageBars(StageSync,d,true)*Shows.y);
        c=b+(1.-b.a)*c;
    }
    fragColor=c;
}
