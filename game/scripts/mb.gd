class_name MB
## Collects triangles by material and turns them into one mesh.

var surfaces := {}

func _s(mat: String) -> Array:
	if not surfaces.has(mat):
		surfaces[mat] = [PackedVector3Array(), PackedVector3Array(), PackedVector2Array(), PackedColorArray(), PackedFloat32Array(), PackedInt32Array()]
	return surfaces[mat]

## Corners go counter-clockwise as seen from the visible side: bottom-left, bottom-right, top-right, top-left.
func quad(mat: String, a: Vector3, b: Vector3, c: Vector3, d: Vector3, col := Color.WHITE, uv := Rect2(0, 0, 1, 1)) -> void:
	var s := _s(mat)
	var verts: PackedVector3Array = s[0]
	var i := verts.size()
	var n := (b - a).cross(c - a)
	if n.length_squared() < 1e-10:
		n = (c - a).cross(d - a)
	n = n.normalized()
	var t := (b - a).normalized()
	if (b - a).length_squared() < 1e-8:
		t = (c - d).normalized()
	for p in [a, b, c, d]:
		s[0].append(p)
		s[1].append(n)
		s[3].append(col)
		s[4].append_array(PackedFloat32Array([t.x, t.y, t.z, 1.0]))
	s[2].append(Vector2(uv.position.x, uv.end.y))
	s[2].append(uv.end)
	s[2].append(Vector2(uv.end.x, uv.position.y))
	s[2].append(uv.position)
	s[5].append_array(PackedInt32Array([i, i + 2, i + 1, i, i + 3, i + 2]))

## A box in the frame of `t`; texture repeats every `tile` metres.
func box(mat: String, t: Transform3D, centre: Vector3, size: Vector3, col := Color.WHITE, tile := 2.0, bottom := false) -> void:
	var h := size * 0.5
	var p := func(x, y, z): return t * (centre + Vector3(x * h.x, y * h.y, z * h.z))
	var u := Rect2(0, 0, size.x / tile, size.y / tile)
	var w := Rect2(0, 0, size.z / tile, size.y / tile)
	var v := Rect2(0, 0, size.x / tile, size.z / tile)
	quad(mat, p.call(-1, -1, 1), p.call(1, -1, 1), p.call(1, 1, 1), p.call(-1, 1, 1), col, u)
	quad(mat, p.call(1, -1, -1), p.call(-1, -1, -1), p.call(-1, 1, -1), p.call(1, 1, -1), col, u)
	quad(mat, p.call(1, -1, 1), p.call(1, -1, -1), p.call(1, 1, -1), p.call(1, 1, 1), col, w)
	quad(mat, p.call(-1, -1, -1), p.call(-1, -1, 1), p.call(-1, 1, 1), p.call(-1, 1, -1), col, w)
	quad(mat, p.call(-1, 1, 1), p.call(1, 1, 1), p.call(1, 1, -1), p.call(-1, 1, -1), col, v)
	if bottom:
		quad(mat, p.call(-1, -1, -1), p.call(1, -1, -1), p.call(1, -1, 1), p.call(-1, -1, 1), col, v)

func cylinder(mat: String, t: Transform3D, base: Vector3, radius: float, height: float, col := Color.WHITE, sides := 8, top := -1.0) -> void:
	var r2 := radius if top < 0.0 else top
	for i in sides:
		var a0 := TAU * i / sides
		var a1 := TAU * (i + 1) / sides
		var d0 := Vector3(sin(a0), 0, cos(a0))
		var d1 := Vector3(sin(a1), 0, cos(a1))
		var up := Vector3(0, height, 0)
		quad(mat, t * (base + d0 * radius), t * (base + d1 * radius), t * (base + up + d1 * r2), t * (base + up + d0 * r2), col, Rect2(float(i) / sides, 0, 1.0 / sides, height / 2.0))
		quad(mat, t * (base + up), t * (base + up + d0 * r2), t * (base + up + d1 * r2), t * (base + up), col)

## A thin square beam from p to q.
func beam(mat: String, p: Vector3, q: Vector3, thick: float, col := Color.WHITE) -> void:
	var d := q - p
	var side := d.cross(Vector3.UP)
	if side.length_squared() < 1e-8:
		side = Vector3.RIGHT
	side = side.normalized() * thick * 0.5
	var up := side.cross(d).normalized() * thick * 0.5
	for pair in [[side, up], [up, -side], [-side, -up], [-up, side]]:
		var a: Vector3 = pair[0]
		var b: Vector3 = pair[1]
		quad(mat, p + a - b, p + a + b, q + a + b, q + a - b, col)

## Flat ground never casts a visible shadow, so it is kept out of the shadow pass.
const GROUND := ["asphalt", "paver", "grass", "soil", "paddy", "water", "river"]

## Adds the collected triangles under `parent`: ground and standing things apart.
func into(parent: Node3D, materials: Dictionary) -> void:
	for ground in [true, false]:
		var keys := surfaces.keys().filter(func(k): return GROUND.has(k) == ground)
		if keys.is_empty():
			continue
		var mi := MeshInstance3D.new()
		mi.mesh = mesh(materials, keys)
		if ground:
			mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		parent.add_child(mi)

func mesh(materials: Dictionary, keys := []) -> ArrayMesh:
	var m := ArrayMesh.new()
	for key in (surfaces.keys() if keys.is_empty() else keys):
		var s: Array = surfaces[key]
		var arrays := []
		arrays.resize(Mesh.ARRAY_MAX)
		arrays[Mesh.ARRAY_VERTEX] = s[0]
		arrays[Mesh.ARRAY_NORMAL] = s[1]
		arrays[Mesh.ARRAY_TEX_UV] = s[2]
		arrays[Mesh.ARRAY_COLOR] = s[3]
		arrays[Mesh.ARRAY_TANGENT] = s[4]
		arrays[Mesh.ARRAY_INDEX] = s[5]
		m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
		m.surface_set_material(m.get_surface_count() - 1, materials[key])
	return m
