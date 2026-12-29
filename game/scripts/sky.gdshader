shader_type sky;

uniform vec3 top : source_color = vec3(0.18, 0.43, 0.77);
uniform vec3 horizon : source_color = vec3(0.72, 0.82, 0.92);
uniform vec3 cloud : source_color = vec3(1.0);
uniform float cover = 0.5;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
	vec2 i = floor(p), f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float fbm(vec2 p) {
	float a = 0.5, v = 0.0;
	for (int i = 0; i < 5; i++) {
		v += a * noise(p);
		p = p * 2.03 + vec2(1.7, 9.2);
		a *= 0.5;
	}
	return v;
}

void sky() {
	float up = max(EYEDIR.y, 0.0);
	vec3 col = mix(horizon, top, pow(up, 0.55));
	vec2 p = EYEDIR.xz / (up + 0.12);
	float n = fbm(p * 1.3);
	float c = smoothstep(1.0 - cover - 0.08, 1.0 - cover + 0.22, n) * smoothstep(0.0, 0.12, up);
	col = mix(col, cloud * mix(0.82, 1.05, fbm(p * 3.1)), c * 0.92);
	if (LIGHT0_ENABLED) {
		float d = max(dot(EYEDIR, LIGHT0_DIRECTION), 0.0);
		col += LIGHT0_COLOR * (pow(d, 900.0) * 6.0 + pow(d, 12.0) * 0.12) * LIGHT0_ENERGY * (1.0 - c * 0.7);
	}
	COLOR = EYEDIR.y < 0.0 ? mix(horizon, vec3(0.2, 0.19, 0.17), min(-EYEDIR.y * 6.0, 1.0)) : col;
}
