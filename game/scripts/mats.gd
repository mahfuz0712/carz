class_name Mats
## The shared materials of the world.

static func _tex(name: String) -> Texture2D:
	return load("res://assets/tex/" + name)

static func _m(albedo := "", normal := "", rough := 0.85, metal := 0.0, scale := 1.0, rough_map := "") -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.vertex_color_use_as_albedo = true
	m.vertex_color_is_srgb = true
	m.roughness = rough
	m.metallic = metal
	m.metallic_specular = 0.35
	m.uv1_scale = Vector3(scale, scale, 1)
	m.texture_filter = BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS_ANISOTROPIC
	if albedo != "":
		m.albedo_texture = _tex(albedo)
	if normal != "":
		m.normal_enabled = true
		m.normal_texture = _tex(normal)
	if rough_map != "":
		m.roughness = 1.0
		m.roughness_texture = _tex(rough_map)
	return m

static func _leaf(name: String) -> StandardMaterial3D:
	var m := _m(name, "", 0.9)
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA_SCISSOR
	m.alpha_scissor_threshold = 0.45
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	m.backlight_enabled = true
	m.backlight = Color(0.25, 0.32, 0.12)
	return m

static func build() -> Dictionary:
	var out := {
		"asphalt": _m("asphalt.jpg", "asphalt_n.png", 0.9, 0.0, 1.0, "asphalt_r.jpg"),
		"paver": _m("paver.jpg", "paver_n.png", 0.85),
		"plaster": _m("plaster.jpg", "plaster_n.png", 0.9),
		"brick": _m("brick.jpg", "brick_n.png", 0.9),
		"facade_a": _m("facade_a.jpg", "facade_a_n.png", 1.0, 0.0, 1.0, "facade_a_r.jpg"),
		"facade_b": _m("facade_b.jpg", "facade_b_n.png", 1.0, 0.0, 1.0, "facade_b_r.jpg"),
		"facade_c": _m("facade_c.jpg", "facade_c_n.png", 1.0, 0.0, 1.0, "facade_c_r.jpg"),
		"goods": _m("goods.jpg", "", 0.55),
		"shutter": _m("shutter.jpg", "shutter_n.png", 0.45, 0.35),
		"mural": _m("mural.jpg", "", 0.8),
		"glass": _m("glass.jpg", "", 0.08, 0.75),
		"tin": _m("tin.jpg", "tin_n.png", 0.45, 0.55),
		"concrete": _m("concrete.jpg", "plaster_n.png", 0.85),
		"grass": _m("grass.jpg", "ground_n.png", 0.95),
		"soil": _m("soil.jpg", "ground_n.png", 0.95),
		"paddy": _m("paddy.jpg", "ground_n.png", 0.9),
		"bark": _m("bark.jpg", "", 0.95),
		"plain": _m("", "", 0.8),
		"gloss": _m("", "", 0.22, 0.45),
		"metal": _m("", "", 0.35, 0.85),
		"water": _m("", "water_n.png", 0.06, 0.55),
		"river": _m("", "water_n.png", 0.35, 0.05),
		"leaves": _leaf("leaves.png"),
		"mango": _leaf("leaves_mango.png"),
		"flower": _leaf("leaves_flower.png"),
		"tea": _leaf("tea.png"),
		"palm": _leaf("palm.png"),
	}
	var glow := _m("", "", 0.5)
	glow.emission_enabled = true
	glow.emission = Color(1.0, 0.86, 0.6)
	glow.emission_energy_multiplier = 0.9
	out["glow"] = glow
	out["signs"] = Signs.material
	return out
