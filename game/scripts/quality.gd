class_name Quality
## Graphics presets. "high" is the look of 1.0.6.

const ORDER := ["low", "medium", "high", "ultra"]
const NAMES := {"low": ["লো", "Low"], "medium": ["মিডিয়াম", "Medium"], "high": ["হাই", "High"], "ultra": ["আল্ট্রা", "Ultra"]}
const SETS := {
	"low": {"scale": 0.65, "msaa": Viewport.MSAA_DISABLED, "shadow": 0, "shadow_far": 0.0, "ahead": 4, "traffic": 9, "people": 0.5, "glow": false},
	"medium": {"scale": 0.8, "msaa": Viewport.MSAA_DISABLED, "shadow": 1024, "shadow_far": 55.0, "ahead": 5, "traffic": 12, "people": 0.75, "glow": false},
	"high": {"scale": 1.0, "msaa": Viewport.MSAA_2X, "shadow": 2048, "shadow_far": 90.0, "ahead": 7, "traffic": 16, "people": 1.0, "glow": false},
	"ultra": {"scale": 1.0, "msaa": Viewport.MSAA_4X, "shadow": 4096, "shadow_far": 140.0, "ahead": 9, "traffic": 20, "people": 1.4, "glow": true},
}
const FPS := [30, 60, 90, 120]

static var now: Dictionary = SETS.high

static func apply(id: String, viewport: Viewport, sun: DirectionalLight3D, env: Environment) -> void:
	now = SETS.get(id, SETS.high)
	viewport.scaling_3d_scale = now.scale
	viewport.msaa_3d = now.msaa
	sun.shadow_enabled = now.shadow > 0
	if now.shadow > 0:
		RenderingServer.directional_shadow_atlas_set_size(now.shadow, true)
		sun.directional_shadow_max_distance = now.shadow_far
	env.glow_enabled = now.glow
	env.glow_intensity = 0.5
	env.glow_bloom = 0.05
	env.fog_depth_end = now.ahead * 80.0 - 20.0
	env.fog_depth_begin = minf(90.0, env.fog_depth_end * 0.3)
