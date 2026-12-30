class_name People
## Real human models (Microsoft Rocketbox, MIT) with idle and walk animations.

const MODELS := ["Male_Adult_01", "Female_Adult_01", "Male_Adult_08", "Female_Adult_05"]
static var _cache := {}
static var _anims := {}

static func _anim(path: String) -> Animation:
	if not _anims.has(path):
		var scene: Node = load(path).instantiate()
		var player: AnimationPlayer = scene.find_children("*", "AnimationPlayer", true, false)[0]
		var best: Animation = null
		for n in player.get_animation_list():
			var a := player.get_animation(n)
			if best == null or a.get_track_count() > best.get_track_count():
				best = a
		best = best.duplicate()
		# Keep the figure in place: the world moves it, not the clip.
		for t in range(best.get_track_count() - 1, -1, -1):
			var path_text := str(best.track_get_path(t))
			if not path_text.begins_with("Skeleton3D:"):
				best.remove_track(t)
				continue
			var bone := path_text.get_slice(":", 1)
			if best.track_get_type(t) == Animation.TYPE_POSITION_3D and bone != "Bip01 Pelvis":
				best.remove_track(t)
		best.loop_mode = Animation.LOOP_LINEAR
		scene.free()
		_anims[path] = best
	return _anims[path]

static func _materials(model: String, mesh: Mesh) -> Array:
	if not _cache.has(model):
		var dir := "res://assets/people/%s/" % model
		var files := {}
		for f in ResourceLoader.list_directory(dir):
			for kind in ["body_color", "body_normal", "head_color", "head_normal", "opacity_color"]:
				if f.contains(kind):
					files[kind] = load(dir + f)
		var out := []
		for i in mesh.get_surface_count():
			var src := mesh.surface_get_material(i).resource_name.to_lower()
			var m := StandardMaterial3D.new()
			m.roughness = 0.75
			m.metallic_specular = 0.25
			if src.contains("opacity"):
				m.albedo_texture = files.get("opacity_color")
				m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA_SCISSOR
				m.alpha_scissor_threshold = 0.4
				m.cull_mode = BaseMaterial3D.CULL_DISABLED
			else:
				var part := "head" if src.contains("head") else "body"
				m.albedo_texture = files.get(part + "_color")
				m.normal_enabled = true
				m.normal_texture = files.get(part + "_normal")
			out.append(m)
		_cache[model] = out
	return _cache[model]

static func make(index: int, walking: bool, far := 90.0) -> Node3D:
	var model: String = MODELS[index % MODELS.size()]
	var person: Node3D = load("res://assets/people/%s/%s.fbx" % [model, model]).instantiate()
	for mi: MeshInstance3D in person.find_children("*", "MeshInstance3D", true, false):
		var mats := _materials(model, mi.mesh)
		for i in mats.size():
			mi.set_surface_override_material(i, mats[i])
		mi.visibility_range_end = far
	var sex := "f" if model.begins_with("F") else "m"
	var player: AnimationPlayer = person.find_children("*", "AnimationPlayer", true, false)[0]
	for n in player.get_animation_library_list():
		player.remove_animation_library(n)
	var lib := AnimationLibrary.new()
	lib.add_animation("go", _anim("res://assets/anim/%s_%s.fbx" % [sex, "walk" if walking else "idle"]))
	player.add_animation_library("", lib)
	player.autoplay = "go"
	player.ready.connect(func():
		player.play("go")
		player.seek(randf() * player.current_animation_length))
	person.add_to_group("people")
	person.set_meta("player", player)
	return person

## Only the people close enough to be seen moving are animated; the rest hold their pose.
static func tick(tree: SceneTree, camera: Camera3D) -> void:
	var eye := camera.global_position
	var ahead := -camera.global_basis.z
	for p: Node3D in tree.get_nodes_in_group("people"):
		var to := p.global_position - eye
		var far := to.length_squared()
		var player: AnimationPlayer = p.get_meta("player")
		var on := far < 55.0 * 55.0 and (far < 144.0 or to.dot(ahead) > 0.0)
		if player.active != on:
			player.active = on
