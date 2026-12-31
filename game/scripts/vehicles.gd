class_name Vehicles
## The player's car model and the traffic of Bangladeshi roads.

static var _cache := {}

static func _std(col: Color, rough: float, metal: float) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = col
	m.roughness = rough
	m.metallic = metal
	return m

## The detailed sports car in a paint scheme. Returns {node, wheels, front, tail}.
static func sports_car(paint: Color, trim: Color, plate := "ঢাকা মেট্রো\nগ ১৭-২৬০৪") -> Dictionary:
	var car: Node3D = load("res://assets/car/CarConcept.glb").instantiate()
	var body := _std(paint, 0.28, 0.55)
	body.clearcoat_enabled = true
	body.clearcoat = 1.0
	body.clearcoat_roughness = 0.04
	var second: StandardMaterial3D = body.duplicate()
	second.albedo_color = trim
	var glass := _std(Color(0.03, 0.05, 0.07, 0.42), 0.03, 0.8)
	glass.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	var leather := _std(trim.lerp(Color(0.08, 0.08, 0.09), 0.55), 0.6, 0.0)
	var tail := _std(Color(0.35, 0.01, 0.01), 0.15, 0.3)
	tail.emission_enabled = true
	tail.emission = Color(1, 0.03, 0.02)
	tail.emission_energy_multiplier = 0.4
	# The sample model carries its authors' marks on the plate and the wheel hub.
	for node: Node3D in car.find_children("*", "Node3D", true, false):
		var n := String(node.name)
		if n.contains("License") or n.contains("Emblem"):
			node.visible = false
	var plate_mesh := MeshInstance3D.new()
	var q := QuadMesh.new()
	q.size = Vector2(0.38, 0.13)
	plate_mesh.mesh = q
	plate_mesh.material_override = _std(Color(0.92, 0.92, 0.9), 0.4, 0.0)
	plate_mesh.position = Vector3(0, 0.31, -1.925)
	plate_mesh.rotation.y = PI
	car.add_child(plate_mesh)
	var text := Label3D.new()
	text.text = plate
	text.font = load("res://assets/font/HindSiliguri-Bold.ttf")
	text.font_size = 40
	text.pixel_size = 0.0012
	text.line_spacing = -14
	text.outline_size = 0
	text.modulate = Color(0.05, 0.05, 0.05)
	text.position = Vector3(0, 0.31, -1.93)
	text.rotation.y = PI
	text.double_sided = false
	car.add_child(text)
	var wheels := []
	var front := []
	for n in ["WheelFrontL", "WheelFrontR", "WheelRearL", "WheelRearR"]:
		var w: Node3D = car.find_child(n, true, false)
		# Turn and spin about upright axes through the hub, whatever way the model's node is rotated.
		var hub := _in_car(car, w)
		var turn := Node3D.new()
		turn.position = hub.origin
		car.add_child(turn)
		var spin := Node3D.new()
		turn.add_child(spin)
		var pads := []
		for child: Node3D in w.find_children("*BrakePad*", "Node3D", true, false):
			pads.append([child, _in_car(car, child)])
		w.get_parent().remove_child(w)
		w.owner = null
		spin.add_child(w)
		w.transform = Transform3D(hub.basis, Vector3.ZERO)
		for pair in pads:
			pair[0].get_parent().remove_child(pair[0])
			pair[0].owner = null
			turn.add_child(pair[0])
			pair[0].transform = Transform3D(pair[1].basis, pair[1].origin - hub.origin)
		wheels.append(spin)
		if n.contains("Front"):
			front.append(turn)
	var roof := []
	for n in ["BodyRoofPanel", "InteriorCage", "BodyWindshield", "BodyWindshieldGasket", "InteriorSeatsColor1", "InteriorSeatsColor2", "InteriorSeatsFrame1", "InteriorSeatsFrame2", "InteriorPillar"]:
		var node := car.find_child(n, true, false)
		if node != null:
			roof.append(node)
	var paints := func(name: String) -> Material:
		if name.begins_with("Paint 1"): return body
		if name.begins_with("Paint 2"): return second
		if name == "Glass": return glass
		if name == "Brakelight": return tail
		if name.contains("Carmine"): return leather
		return null
	roof = _merge(car, wheels, roof, paints)
	return {"node": car, "wheels": wheels, "front": front, "tail": tail, "roof": roof}

## The model is about a hundred small meshes, each one its own draw. Parts that move together
## are joined into one mesh with one surface per material: the same picture, far fewer draws.
static func _merge(car: Node3D, wheels: Array, roof: Array, paints: Callable) -> Array:
	var groups := {}  # key -> {root, parts: [[mesh instance, transform in root]]}
	for mi: MeshInstance3D in car.find_children("*", "MeshInstance3D", true, false):
		if mi.material_override != null or not _shown(car, mi):
			continue
		var key := "body"
		var root: Node3D = car
		var moves := false
		var p: Node = mi
		while p != car:
			var n := String(p.name)
			if wheels.has(p):
				key = "wheel%d" % wheels.find(p)
				root = p
				break
			if n.begins_with("InteriorSteeringWheel") or n.contains("BrakePad"):
				moves = true
			if roof.has(p):
				key = "roof"
			elif key == "body" and n.begins_with("Interior"):
				key = "inner"
			p = p.get_parent()
		if moves:
			for i in mi.mesh.get_surface_count():
				var m: Material = paints.call(mi.mesh.surface_get_material(i).resource_name)
				if m != null:
					mi.set_surface_override_material(i, m)
			continue
		if not groups.has(key):
			groups[key] = {"root": root, "parts": []}
		groups[key].parts.append([mi, _in_car(root, mi)])
	var tops := []
	for key: String in groups:
		var cached := "car_" + key
		if not _cache.has(cached):
			_cache[cached] = _join(groups[key].parts)
		var joined := MeshInstance3D.new()
		joined.mesh = _cache[cached][0]
		var names: PackedStringArray = _cache[cached][1]
		for i in names.size():
			var m: Material = paints.call(names[i])
			if m != null:
				joined.set_surface_override_material(i, m)
		if key == "inner":
			joined.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		groups[key].root.add_child(joined)
		if key == "roof":
			tops.append(joined)
		for part in groups[key].parts:
			part[0].mesh = null
	return tops

static func _shown(car: Node, node: Node) -> bool:
	while node != car:
		if not (node as Node3D).visible:
			return false
		node = node.get_parent()
	return true

## Returns [mesh with levels of detail, material names per surface].
static func _join(parts: Array) -> Array:
	var by_material := {}
	for part in parts:
		var mesh: Mesh = part[0].mesh
		var xf: Transform3D = part[1]
		var turn := xf.basis.inverse().transposed()
		var mirrored := xf.basis.determinant() < 0.0
		for i in mesh.get_surface_count():
			var material := mesh.surface_get_material(i)
			if not by_material.has(material):
				by_material[material] = [PackedVector3Array(), PackedVector3Array(), PackedFloat32Array(), PackedVector2Array(), PackedInt32Array()]
			var out: Array = by_material[material]
			var src := mesh.surface_get_arrays(i)
			var verts: PackedVector3Array = src[Mesh.ARRAY_VERTEX]
			var base: int = out[0].size()
			out[0].append_array(xf * verts)
			for k in verts.size():
				out[1].append((turn * src[Mesh.ARRAY_NORMAL][k]).normalized())
			var tangents = src[Mesh.ARRAY_TANGENT]
			for k in verts.size():
				var t := Vector3.RIGHT
				var w := 1.0
				if tangents != null and tangents.size() > 0:
					t = (xf.basis * Vector3(tangents[k * 4], tangents[k * 4 + 1], tangents[k * 4 + 2])).normalized()
					w = tangents[k * 4 + 3] * (-1.0 if mirrored else 1.0)
				out[2].append_array(PackedFloat32Array([t.x, t.y, t.z, w]))
			var uv = src[Mesh.ARRAY_TEX_UV]
			if uv != null and uv.size() == verts.size():
				out[3].append_array(uv)
			else:
				var blank := PackedVector2Array()
				blank.resize(verts.size())
				out[3].append_array(blank)
			var index = src[Mesh.ARRAY_INDEX]
			if index == null or index.size() == 0:
				index = range(verts.size())
			for k in range(0, index.size(), 3):
				out[4].append(base + index[k])
				out[4].append(base + index[k + (2 if mirrored else 1)])
				out[4].append(base + index[k + (1 if mirrored else 2)])
	var builder := ImporterMesh.new()
	var names := PackedStringArray()
	for material: Material in by_material:
		var out: Array = by_material[material]
		var arrays := []
		arrays.resize(Mesh.ARRAY_MAX)
		arrays[Mesh.ARRAY_VERTEX] = out[0]
		arrays[Mesh.ARRAY_NORMAL] = out[1]
		arrays[Mesh.ARRAY_TANGENT] = out[2]
		arrays[Mesh.ARRAY_TEX_UV] = out[3]
		arrays[Mesh.ARRAY_INDEX] = out[4]
		builder.add_surface(Mesh.PRIMITIVE_TRIANGLES, arrays, [], {}, material)
		names.append(material.resource_name)
	builder.generate_lods(25.0, 60.0, [])
	return [builder.get_mesh(), names]

static func _in_car(car: Node, node: Node3D) -> Transform3D:
	var t := node.transform
	var p := node.get_parent()
	while p != car:
		t = (p as Node3D).transform * t
		p = p.get_parent()
	return t

static func _mats() -> Dictionary:
	if not _cache.has("mats"):
		var make := func(rough, metal):
			var m := _std(Color.WHITE, rough, metal)
			m.vertex_color_use_as_albedo = true
			m.vertex_color_is_srgb = true
			return m
		var paint: StandardMaterial3D = make.call(0.3, 0.4)
		paint.clearcoat_enabled = true
		paint.clearcoat = 0.8
		var glow: StandardMaterial3D = make.call(0.3, 0.0)
		glow.emission_enabled = true
		glow.emission = Color(0.6, 0.45, 0.3)
		_cache["mats"] = {"paint": paint, "glass": make.call(0.05, 0.85), "plain": make.call(0.75, 0.0), "metal": make.call(0.35, 0.85), "glow": glow}
	return _cache["mats"]

## A smooth body through cross sections [z, half width, bottom, top], rounded like pressed steel.
static func _loft(mb: MB, mat: String, sections: Array, col: Color, power := 4.0, sides := 20) -> void:
	var rings := []
	for s in sections:
		var ring := PackedVector3Array()
		var cy: float = (s[2] + s[3]) * 0.5
		var hy: float = (s[3] - s[2]) * 0.5
		for i in sides:
			var a := TAU * i / sides
			var cx := cos(a)
			var sy := sin(a)
			ring.append(Vector3(signf(cx) * pow(absf(cx), 2.0 / power) * s[1], cy + signf(sy) * pow(absf(sy), 2.0 / power) * hy, s[0]))
		rings.append(ring)
	for r in rings.size() - 1:
		for i in sides:
			var j := (i + 1) % sides
			mb.quad(mat, rings[r][i], rings[r][j], rings[r + 1][j], rings[r + 1][i], col)
	var last: PackedVector3Array = rings.back()
	var first: PackedVector3Array = rings[0]
	for i in sides:
		var j := (i + 1) % sides
		var c0 := Vector3(0, (sections[0][2] + sections[0][3]) * 0.5, sections[0][0])
		var c1 := Vector3(0, (sections.back()[2] + sections.back()[3]) * 0.5, sections.back()[0])
		mb.quad(mat, c0, first[j], first[i], c0, col)
		mb.quad(mat, c1, last[i], last[j], c1, col)

static func _wheel(mb: MB, x: float, z: float, r: float, w: float) -> void:
	var t := Transform3D(Basis(Vector3(0, 0, 1), PI / 2), Vector3(x + w * 0.5, r, z))
	mb.cylinder("plain", t, Vector3.ZERO, r, w, Color("161616"), 16)
	mb.cylinder("metal", t, Vector3(0, -0.01, 0), r * 0.55, w + 0.02, Color("b9bcc0"), 12)

static func _side_quad(mb: MB, mat: String, x: float, z0: float, z1: float, y0: float, y1: float, col: Color) -> void:
	if x > 0:
		mb.quad(mat, Vector3(x, y0, z1), Vector3(x, y0, z0), Vector3(x, y1, z0), Vector3(x, y1, z1), col)
	else:
		mb.quad(mat, Vector3(x, y0, z0), Vector3(x, y0, z1), Vector3(x, y1, z1), Vector3(x, y1, z0), col)

static func _label(parent: Node3D, text: String, pos: Vector3, yaw: float, size: float, col: Color) -> void:
	var l := Label3D.new()
	l.text = text
	l.font = load("res://assets/font/HindSiliguri-Bold.ttf")
	l.font_size = 64
	l.pixel_size = size / 64.0
	l.modulate = col
	l.outline_size = 8
	l.outline_modulate = Color(0, 0, 0, 0.6)
	l.position = pos
	l.rotation.y = yaw
	l.double_sided = false
	l.visibility_range_end = 70.0
	parent.add_child(l)

## name, body, side band, roof, lettering — Dhaka city services in their usual kind of colours.
const BUSES := [
	["পিপিবী সিটি পরিবহন", "1f5fa8", "f4f1e6", "f4f1e6", "b3261e"],
	["আজমেরী গ্লোরী", "e9e6da", "1c4f9c", "1c4f9c", "ffffff"],
	["বলাকা সার্ভিস", "c0332b", "f4f1e6", "e9e6da", "a51e1e"],
	["গাজীপুর পরিবহন", "2f7d46", "f1d65a", "e9e6da", "14432a"],
	["এয়ারপোর্ট পরিবহন", "e8e8e4", "2a8fb5", "2a8fb5", "ffffff"],
	["ভুঁইয়া পরিবহন", "7a2433", "e8d9b0", "e8d9b0", "5c1020"],
	["মধুমতি পরিবহন", "d9822b", "f4f1e6", "f4f1e6", "7a3a05"],
	["বসুমতী পরিবহন", "2b6f8f", "e9e6da", "c0332b", "0f3a52"],
	["অভিজাত পরিবহন", "3b3f8c", "d9d9d4", "d9d9d4", "22265e"],
	["রাজধানী পরিবহন", "1e7a6d", "f3c33b", "f4f1e6", "0c3d36"],
]

const KINDS := ["sedan", "sedan", "bus", "truck", "cng", "cng", "bike", "sedan", "bus", "rickshaw"]

## Traffic facing +Z. Returns {node, length, width}.
static func traffic(kind: String, variant: int) -> Dictionary:
	var colours := ["c62828", "1565c0", "eeeeee", "2e7d32", "f9a825", "37474f", "6a1b9a", "00838f"]
	var col := Color(colours[variant % colours.size()])
	var root := Node3D.new()
	var size := {"sedan": [4.4, 1.8], "bus": [10.0, 2.5], "truck": [7.4, 2.4], "cng": [2.7, 1.35], "bike": [2.0, 0.7], "rickshaw": [2.4, 1.2]}
	var key := "%s%d" % [kind, variant % (BUSES.size() if kind == "bus" else colours.size())]
	if not _cache.has(key):
		var mb := MB.new()
		var dark := Color("121417")
		match kind:
			"sedan":
				_loft(mb, "paint", [[-2.2, 0.72, 0.42, 0.9], [-2.0, 0.86, 0.3, 1.02], [-1.2, 0.9, 0.26, 1.04], [0.7, 0.9, 0.26, 0.98], [1.7, 0.87, 0.28, 0.86], [2.15, 0.7, 0.36, 0.7]], col)
				_loft(mb, "glass", [[-1.55, 0.7, 0.94, 1.03], [-0.9, 0.76, 0.94, 1.46], [0.25, 0.76, 0.92, 1.48], [1.15, 0.7, 0.9, 0.99]], dark)
				_loft(mb, "paint", [[-0.95, 0.66, 1.38, 1.5], [0.25, 0.66, 1.4, 1.52]], col)
				for x in [-0.8, 0.8]:
					_wheel(mb, x, -1.35, 0.34, 0.24)
					_wheel(mb, x, 1.4, 0.34, 0.24)
				for x in [-0.55, 0.55]:
					mb.box("glow", Transform3D.IDENTITY, Vector3(x, 0.66, 2.17), Vector3(0.34, 0.12, 0.04), Color("fff3d0"))
					mb.box("glow", Transform3D.IDENTITY, Vector3(x, 0.8, -2.2), Vector3(0.4, 0.12, 0.04), Color("b00000"))
			"bus":
				var c: Array = BUSES[variant % BUSES.size()]
				var body := Color(c[1])
				var band := Color(c[2])
				var roof := Color(c[3])
				_loft(mb, "paint", [[-5.0, 1.15, 0.55, 2.95], [-4.75, 1.25, 0.45, 3.1], [4.5, 1.25, 0.45, 3.1], [4.82, 1.22, 0.45, 3.02], [5.0, 1.12, 0.6, 2.75]], body, 9.0, 24)
				_loft(mb, "paint", [[-4.8, 1.05, 3.0, 3.18], [4.6, 1.05, 3.0, 3.18]], roof, 6.0, 16)
				for side in [-1.0, 1.0]:
					var x: float = side * 1.262
					_side_quad(mb, "paint", x, -4.85, 4.85, 1.0, 1.55, band)
					_side_quad(mb, "paint", x * 1.001, -4.85, 4.85, 1.55, 1.63, roof)
					_side_quad(mb, "plain", x * 1.001, -4.85, 4.85, 0.5, 0.72, Color("3a3d40"))
					# sliding windows in aluminium frames
					for i in 8:
						var z := -4.6 + i * 1.12
						_side_quad(mb, "metal", x * 1.002, z, z + 1.0, 1.74, 2.72, Color("c9ced2"))
						_side_quad(mb, "glass", x * 1.004, z + 0.05, z + 0.48, 1.8, 2.66, dark)
						_side_quad(mb, "glass", x * 1.004, z + 0.52, z + 0.95, 1.8, 2.66, dark)
					# old scrapes and patched panels
					for i in 4:
						var z := -3.9 + i * 2.3 + (variant % 3) * 0.2
						_side_quad(mb, "plain", x * 1.003, z, z + 0.7, 0.8 + 0.04 * i, 0.84 + 0.04 * i, Color("9a9c9e"))
				# Left-hand traffic: the doors are on the left (+X).
				for z in [3.55, -1.3]:
					_side_quad(mb, "metal", 1.268, z, z + 0.9, 0.55, 2.74, Color("aeb4ba"))
					_side_quad(mb, "paint", 1.272, z + 0.05, z + 0.85, 0.6, 1.55, band)
					_side_quad(mb, "glass", 1.272, z + 0.07, z + 0.43, 1.62, 2.68, dark)
					_side_quad(mb, "glass", 1.272, z + 0.47, z + 0.83, 1.62, 2.68, dark)
					mb.beam("metal", Vector3(1.29, 1.0, z + 0.45), Vector3(1.29, 1.5, z + 0.45), 0.035, Color("e4e7ea"))
				for x in [-0.55, 0.55]:
					mb.box("glass", Transform3D.IDENTITY, Vector3(x, 2.0, 5.0), Vector3(1.02, 1.1, 0.05), dark)
				mb.box("plain", Transform3D.IDENTITY, Vector3(0, 2.78, 5.0), Vector3(1.9, 0.34, 0.06), Color("f2efe4"))
				mb.box("glass", Transform3D.IDENTITY, Vector3(0, 2.2, -5.0), Vector3(1.9, 0.8, 0.05), dark)
				for z in [5.04, -5.04]:
					mb.box("metal", Transform3D.IDENTITY, Vector3(0, 0.62, z), Vector3(2.42, 0.22, 0.16), Color("5b6066"))
				for i in 5:
					mb.box("plain", Transform3D.IDENTITY, Vector3(0, 0.95 + i * 0.09, 5.01), Vector3(0.9, 0.035, 0.04), dark)
				for x in [-1.32, 1.32]:
					mb.beam("plain", Vector3(x * 0.93, 2.5, 4.9), Vector3(x * 1.1, 2.15, 5.2), 0.05, dark)
					mb.box("plain", Transform3D.IDENTITY, Vector3(x * 1.1, 2.0, 5.2), Vector3(0.14, 0.34, 0.08), dark)
				for x in [-0.85, 0.85]:
					mb.box("glow", Transform3D.IDENTITY, Vector3(x, 0.95, 5.02), Vector3(0.3, 0.18, 0.05), Color("fff3d0"))
					mb.box("glow", Transform3D.IDENTITY, Vector3(x, 1.0, -5.02), Vector3(0.22, 0.3, 0.05), Color("b00000"))
				for side in [-1.0, 1.0]:
					for z in [-3.0, 2.7]:
						_side_quad(mb, "plain", side * 1.266, z - 0.66, z + 0.66, 0.46, 1.12, Color("0d0e10"))
						_wheel(mb, side * 1.13, z, 0.52, 0.36)
			"truck":
				_loft(mb, "paint", [[1.7, 1.15, 0.8, 2.9], [3.2, 1.18, 0.75, 2.85], [3.55, 1.1, 0.8, 2.3], [3.7, 1.02, 0.85, 1.5]], col, 8.0, 24)
				mb.box("glass", Transform3D.IDENTITY, Vector3(0, 2.25, 3.55), Vector3(1.95, 0.75, 0.08), dark)
				mb.box("paint", Transform3D.IDENTITY, Vector3(0, 2.0, -1.05), Vector3(2.42, 1.9, 5.1), Color("c8791e"))
				for i in 6:
					for x in [-1.215, 1.215]:
						_side_quad(mb, "paint", x, -3.4 + i * 0.82, -2.95 + i * 0.82, 1.35, 2.65, Color(colours[(variant + i) % colours.size()]))
				mb.box("plain", Transform3D.IDENTITY, Vector3(0, 0.8, 0.1), Vector3(1.8, 0.35, 7.0), dark)
				for x in [-1.0, 1.0]:
					for z in [-2.6, -1.4, 2.7]:
						_wheel(mb, x, z, 0.52, 0.34)
			"cng":
				_loft(mb, "paint", [[-1.35, 0.6, 0.35, 1.0], [-1.15, 0.66, 0.3, 1.1], [0.9, 0.64, 0.3, 1.1], [1.3, 0.3, 0.4, 0.95]], Color("1b7a3a"), 5.0)
				_loft(mb, "paint", [[-1.25, 0.56, 1.6, 1.78], [-0.9, 0.66, 1.62, 1.92], [0.55, 0.62, 1.62, 1.9], [0.95, 0.45, 1.55, 1.7]], Color("2a2d28") if variant % 3 == 0 else Color("e8c21a"), 3.0)
				for x in [-0.6, 0.6]:
					for z in [-1.12, -0.05, 0.85]:
						mb.beam("paint", Vector3(x, 1.05, z), Vector3(x * 0.96, 1.7, z * 0.95), 0.06, Color("1b7a3a"))
					_wheel(mb, x, -0.85, 0.27, 0.16)
				mb.box("glass", Transform3D.IDENTITY, Vector3(0, 1.38, 0.95), Vector3(1.05, 0.55, 0.04), dark)
				mb.box("paint", Transform3D.IDENTITY, Vector3(0, 1.3, -1.2), Vector3(1.18, 0.6, 0.06), Color("1b7a3a"))
				_wheel(mb, 0.0, 1.05, 0.27, 0.16)
				mb.box("glow", Transform3D.IDENTITY, Vector3(0, 0.85, 1.31), Vector3(0.2, 0.14, 0.05), Color("fff3d0"))
			"bike":
				_wheel(mb, 0.0, -0.7, 0.32, 0.12)
				_wheel(mb, 0.0, 0.7, 0.32, 0.12)
				_loft(mb, "paint", [[-0.7, 0.1, 0.55, 0.8], [-0.1, 0.18, 0.4, 0.82], [0.4, 0.2, 0.55, 1.02], [0.55, 0.1, 0.7, 0.95]], col, 2.4, 12)
				mb.beam("metal", Vector3(0, 0.32, 0.7), Vector3(0, 1.1, 0.45), 0.07, Color("aaaaaa"))
				mb.beam("plain", Vector3(-0.35, 1.1, 0.45), Vector3(0.35, 1.1, 0.45), 0.05, dark)
				# rider
				_loft(mb, "plain", [[-0.35, 0.18, 0.85, 1.45], [-0.05, 0.2, 0.9, 1.5]], Color("31445c"), 2.5, 12)
				_loft(mb, "paint", [[-0.3, 0.13, 1.52, 1.8], [-0.02, 0.13, 1.52, 1.8]], col, 2.0, 12)
				for x in [-0.16, 0.16]:
					mb.beam("plain", Vector3(x, 0.9, -0.25), Vector3(x, 0.85, 0.2), 0.14, Color("232a36"))
					mb.beam("plain", Vector3(x, 0.85, 0.2), Vector3(x, 0.42, 0.25), 0.12, Color("232a36"))
					mb.beam("plain", Vector3(x, 1.35, -0.1), Vector3(x * 1.6, 1.1, 0.45), 0.09, Color("31445c"))
			"rickshaw":
				for p in [[0.0, 0.85], [-0.55, -0.7], [0.55, -0.7]]:
					for i in 16:
						var a := TAU * i / 16.0
						var b := TAU * (i + 1) / 16.0
						var c := Vector3(p[0], 0.36, p[1])
						mb.beam("plain", c + Vector3(0, sin(a), cos(a)) * 0.36, c + Vector3(0, sin(b), cos(b)) * 0.36, 0.05, dark)
						if i % 2 == 0:
							mb.beam("metal", c, c + Vector3(0, sin(a), cos(a)) * 0.35, 0.012, Color("cccccc"))
				mb.beam("metal", Vector3(0, 0.36, 0.85), Vector3(0, 1.15, 0.6), 0.05, Color("8a1f1f"))
				mb.beam("metal", Vector3(0, 0.6, 0.7), Vector3(0, 0.55, -0.7), 0.06, Color("8a1f1f"))
				mb.box("paint", Transform3D.IDENTITY, Vector3(0, 0.8, -0.7), Vector3(1.0, 0.18, 0.6), col)
				mb.box("paint", Transform3D.IDENTITY, Vector3(0, 1.1, -1.0), Vector3(1.0, 0.6, 0.08), Color("1a5fb4"))
				_loft(mb, "paint", [[-1.08, 0.5, 1.4, 1.95], [-0.8, 0.54, 1.75, 2.05], [-0.45, 0.5, 1.9, 2.0]], Color("b3261e"), 2.5, 14)
		_cache[key] = mb.mesh(_mats())
	var mi := MeshInstance3D.new()
	mi.mesh = _cache[key]
	mi.visibility_range_end = 420.0
	root.add_child(mi)
	if kind == "bus":
		var c: Array = BUSES[variant % BUSES.size()]
		var ink := Color(c[4])
		for side in [-1.0, 1.0]:
			_label(root, c[0], Vector3(side * 1.29, 1.27, 0), side * PI / 2, 0.42, ink)
		_label(root, c[0], Vector3(0, 2.78, 5.04), 0.0, 0.22, Color("1a1a1a"))
		_label(root, c[0], Vector3(0, 1.35, -5.04), PI, 0.24, ink)
		_label(root, "ঢাকা মেট্রো-ব ১%d-%d%d২%d" % [variant % 5, variant % 7 + 1, variant % 9, variant % 8], Vector3(0, 0.62, -5.14), PI, 0.13, Color.WHITE)
	if kind == "truck":
		_label(root, "মায়ের দোয়া", Vector3(0, 2.3, -3.63), PI, 0.4, Color("fff7d0"))
	return {"node": root, "length": size[kind][0], "width": size[kind][1]}

## A car of another body style, built to the same shape of answer as sports_car.
## Each style: body sections, cabin sections, roof sections, half track, axles, wheel radius, driver's eye.
const BODIES := {
	"hatch": {"body": [[-1.75, 0.7, 0.45, 1.0], [-1.55, 0.83, 0.32, 1.06], [0.9, 0.83, 0.3, 0.98], [1.6, 0.8, 0.32, 0.84], [1.95, 0.66, 0.4, 0.7]],
		"glass": [[-1.66, 0.72, 0.98, 1.1], [-1.45, 0.76, 0.96, 1.54], [0.35, 0.76, 0.94, 1.54], [1.15, 0.7, 0.92, 1.0]],
		"roof": [[-1.48, 0.68, 1.46, 1.6], [0.35, 0.68, 1.46, 1.6]], "track": 0.75, "axle": [-1.2, 1.25], "tyre": 0.33, "eye": Vector3(0.0, 1.3, 0.1)},
	"saloon": {"body": [[-2.25, 0.74, 0.45, 0.92], [-2.05, 0.87, 0.34, 1.0], [-1.2, 0.89, 0.3, 1.02], [0.9, 0.89, 0.3, 0.98], [1.9, 0.86, 0.32, 0.86], [2.25, 0.72, 0.4, 0.72]],
		"glass": [[-1.5, 0.72, 0.96, 1.04], [-0.95, 0.76, 0.96, 1.46], [0.3, 0.76, 0.94, 1.46], [1.2, 0.7, 0.92, 1.0]],
		"roof": [[-1.0, 0.68, 1.4, 1.52], [0.3, 0.68, 1.4, 1.52]], "track": 0.8, "axle": [-1.4, 1.45], "tyre": 0.34, "eye": Vector3(0.0, 1.24, 0.1)},
	"suv": {"body": [[-2.2, 0.8, 0.55, 1.2], [-2.0, 0.95, 0.45, 1.25], [0.9, 0.95, 0.45, 1.2], [1.9, 0.92, 0.47, 1.08], [2.2, 0.8, 0.55, 0.92]],
		"glass": [[-2.12, 0.86, 1.18, 1.3], [-1.95, 0.88, 1.16, 1.86], [0.45, 0.88, 1.14, 1.86], [1.15, 0.82, 1.12, 1.22]],
		"roof": [[-2.0, 0.82, 1.8, 1.96], [0.45, 0.82, 1.8, 1.96]], "track": 0.86, "axle": [-1.4, 1.45], "tyre": 0.43, "eye": Vector3(0.0, 1.58, 0.25)},
	"van": {"body": [[-2.35, 0.82, 0.45, 1.15], [-2.2, 0.93, 0.36, 1.2], [1.6, 0.93, 0.36, 1.18], [2.3, 0.86, 0.42, 1.0], [2.45, 0.74, 0.5, 0.85]],
		"glass": [[-2.3, 0.86, 1.14, 1.9], [-2.2, 0.9, 1.14, 1.98], [1.45, 0.88, 1.14, 1.98], [2.2, 0.8, 1.04, 1.2]],
		"roof": [[-2.28, 0.86, 1.88, 2.14], [1.45, 0.84, 1.88, 2.14]], "track": 0.83, "axle": [-1.55, 1.6], "tyre": 0.36, "eye": Vector3(0.0, 1.62, 1.0)},
	"pickup": {"body": [[-0.15, 0.93, 0.5, 1.2], [1.1, 0.93, 0.48, 1.15], [2.15, 0.9, 0.5, 1.02], [2.4, 0.78, 0.58, 0.88]],
		"glass": [[-0.1, 0.84, 1.12, 1.84], [0.9, 0.84, 1.1, 1.84], [1.5, 0.8, 1.08, 1.18]],
		"roof": [[-0.15, 0.82, 1.78, 1.94], [0.92, 0.8, 1.78, 1.94]], "track": 0.86, "axle": [-1.6, 1.6], "tyre": 0.44, "eye": Vector3(0.0, 1.56, 0.55)},
}

static func player_car(spec: Array, paint: String) -> Dictionary:
	var col := Color(paint if paint != "" else spec[7])
	if spec.size() > 11:
		return custom_car(spec[11], col, Color(spec[8]))
	return sports_car(col, Color(spec[8]))

static func custom_car(style: String, paint: Color, trim: Color) -> Dictionary:
	var def: Dictionary = BODIES[style]
	var dark := Color("121417")
	var car := Node3D.new()
	var mesh := func(mb: MB) -> MeshInstance3D:
		var mi := MeshInstance3D.new()
		mi.mesh = mb.mesh(_mats())
		car.add_child(mi)
		return mi
	var mb := MB.new()
	_loft(mb, "paint", def.body, paint, 5.0, 24)
	var nose: Array = def.body.back()
	var rear: Array = def.body.front()
	var w: float = def.track
	for x in [-1.0, 1.0]:
		mb.box("glow", Transform3D.IDENTITY, Vector3(x * nose[1] * 0.68, (nose[2] + nose[3]) * 0.5 + 0.06, nose[0] + 0.01), Vector3(0.3, 0.12, 0.05), Color("fff3d0"))
		# side mirrors and a rubbing strip
		var front: float = def.glass.back()[0]
		mb.box("paint", Transform3D.IDENTITY, Vector3(x * (w + 0.22), def.glass.back()[2] + 0.12, front - 0.1), Vector3(0.22, 0.14, 0.09), paint)
		_side_quad(mb, "plain", x * (w + 0.165 if style in ["suv", "pickup", "van"] else w + 0.115), def.axle[0] + 0.55, def.axle[1] - 0.55, 0.5, 0.66, trim)
		for z in def.axle:
			mb.box("plain", Transform3D.IDENTITY, Vector3(x * (w + 0.02), def.tyre + def.tyre * 0.92, z), Vector3(0.32, 0.09, def.tyre * 2.2), trim)
	mb.box("plain", Transform3D.IDENTITY, Vector3(0, nose[2] + 0.12, nose[0] + 0.02), Vector3(nose[1] * 0.8, 0.14, 0.04), dark)
	mb.box("plain", Transform3D.IDENTITY, Vector3(0, def.body[0][2] + 0.08, def.body[0][0] - 0.02), Vector3(rear[1] * 1.8, 0.14, 0.1), dark)
	if style == "pickup":
		mb.box("plain", Transform3D.IDENTITY, Vector3(0, 0.62, -1.3), Vector3(1.8, 0.24, 2.3), dark)
		for x in [-0.92, 0.92]:
			mb.box("paint", Transform3D.IDENTITY, Vector3(x, 0.98, -1.3), Vector3(0.1, 0.55, 2.4), paint)
		mb.box("paint", Transform3D.IDENTITY, Vector3(0, 0.98, -2.45), Vector3(1.9, 0.55, 0.1), paint)
		rear = [-2.5, 0.93, 0.6, 1.2]
	if style == "suv":
		mb.box("plain", Transform3D.IDENTITY, Vector3(0, 1.05, -2.3), Vector3(0.7, 0.7, 0.2), dark)
	mesh.call(mb)
	var top := MB.new()
	_loft(top, "glass", def.glass, dark, 6.0, 20)
	_loft(top, "paint", def.roof, paint, 5.0, 20)
	# window pillars, so the glass reads as windows
	var last: Array = def.glass[def.glass.size() - 2]
	for x in [-1.0, 1.0]:
		var from: float = def.glass[1][0]
		for i in 3:
			var z := lerpf(from, last[0], i / 2.0)
			top.beam("paint", Vector3(x * last[1] * 1.005, last[2], z), Vector3(x * last[1] * 0.985, last[3] - 0.04, z), 0.09, paint)
		top.beam("metal", Vector3(x * last[1] * 1.02, last[2] + 0.03, def.glass[0][0]), Vector3(x * last[1] * 1.02, last[2] + 0.03, last[0] + 0.1), 0.035, Color("c4c8cc"))
	var roof := [mesh.call(top)]
	var tail := _std(Color(0.35, 0.01, 0.01), 0.15, 0.3)
	tail.emission_enabled = true
	tail.emission = Color(1, 0.03, 0.02)
	tail.emission_energy_multiplier = 0.4
	for x in [-1.0, 1.0]:
		var lamp := MeshInstance3D.new()
		var box := BoxMesh.new()
		box.size = Vector3(0.24, 0.16, 0.05)
		lamp.mesh = box
		lamp.material_override = tail
		lamp.position = Vector3(x * rear[1] * 0.72, rear[3] - 0.14, rear[0] - 0.02)
		car.add_child(lamp)
	_label(car, "ঢাকা মেট্রো\nগ ১৭-২৬০৪", Vector3(0, rear[2] + 0.2, rear[0] - 0.08), PI, 0.1, Color.WHITE)
	# what the driver sees from inside
	var eye: Vector3 = def.eye
	var dash := MB.new()
	dash.box("plain", Transform3D.IDENTITY, Vector3(0, eye.y - 0.42, eye.z + 0.72), Vector3(w * 2.0, 0.16, 0.3), Color("26282c"))
	mesh.call(dash)
	var wheel := MeshInstance3D.new()
	wheel.name = "InteriorSteeringWheel"
	var torus := TorusMesh.new()
	torus.inner_radius = 0.15
	torus.outer_radius = 0.19
	wheel.mesh = torus
	wheel.material_override = _std(dark, 0.6, 0.0)
	wheel.position = Vector3(-0.34, eye.y - 0.5, eye.z + 0.62)
	wheel.rotation.x = -PI * 0.38
	car.add_child(wheel)
	var wheels := []
	var front := []
	for z in [def.axle[1], def.axle[0]]:
		for x in [w, -w]:
			var turn := Node3D.new()
			turn.position = Vector3(x, def.tyre, z)
			car.add_child(turn)
			var spin := Node3D.new()
			turn.add_child(spin)
			var tyre := MB.new()
			var across := Transform3D(Basis(Vector3(0, 0, 1), PI / 2), Vector3(0.13, 0, 0))
			tyre.cylinder("plain", across, Vector3.ZERO, def.tyre, 0.26, Color("161616"), 18)
			tyre.cylinder("metal", across, Vector3(0, -0.01, 0), def.tyre * 0.58, 0.28, Color("b9bcc0"), 10)
			for k in 4:
				tyre.box("plain", Transform3D(Basis(Vector3.RIGHT, k * PI / 4), Vector3.ZERO), Vector3(signf(x) * 0.15, 0, 0), Vector3(0.02, def.tyre * 1.05, 0.06), Color("4a4e53"))
			var mi := MeshInstance3D.new()
			mi.mesh = tyre.mesh(_mats())
			spin.add_child(mi)
			wheels.append(spin)
			if z > 0.0:
				front.append(turn)
	return {"node": car, "wheels": wheels, "front": front, "tail": tail, "roof": roof, "eye": eye}
