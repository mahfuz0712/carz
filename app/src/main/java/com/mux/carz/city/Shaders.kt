package com.mux.carz.city

/**
 * GLSL for the city. Lighting is worked out per pixel: sun and sky, shine on paint and glass,
 * grain on road and walls, and headlights at night.
 */
object Shaders {
    const val CITY_VERTEX = """
        uniform mat4 uViewProjection;
        uniform mat4 uModel;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        varying vec3 vWorld;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying float vMaterial;
        void main() {
            vec4 world = uModel * vec4(aPosition, 1.0);
            gl_Position = uViewProjection * world;
            vWorld = world.xyz;
            vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
            vColor = aColor.rgb;
            vMaterial = floor(aColor.a * 12.75 + 0.5);
        }
    """

    const val CITY_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec3 uEye;
        uniform vec3 uFog;
        uniform vec3 uCar;
        uniform vec2 uCarDirection;
        uniform float uFar;
        uniform float uNight;
        uniform float uShadow;
        varying vec3 vWorld;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying float vMaterial;

        float hash(vec2 p) {
            p = mod(p, 97.0);
            return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
        }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
        }

        void main() {
            if (uShadow > 0.0) {
                gl_FragColor = vec4(0.0, 0.0, 0.0, vColor.r * uShadow);
                return;
            }
            vec3 toEye = uEye - vWorld;
            float distance = length(toEye);
            vec3 v = toEye / distance;
            vec3 n = normalize(vNormal);
            if (dot(n, v) < -0.25) n = -n;
            vec3 base = vColor;
            vec3 sun = normalize(vec3(0.45, 0.75, -0.35));
            float shine = 0.0;
            float mirror = 0.0;
            float glow = 0.0;
            float m = vMaterial;
            float detail = clamp(1.0 - distance / 90.0, 0.0, 1.0);

            if (m == 1.0) {
                base *= 1.0 + detail * (noise(vWorld.xz * 9.0) - 0.5) * 0.3 + (noise(vWorld.xz * 0.45) - 0.5) * 0.18;
                shine = 0.08;
            } else if (m == 2.0) {
                vec2 face = vec2(vWorld.x + vWorld.z, vWorld.y);
                base *= 1.0 + detail * (noise(face * 6.0) - 0.5) * 0.12 + (noise(face * 0.7) - 0.5) * 0.16;
                // Rain streaks and street grime
                base *= 1.0 - 0.14 * clamp(1.0 - vWorld.y / 1.6, 0.0, 1.0) * step(abs(n.y), 0.5);
            } else if (m == 4.0) {
                base *= 1.0 + detail * (noise(vWorld.xz * 4.0) - 0.5) * 0.28 + (noise(vWorld.xz * 0.2) - 0.5) * 0.3;
            } else if (m == 5.0) {
                mirror = 0.35;
                shine = 0.7;
            } else if (m == 6.0) {
                mirror = 0.1;
                shine = 0.55;
            } else if (m == 7.0) {
                if (uNight > 0.5) {
                    base = vec3(1.0, 0.8, 0.45);
                    glow = 1.0;
                } else {
                    mirror = 0.3;
                    shine = 0.6;
                }
            } else if (m == 8.0) {
                glow = mix(0.45, 1.0, uNight);
            } else if (m == 9.0) {
                base *= 1.0 + (noise(vec2(vWorld.x + vWorld.y, vWorld.z + vWorld.y) * 3.5) - 0.5) * 0.55 * (0.4 + detail);
            }

            float up = n.y * 0.5 + 0.5;
            float direct = max(dot(n, sun), 0.0);
            vec3 ambient = mix(mix(vec3(0.44, 0.40, 0.36), vec3(0.62, 0.67, 0.76), up),
                               mix(vec3(0.15, 0.15, 0.22), vec3(0.24, 0.28, 0.45), up), uNight);
            vec3 sunlight = mix(vec3(0.56, 0.49, 0.39), vec3(0.12, 0.15, 0.24), uNight);
            vec3 light = ambient + sunlight * direct;

            if (uNight > 0.5) {
                // Headlights: a cone on whatever is ahead of the car.
                vec3 d = vWorld - uCar;
                float ahead = dot(d.xz, uCarDirection);
                if (ahead > 0.5 && ahead < 45.0) {
                    float aside = abs(d.x * uCarDirection.y - d.z * uCarDirection.x);
                    float cone = clamp(1.0 - aside / (1.5 + ahead * 0.35), 0.0, 1.0) * (1.0 - ahead / 45.0);
                    light += vec3(1.0, 0.92, 0.72) * cone * clamp(1.0 - abs(d.y) / 6.0, 0.0, 1.0) * 1.1;
                }
            }

            vec3 color = base * light;
            if (mirror > 0.0) {
                vec3 r = reflect(-v, n);
                vec3 reflected = mix(vec3(0.35, 0.33, 0.30), uFog * 1.05, clamp(r.y * 2.0 + 0.5, 0.0, 1.0));
                float edge = pow(1.0 - clamp(dot(n, v), 0.0, 1.0), 3.0);
                color = mix(color, reflected, clamp(mirror + edge * 0.45, 0.0, 0.85));
            }
            if (shine > 0.0) {
                float spark = pow(max(dot(n, normalize(sun + v)), 0.0), 40.0);
                color += sunlight * spark * shine * 1.6;
            }
            color = mix(color, base * 1.15, glow);
            float fog = clamp((distance - uFar * 0.3) / (uFar * 0.68), 0.0, 1.0);
            gl_FragColor = vec4(mix(color, uFog, fog), 1.0);
        }
    """

    /** Plain sun-and-shade, used if a phone cannot compile the detailed shader above. */
    const val CITY_FRAGMENT_SIMPLE = """
        precision mediump float;
        uniform vec3 uFog;
        uniform float uNight;
        uniform float uShadow;
        varying vec3 vNormal;
        varying vec3 vColor;
        void main() {
            if (uShadow > 0.0) {
                gl_FragColor = vec4(0.0, 0.0, 0.0, vColor.r * uShadow);
                return;
            }
            float up = normalize(vNormal).y * 0.5 + 0.5;
            vec3 color = vColor * (0.6 + 0.45 * up) * mix(1.0, 0.45, uNight);
            gl_FragColor = vec4(color, 1.0);
        }
    """

    const val SIGN_VERTEX = """
        uniform mat4 uMatrix;
        uniform float uFar;
        attribute vec3 aPosition;
        attribute vec2 aUv;
        varying vec2 vUv;
        varying float vFog;
        void main() {
            gl_Position = uMatrix * vec4(aPosition, 1.0);
            vUv = aUv;
            vFog = clamp((gl_Position.w - uFar * 0.3) / (uFar * 0.68), 0.0, 1.0);
        }
    """

    const val SIGN_FRAGMENT = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform vec3 uFog;
        uniform float uLight;
        varying vec2 vUv;
        varying float vFog;
        void main() { gl_FragColor = vec4(mix(texture2D(uTexture, vUv).rgb * uLight, uFog, vFog), 1.0); }
    """

    const val SKY_VERTEX = """
        uniform vec3 uRight;
        uniform vec3 uUp;
        uniform vec3 uForward;
        attribute vec2 aPosition;
        varying vec3 vRay;
        void main() {
            gl_Position = vec4(aPosition, 0.0, 1.0);
            vRay = uForward + uRight * aPosition.x + uUp * aPosition.y;
        }
    """

    const val SKY_FRAGMENT = """
        precision mediump float;
        uniform vec3 uHorizon;
        uniform vec3 uZenith;
        uniform float uNight;
        varying vec3 vRay;
        float hash(vec2 p) { return fract(sin(dot(mod(p, 61.0), vec2(12.9898, 78.233))) * 4375.85); }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
        }
        void main() {
            vec3 d = normalize(vRay);
            float h = clamp(d.y, 0.0, 1.0);
            vec3 color = mix(uHorizon, uZenith, pow(h, 0.55));
            vec3 sun = normalize(vec3(0.45, 0.75, -0.35));
            float facing = max(dot(d, sun), 0.0);
            if (d.y > 0.02) {
                vec2 p = d.xz / (d.y + 0.18) * 2.2;
                float cloud = noise(p) * 0.65 + noise(p * 2.7) * 0.35;
                cloud = smoothstep(0.55, 0.85, cloud) * clamp(d.y * 5.0, 0.0, 1.0);
                color = mix(color, mix(vec3(1.0), vec3(0.16, 0.18, 0.28), uNight), cloud * 0.8);
            }
            color += mix(vec3(1.0, 0.92, 0.7), vec3(0.8, 0.85, 1.0), uNight) * (pow(facing, 600.0) + pow(facing, 12.0) * 0.12);
            gl_FragColor = vec4(color, 1.0);
        }
    """
}
